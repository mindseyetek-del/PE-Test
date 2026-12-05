package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.engine.FinancialEngine
import com.example.engine.PkrFormatter
import com.example.engine.ReportExporter
import com.example.model.AppLanguage
import com.example.model.Household
import com.example.model.HouseholdRole
import com.example.model.PakistanCategories
import com.example.model.SharedHouseholdItem
import com.example.model.SharedItemType
import com.example.ui.components.CategoryBreakdownChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.UiStrings
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.DashboardBundle

@Composable
fun HouseholdScreen(
    bundle: DashboardBundle,
    currentUserId: String,
    language: AppLanguage,
    onBack: () -> Unit,
    onCreateHousehold: (String) -> Unit,
    onJoinHousehold: (String) -> Unit,
    onAddSharedItem: (Household, SharedHouseholdItem) -> Unit,
    onToggleSharedItemPaid: (String, String, Boolean) -> Unit,
    onUpdateMemberRole: (Household, String, HouseholdRole) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val activeHousehold = bundle.households.firstOrNull { it.id == bundle.profile?.activeHouseholdId }
        ?: bundle.households.firstOrNull()

    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var showAddSharedDialog by remember { mutableStateOf(false) }

    val myRole = activeHousehold?.memberRoles?.get(currentUserId)?.let { HouseholdRole.fromRaw(it) }
    val canEditShared = myRole == HouseholdRole.OWNER || myRole == HouseholdRole.ADMIN || myRole == HouseholdRole.MEMBER
    val canManageRoles = myRole == HouseholdRole.OWNER || myRole == HouseholdRole.ADMIN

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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("household_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = if (language == AppLanguage.UR) "خاندانی اور گھریلو اشتراک" else "Family & Household",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Privacy consent notice
        item {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Privacy First: Personal PKR wallets and transactions remain strictly private. Only items you add here are shared with household members.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        if (activeHousehold == null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.Groups, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(34.dp))
                        Text(
                            text = "Manage Household Expenses Together",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Share monthly groceries, LESCO/SNGPL utility bills, rent, and family savings goals with transparent role controls (Owner, Admin, Member, Viewer).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { showCreateDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("create_household_button")
                            ) {
                                Text("Create Household")
                            }
                            OutlinedButton(
                                onClick = { showJoinDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("join_household_button")
                            ) {
                                Text("Join via Code")
                            }
                        }
                    }
                }
            }
        } else {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(activeHousehold.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Invite Code: ${activeHousehold.inviteCode} • Your Role: ${myRole?.labelEn ?: "Member"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            IconButton(
                                onClick = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Join my '${activeHousehold.name}' household on SpendWise Pakistan using invite code: ${activeHousehold.inviteCode}"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Household Invite Code"))
                                }
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = "Share invite code")
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(10.dp))

                        Text("Members (${activeHousehold.memberUids.size})", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        activeHousehold.memberUids.forEach { memberUid ->
                            val memberName = activeHousehold.memberNames[memberUid] ?: "Member"
                            val role = HouseholdRole.fromRaw(activeHousehold.memberRoles[memberUid])
                            var roleMenuExpanded by remember { mutableStateOf(false) }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (memberUid == currentUserId) "$memberName (You)" else memberName,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (canManageRoles && memberUid != activeHousehold.ownerId) {
                                    TextButton(onClick = { roleMenuExpanded = true }) {
                                        Text(role.labelEn)
                                    }
                                    DropdownMenu(
                                        expanded = roleMenuExpanded,
                                        onDismissRequest = { roleMenuExpanded = false }
                                    ) {
                                        listOf(HouseholdRole.ADMIN, HouseholdRole.MEMBER, HouseholdRole.VIEWER).forEach { r ->
                                            DropdownMenuItem(
                                                text = { Text(r.labelEn) },
                                                onClick = {
                                                    roleMenuExpanded = false
                                                    onUpdateMemberRole(activeHousehold, memberUid, r)
                                                }
                                            )
                                        }
                                    }
                                } else {
                                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(999.dp)) {
                                        Text(
                                            text = role.labelEn,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Shared Bills, Budgets & Goals", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (canEditShared) {
                        Button(onClick = { showAddSharedDialog = true }) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Shared")
                        }
                    }
                }
            }

            if (bundle.sharedItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No shared items yet",
                        subtitle = "Add a shared grocery budget, LESCO bill, or family savings goal above."
                    )
                }
            } else {
                items(bundle.sharedItems, key = { it.id }) { item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Checkbox(
                                    checked = item.paid,
                                    enabled = canEditShared,
                                    onCheckedChange = { checked ->
                                        onToggleSharedItemPaid(activeHousehold.id, item.id, checked)
                                    }
                                )
                                Column {
                                    Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "${SharedItemType.fromRaw(item.itemType).labelEn} • ${item.category} • By ${item.createdByName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = PkrFormatter.formatPkr(item.amountPkr),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = if (item.paid) EmeraldPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        SingleTextPromptDialog(
            title = "Create Family Household",
            label = "Household Name (e.g., Khan Family)",
            confirmLabel = "Create",
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                onCreateHousehold(name)
                showCreateDialog = false
            }
        )
    }

    if (showJoinDialog) {
        SingleTextPromptDialog(
            title = "Join Household via Invite Code",
            label = "Invite Code (e.g., PK4A9F2C)",
            confirmLabel = "Join",
            onDismiss = { showJoinDialog = false },
            onConfirm = { code ->
                onJoinHousehold(code)
                showJoinDialog = false
            }
        )
    }

    if (showAddSharedDialog && activeHousehold != null) {
        AddSharedItemDialog(
            onDismiss = { showAddSharedDialog = false },
            onSave = { shared ->
                onAddSharedItem(activeHousehold, shared)
                showAddSharedDialog = false
            }
        )
    }
}

@Composable
fun ReportsScreen(
    bundle: DashboardBundle,
    language: AppLanguage,
    strings: UiStrings,
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val summary = bundle.summary
    val recurringExpenses = remember(bundle.transactions) {
        bundle.transactions.filter { it.recurring && FinancialEngine.isCountableExpense(it) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("reports_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = strings.reportsExport,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Export Actions
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        try {
                            val uri = ReportExporter.exportCsv(context, bundle.transactions)
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(share, "Export PKR CSV Report"))
                        } catch (e: Exception) {
                            onNotify(e.localizedMessage ?: "CSV export failed.")
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_csv_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export CSV")
                }
                OutlinedButton(
                    onClick = {
                        try {
                            val uri = ReportExporter.exportPdf(
                                context = context,
                                profile = bundle.profile,
                                summary = summary,
                                transactions = bundle.transactions,
                                bills = bundle.bills,
                                goals = bundle.goals
                            )
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(share, "Export PKR PDF Report"))
                        } catch (e: Exception) {
                            onNotify(e.localizedMessage ?: "PDF export failed.")
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_pdf_button")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export PDF")
                }
            }
        }

        // Income vs Expense Bar Chart
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Income vs Expenses (${bundle.dateFilter.labelEn})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(12.dp))
                    val maxVal = maxOf(summary.periodIncomePkr, summary.periodExpensesPkr, 1L).toFloat()
                    Canvas(modifier = Modifier.fillMaxWidth().height(90.dp)) {
                        val incomeW = (summary.periodIncomePkr / maxVal) * (size.width * 0.85f)
                        val expenseW = (summary.periodExpensesPkr / maxVal) * (size.width * 0.85f)
                        drawRoundRect(
                            color = EmeraldPrimary,
                            topLeft = Offset(0f, 8.dp.toPx()),
                            size = Size(incomeW.coerceAtLeast(8f), 26.dp.toPx()),
                            cornerRadius = CornerRadius(12f, 12f)
                        )
                        drawRoundRect(
                            color = CrimsonAlert,
                            topLeft = Offset(0f, 48.dp.toPx()),
                            size = Size(expenseW.coerceAtLeast(8f), 26.dp.toPx()),
                            cornerRadius = CornerRadius(12f, 12f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Income: ${PkrFormatter.formatPkr(summary.periodIncomePkr)}", style = MaterialTheme.typography.labelMedium, color = EmeraldPrimary)
                        Text("Expenses: ${PkrFormatter.formatPkr(summary.periodExpensesPkr)}", style = MaterialTheme.typography.labelMedium, color = CrimsonAlert)
                    }
                }
            }
        }

        item {
            Text(strings.spendingBreakdown, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            CategoryBreakdownChart(categoryTotals = summary.categoryTotalsPkr, language = language)
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Recurring Monthly Expenses (${recurringExpenses.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (recurringExpenses.isEmpty()) {
                        Text("No recurring expenses flagged yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        recurringExpenses.take(6).forEach { tx ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${tx.title} (${tx.category})", style = MaterialTheme.typography.bodySmall)
                                Text(PkrFormatter.formatPkr(tx.amountPkr), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SingleTextPromptDialog(
    title: String,
    label: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(enabled = value.isNotBlank(), onClick = { onConfirm(value.trim()) }) {
                Text(confirmLabel)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddSharedItemDialog(
    onDismiss: () -> Unit,
    onSave: (SharedHouseholdItem) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Groceries") }
    var itemType by remember { mutableStateOf(SharedItemType.EXPENSE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Shared Household Item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SharedItemType.entries.forEach { t ->
                        FilterChip(selected = itemType == t, onClick = { itemType = t }, label = { Text(t.labelEn) })
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (e.g., Monthly Ration, LESCO Bill)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit).take(10) },
                    label = { Text("Amount (PKR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PakistanCategories.expenseCategories.take(10).forEach { cat ->
                        FilterChip(selected = category == cat.nameEn, onClick = { category = cat.nameEn }, label = { Text(cat.nameEn) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = (amountText.toLongOrNull() ?: 1000L).coerceAtLeast(1L)
                onSave(
                    SharedHouseholdItem(
                        itemType = itemType.name,
                        title = title.ifBlank { category },
                        category = category,
                        amountPkr = amt
                    )
                )
            }) { Text("Share") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
