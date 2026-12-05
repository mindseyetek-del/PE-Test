package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.engine.DashboardSummary
import com.example.engine.PkrFormatter
import com.example.model.AiChatMessage
import com.example.model.MoneyTransaction
import com.example.model.PakistanCategories
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "SpendWiseAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class ExtractedReceiptDraft(
    val merchantName: String,
    val dateDdMmYyyy: String,
    val totalAmountPkr: Long,
    val taxAmountPkr: Long,
    val discountAmountPkr: Long,
    val suggestedCategory: String,
    val essential: Boolean,
    val items: List<String>,
    val confidenceNote: String
)

class SpendWiseAiService {

    private val assistantSystemInstruction: Content by lazy {
        content {
            text(
                """
                You are SpendWise Pakistan, a warm, practical, non-judgmental personal and household money-management assistant for Pakistan.
                Rules you MUST strictly follow:
                1. Currency is EXCLUSIVELY Pakistani Rupees (PKR / Rs.). Never convert to USD, GBP, or AED.
                2. NEVER invent, guess, or recalculate financial balances. Use ONLY the verified deterministic PKR figures supplied in the [VERIFIED_FINANCIAL_CONTEXT] block.
                3. If the context indicates insufficient data or missing records, clearly state what information is missing and give general practical guidance.
                4. Support English, Urdu (اردو), and Roman Urdu seamlessly. Reply in the same language/script the user used (or bilingual if helpful).
                5. Explain the reasoning behind any recommendation and cite supporting figures/transactions from the verified context.
                6. Never shame, blame, or judge users for their spending.
                7. Do NOT present yourself as a licensed financial, investment, tax, lending, or legal advisor; provide general educational money-management guidance only.
                """.trimIndent()
            )
        }
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = assistantSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                maxOutputTokens = 4096
            }
        )

    private val primaryChatModel by lazy {
        createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val receiptSchema: Schema by lazy {
        val categoryNames = PakistanCategories.expenseCategories.map { it.nameEn }
        Schema.obj(
            properties = mapOf(
                "merchantName" to Schema.string(description = "Store, utility, restaurant, or pharmacy name"),
                "dateDdMmYyyy" to Schema.string(description = "Receipt date formatted DD-MM-YYYY if visible, else empty"),
                "totalAmountPkr" to Schema.integer(description = "Final total paid amount in whole Pakistani Rupees (PKR)"),
                "taxAmountPkr" to Schema.integer(description = "GST or service tax in whole PKR if visible, else 0"),
                "discountAmountPkr" to Schema.integer(description = "Discount in whole PKR if visible, else 0"),
                "suggestedCategory" to Schema.enumeration(
                    values = categoryNames,
                    description = "Best matching SpendWise Pakistan expense category"
                ),
                "essential" to Schema.boolean(description = "True if essential household/utility/medical/transport/school item, false if discretionary"),
                "items" to Schema.array(
                    items = Schema.string(),
                    description = "Purchased line items visible on the receipt"
                ),
                "confidenceNote" to Schema.string(description = "Short note about any blurry or uncertain fields")
            ),
            optionalProperties = listOf("dateDdMmYyyy", "taxAmountPkr", "discountAmountPkr", "items", "confidenceNote")
        )
    }

    private fun createReceiptModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = receiptSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryReceiptModel by lazy {
        createReceiptModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackReceiptModel by lazy {
        createReceiptModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun buildVerifiedContext(
        profile: UserProfile?,
        summary: DashboardSummary,
        recentTransactions: List<MoneyTransaction>
    ): String {
        val topCategories = summary.categoryTotalsPkr.entries.take(6).joinToString("; ") { (cat, amt) ->
            "$cat: ${PkrFormatter.formatPkr(amt)}"
        }.ifBlank { "No expenses recorded in active range" }

        val upcomingBillsSummary = summary.upcomingBills.take(5).joinToString("; ") { bill ->
            "${bill.title}: ${PkrFormatter.formatPkr(bill.expectedAmountPkr)} due ${PkrFormatter.formatDate(bill.dueDateEpochMs)} (${bill.paymentStatus})"
        }.ifBlank { "None" }

        val budgetSummary = summary.budgetProgressList.take(5).joinToString("; ") { bp ->
            "${bp.budget.name} (${bp.budget.category}): ${PkrFormatter.formatPkr(bp.spentPkr)} / ${PkrFormatter.formatPkr(bp.budget.limitPkr)} (${bp.utilizationPct}%)"
        }.ifBlank { "No budgets configured" }

        val goalSummary = summary.goalForecasts.take(4).joinToString("; ") { gf ->
            "${gf.goal.title}: saved ${PkrFormatter.formatPkr(gf.goal.savedAmountPkr)} of ${PkrFormatter.formatPkr(gf.goal.targetAmountPkr)} (recommended ${PkrFormatter.formatPkr(gf.recommendedMonthlyPkr)}/mo)"
        }.ifBlank { "No savings goals configured" }

        val recentTxSummary = recentTransactions.take(10).joinToString("; ") { tx ->
            "${PkrFormatter.formatDate(tx.dateEpochMs)} ${tx.type} '${tx.title}' (${tx.category}): ${PkrFormatter.formatPkr(tx.amountPkr)} [${tx.status}]"
        }.ifBlank { "No transactions recorded yet" }

        val sts = summary.safeToSpend
        val pf = summary.paydayForecast

        return """
            [VERIFIED_FINANCIAL_CONTEXT]
            User: ${profile?.displayName ?: "User"} | Household Size: ${profile?.householdSize ?: 1} | Employment: ${profile?.employmentType ?: "SALARIED"} | Preferred Language: ${profile?.preferredLanguage ?: "EN"}
            Available Cash Balance: ${PkrFormatter.formatPkr(summary.totalAvailableBalancePkr)}
            Expected Income (Not yet received): ${PkrFormatter.formatPkr(summary.expectedIncomePkr)}
            Period Received Income: ${PkrFormatter.formatPkr(summary.periodIncomePkr)}
            Period Confirmed Expenses: ${PkrFormatter.formatPkr(summary.periodExpensesPkr)}
            Safe-to-Spend Sufficient Data: ${sts.hasSufficientData}
            Safe-to-Spend Today: ${if (sts.hasSufficientData) PkrFormatter.formatPkr(sts.safeToSpendTodayPkr) else "Not enough information to calculate safely"}
            Discretionary Remaining Until Payday: ${PkrFormatter.formatPkr(sts.discretionaryRemainingPkr)}
            Reserved Upcoming Bills: ${PkrFormatter.formatPkr(sts.reservedUpcomingBillsPkr)}
            Essential Reserve: ${PkrFormatter.formatPkr(sts.essentialExpenseReservePkr)}
            Planned Monthly Savings: ${PkrFormatter.formatPkr(sts.plannedSavingsPkr)}
            Emergency Buffer: ${PkrFormatter.formatPkr(sts.emergencyBufferPkr)}
            Next Payday: ${PkrFormatter.formatDate(PkrFormatter.startOfDayEpochMs(sts.nextPaydayDate))} (${sts.daysUntilPayday} days left)
            Payday Survival Estimated Remaining Balance: ${PkrFormatter.formatPkr(pf.estimatedRemainingBalancePkr)} | Expected Shortfall: ${PkrFormatter.formatPkr(pf.expectedShortfallPkr)} | Average Daily Spend: ${PkrFormatter.formatPkr(pf.averageDailySpendPkr)} | Recommended Daily Limit: ${PkrFormatter.formatPkr(pf.recommendedDailyLimitPkr)}
            Top Expense Categories: $topCategories
            Budgets: $budgetSummary
            Upcoming Unpaid Bills: $upcomingBillsSummary
            Savings Goals: $goalSummary
            Recent Transactions: $recentTxSummary
            [/VERIFIED_FINANCIAL_CONTEXT]
        """.trimIndent()
    }

    suspend fun streamAssistantReply(
        question: String,
        history: List<AiChatMessage>,
        verifiedContext: String,
        onChunk: (String) -> Unit
    ): String {
        val chatHistory = history.takeLast(8).map { msg ->
            content(if (msg.role == "ASSISTANT") "model" else "user") {
                text(msg.content)
            }
        }
        val promptText = "$verifiedContext\n\nUser Question: $question"
        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(promptText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
    }

    suspend fun extractReceipt(bitmap: Bitmap): ExtractedReceiptDraft {
        val scaledBitmap = scaleBitmapForPayload(bitmap, maxSide = 1280)
        val prompt = content {
            image(scaledBitmap)
            text(
                """
                Analyze this Pakistani receipt, utility bill, pharmacy slip, or store invoice.
                Extract the merchant name, transaction date (DD-MM-YYYY), final total paid amount in whole PKR,
                any visible GST/tax or discount in whole PKR, purchased line items, and the most suitable category.
                Do not invent numbers that are not visible; use 0 if tax/discount is absent.
                """.trimIndent()
            )
        }

        val jsonString = runWithFallback(primaryReceiptModel, fallbackReceiptModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Receipt scanner returned an empty response.")
        }

        val json = JSONObject(jsonString)
        val itemsArray = json.optJSONArray("items")
        val items = if (itemsArray != null) {
            (0 until itemsArray.length()).mapNotNull { idx ->
                itemsArray.optString(idx).takeIf { it.isNotBlank() }
            }
        } else {
            emptyList()
        }

        val rawCategory = json.optString("suggestedCategory", "Groceries")
        val matchedCategory = PakistanCategories.findExpenseCategory(rawCategory).nameEn

        return ExtractedReceiptDraft(
            merchantName = json.optString("merchantName", "Pakistani Store").ifBlank { "Pakistani Store" },
            dateDdMmYyyy = json.optString("dateDdMmYyyy", ""),
            totalAmountPkr = json.optLong("totalAmountPkr", 0L).coerceAtLeast(0L),
            taxAmountPkr = json.optLong("taxAmountPkr", 0L).coerceAtLeast(0L),
            discountAmountPkr = json.optLong("discountAmountPkr", 0L).coerceAtLeast(0L),
            suggestedCategory = matchedCategory,
            essential = json.optBoolean("essential", true),
            items = items,
            confidenceNote = json.optString("confidenceNote", "")
        )
    }

    private fun scaleBitmapForPayload(source: Bitmap, maxSide: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxSide && h <= maxSide) return source
        val ratio = maxSide.toFloat() / maxOf(w, h).toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }
}
