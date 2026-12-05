package com.example.engine

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.model.Bill
import com.example.model.MoneyTransaction
import com.example.model.SavingsGoal
import com.example.model.TransactionType
import com.example.model.UserProfile
import java.io.File
import java.io.FileOutputStream

object ReportExporter {

    fun exportCsv(
        context: Context,
        transactions: List<MoneyTransaction>
    ): android.net.Uri {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "spendwise_pakistan_report_${System.currentTimeMillis()}.csv")
        val sb = StringBuilder()
        sb.appendLine("Date (Asia/Karachi),Type,Title,Category,Payment Method,Amount (PKR),Status,Essential,Merchant,Notes")
        transactions.sortedByDescending { it.dateEpochMs }.forEach { tx ->
            fun esc(v: String?): String = "\"${(v ?: "").replace("\"", "\"\"")}\""
            sb.appendLine(
                listOf(
                    esc(PkrFormatter.formatDate(tx.dateEpochMs)),
                    esc(tx.type),
                    esc(tx.title),
                    esc(tx.category),
                    esc(tx.paymentMethod),
                    tx.amountPkr.toString(),
                    esc(tx.status),
                    tx.essential.toString(),
                    esc(tx.merchant),
                    esc(tx.notes)
                ).joinToString(",")
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun exportPdf(
        context: Context,
        profile: UserProfile?,
        summary: DashboardSummary,
        transactions: List<MoneyTransaction>,
        bills: List<Bill>,
        goals: List<SavingsGoal>
    ): android.net.Uri {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "spendwise_pakistan_statement_${System.currentTimeMillis()}.pdf")

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val headerPaint = Paint().apply {
            color = Color.parseColor("#0B1F3A")
            textSize = 18f
            isFakeBoldText = true
        }
        val subPaint = Paint().apply {
            color = Color.parseColor("#10B981")
            textSize = 11f
            isFakeBoldText = true
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#0B1F3A")
            textSize = 13f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 10.5f
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 9.5f
        }

        var y = 44f
        canvas.drawText("SpendWise Pakistan — Monthly PKR Financial Report", 36f, y, headerPaint)
        y += 18f
        canvas.drawText(
            "Owner: ${profile?.displayName ?: "User"} | Currency: PKR | Generated: ${PkrFormatter.formatDate(System.currentTimeMillis())} (Asia/Karachi)",
            36f,
            y,
            mutedPaint
        )
        y += 24f

        canvas.drawText("1. Financial Position Summary", 36f, y, sectionPaint)
        y += 16f
        val lines = listOf(
            "Available Cash Balance: ${PkrFormatter.formatPkr(summary.totalAvailableBalancePkr)}",
            "Period Received Income: ${PkrFormatter.formatPkr(summary.periodIncomePkr)}",
            "Period Confirmed Expenses: ${PkrFormatter.formatPkr(summary.periodExpensesPkr)}",
            "Expected Income (Excluded from Cash): ${PkrFormatter.formatPkr(summary.expectedIncomePkr)}",
            "Safe-to-Spend Today: ${if (summary.safeToSpend.hasSufficientData) PkrFormatter.formatPkr(summary.safeToSpend.safeToSpendTodayPkr) else "Not enough information"}",
            "Next Payday: ${PkrFormatter.formatDate(PkrFormatter.startOfDayEpochMs(summary.safeToSpend.nextPaydayDate))} (${summary.safeToSpend.daysUntilPayday} days)",
            "Projected Payday Remaining: ${PkrFormatter.formatPkr(summary.paydayForecast.estimatedRemainingBalancePkr)}"
        )
        lines.forEach { line ->
            canvas.drawText(line, 44f, y, bodyPaint)
            y += 14f
        }

        y += 10f
        canvas.drawText("2. Top Expense Categories", 36f, y, sectionPaint)
        y += 16f
        if (summary.categoryTotalsPkr.isEmpty()) {
            canvas.drawText("No confirmed expenses recorded for this period.", 44f, y, mutedPaint)
            y += 14f
        } else {
            summary.categoryTotalsPkr.entries.take(8).forEach { (cat, total) ->
                canvas.drawText("• $cat: ${PkrFormatter.formatPkr(total)}", 44f, y, bodyPaint)
                y += 14f
            }
        }

        y += 10f
        canvas.drawText("3. Budgets & Upcoming Bills (${bills.size})", 36f, y, sectionPaint)
        y += 16f
        summary.budgetProgressList.take(5).forEach { bp ->
            canvas.drawText(
                "• ${bp.budget.name}: ${PkrFormatter.formatPkr(bp.spentPkr)} / ${PkrFormatter.formatPkr(bp.budget.limitPkr)} (${bp.utilizationPct}%)",
                44f,
                y,
                bodyPaint
            )
            y += 14f
        }
        y += 6f
        summary.upcomingBills.take(5).forEach { bill ->
            canvas.drawText(
                "• Bill: ${bill.title} — ${PkrFormatter.formatPkr(bill.expectedAmountPkr)} due ${PkrFormatter.formatDate(bill.dueDateEpochMs)}",
                44f,
                y,
                bodyPaint
            )
            y += 14f
        }

        y += 10f
        canvas.drawText("4. Savings Goals (${goals.size})", 36f, y, sectionPaint)
        y += 16f
        goals.take(5).forEach { goal ->
            canvas.drawText(
                "• ${goal.title}: ${PkrFormatter.formatPkr(goal.savedAmountPkr)} / ${PkrFormatter.formatPkr(goal.targetAmountPkr)}",
                44f,
                y,
                bodyPaint
            )
            y += 14f
        }

        y += 12f
        canvas.drawText("5. Recent Transactions", 36f, y, sectionPaint)
        y += 16f
        transactions.sortedByDescending { it.dateEpochMs }.take(12).forEach { tx ->
            if (y < 805f) {
                val sign = if (TransactionType.fromRaw(tx.type) == TransactionType.INCOME) "+" else "-"
                canvas.drawText(
                    "${PkrFormatter.formatDate(tx.dateEpochMs)} | ${tx.title.take(28)} (${tx.category}) | $sign${PkrFormatter.formatPkr(tx.amountPkr)}",
                    44f,
                    y,
                    bodyPaint
                )
                y += 13f
            }
        }

        canvas.drawText(
            "SpendWise Pakistan — Informational summary based solely on recorded user transactions.",
            36f,
            824f,
            subPaint
        )

        doc.finishPage(page)
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()

        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
}
