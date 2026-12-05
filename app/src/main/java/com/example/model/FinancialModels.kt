package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class HouseholdStatus(val labelEn: String, val labelUr: String) {
    INDIVIDUAL("Individual", "انفرادی"),
    COUPLE("Couple", "میاں بیوی"),
    FAMILY("Nuclear Family", "خاندان"),
    JOINT_FAMILY("Joint Family", "مشترکہ خاندان");

    companion object {
        fun fromRaw(raw: String?): HouseholdStatus =
            entries.firstOrNull { it.name == raw } ?: INDIVIDUAL
    }
}

enum class EmploymentType(val labelEn: String, val labelUr: String) {
    SALARIED("Salaried Employee", "ملازمت پیشہ"),
    BUSINESS("Business / Self-Employed", "کاروباری"),
    FREELANCER("Freelancer (PKR)", "فری لانسر"),
    HOMEMAKER("Household Manager", "گھریلو بجٹ منتظم"),
    STUDENT("Student", "طالب علم"),
    RETIRED("Retired", "ریٹائرڈ");

    companion object {
        fun fromRaw(raw: String?): EmploymentType =
            entries.firstOrNull { it.name == raw } ?: SALARIED
    }
}

enum class IncomeFrequency(val labelEn: String, val labelUr: String) {
    MONTHLY("Monthly", "ماہانہ"),
    BIWEEKLY("Bi-Weekly", "دو ہفتہ وار"),
    WEEKLY("Weekly", "ہفتہ وار"),
    IRREGULAR("Irregular / Project", "غیر مستقل");

    companion object {
        fun fromRaw(raw: String?): IncomeFrequency =
            entries.firstOrNull { it.name == raw } ?: MONTHLY
    }
}

enum class AppLanguage(val code: String, val label: String) {
    EN("EN", "English"),
    UR("UR", "اردو");

    companion object {
        fun fromRaw(raw: String?): AppLanguage =
            entries.firstOrNull { it.name == raw } ?: EN
    }
}

enum class PlanTier(val labelEn: String, val monthlyPricePkr: Long) {
    FREE("Free Plan", 0L),
    PREMIUM("Premium Plan", 499L),
    FAMILY("Family Plan", 899L);

    companion object {
        fun fromRaw(raw: String?): PlanTier =
            entries.firstOrNull { it.name == raw } ?: FREE
    }
}

enum class AccountType(val labelEn: String, val labelUr: String, val liquidCash: Boolean) {
    CASH("Cash Wallet", "نقد رقم", true),
    BANK("Bank Account", "بینک اکاؤنٹ", true),
    JAZZCASH("JazzCash", "جاز کیش", true),
    EASYPAISA("Easypaisa", "ایزی پیسہ", true),
    RAAST_WALLET("Raast / Digital Wallet", "راست والٹ", true),
    SAVINGS("Savings Vault", "بچت اکاؤنٹ", true),
    CREDIT_CARD("Credit Card", "کریڈٹ کارڈ", false);

    companion object {
        fun fromRaw(raw: String?): AccountType =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class TransactionType(val labelEn: String, val labelUr: String) {
    INCOME("Income", "آمدنی"),
    EXPENSE("Expense", "اخراجات"),
    TRANSFER("Self Transfer", "ذاتی منتقلی");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class TransactionStatus(val labelEn: String, val labelUr: String) {
    CONFIRMED("Confirmed", "تصدیق شدہ"),
    RECEIVED("Received", "وصول شدہ"),
    EXPECTED("Expected", "متوقع"),
    OVERDUE("Overdue", "تاخیر شدہ"),
    CANCELLED("Cancelled", "منسوخ");

    companion object {
        fun fromRaw(raw: String?): TransactionStatus =
            entries.firstOrNull { it.name == raw } ?: CONFIRMED
    }
}

enum class PaymentMethod(val labelEn: String, val labelUr: String) {
    CASH("Cash", "نقد"),
    BANK_TRANSFER("Bank Transfer", "بینک ٹرانسفر"),
    DEBIT_CARD("Debit Card", "ڈیبٹ کارڈ"),
    CREDIT_CARD("Credit Card", "کریڈٹ کارڈ"),
    JAZZCASH("JazzCash", "جاز کیش"),
    EASYPAISA("Easypaisa", "ایزی پیسہ"),
    RAAST("Raast", "راست"),
    OTHER("Other", "دیگر");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class BudgetPeriod(val labelEn: String, val labelUr: String) {
    MONTHLY("Monthly", "ماہانہ"),
    WEEKLY("Weekly", "ہفتہ وار"),
    CUSTOM("Custom", "مخصوص");

    companion object {
        fun fromRaw(raw: String?): BudgetPeriod =
            entries.firstOrNull { it.name == raw } ?: MONTHLY
    }
}

enum class BillFrequency(val labelEn: String, val labelUr: String) {
    MONTHLY("Monthly", "ماہانہ"),
    QUARTERLY("Quarterly", "سہ ماہی"),
    YEARLY("Yearly", "سالانہ"),
    ONE_TIME("One-Time", "ایک بار");

    companion object {
        fun fromRaw(raw: String?): BillFrequency =
            entries.firstOrNull { it.name == raw } ?: MONTHLY
    }
}

enum class BillPaymentStatus(val labelEn: String, val labelUr: String) {
    UPCOMING("Upcoming", "آنے والا"),
    PAID("Paid", "ادا شدہ"),
    OVERDUE("Overdue", "واجب الادا");

    companion object {
        fun fromRaw(raw: String?): BillPaymentStatus =
            entries.firstOrNull { it.name == raw } ?: UPCOMING
    }
}

enum class GoalPriority(val labelEn: String, val labelUr: String) {
    HIGH("High", "اہم"),
    MEDIUM("Medium", "درمیانہ"),
    LOW("Low", "کم");

    companion object {
        fun fromRaw(raw: String?): GoalPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class HouseholdRole(val labelEn: String) {
    OWNER("Owner"),
    ADMIN("Administrator"),
    MEMBER("Member"),
    VIEWER("Viewer");

    companion object {
        fun fromRaw(raw: String?): HouseholdRole =
            entries.firstOrNull { it.name == raw } ?: MEMBER
    }
}

enum class SharedItemType(val labelEn: String, val labelUr: String) {
    EXPENSE("Shared Expense", "مشترکہ خرچ"),
    BUDGET("Shared Budget", "مشترکہ بجٹ"),
    BILL("Shared Bill", "مشترکہ بل"),
    GOAL("Family Goal", "خاندانی ہدف");

    companion object {
        fun fromRaw(raw: String?): SharedItemType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class DateRangeFilter(val labelEn: String, val labelUr: String) {
    TODAY("Today", "آج"),
    THIS_WEEK("This Week", "اس ہفتے"),
    THIS_MONTH("This Month", "اس ماہ"),
    LAST_MONTH("Last Month", "پچھلے ماہ"),
    CUSTOM("Custom", "مخصوص")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val phoneNumber: String? = null,
    val householdStatus: String = HouseholdStatus.INDIVIDUAL.name,
    val employmentType: String = EmploymentType.SALARIED.name,
    val incomeFrequency: String = IncomeFrequency.MONTHLY.name,
    val salaryDay: Long = 1L,
    val householdSize: Long = 1L,
    val emergencyBufferPkr: Long = 20_000L,
    val preferredLanguage: String = AppLanguage.EN.name,
    val notificationsEnabled: Boolean = true,
    val billRemindersEnabled: Boolean = true,
    val budgetAlertsEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val activeHouseholdId: String? = null,
    val planTier: String = PlanTier.FREE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "displayName" to displayName.trim().take(80).ifBlank { "SpendWise User" },
            "email" to email?.trim()?.take(120)?.takeIf { it.isNotEmpty() },
            "phoneNumber" to phoneNumber?.trim()?.take(24)?.takeIf { it.isNotEmpty() },
            "householdStatus" to HouseholdStatus.fromRaw(householdStatus).name,
            "employmentType" to EmploymentType.fromRaw(employmentType).name,
            "incomeFrequency" to IncomeFrequency.fromRaw(incomeFrequency).name,
            "salaryDay" to salaryDay.coerceIn(1L, 31L),
            "householdSize" to householdSize.coerceIn(1L, 30L),
            "emergencyBufferPkr" to emergencyBufferPkr.coerceIn(0L, 1_000_000_000L),
            "preferredLanguage" to AppLanguage.fromRaw(preferredLanguage).name,
            "notificationsEnabled" to notificationsEnabled,
            "billRemindersEnabled" to billRemindersEnabled,
            "budgetAlertsEnabled" to budgetAlertsEnabled,
            "onboardingCompleted" to onboardingCompleted,
            "activeHouseholdId" to activeHouseholdId?.takeIf { it.isNotBlank() },
            "planTier" to PlanTier.fromRaw(planTier).name,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FinancialAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val accountType: String = AccountType.CASH.name,
    val balancePkr: Long = 0L,
    val includedInSafeToSpend: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name.trim().take(60).ifBlank { "Cash Wallet" },
        "accountType" to AccountType.fromRaw(accountType).name,
        "balancePkr" to balancePkr.coerceIn(-1_000_000_000L, 10_000_000_000L),
        "includedInSafeToSpend" to includedInSafeToSpend,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class MoneyTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TransactionType.EXPENSE.name,
    val title: String = "",
    val amountPkr: Long = 0L,
    val categoryGroup: String = "HOUSEHOLD",
    val category: String = "Groceries",
    val subcategory: String? = null,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val accountId: String = "cash_default",
    val toAccountId: String? = null,
    val merchant: String? = null,
    val notes: String? = null,
    val dateEpochMs: Long = 0L,
    val status: String = TransactionStatus.CONFIRMED.name,
    val essential: Boolean = true,
    val recurring: Boolean = false,
    val creditCardRepayment: Boolean = false,
    val receiptSignature: String? = null,
    val householdId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "type" to TransactionType.fromRaw(type).name,
            "title" to title.trim().take(100).ifBlank { category },
            "amountPkr" to amountPkr.coerceIn(1L, 1_000_000_000L),
            "categoryGroup" to categoryGroup.trim().take(40).ifBlank { "OTHER" },
            "category" to category.trim().take(60).ifBlank { "Miscellaneous" },
            "subcategory" to subcategory?.trim()?.take(60)?.takeIf { it.isNotEmpty() },
            "paymentMethod" to PaymentMethod.fromRaw(paymentMethod).name,
            "accountId" to accountId.trim().take(128).ifBlank { "cash_default" },
            "toAccountId" to toAccountId?.trim()?.take(128)?.takeIf { it.isNotEmpty() },
            "merchant" to merchant?.trim()?.take(80)?.takeIf { it.isNotEmpty() },
            "notes" to notes?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
            "dateEpochMs" to dateEpochMs.coerceAtLeast(0L),
            "status" to TransactionStatus.fromRaw(status).name,
            "essential" to essential,
            "recurring" to recurring,
            "creditCardRepayment" to creditCardRepayment,
            "receiptSignature" to receiptSignature?.trim()?.take(128)?.takeIf { it.isNotEmpty() },
            "householdId" to householdId?.trim()?.take(128)?.takeIf { it.isNotEmpty() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class Budget(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "Groceries",
    val period: String = BudgetPeriod.MONTHLY.name,
    val limitPkr: Long = 0L,
    val alertThresholdPct: Long = 75L,
    val carryForward: Boolean = false,
    val householdId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "name" to name.trim().take(60).ifBlank { "$category Budget" },
            "category" to category.trim().take(60).ifBlank { "ALL" },
            "period" to BudgetPeriod.fromRaw(period).name,
            "limitPkr" to limitPkr.coerceIn(1L, 1_000_000_000L),
            "alertThresholdPct" to alertThresholdPct.coerceIn(10L, 100L),
            "carryForward" to carryForward,
            "householdId" to householdId?.trim()?.take(128)?.takeIf { it.isNotEmpty() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class Bill(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "Electricity",
    val expectedAmountPkr: Long = 0L,
    val actualPaidPkr: Long = 0L,
    val dueDayOfMonth: Long = 15L,
    val dueDateEpochMs: Long = 0L,
    val frequency: String = BillFrequency.MONTHLY.name,
    val paymentStatus: String = BillPaymentStatus.UPCOMING.name,
    val reminderDaysBefore: Long = 3L,
    val accountId: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "title" to title.trim().take(80).ifBlank { "$category Bill" },
            "category" to category.trim().take(60).ifBlank { "Electricity" },
            "expectedAmountPkr" to expectedAmountPkr.coerceIn(1L, 1_000_000_000L),
            "actualPaidPkr" to actualPaidPkr.coerceIn(0L, 1_000_000_000L),
            "dueDayOfMonth" to dueDayOfMonth.coerceIn(1L, 31L),
            "dueDateEpochMs" to dueDateEpochMs.coerceAtLeast(0L),
            "frequency" to BillFrequency.fromRaw(frequency).name,
            "paymentStatus" to BillPaymentStatus.fromRaw(paymentStatus).name,
            "reminderDaysBefore" to reminderDaysBefore.coerceIn(0L, 30L),
            "accountId" to accountId?.trim()?.take(128)?.takeIf { it.isNotEmpty() },
            "notes" to notes?.trim()?.take(200)?.takeIf { it.isNotEmpty() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class SavingsGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val targetAmountPkr: Long = 0L,
    val savedAmountPkr: Long = 0L,
    val monthlyContributionPkr: Long = 0L,
    val targetDateEpochMs: Long = 0L,
    val priority: String = GoalPriority.MEDIUM.name,
    val linkedAccountId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "title" to title.trim().take(80).ifBlank { "Savings Goal" },
            "targetAmountPkr" to targetAmountPkr.coerceIn(1L, 10_000_000_000L),
            "savedAmountPkr" to savedAmountPkr.coerceIn(0L, 10_000_000_000L),
            "monthlyContributionPkr" to monthlyContributionPkr.coerceIn(0L, 1_000_000_000L),
            "targetDateEpochMs" to targetDateEpochMs.coerceAtLeast(0L),
            "priority" to GoalPriority.fromRaw(priority).name,
            "linkedAccountId" to linkedAccountId?.trim()?.take(128)?.takeIf { it.isNotEmpty() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class AiChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "USER",
    val content: String = "",
    val languageHint: String = "EN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "role" to if (role == "ASSISTANT") "ASSISTANT" else "USER",
        "content" to content.trim().take(6000).ifBlank { "..." },
        "languageHint" to when (languageHint) {
            "UR", "ROMAN_UR" -> languageHint
            else -> "EN"
        },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Household(
    @DocumentId val id: String = "",
    val name: String = "",
    val ownerId: String = "",
    val inviteCode: String = "",
    val memberUids: List<String> = emptyList(),
    val memberRoles: Map<String, String> = emptyMap(),
    val memberNames: Map<String, String> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedHouseholdItem(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val createdByUid: String = "",
    val createdByName: String = "",
    val itemType: String = SharedItemType.EXPENSE.name,
    val title: String = "",
    val category: String = "Groceries",
    val amountPkr: Long = 0L,
    val targetAmountPkr: Long = 0L,
    val paid: Boolean = false,
    val memberUids: List<String> = emptyList(),
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String, creatorName: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "householdId" to householdId,
            "createdByUid" to uid,
            "createdByName" to creatorName.trim().take(80).ifBlank { "Member" },
            "itemType" to SharedItemType.fromRaw(itemType).name,
            "title" to title.trim().take(100).ifBlank { category },
            "category" to category.trim().take(60).ifBlank { "Groceries" },
            "amountPkr" to amountPkr.coerceIn(1L, 1_000_000_000L),
            "targetAmountPkr" to targetAmountPkr.coerceIn(0L, 1_000_000_000L),
            "paid" to paid,
            "memberUids" to memberUids.distinct().take(12),
            "notes" to notes?.trim()?.take(250)?.takeIf { it.isNotEmpty() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}
