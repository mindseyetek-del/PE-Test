package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.FinancialWarningLevel
import com.example.engine.PkrFormatter
import com.example.model.AppLanguage
import com.example.model.DateRangeFilter
import com.example.ui.components.CategoryBreakdownChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FinancialHeroBalanceCard
import com.example.ui.components.SafeToSpendCard
import com.example.ui.components.UiStrings
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.DashboardBundle
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun HomeDashboardScreen(
    bundle: DashboardBundle,
    language: AppLanguage,
    strings: UiStrings,
    onToggleLanguage: () -> Unit,
    onSelectDateFilter: (DateRangeFilter, LocalDate?, LocalDate?) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenReceiptScanner: () -> Unit,
    onOpenBills: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenHousehold: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenBudgets: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCustomDateDialog by remember { mutableStateOf(false) }
    val summary = bundle.summary
    val userName = bundle.profile?.displayName?.split(" ")?.firstOrNull().orEmpty().ifBlank { "Friend" }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header: Greeting + Language pill + Notifications + Profile
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (language == AppLanguage.UR) "السلام علیکم، $userName" else "Assalam-o-Alaikum, $userName",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Asia/Karachi • ${PkrFormatter.formatDate(System.currentTimeMillis())}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onToggleLanguage)
                            .testTag("language_toggle_pill")
                    ) {
                        Text(
                            text = if (language == AppLanguage.UR) "EN" else "اردو",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (summary.smartInsights.isNotEmpty()) {
                                    Badge { Text("${summary.smartInsights.size}") }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = "Smart notifications"
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenProfile,
                        modifier = Modifier.testTag("top_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = "Profile"
                        )
                    }
                }
            }
        }

        // Date Range Selector
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DateRangeFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = bundle.dateFilter == filter,
                        onClick = {
                            if (filter == DateRangeFilter.CUSTOM) {
                                showCustomDateDialog = true
                            } else {
                                onSelectDateFilter(filter, null, null)
                            }
                        },
                        label = { Text(if (language == AppLanguage.UR) filter.labelUr else filter.labelEn) },
                        modifier = Modifier.testTag("date_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        // Financial Summary Hero Card
        item {
            FinancialHeroBalanceCard(
                availableBalancePkr = summary.totalAvailableBalancePkr,
                periodIncomePkr = summary.periodIncomePkr,
                periodExpensesPkr = summary.periodExpensesPkr,
                expectedIncomePkr = summary.expectedIncomePkr,
                strings = strings
            )
        }

        // Primary Intelligence Card: Safe-to-Spend Today
        item {
            SafeToSpendCard(
                safeToSpend = summary.safeToSpend,
                language = language,
                strings = strings
            )
        }

        // Payday Survival Predictor Card
        item {
            val pf = summary.paydayForecast
            val hasShortfall = pf.hasSufficientData && pf.expectedShortfallPkr > 0L
            val accent = if (hasShortfall) CrimsonAlert else EmeraldPrimary
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payday_forecast_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.paydayCountdown,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = accent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "${pf.daysUntilPayday} ${strings.daysLeft}",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (!pf.hasSufficientData) {
                        Text(
                            text = if (language == AppLanguage.UR) {
                                "تنخواہ پیش گوئی کے لیے کم از کم ایک اکاؤنٹ بیلنس اور اخراجات ریکارڈ کریں۔"
                            } else {
                                "Record your account balance and a few daily expenses to project your end-of-month survival."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = if (hasShortfall) {
                                if (language == AppLanguage.UR) {
                                    "موجودہ رفتار کے مطابق تنخواہ سے پہلے ${PkrFormatter.formatPkr(pf.expectedShortfallPkr)} کی کمی متوقع ہے۔"
                                } else {
                                    "Your balance may fall short by ${PkrFormatter.formatPkr(pf.expectedShortfallPkr)} before payday. Keep daily spending under ${PkrFormatter.formatPkr(pf.recommendedDailyLimitPkr)}."
                                }
                            } else {
                                if (language == AppLanguage.UR) {
                                    "اندازے کے مطابق تنخواہ تک ${PkrFormatter.formatPkr(pf.estimatedRemainingBalancePkr)} بچ جائیں گے۔"
                                } else {
                                    "Estimated remaining balance at payday: ${PkrFormatter.formatPkr(pf.estimatedRemainingBalancePkr)} (avg ${PkrFormatter.formatPkr(pf.averageDailySpendPkr)}/day)."
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (hasShortfall) CrimsonAlert else MaterialTheme.colorScheme.onSurface
                        )
                        if (pf.highSpendingWeekdays.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "High-spending days: ${pf.highSpendingWeekdays.joinToString(", ")} • Estimate based on recorded data",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Quick Module Shortcuts (Receipt Scanner, Bills, Goals, Household, Reports)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickModuleTile(
                    icon = Icons.Filled.CameraAlt,
                    label = strings.scanReceipt,
                    accent = EmeraldPrimary,
                    onClick = onOpenReceiptScanner,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_scan_receipt")
                )
                QuickModuleTile(
                    icon = Icons.Filled.CalendarMonth,
                    label = if (language == AppLanguage.UR) "بلز" else "Bills",
                    accent = GoldAccent,
                    onClick = onOpenBills,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_bills")
                )
                QuickModuleTile(
                    icon = Icons.Filled.Savings,
                    label = if (language == AppLanguage.UR) "بچت اہداف" else "Goals",
                    accent = Color(0xFF0284C7),
                    onClick = onOpenGoals,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_goals")
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickModuleTile(
                    icon = Icons.Filled.Groups,
                    label = strings.familyHousehold,
                    accent = Color(0xFF7C3AED),
                    onClick = onOpenHousehold,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_household")
                )
                QuickModuleTile(
                    icon = Icons.Filled.Assessment,
                    label = strings.reportsExport,
                    accent = MaterialTheme.colorScheme.primary,
                    onClick = onOpenReports,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_reports")
                )
            }
        }

        // Spending Breakdown
        item {
            SectionTitleRow(title = strings.spendingBreakdown, actionLabel = strings.reportsExport, onAction = onOpenReports)
            Spacer(modifier = Modifier.height(8.dp))
            CategoryBreakdownChart(categoryTotals = summary.categoryTotalsPkr, language = language)
        }

        // Upcoming Bills Preview
        item {
            SectionTitleRow(
                title = strings.upcomingBills,
                actionLabel = if (language == AppLanguage.UR) "سب دیکھیں" else "Manage",
                onAction = onOpenBills
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (summary.upcomingBills.isEmpty()) {
                EmptyStateCard(
                    title = if (language == AppLanguage.UR) "کوئی آنے والا بل نہیں" else "No unpaid bills",
                    subtitle = strings.emptyBills
                )
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        summary.upcomingBills.take(3).forEach { bill ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bill.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Due ${PkrFormatter.formatDate(bill.dueDateEpochMs)} • ${bill.category}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = PkrFormatter.formatPkr(bill.expectedAmountPkr),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Budget Progress Preview
        item {
            SectionTitleRow(
                title = strings.budgetProgress,
                actionLabel = if (language == AppLanguage.UR) "بجٹ دیکھیں" else "All Budgets",
                onAction = onOpenBudgets
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (summary.budgetProgressList.isEmpty()) {
                EmptyStateCard(
                    title = if (language == AppLanguage.UR) "بجٹ مقرر نہیں" else "No budgets configured",
                    subtitle = strings.emptyBudgets
                )
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        summary.budgetProgressList.take(3).forEach { bp ->
                            val barColor = when {
                                bp.isOverBudget -> CrimsonAlert
                                bp.utilizationPct >= 75 -> GoldAccent
                                else -> EmeraldPrimary
                            }
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(bp.budget.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${PkrFormatter.formatPkr(bp.spentPkr)} / ${PkrFormatter.formatPkr(bp.budget.limitPkr)} (${bp.utilizationPct}%)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { (bp.utilizationPct / 100f).coerceIn(0f, 1f) },
                                    color = barColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Smart AI & Deterministic Recommendations
        item {
            SectionTitleRow(
                title = strings.aiInsights,
                actionLabel = if (language == AppLanguage.UR) "مزید" else "Alerts",
                onAction = onOpenNotifications
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (summary.smartInsights.isEmpty()) {
                EmptyStateCard(
                    title = if (language == AppLanguage.UR) "مالی صورتحال مستحکم ہے" else "Everything looks balanced",
                    subtitle = if (language == AppLanguage.UR) "اخراجات ریکارڈ کرتے رہیں تاکہ ہوشیار مشورے ملیں۔" else "Keep logging expenses to receive personalized PKR savings recommendations."
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.smartInsights.take(3).forEach { insight ->
                        val badgeColor = when (insight.severity) {
                            FinancialWarningLevel.CRITICAL -> CrimsonAlert
                            FinancialWarningLevel.CAUTION -> GoldAccent
                            else -> EmeraldPrimary
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(badgeColor)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (language == AppLanguage.UR) insight.titleUr else insight.titleEn,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = if (language == AppLanguage.UR) insight.detailUr else insight.detailEn,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomDateDialog) {
        CustomDateRangeDialog(
            onDismiss = { showCustomDateDialog = false },
            onApply = { start, end ->
                onSelectDateFilter(DateRangeFilter.CUSTOM, start, end)
                showCustomDateDialog = false
            }
        )
    }
}

@Composable
private fun QuickModuleTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(78.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionTitleRow(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        TextButton(onClick = onAction) {
            Text(actionLabel)
        }
    }
}

@Composable
private fun CustomDateRangeDialog(
    onDismiss: () -> Unit,
    onApply: (LocalDate, LocalDate) -> Unit
) {
    val formatter = DateTimeFormatter.ofPattern("dd-MM-yyyy")
    val today = PkrFormatter.todayKarachi()
    var startText by remember { mutableStateOf(today.withDayOfMonth(1).format(formatter)) }
    var endText by remember { mutableStateOf(today.format(formatter)) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Date Range (DD-MM-YYYY)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = startText,
                    onValueChange = { startText = it },
                    label = { Text("Start Date (DD-MM-YYYY)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = endText,
                    onValueChange = { endText = it },
                    label = { Text("End Date (DD-MM-YYYY)") },
                    singleLine = true
                )
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                try {
                    val s = LocalDate.parse(startText.trim(), formatter)
                    val e = LocalDate.parse(endText.trim(), formatter)
                    onApply(s, e)
                } catch (_: Exception) {
                    error = "Please enter valid dates in DD-MM-YYYY format."
                }
            }) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
