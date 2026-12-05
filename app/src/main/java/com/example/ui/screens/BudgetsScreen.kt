package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.example.engine.BudgetProgress
import com.example.engine.PkrFormatter
import com.example.model.AppLanguage
import com.example.model.Budget
import com.example.model.BudgetPeriod
import com.example.model.PakistanCategories
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.UiStrings
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.DashboardBundle
import kotlin.math.roundToInt

@Composable
fun BudgetsScreen(
    bundle: DashboardBundle,
    language: AppLanguage,
    strings: UiStrings,
    onSaveBudget: (Budget) -> Unit,
    onDeleteBudget: (String) -> Unit,
    onOpenBills: () -> Unit,
    onOpenGoals: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showBudgetDialog by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<Budget?>(null) }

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
                Text(
                    text = strings.budgetProgress,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = { showBudgetDialog = true },
                    modifier = Modifier.testTag("add_budget_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (language == AppLanguage.UR) "نیا بجٹ" else "New Budget")
                }
            }
        }

        // Quick navigation strip to Bills & Savings Goals
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onOpenBills,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("${strings.upcomingBills} (${bundle.summary.upcomingBills.size})")
                }
                OutlinedButton(
                    onClick = onOpenGoals,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("${strings.savingsGoals} (${bundle.goals.size})")
                }
            }
        }

        if (bundle.summary.budgetProgressList.isEmpty()) {
            item {
                EmptyStateCard(
                    title = if (language == AppLanguage.UR) "کوئی بجٹ موجود نہیں" else "No PKR Budgets Yet",
                    subtitle = strings.emptyBudgets
                )
            }
        } else {
            items(bundle.summary.budgetProgressList, key = { it.budget.id }) { bp ->
                BudgetCard(
                    bp = bp,
                    language = language,
                    onClick = { editingBudget = bp.budget },
                    onDelete = { onDeleteBudget(bp.budget.id) }
                )
            }
        }
    }

    if (showBudgetDialog || editingBudget != null) {
        BudgetEditorDialog(
            initial = editingBudget,
            language = language,
            onDismiss = {
                showBudgetDialog = false
                editingBudget = null
            },
            onSave = { budget ->
                onSaveBudget(budget)
                showBudgetDialog = false
                editingBudget = null
            }
        )
    }
}

@Composable
private fun BudgetCard(
    bp: BudgetProgress,
    language: AppLanguage,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val barColor = when {
        bp.isOverBudget -> CrimsonAlert
        bp.utilizationPct >= bp.budget.alertThresholdPct.toInt() -> GoldAccent
        else -> EmeraldPrimary
    }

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bp.budget.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${PakistanCategories.displayCategory(bp.budget.category, language)} • ${BudgetPeriod.fromRaw(bp.budget.period).labelEn} • Alert at ${bp.budget.alertThresholdPct}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Delete budget",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { (bp.utilizationPct / 100f).coerceIn(0f, 1f) },
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Spent: ${PkrFormatter.formatPkr(bp.spentPkr)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                )
                Text(
                    text = if (bp.remainingPkr >= 0L) {
                        "Left: ${PkrFormatter.formatPkr(bp.remainingPkr)}"
                    } else {
                        "Over: ${PkrFormatter.formatPkr(-bp.remainingPkr)}"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = barColor,
                    fontWeight = FontWeight.Bold
                )
            }

            if (bp.triggeredMilestones.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    bp.triggeredMilestones.forEach { m ->
                        Surface(
                            color = barColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "$m% reached",
                                style = MaterialTheme.typography.labelSmall,
                                color = barColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetEditorDialog(
    initial: Budget?,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (Budget) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Groceries") }
    var limitText by remember { mutableStateOf(initial?.limitPkr?.toString() ?: "30000") }
    var period by remember { mutableStateOf(BudgetPeriod.fromRaw(initial?.period)) }
    var alertThreshold by remember { mutableFloatStateOf((initial?.alertThresholdPct ?: 75L).toFloat()) }
    var carryForward by remember { mutableStateOf(initial?.carryForward ?: false) }

    val categories = listOf("ALL") + PakistanCategories.expenseCategories.map { it.nameEn }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create PKR Budget" else "Edit PKR Budget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Budget Name (e.g., Monthly Groceries)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it.filter(Char::isDigit).take(10) },
                    label = { Text("Limit Amount (PKR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BudgetPeriod.entries.forEach { p ->
                        FilterChip(
                            selected = period == p,
                            onClick = { period = p },
                            label = { Text(if (language == AppLanguage.UR) p.labelUr else p.labelEn) }
                        )
                    }
                }
                Text("Category", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.take(18).forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(if (cat == "ALL") "All Expenses" else cat) }
                        )
                    }
                }
                Text("Alert Threshold: ${alertThreshold.roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = alertThreshold,
                    onValueChange = { alertThreshold = it },
                    valueRange = 25f..100f
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Carry-Forward Unused", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = carryForward, onCheckedChange = { carryForward = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val limit = (limitText.toLongOrNull() ?: 10_000L).coerceAtLeast(1L)
                    onSave(
                        (initial ?: Budget()).copy(
                            name = name.ifBlank { if (category == "ALL") "Monthly Budget" else "$category Budget" },
                            category = category,
                            period = period.name,
                            limitPkr = limit,
                            alertThresholdPct = alertThreshold.roundToInt().toLong(),
                            carryForward = carryForward
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
