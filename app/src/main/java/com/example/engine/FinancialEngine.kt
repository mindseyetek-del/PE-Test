package com.example.engine

import com.example.model.AccountType
import com.example.model.Bill
import com.example.model.BillPaymentStatus
import com.example.model.Budget
import com.example.model.BudgetPeriod
import com.example.model.DateRangeFilter
import com.example.model.FinancialAccount
import com.example.model.MoneyTransaction
import com.example.model.PaymentMethod
import com.example.model.SavingsGoal
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import com.example.model.UserProfile
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.roundToInt

enum class FinancialWarningLevel {
    HEALTHY,
    CAUTION,
    CRITICAL,
    INSUFFICIENT_DATA
}

data class SafeToSpendBreakdown(
    val status: FinancialWarningLevel,
    val availableCashPkr: Long,
    val expectedIncomeSeparatePkr: Long,
    val reservedUpcomingBillsPkr: Long,
    val essentialExpenseReservePkr: Long,
    val plannedSavingsPkr: Long,
    val outstandingObligationsPkr: Long,
    val emergencyBufferPkr: Long,
    val discretionaryRemainingPkr: Long,
    val safeToSpendTodayPkr: Long,
    val estimatedDailyLimitPkr: Long,
    val daysUntilPayday: Int,
    val nextPaydayDate: LocalDate,
    val hasSufficientData: Boolean
)

data class PaydayForecast(
    val daysUntilPayday: Int,
    val nextPaydayDate: LocalDate,
    val currentAvailableCashPkr: Long,
    val expectedIncomeBeforePaydayPkr: Long,
    val upcomingBillsBeforePaydayPkr: Long,
    val averageDailySpendPkr: Long,
    val projectedAdditionalSpendPkr: Long,
    val plannedSavingsPkr: Long,
    val estimatedRemainingBalancePkr: Long,
    val expectedShortfallPkr: Long,
    val recommendedDailyLimitPkr: Long,
    val highSpendingWeekdays: List<String>,
    val riskBills: List<Bill>,
    val hasSufficientData: Boolean
)

data class BudgetProgress(
    val budget: Budget,
    val spentPkr: Long,
    val remainingPkr: Long,
    val utilizationPct: Int,
    val triggeredMilestones: List<Int>,
    val isOverBudget: Boolean
)

data class GoalForecast(
    val goal: SavingsGoal,
    val remainingPkr: Long,
    val progressPct: Int,
    val daysRemaining: Long,
    val recommendedMonthlyPkr: Long,
    val recommendedWeeklyPkr: Long,
    val monthsAtCurrentPlan: Int?,
    val onTrack: Boolean
)

data class SmartInsightItem(
    val id: String,
    val titleEn: String,
    val titleUr: String,
    val detailEn: String,
    val detailUr: String,
    val severity: FinancialWarningLevel,
    val potentialMonthlySavingsPkr: Long = 0L,
    val supportingTransactionIds: List<String> = emptyList()
)

data class DashboardSummary(
    val totalAvailableBalancePkr: Long,
    val periodIncomePkr: Long,
    val periodExpensesPkr: Long,
    val monthlyBudgetLimitPkr: Long,
    val remainingMonthlyBudgetPkr: Long,
    val expectedIncomePkr: Long,
    val safeToSpend: SafeToSpendBreakdown,
    val paydayForecast: PaydayForecast,
    val budgetProgressList: List<BudgetProgress>,
    val upcomingBills: List<Bill>,
    val goalForecasts: List<GoalForecast>,
    val categoryTotalsPkr: Map<String, Long>,
    val smartInsights: List<SmartInsightItem>
)

object FinancialEngine {

    fun isActiveTransaction(tx: MoneyTransaction): Boolean {
        val status = TransactionStatus.fromRaw(tx.status)
        return status != TransactionStatus.CANCELLED
    }

    fun isCountableExpense(tx: MoneyTransaction): Boolean {
        if (!isActiveTransaction(tx)) return false
        if (TransactionType.fromRaw(tx.type) != TransactionType.EXPENSE) return false
        // Credit card repayments must not double-count purchases already logged on the card.
        if (tx.creditCardRepayment) return false
        return true
    }

    fun isCountableReceivedIncome(tx: MoneyTransaction): Boolean {
        if (!isActiveTransaction(tx)) return false
        if (TransactionType.fromRaw(tx.type) != TransactionType.INCOME) return false
        val status = TransactionStatus.fromRaw(tx.status)
        return status == TransactionStatus.RECEIVED || status == TransactionStatus.CONFIRMED
    }

    fun isExpectedIncome(tx: MoneyTransaction): Boolean {
        if (!isActiveTransaction(tx)) return false
        if (TransactionType.fromRaw(tx.type) != TransactionType.INCOME) return false
        val status = TransactionStatus.fromRaw(tx.status)
        return status == TransactionStatus.EXPECTED || status == TransactionStatus.OVERDUE
    }

    fun computeReceiptSignature(merchant: String, amountPkr: Long, dateEpochMs: Long): String {
        val dateStr = PkrFormatter.formatDate(dateEpochMs)
        val cleanMerchant = merchant.trim().lowercase().replace(Regex("\\s+"), "_")
        return "${cleanMerchant.take(48)}|$amountPkr|$dateStr"
    }

    fun isDuplicateReceipt(
        signature: String,
        existingTransactions: List<MoneyTransaction>
    ): MoneyTransaction? {
        if (signature.isBlank()) return null
        return existingTransactions.firstOrNull { tx ->
            isActiveTransaction(tx) && (
                tx.receiptSignature == signature ||
                    (
                        !tx.merchant.isNullOrBlank() &&
                            computeReceiptSignature(tx.merchant, tx.amountPkr, tx.dateEpochMs) == signature
                        )
                )
        }
    }

    fun dateRangeBounds(
        filter: DateRangeFilter,
        today: LocalDate = PkrFormatter.todayKarachi(),
        customStartDate: LocalDate? = null,
        customEndDate: LocalDate? = null
    ): Pair<Long, Long> {
        val (startDate, endDate) = when (filter) {
            DateRangeFilter.TODAY -> today to today
            DateRangeFilter.THIS_WEEK -> PkrFormatter.startOfWeekMonday(today) to PkrFormatter.startOfWeekMonday(today).plusDays(6)
            DateRangeFilter.THIS_MONTH -> today.withDayOfMonth(1) to today.withDayOfMonth(today.lengthOfMonth())
            DateRangeFilter.LAST_MONTH -> {
                val prev = today.minusMonths(1)
                prev.withDayOfMonth(1) to prev.withDayOfMonth(prev.lengthOfMonth())
            }
            DateRangeFilter.CUSTOM -> {
                val s = customStartDate ?: today.withDayOfMonth(1)
                val e = customEndDate ?: today
                if (e.isBefore(s)) s to s else s to e
            }
        }
        return PkrFormatter.startOfDayEpochMs(startDate) to PkrFormatter.endOfDayEpochMs(endDate)
    }

    fun nextPaydayDate(salaryDay: Int, today: LocalDate = PkrFormatter.todayKarachi()): LocalDate {
        val clampedCurrentMonth = salaryDay.coerceIn(1, today.lengthOfMonth())
        val candidate = today.withDayOfMonth(clampedCurrentMonth)
        return if (!candidate.isAfter(today)) {
            val nextMonth = today.plusMonths(1)
            nextMonth.withDayOfMonth(salaryDay.coerceIn(1, nextMonth.lengthOfMonth()))
        } else {
            candidate
        }
    }

    fun computeAvailableCashBalance(accounts: List<FinancialAccount>): Long {
        return accounts
            .filter { account ->
                val type = AccountType.fromRaw(account.accountType)
                account.includedInSafeToSpend && type.liquidCash
            }
            .sumOf { it.balancePkr }
    }

    fun computeCreditCardObligations(accounts: List<FinancialAccount>): Long {
        return accounts
            .filter { AccountType.fromRaw(it.accountType) == AccountType.CREDIT_CARD }
            .sumOf { if (it.balancePkr < 0L) -it.balancePkr else 0L }
    }

    fun calculateSafeToSpend(
        profile: UserProfile?,
        accounts: List<FinancialAccount>,
        transactions: List<MoneyTransaction>,
        budgets: List<Budget>,
        bills: List<Bill>,
        goals: List<SavingsGoal>,
        today: LocalDate = PkrFormatter.todayKarachi()
    ): SafeToSpendBreakdown {
        val salaryDay = (profile?.salaryDay ?: 1L).toInt().coerceIn(1, 31)
        val nextPayday = nextPaydayDate(salaryDay, today)
        val daysUntilPayday = max(1, ChronoUnit.DAYS.between(today, nextPayday).toInt())

        val availableCash = computeAvailableCashBalance(accounts)
        val expectedIncomeSeparate = transactions
            .filter { isExpectedIncome(it) }
            .sumOf { it.amountPkr }

        val hasAccounts = accounts.any { AccountType.fromRaw(it.accountType).liquidCash }
        val hasConfirmedActivity = transactions.any { isActiveTransaction(it) }
        val hasSufficientData = hasAccounts && (availableCash > 0L || hasConfirmedActivity)

        if (!hasSufficientData) {
            return SafeToSpendBreakdown(
                status = FinancialWarningLevel.INSUFFICIENT_DATA,
                availableCashPkr = availableCash,
                expectedIncomeSeparatePkr = expectedIncomeSeparate,
                reservedUpcomingBillsPkr = 0L,
                essentialExpenseReservePkr = 0L,
                plannedSavingsPkr = 0L,
                outstandingObligationsPkr = 0L,
                emergencyBufferPkr = profile?.emergencyBufferPkr ?: 0L,
                discretionaryRemainingPkr = 0L,
                safeToSpendTodayPkr = 0L,
                estimatedDailyLimitPkr = 0L,
                daysUntilPayday = daysUntilPayday,
                nextPaydayDate = nextPayday,
                hasSufficientData = false
            )
        }

        val paydayEndMs = PkrFormatter.endOfDayEpochMs(nextPayday)
        // Paid bills are excluded so already-paid bills are never double-counted.
        val reservedBills = bills
            .filter { bill ->
                val status = BillPaymentStatus.fromRaw(bill.paymentStatus)
                status != BillPaymentStatus.PAID && bill.dueDateEpochMs <= paydayEndMs
            }
            .sumOf { max(0L, it.expectedAmountPkr - it.actualPaidPkr) }

        // Essential expense reserve = remaining essential budget categories not yet covered by unpaid bills
        val monthBounds = dateRangeBounds(DateRangeFilter.THIS_MONTH, today)
        val billCategoriesLower = bills
            .filter { BillPaymentStatus.fromRaw(it.paymentStatus) != BillPaymentStatus.PAID }
            .map { it.category.trim().lowercase() }
            .toSet()

        val monthExpenses = transactions.filter {
            isCountableExpense(it) && it.dateEpochMs in monthBounds.first..monthBounds.second
        }

        val essentialReserve = budgets
            .filter {
                val period = BudgetPeriod.fromRaw(it.period)
                period == BudgetPeriod.MONTHLY &&
                    !it.category.equals("ALL", ignoreCase = true) &&
                    com.example.model.PakistanCategories.findExpenseCategory(it.category).defaultEssential &&
                    it.category.trim().lowercase() !in billCategoriesLower
            }
            .sumOf { budget ->
                val spentInCat = monthExpenses
                    .filter { it.category.equals(budget.category, ignoreCase = true) }
                    .sumOf { it.amountPkr }
                max(0L, budget.limitPkr - spentInCat)
            }

        val plannedSavings = goals.sumOf { goal ->
            val needed = max(0L, goal.targetAmountPkr - goal.savedAmountPkr)
            minOf(goal.monthlyContributionPkr, needed)
        }

        val obligations = computeCreditCardObligations(accounts)
        val emergencyBuffer = max(0L, profile?.emergencyBufferPkr ?: 0L)

        val discretionaryRemaining =
            availableCash - reservedBills - essentialReserve - plannedSavings - obligations - emergencyBuffer

        val dailyLimit = if (discretionaryRemaining > 0L) {
            discretionaryRemaining / daysUntilPayday
        } else {
            0L
        }

        val warning = when {
            discretionaryRemaining <= 0L -> FinancialWarningLevel.CRITICAL
            dailyLimit < 1_000L -> FinancialWarningLevel.CAUTION
            else -> FinancialWarningLevel.HEALTHY
        }

        return SafeToSpendBreakdown(
            status = warning,
            availableCashPkr = availableCash,
            expectedIncomeSeparatePkr = expectedIncomeSeparate,
            reservedUpcomingBillsPkr = reservedBills,
            essentialExpenseReservePkr = essentialReserve,
            plannedSavingsPkr = plannedSavings,
            outstandingObligationsPkr = obligations,
            emergencyBufferPkr = emergencyBuffer,
            discretionaryRemainingPkr = discretionaryRemaining,
            safeToSpendTodayPkr = max(0L, dailyLimit),
            estimatedDailyLimitPkr = max(0L, dailyLimit),
            daysUntilPayday = daysUntilPayday,
            nextPaydayDate = nextPayday,
            hasSufficientData = true
        )
    }

    fun calculatePaydayForecast(
        profile: UserProfile?,
        accounts: List<FinancialAccount>,
        transactions: List<MoneyTransaction>,
        bills: List<Bill>,
        goals: List<SavingsGoal>,
        today: LocalDate = PkrFormatter.todayKarachi()
    ): PaydayForecast {
        val salaryDay = (profile?.salaryDay ?: 1L).toInt().coerceIn(1, 31)
        val nextPayday = nextPaydayDate(salaryDay, today)
        val daysUntilPayday = max(1, ChronoUnit.DAYS.between(today, nextPayday).toInt())
        val paydayEndMs = PkrFormatter.endOfDayEpochMs(nextPayday)
        val todayStartMs = PkrFormatter.startOfDayEpochMs(today)

        val availableCash = computeAvailableCashBalance(accounts)
        val expectedIncomeBeforePayday = transactions
            .filter { isExpectedIncome(it) && it.dateEpochMs in todayStartMs..paydayEndMs }
            .sumOf { it.amountPkr }

        val riskBills = bills
            .filter { bill ->
                val status = BillPaymentStatus.fromRaw(bill.paymentStatus)
                status != BillPaymentStatus.PAID && bill.dueDateEpochMs <= paydayEndMs
            }
            .sortedBy { it.dueDateEpochMs }

        val upcomingBillsTotal = riskBills.sumOf { max(0L, it.expectedAmountPkr - it.actualPaidPkr) }
        val plannedSavings = goals.sumOf {
            minOf(it.monthlyContributionPkr, max(0L, it.targetAmountPkr - it.savedAmountPkr))
        }

        val lookbackStartMs = PkrFormatter.startOfDayEpochMs(today.minusDays(29))
        val recentExpenses = transactions.filter {
            isCountableExpense(it) && it.dateEpochMs >= lookbackStartMs && it.dateEpochMs <= PkrFormatter.endOfDayEpochMs(today)
        }
        val hasSufficientData = accounts.isNotEmpty() && (availableCash > 0L || recentExpenses.isNotEmpty())

        val activeDaysObserved = recentExpenses
            .map { PkrFormatter.toLocalDate(it.dateEpochMs) }
            .distinct()
            .size
            .coerceAtLeast(1)

        val avgDailySpend = if (recentExpenses.isEmpty()) {
            0L
        } else {
            val totalRecent = recentExpenses.sumOf { it.amountPkr }
            val spanDays = max(activeDaysObserved, 7)
            totalRecent / spanDays
        }

        val projectedAdditionalSpend = avgDailySpend * daysUntilPayday
        val estimatedRemaining = availableCash - upcomingBillsTotal - projectedAdditionalSpend - plannedSavings
        val shortfall = if (estimatedRemaining < 0L) -estimatedRemaining else 0L

        val netBeforeDailySpend = availableCash - upcomingBillsTotal - plannedSavings
        val recommendedDailyLimit = if (netBeforeDailySpend > 0L) netBeforeDailySpend / daysUntilPayday else 0L

        val highSpendingWeekdays = recentExpenses
            .groupBy { PkrFormatter.toLocalDate(it.dateEpochMs).dayOfWeek }
            .mapValues { (_, list) -> list.sumOf { it.amountPkr } }
            .entries
            .sortedByDescending { it.value }
            .take(2)
            .map { it.key.name.lowercase().replaceFirstChar { ch -> ch.uppercase() } }

        return PaydayForecast(
            daysUntilPayday = daysUntilPayday,
            nextPaydayDate = nextPayday,
            currentAvailableCashPkr = availableCash,
            expectedIncomeBeforePaydayPkr = expectedIncomeBeforePayday,
            upcomingBillsBeforePaydayPkr = upcomingBillsTotal,
            averageDailySpendPkr = avgDailySpend,
            projectedAdditionalSpendPkr = projectedAdditionalSpend,
            plannedSavingsPkr = plannedSavings,
            estimatedRemainingBalancePkr = estimatedRemaining,
            expectedShortfallPkr = shortfall,
            recommendedDailyLimitPkr = recommendedDailyLimit,
            highSpendingWeekdays = highSpendingWeekdays,
            riskBills = riskBills,
            hasSufficientData = hasSufficientData
        )
    }

    fun calculateBudgetProgress(
        budgets: List<Budget>,
        transactions: List<MoneyTransaction>,
        today: LocalDate = PkrFormatter.todayKarachi()
    ): List<BudgetProgress> {
        val monthBounds = dateRangeBounds(DateRangeFilter.THIS_MONTH, today)
        val weekBounds = dateRangeBounds(DateRangeFilter.THIS_WEEK, today)

        return budgets.map { budget ->
            val bounds = when (BudgetPeriod.fromRaw(budget.period)) {
                BudgetPeriod.WEEKLY -> weekBounds
                BudgetPeriod.MONTHLY, BudgetPeriod.CUSTOM -> monthBounds
            }
            val spent = transactions
                .filter { tx ->
                    isCountableExpense(tx) &&
                        tx.dateEpochMs in bounds.first..bounds.second &&
                        (budget.category.equals("ALL", ignoreCase = true) ||
                            tx.category.equals(budget.category, ignoreCase = true))
                }
                .sumOf { it.amountPkr }

            val pct = if (budget.limitPkr > 0L) {
                ((spent * 100.0) / budget.limitPkr).roundToInt().coerceAtLeast(0)
            } else {
                0
            }
            val remaining = budget.limitPkr - spent
            val milestones = listOf(50, 75, 90, 100).filter { pct >= it }
            BudgetProgress(
                budget = budget,
                spentPkr = spent,
                remainingPkr = remaining,
                utilizationPct = pct,
                triggeredMilestones = milestones,
                isOverBudget = spent > budget.limitPkr
            )
        }.sortedByDescending { it.utilizationPct }
    }

    fun calculateGoalForecasts(
        goals: List<SavingsGoal>,
        today: LocalDate = PkrFormatter.todayKarachi()
    ): List<GoalForecast> {
        return goals.map { goal ->
            val remaining = max(0L, goal.targetAmountPkr - goal.savedAmountPkr)
            val pct = if (goal.targetAmountPkr > 0L) {
                ((goal.savedAmountPkr * 100.0) / goal.targetAmountPkr).roundToInt().coerceIn(0, 100)
            } else {
                0
            }
            val targetDate = if (goal.targetDateEpochMs > 0L) {
                PkrFormatter.toLocalDate(goal.targetDateEpochMs)
            } else {
                today.plusMonths(6)
            }
            val daysRemaining = max(1L, ChronoUnit.DAYS.between(today, targetDate))
            val weeksRemaining = max(1L, (daysRemaining + 6L) / 7L)
            val monthsRemaining = max(1L, (daysRemaining + 29L) / 30L)
            val recommendedMonthly = if (remaining == 0L) 0L else (remaining + monthsRemaining - 1L) / monthsRemaining
            val recommendedWeekly = if (remaining == 0L) 0L else (remaining + weeksRemaining - 1L) / weeksRemaining
            val monthsAtPlan = if (remaining == 0L) {
                0
            } else if (goal.monthlyContributionPkr > 0L) {
                ((remaining + goal.monthlyContributionPkr - 1L) / goal.monthlyContributionPkr).toInt()
            } else {
                null
            }
            val onTrack = remaining == 0L || (goal.monthlyContributionPkr >= recommendedMonthly)
            GoalForecast(
                goal = goal,
                remainingPkr = remaining,
                progressPct = pct,
                daysRemaining = daysRemaining,
                recommendedMonthlyPkr = recommendedMonthly,
                recommendedWeeklyPkr = recommendedWeekly,
                monthsAtCurrentPlan = monthsAtPlan,
                onTrack = onTrack
            )
        }
    }

    fun generateSmartInsights(
        profile: UserProfile?,
        transactions: List<MoneyTransaction>,
        budgets: List<BudgetProgress>,
        bills: List<Bill>,
        safeToSpend: SafeToSpendBreakdown,
        paydayForecast: PaydayForecast,
        today: LocalDate = PkrFormatter.todayKarachi()
    ): List<SmartInsightItem> {
        val insights = mutableListOf<SmartInsightItem>()
        val thisMonthBounds = dateRangeBounds(DateRangeFilter.THIS_MONTH, today)
        val lastMonthBounds = dateRangeBounds(DateRangeFilter.LAST_MONTH, today)

        val thisMonthExpenses = transactions.filter {
            isCountableExpense(it) && it.dateEpochMs in thisMonthBounds.first..thisMonthBounds.second
        }
        val lastMonthExpenses = transactions.filter {
            isCountableExpense(it) && it.dateEpochMs in lastMonthBounds.first..lastMonthBounds.second
        }

        // 1. Payday survival warning
        if (paydayForecast.hasSufficientData && paydayForecast.expectedShortfallPkr > 0L) {
            insights += SmartInsightItem(
                id = "payday_shortfall",
                titleEn = "Payday Alert: ${paydayForecast.daysUntilPayday} Days Left",
                titleUr = "تنخواہ میں ${paydayForecast.daysUntilPayday} دن باقی",
                detailEn = "Based on your recent spending pattern, your balance may fall short by ${PkrFormatter.formatPkr(paydayForecast.expectedShortfallPkr)} before payday. Aim for under ${PkrFormatter.formatPkr(paydayForecast.recommendedDailyLimitPkr)}/day.",
                detailUr = "موجودہ اخراجات کی رفتار کے مطابق تنخواہ سے پہلے ${PkrFormatter.formatPkr(paydayForecast.expectedShortfallPkr)} کی کمی ہو سکتی ہے۔ روزانہ ${PkrFormatter.formatPkr(paydayForecast.recommendedDailyLimitPkr)} تک محدود رہیں۔",
                severity = FinancialWarningLevel.CRITICAL,
                potentialMonthlySavingsPkr = paydayForecast.expectedShortfallPkr
            )
        }

        // 2. Category spikes compared with last month (exact data)
        val thisByCat = thisMonthExpenses.groupBy { it.category }
        val lastByCat = lastMonthExpenses.groupBy { it.category }
        thisByCat.forEach { (cat, txs) ->
            val currentSum = txs.sumOf { it.amountPkr }
            val prevSum = lastByCat[cat]?.sumOf { it.amountPkr } ?: 0L
            if (prevSum > 0L && currentSum > prevSum) {
                val pctIncrease = (((currentSum - prevSum) * 100.0) / prevSum).roundToInt()
                if (pctIncrease >= 20 && currentSum - prevSum >= 1_000L) {
                    val suggestedCut = ((currentSum - prevSum) / 2L).coerceAtLeast(500L)
                    insights += SmartInsightItem(
                        id = "spike_$cat",
                        titleEn = "$cat Spending Up $pctIncrease%",
                        titleUr = "$cat کے اخراجات میں $pctIncrease% اضافہ",
                        detailEn = "Your $cat spending rose from ${PkrFormatter.formatPkr(prevSum)} last month to ${PkrFormatter.formatPkr(currentSum)} this month. Reducing it by ${PkrFormatter.formatPkr(suggestedCut)} improves monthly savings.",
                        detailUr = "$cat پر خرچ پچھلے ماہ ${PkrFormatter.formatPkr(prevSum)} سے بڑھ کر اس ماہ ${PkrFormatter.formatPkr(currentSum)} ہو گیا۔ ${PkrFormatter.formatPkr(suggestedCut)} کم کرنے سے بچت بڑھے گی۔",
                        severity = FinancialWarningLevel.CAUTION,
                        potentialMonthlySavingsPkr = suggestedCut,
                        supportingTransactionIds = txs.take(3).map { it.id }
                    )
                }
            }
        }

        // 3. Repeated small discretionary purchases (e.g., food delivery / ride-hailing / coffee)
        val repeatedSmall = thisMonthExpenses
            .filter { !it.essential && it.amountPkr <= 2_500L }
            .groupBy { it.category }
            .filter { (_, list) -> list.size >= 4 }
        repeatedSmall.forEach { (cat, list) ->
            val total = list.sumOf { it.amountPkr }
            insights += SmartInsightItem(
                id = "repeated_$cat",
                titleEn = "${list.size} Small $cat Purchases",
                titleUr = "$cat کی ${list.size} چھوٹی خریداریاں",
                detailEn = "Frequent small $cat expenses totaled ${PkrFormatter.formatPkr(total)} this month across ${list.size} entries. Cutting 2 trips/orders could save ~${PkrFormatter.formatPkr((total / list.size) * 2)}.",
                detailUr = "اس ماہ $cat میں ${list.size} چھوٹے اخراجات ملا کر ${PkrFormatter.formatPkr(total)} بنے۔",
                severity = FinancialWarningLevel.CAUTION,
                potentialMonthlySavingsPkr = (total / list.size) * 2L,
                supportingTransactionIds = list.take(4).map { it.id }
            )
        }

        // 4. Budget threshold warnings
        budgets.filter { it.utilizationPct >= it.budget.alertThresholdPct.toInt() }.take(2).forEach { bp ->
            insights += SmartInsightItem(
                id = "budget_${bp.budget.id}",
                titleEn = "${bp.budget.name}: ${bp.utilizationPct}% Used",
                titleUr = "${bp.budget.name}: ${bp.utilizationPct}% استعمال",
                detailEn = if (bp.isOverBudget) {
                    "Exceeded ${PkrFormatter.formatPkr(bp.budget.limitPkr)} limit by ${PkrFormatter.formatPkr(-bp.remainingPkr)}."
                } else {
                    "${PkrFormatter.formatPkr(bp.remainingPkr)} remaining out of ${PkrFormatter.formatPkr(bp.budget.limitPkr)}."
                },
                detailUr = if (bp.isOverBudget) {
                    "بجٹ حد ${PkrFormatter.formatPkr(bp.budget.limitPkr)} سے ${PkrFormatter.formatPkr(-bp.remainingPkr)} زیادہ خرچ ہو چکا ہے۔"
                } else {
                    "${PkrFormatter.formatPkr(bp.budget.limitPkr)} میں سے ${PkrFormatter.formatPkr(bp.remainingPkr)} باقی ہیں۔"
                },
                severity = if (bp.isOverBudget || bp.utilizationPct >= 90) FinancialWarningLevel.CRITICAL else FinancialWarningLevel.CAUTION
            )
        }

        // 5. Upcoming bills within reminder window
        val todayMs = PkrFormatter.startOfDayEpochMs(today)
        bills.filter { BillPaymentStatus.fromRaw(it.paymentStatus) != BillPaymentStatus.PAID }
            .forEach { bill ->
                val daysLeft = ChronoUnit.DAYS.between(today, PkrFormatter.toLocalDate(bill.dueDateEpochMs))
                if (daysLeft <= bill.reminderDaysBefore) {
                    val overdue = bill.dueDateEpochMs < todayMs
                    insights += SmartInsightItem(
                        id = "bill_${bill.id}",
                        titleEn = if (overdue) "Overdue Bill: ${bill.title}" else "Bill Due Soon: ${bill.title}",
                        titleUr = if (overdue) "واجب الادا بل: ${bill.title}" else "قریبی بل: ${bill.title}",
                        detailEn = "${PkrFormatter.formatPkr(bill.expectedAmountPkr)} due on ${PkrFormatter.formatDate(bill.dueDateEpochMs)}.",
                        detailUr = "${PkrFormatter.formatPkr(bill.expectedAmountPkr)} کی آخری تاریخ ${PkrFormatter.formatDate(bill.dueDateEpochMs)} ہے۔",
                        severity = if (overdue) FinancialWarningLevel.CRITICAL else FinancialWarningLevel.CAUTION
                    )
                }
            }

        // 6. Low balance vs emergency buffer
        val buffer = profile?.emergencyBufferPkr ?: 0L
        if (safeToSpend.hasSufficientData && buffer > 0L && safeToSpend.availableCashPkr < buffer) {
            insights += SmartInsightItem(
                id = "low_buffer",
                titleEn = "Below Emergency Buffer",
                titleUr = "ہنگامی بچت حد سے کم بیلنس",
                detailEn = "Available cash (${PkrFormatter.formatPkr(safeToSpend.availableCashPkr)}) is below your ${PkrFormatter.formatPkr(buffer)} emergency buffer.",
                detailUr = "موجودہ نقد رقم (${PkrFormatter.formatPkr(safeToSpend.availableCashPkr)}) آپ کے ہنگامی بفر ${PkrFormatter.formatPkr(buffer)} سے کم ہے۔",
                severity = FinancialWarningLevel.CRITICAL
            )
        }

        return insights.distinctBy { it.id }.take(6)
    }

    fun buildDashboardSummary(
        profile: UserProfile?,
        accounts: List<FinancialAccount>,
        transactions: List<MoneyTransaction>,
        budgets: List<Budget>,
        bills: List<Bill>,
        goals: List<SavingsGoal>,
        dateFilter: DateRangeFilter,
        customStart: LocalDate? = null,
        customEnd: LocalDate? = null,
        today: LocalDate = PkrFormatter.todayKarachi()
    ): DashboardSummary {
        val bounds = dateRangeBounds(dateFilter, today, customStart, customEnd)
        val availableBalance = computeAvailableCashBalance(accounts)

        val periodTransactions = transactions.filter {
            isActiveTransaction(it) && it.dateEpochMs in bounds.first..bounds.second
        }
        val periodIncome = periodTransactions
            .filter { isCountableReceivedIncome(it) }
            .sumOf { it.amountPkr }
        val periodExpenses = periodTransactions
            .filter { isCountableExpense(it) }
            .sumOf { it.amountPkr }
        val expectedIncome = transactions
            .filter { isExpectedIncome(it) }
            .sumOf { it.amountPkr }

        val budgetProgress = calculateBudgetProgress(budgets, transactions, today)
        val overallBudget = budgetProgress.firstOrNull { it.budget.category.equals("ALL", ignoreCase = true) }
        val totalBudgetLimit = overallBudget?.budget?.limitPkr
            ?: budgets.filter { BudgetPeriod.fromRaw(it.period) == BudgetPeriod.MONTHLY }.sumOf { it.limitPkr }

        val monthBounds = dateRangeBounds(DateRangeFilter.THIS_MONTH, today)
        val thisMonthSpent = transactions
            .filter { isCountableExpense(it) && it.dateEpochMs in monthBounds.first..monthBounds.second }
            .sumOf { it.amountPkr }
        val remainingMonthlyBudget = overallBudget?.remainingPkr ?: (totalBudgetLimit - thisMonthSpent)

        val safeToSpend = calculateSafeToSpend(profile, accounts, transactions, budgets, bills, goals, today)
        val paydayForecast = calculatePaydayForecast(profile, accounts, transactions, bills, goals, today)
        val goalForecasts = calculateGoalForecasts(goals, today)
        val upcomingBills = bills
            .filter { BillPaymentStatus.fromRaw(it.paymentStatus) != BillPaymentStatus.PAID }
            .sortedBy { it.dueDateEpochMs }

        val categoryTotals = periodTransactions
            .filter { isCountableExpense(it) }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amountPkr } }
            .entries
            .sortedByDescending { it.value }
            .associate { it.key to it.value }

        val insights = generateSmartInsights(profile, transactions, budgetProgress, bills, safeToSpend, paydayForecast, today)

        return DashboardSummary(
            totalAvailableBalancePkr = availableBalance,
            periodIncomePkr = periodIncome,
            periodExpensesPkr = periodExpenses,
            monthlyBudgetLimitPkr = totalBudgetLimit,
            remainingMonthlyBudgetPkr = remainingMonthlyBudget,
            expectedIncomePkr = expectedIncome,
            safeToSpend = safeToSpend,
            paydayForecast = paydayForecast,
            budgetProgressList = budgetProgress,
            upcomingBills = upcomingBills,
            goalForecasts = goalForecasts,
            categoryTotalsPkr = categoryTotals,
            smartInsights = insights
        )
    }
}
