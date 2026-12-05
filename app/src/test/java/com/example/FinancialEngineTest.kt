package com.example

import com.example.engine.FinancialEngine
import com.example.engine.FinancialWarningLevel
import com.example.engine.PkrFormatter
import com.example.model.AccountType
import com.example.model.Bill
import com.example.model.BillPaymentStatus
import com.example.model.Budget
import com.example.model.FinancialAccount
import com.example.model.MoneyTransaction
import com.example.model.SavingsGoal
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import com.example.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FinancialEngineTest {

    @Test
    fun pkrFormatter_formatsWholeRupeesWithGrouping() {
        assertEquals("Rs. 0", PkrFormatter.formatPkr(0L))
        assertEquals("Rs. 45,250", PkrFormatter.formatPkr(45_250L))
        assertEquals("-Rs. 12,000", PkrFormatter.formatPkr(-12_000L))
        assertEquals("Rs. 1.5L", PkrFormatter.formatCompactPkr(150_000L))
        assertEquals("Rs. 2.0Cr", PkrFormatter.formatCompactPkr(20_000_000L))
    }

    @Test
    fun safeToSpend_returnsInsufficientDataWhenNoBalancesOrActivity() {
        val result = FinancialEngine.calculateSafeToSpend(
            profile = UserProfile(salaryDay = 1L, emergencyBufferPkr = 20_000L),
            accounts = listOf(
                FinancialAccount(id = "cash", accountType = AccountType.CASH.name, balancePkr = 0L)
            ),
            transactions = emptyList(),
            budgets = emptyList(),
            bills = emptyList(),
            goals = emptyList(),
            today = LocalDate.of(2026, 5, 10)
        )
        assertFalse(result.hasSufficientData)
        assertEquals(FinancialWarningLevel.INSUFFICIENT_DATA, result.status)
    }

    @Test
    fun safeToSpend_excludesPaidBillsAndExpectedIncomeFromCash() {
        val today = LocalDate.of(2026, 5, 11)
        val accounts = listOf(
            FinancialAccount(id = "bank", accountType = AccountType.BANK.name, balancePkr = 120_000L, includedInSafeToSpend = true),
            FinancialAccount(id = "cc", accountType = AccountType.CREDIT_CARD.name, balancePkr = -10_000L, includedInSafeToSpend = false)
        )
        val bills = listOf(
            Bill(
                id = "lesco",
                title = "LESCO",
                category = "Electricity",
                expectedAmountPkr = 18_000L,
                dueDateEpochMs = PkrFormatter.startOfDayEpochMs(today.plusDays(4)),
                paymentStatus = BillPaymentStatus.UPCOMING.name
            ),
            Bill(
                id = "sngpl_paid",
                title = "SNGPL",
                category = "Gas",
                expectedAmountPkr = 5_000L,
                actualPaidPkr = 5_000L,
                dueDateEpochMs = PkrFormatter.startOfDayEpochMs(today.plusDays(2)),
                paymentStatus = BillPaymentStatus.PAID.name
            )
        )
        val txs = listOf(
            MoneyTransaction(
                id = "expected_bonus",
                type = TransactionType.INCOME.name,
                title = "Freelance Milestone",
                amountPkr = 50_000L,
                status = TransactionStatus.EXPECTED.name,
                dateEpochMs = PkrFormatter.startOfDayEpochMs(today.plusDays(3))
            )
        )
        val goals = listOf(
            SavingsGoal(
                id = "ef",
                title = "Emergency Fund",
                targetAmountPkr = 200_000L,
                savedAmountPkr = 50_000L,
                monthlyContributionPkr = 10_000L
            )
        )

        val sts = FinancialEngine.calculateSafeToSpend(
            profile = UserProfile(salaryDay = 1L, emergencyBufferPkr = 20_000L),
            accounts = accounts,
            transactions = txs,
            budgets = emptyList(),
            bills = bills,
            goals = goals,
            today = today
        )

        assertTrue(sts.hasSufficientData)
        assertEquals(120_000L, sts.availableCashPkr)
        assertEquals(50_000L, sts.expectedIncomeSeparatePkr)
        assertEquals(18_000L, sts.reservedUpcomingBillsPkr) // Paid SNGPL excluded
        assertEquals(10_000L, sts.outstandingObligationsPkr)
        assertEquals(10_000L, sts.plannedSavingsPkr)
        assertEquals(20_000L, sts.emergencyBufferPkr)
        // 120,000 - 18,000 - 0 - 10,000 - 10,000 - 20,000 = 62,000
        assertEquals(62_000L, sts.discretionaryRemainingPkr)
        assertEquals(21, sts.daysUntilPayday) // May 11 -> June 1 = 21 days
        assertEquals(62_000L / 21L, sts.safeToSpendTodayPkr)
    }

    @Test
    fun creditCardRepaymentAndTransfers_areExcludedFromCountableExpenses() {
        val today = LocalDate.of(2026, 5, 11)
        val dayMs = PkrFormatter.startOfDayEpochMs(today)
        val txs = listOf(
            MoneyTransaction(
                id = "1",
                type = TransactionType.EXPENSE.name,
                title = "Imtiaz Groceries",
                category = "Groceries",
                amountPkr = 12_000L,
                dateEpochMs = dayMs
            ),
            MoneyTransaction(
                id = "2",
                type = TransactionType.EXPENSE.name,
                title = "HBL Credit Card Payment",
                category = "Credit Card Payments",
                amountPkr = 25_000L,
                creditCardRepayment = true,
                dateEpochMs = dayMs
            ),
            MoneyTransaction(
                id = "3",
                type = TransactionType.TRANSFER.name,
                title = "JazzCash Topup",
                amountPkr = 15_000L,
                dateEpochMs = dayMs
            )
        )

        val progress = FinancialEngine.calculateBudgetProgress(
            budgets = listOf(Budget(id = "all", name = "Monthly", category = "ALL", limitPkr = 20_000L)),
            transactions = txs,
            today = today
        ).first()

        assertEquals(12_000L, progress.spentPkr)
        assertEquals(8_000L, progress.remainingPkr)
        assertEquals(60, progress.utilizationPct)
        assertEquals(listOf(50), progress.triggeredMilestones)
    }

    @Test
    fun paydaySurvival_detectsShortfallAndRecommendsDailyCap() {
        val today = LocalDate.of(2026, 5, 21) // 11 days until June 1
        val accounts = listOf(
            FinancialAccount(id = "cash", accountType = AccountType.CASH.name, balancePkr = 25_000L)
        )
        val bills = listOf(
            Bill(
                id = "rent",
                title = "House Rent",
                expectedAmountPkr = 20_000L,
                dueDateEpochMs = PkrFormatter.startOfDayEpochMs(today.plusDays(4)),
                paymentStatus = BillPaymentStatus.UPCOMING.name
            )
        )
        val recentExpenses = (1..7).map { offset ->
            MoneyTransaction(
                id = "e$offset",
                type = TransactionType.EXPENSE.name,
                title = "Daily Spend",
                category = "Groceries",
                amountPkr = 2_000L,
                dateEpochMs = PkrFormatter.startOfDayEpochMs(today.minusDays(offset.toLong()))
            )
        }

        val pf = FinancialEngine.calculatePaydayForecast(
            profile = UserProfile(salaryDay = 1L),
            accounts = accounts,
            transactions = recentExpenses,
            bills = bills,
            goals = emptyList(),
            today = today
        )

        assertTrue(pf.hasSufficientData)
        assertEquals(2_000L, pf.averageDailySpendPkr)
        assertTrue(pf.expectedShortfallPkr > 0L)
        // Net before daily spend = 25,000 - 20,000 = 5,000 over 11 days = 454/day
        assertEquals(5_000L / 11L, pf.recommendedDailyLimitPkr)
    }

    @Test
    fun duplicateReceiptDetection_matchesMerchantAmountAndDate() {
        val dateMs = PkrFormatter.startOfDayEpochMs(LocalDate.of(2026, 5, 10))
        val sig = FinancialEngine.computeReceiptSignature("Imtiaz Super Market", 8_450L, dateMs)
        val existing = listOf(
            MoneyTransaction(
                id = "tx1",
                type = TransactionType.EXPENSE.name,
                merchant = "Imtiaz Super Market",
                amountPkr = 8_450L,
                dateEpochMs = dateMs
            )
        )

        val match = FinancialEngine.isDuplicateReceipt(sig, existing)
        assertNotNull(match)
        assertEquals("tx1", match?.id)

        val nonMatch = FinancialEngine.isDuplicateReceipt(
            FinancialEngine.computeReceiptSignature("Imtiaz Super Market", 9_100L, dateMs),
            existing
        )
        assertNull(nonMatch)
    }
}
