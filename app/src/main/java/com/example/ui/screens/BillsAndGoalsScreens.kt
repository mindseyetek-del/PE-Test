package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.engine.GoalForecast
import com.example.engine.PkrFormatter
import com.example.model.AppLanguage
import com.example.model.Bill
import com.example.model.BillFrequency
import com.example.model.BillPaymentStatus
import com.example.model.FinancialAccount
import com.example.model.GoalPriority
import com.example.model.PakistanCategories
import com.example.model.SavingsGoal
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.UiStrings
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.DashboardBundle
import java.time.LocalDate

@Composable
fun BillsScreen(
    bundle: DashboardBundle,
    language: AppLanguage,
    strings: UiStrings,
    onBack: () -> Unit,
    onSaveBill: (Bill) -> Unit,
    onMarkBillPaid: (Bill, Long, String, Boolean) -> Unit,
    onDeleteBill: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedStatus by remember { mutableStateOf(BillPaymentStatus.UPCOMING) }
    var showBillEditor by remember { mutableStateOf(false) }
    var editingBill by remember { mutableStateOf<Bill?>(null) }
    var payingBill by remember { mutableStateOf<Bill?>(null) }

    val todayMs = PkrFormatter.startOfDayEpochMs(PkrFormatter.todayKarachi())
    val filteredBills = remember(bundle.bills, selectedStatus, todayMs) {
        bundle.bills.filter { bill ->
            val st = BillPaymentStatus.fromRaw(bill.paymentStatus)
            when (selectedStatus) {
                BillPaymentStatus.UPCOMING -> st == BillPaymentStatus.UPCOMING && bill.dueDateEpochMs >= todayMs
                BillPaymentStatus.OVERDUE -> st == BillPaymentStatus.OVERDUE ||
                    (st == BillPaymentStatus.UPCOMING && bill.dueDateEpochMs < todayMs)
                BillPaymentStatus.PAID -> st == BillPaymentStatus.PAID
            }
        }.sortedBy { it.dueDateEpochMs }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("bills_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = if (language == AppLanguage.UR) "بلز اور یاد دہانیاں" else "Bills & Due Dates",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Button(
                    onClick = { showBillEditor = true },
                    modifier = Modifier.testTag("add_bill_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (language == AppLanguage.UR) "نیا بل" else "Add Bill")
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BillPaymentStatus.entries.forEach { st ->
                    FilterChip(
                        selected = selectedStatus == st,
                        onClick = { selectedStatus = st },
                        label = { Text(if (language == AppLanguage.UR) st.labelUr else st.labelEn) }
                    )
                }
            }
        }

        if (filteredBills.isEmpty()) {
            item {
                EmptyStateCard(
                    title = if (language == AppLanguage.UR) "اس فہرست میں کوئی بل نہیں" else "No bills in this view",
                    subtitle = strings.emptyBills
                )
            }
        } else {
            items(filteredBills, key = { it.id }) { bill ->
                val isPaid = BillPaymentStatus.fromRaw(bill.paymentStatus) == BillPaymentStatus.PAID
                val isOverdue = !isPaid && bill.dueDateEpochMs < todayMs
                val badgeColor = when {
                    isPaid -> EmeraldPrimary
                    isOverdue -> CrimsonAlert
                    else -> GoldAccent
                }
                Card(
                    onClick = { editingBill = bill },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bill.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${bill.category} • ${BillFrequency.fromRaw(bill.frequency).labelEn} • Due ${PkrFormatter.formatDate(bill.dueDateEpochMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteBill(bill.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete bill", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isPaid && bill.actualPaidPkr > 0L) {
                                    "Paid: ${PkrFormatter.formatPkr(bill.actualPaidPkr)}"
                                } else {
                                    "Expected: ${PkrFormatter.formatPkr(bill.expectedAmountPkr)}"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = badgeColor,
                                fontWeight = FontWeight.Bold
                            )
                            if (!isPaid) {
                                OutlinedButton(
                                    onClick = { payingBill = bill },
                                    modifier = Modifier.testTag("mark_bill_paid_${bill.id}")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (language == AppLanguage.UR) "ادا شدہ" else "Mark Paid")
                                }
                            } else {
                                Surface(color = EmeraldPrimary.copy(alpha = 0.14f), shape = RoundedCornerShape(999.dp)) {
                                    Text(
                                        text = if (language == AppLanguage.UR) "ادا شدہ" else "Paid",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBillEditor || editingBill != null) {
        BillEditorDialog(
            initial = editingBill,
            onDismiss = {
                showBillEditor = false
                editingBill = null
            },
            onSave = { bill ->
                onSaveBill(bill)
                showBillEditor = false
                editingBill = null
            }
        )
    }

    if (payingBill != null) {
        MarkBillPaidDialog(
            bill = payingBill!!,
            accounts = bundle.accounts,
            onDismiss = { payingBill = null },
            onConfirm = { amountPkr, accountId, recordTx ->
                onMarkBillPaid(payingBill!!, amountPkr, accountId, recordTx)
                payingBill = null
            }
        )
    }
}

@Composable
fun SavingsGoalsScreen(
    bundle: DashboardBundle,
    language: AppLanguage,
    strings: UiStrings,
    onBack: () -> Unit,
    onSaveGoal: (SavingsGoal) -> Unit,
    onContributeGoal: (SavingsGoal, Long) -> Unit,
    onDeleteGoal: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var showGoalEditor by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var contributingGoal by remember { mutableStateOf<SavingsGoal?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("goals_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = strings.savingsGoals,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Button(
                    onClick = { showGoalEditor = true },
                    modifier = Modifier.testTag("add_goal_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (language == AppLanguage.UR) "نیا ہدف" else "Add Goal")
                }
            }
        }

        if (bundle.summary.goalForecasts.isEmpty()) {
            item {
                EmptyStateCard(
                    title = if (language == AppLanguage.UR) "کوئی بچت ہدف نہیں" else "No Savings Goals Yet",
                    subtitle = strings.emptyGoals
                )
            }
        } else {
            items(bundle.summary.goalForecasts, key = { it.goal.id }) { forecast ->
                GoalProgressCard(
                    forecast = forecast,
                    language = language,
                    onClick = { editingGoal = forecast.goal },
                    onContribute = { contributingGoal = forecast.goal },
                    onDelete = { onDeleteGoal(forecast.goal.id) }
                )
            }
        }
    }

    if (showGoalEditor || editingGoal != null) {
        GoalEditorDialog(
            initial = editingGoal,
            onDismiss = {
                showGoalEditor = false
                editingGoal = null
            },
            onSave = { goal ->
                onSaveGoal(goal)
                showGoalEditor = false
                editingGoal = null
            }
        )
    }

    if (contributingGoal != null) {
        ContributeGoalDialog(
            goal = contributingGoal!!,
            onDismiss = { contributingGoal = null },
            onConfirm = { amt ->
                onContributeGoal(contributingGoal!!, amt)
                contributingGoal = null
            }
        )
    }
}

@Composable
private fun GoalProgressCard(
    forecast: GoalForecast,
    language: AppLanguage,
    onClick: () -> Unit,
    onContribute: () -> Unit,
    onDelete: () -> Unit
) {
    val goal = forecast.goal
    val accent = if (forecast.onTrack) EmeraldPrimary else GoldAccent
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Savings, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(goal.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Priority: ${GoalPriority.fromRaw(goal.priority).labelEn} • Target ${PkrFormatter.formatDate(goal.targetDateEpochMs)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete goal", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { (forecast.progressPct / 100f).coerceIn(0f, 1f) },
                color = accent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "${PkrFormatter.formatPkr(goal.savedAmountPkr)} / ${PkrFormatter.formatPkr(goal.targetAmountPkr)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${forecast.progressPct}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Suggested pace: ${PkrFormatter.formatPkr(forecast.recommendedMonthlyPkr)}/mo (${PkrFormatter.formatPkr(forecast.recommendedWeeklyPkr)}/wk)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(onClick = onContribute, modifier = Modifier.fillMaxWidth()) {
                Text(if (language == AppLanguage.UR) "+ PKR شامل کریں" else "+ Contribute PKR")
            }
        }
    }
}

@Composable
private fun BillEditorDialog(
    initial: Bill?,
    onDismiss: () -> Unit,
    onSave: (Bill) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Electricity") }
    var amountText by remember { mutableStateOf(initial?.expectedAmountPkr?.takeIf { it > 0 }?.toString() ?: "8000") }
    var dueDayText by remember { mutableStateOf(initial?.dueDayOfMonth?.toString() ?: "18") }
    var frequency by remember { mutableStateOf(BillFrequency.fromRaw(initial?.frequency)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add PKR Bill Reminder" else "Edit Bill") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Bill Name (e.g., LESCO, SNGPL, PTCL)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter(Char::isDigit).take(10) },
                        label = { Text("Expected (PKR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dueDayText,
                        onValueChange = { dueDayText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Due Day (1-31)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PakistanCategories.billCategories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BillFrequency.entries.forEach { freq ->
                        FilterChip(
                            selected = frequency == freq,
                            onClick = { frequency = freq },
                            label = { Text(freq.labelEn) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = (amountText.toLongOrNull() ?: 1000L).coerceAtLeast(1L)
                val day = (dueDayText.toLongOrNull() ?: 15L).coerceIn(1L, 31L)
                val today = PkrFormatter.todayKarachi()
                val dueLocal = if (day.toInt() >= today.dayOfMonth) {
                    today.withDayOfMonth(day.toInt().coerceAtMost(today.lengthOfMonth()))
                } else {
                    val nextM = today.plusMonths(1)
                    nextM.withDayOfMonth(day.toInt().coerceAtMost(nextM.lengthOfMonth()))
                }
                onSave(
                    (initial ?: Bill()).copy(
                        title = title.ifBlank { "$category Bill" },
                        category = category,
                        expectedAmountPkr = amt,
                        dueDayOfMonth = day,
                        dueDateEpochMs = initial?.dueDateEpochMs?.takeIf { it > 0L } ?: PkrFormatter.startOfDayEpochMs(dueLocal),
                        frequency = frequency.name
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun MarkBillPaidDialog(
    bill: Bill,
    accounts: List<FinancialAccount>,
    onDismiss: () -> Unit,
    onConfirm: (Long, String, Boolean) -> Unit
) {
    var paidAmountText by remember { mutableStateOf(bill.expectedAmountPkr.toString()) }
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: "bank_default") }
    var recordExpenseTx by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mark '${bill.title}' Paid") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Confirm manual bill payment details (SpendWise tracks bill status and does not auto-pay bank portals).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = paidAmountText,
                    onValueChange = { paidAmountText = it.filter(Char::isDigit).take(10) },
                    label = { Text("Actual Paid Amount (PKR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.id,
                            onClick = { selectedAccountId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Record expense in PKR Ledger", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = recordExpenseTx, onCheckedChange = { recordExpenseTx = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = (paidAmountText.toLongOrNull() ?: bill.expectedAmountPkr).coerceAtLeast(1L)
                onConfirm(amt, selectedAccountId, recordExpenseTx)
            }) { Text("Confirm Paid") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun GoalEditorDialog(
    initial: SavingsGoal?,
    onDismiss: () -> Unit,
    onSave: (SavingsGoal) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var targetText by remember { mutableStateOf(initial?.targetAmountPkr?.takeIf { it > 0 }?.toString() ?: "100000") }
    var savedText by remember { mutableStateOf(initial?.savedAmountPkr?.toString() ?: "0") }
    var monthlyText by remember { mutableStateOf(initial?.monthlyContributionPkr?.takeIf { it > 0 }?.toString() ?: "15000") }
    var monthsAheadText by remember { mutableStateOf("6") }
    var priority by remember { mutableStateOf(GoalPriority.fromRaw(initial?.priority)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create PKR Savings Goal" else "Edit Savings Goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PakistanCategories.goalPresets.forEach { preset ->
                        FilterChip(
                            selected = title == preset,
                            onClick = { title = preset },
                            label = { Text(preset) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Goal Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it.filter(Char::isDigit).take(10) },
                        label = { Text("Target (PKR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = savedText,
                        onValueChange = { savedText = it.filter(Char::isDigit).take(10) },
                        label = { Text("Saved (PKR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = monthlyText,
                        onValueChange = { monthlyText = it.filter(Char::isDigit).take(9) },
                        label = { Text("Monthly Plan (PKR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    if (initial == null) {
                        OutlinedTextField(
                            value = monthsAheadText,
                            onValueChange = { monthsAheadText = it.filter(Char::isDigit).take(3) },
                            label = { Text("Target Months") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GoalPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.labelEn) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val target = (targetText.toLongOrNull() ?: 50_000L).coerceAtLeast(1L)
                val saved = (savedText.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                val monthly = (monthlyText.toLongOrNull() ?: 5_000L).coerceAtLeast(0L)
                val months = (monthsAheadText.toLongOrNull() ?: 6L).coerceIn(1L, 120L)
                val targetEpoch = initial?.targetDateEpochMs?.takeIf { it > 0L }
                    ?: PkrFormatter.startOfDayEpochMs(PkrFormatter.todayKarachi().plusMonths(months))
                onSave(
                    (initial ?: SavingsGoal()).copy(
                        title = title.ifBlank { "PKR Savings Goal" },
                        targetAmountPkr = target,
                        savedAmountPkr = saved,
                        monthlyContributionPkr = monthly,
                        targetDateEpochMs = targetEpoch,
                        priority = priority.name
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ContributeGoalDialog(
    goal: SavingsGoal,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    var amountText by remember { mutableStateOf(goal.monthlyContributionPkr.takeIf { it > 0 }?.toString() ?: "5000") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Contribute to ${goal.title}") },
        text = {
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter(Char::isDigit).take(10) },
                label = { Text("Contribution Amount (PKR)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = {
                val amt = (amountText.toLongOrNull() ?: 1000L).coerceAtLeast(1L)
                onConfirm(amt)
            }) { Text("Add PKR") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
