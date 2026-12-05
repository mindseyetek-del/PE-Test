package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.PkrFormatter
import com.example.model.AccountType
import com.example.model.AppLanguage
import com.example.model.FinancialAccount
import com.example.model.MoneyTransaction
import com.example.model.PakistanCategories
import com.example.model.PaymentMethod
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.UiStrings
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.DashboardBundle

private enum class TxFilterTab(val labelEn: String, val labelUr: String) {
    ALL("All", "تمام"),
    EXPENSE("Expenses", "اخراجات"),
    INCOME("Income", "آمدنی"),
    EXPECTED("Expected", "متوقع"),
    TRANSFER("Transfers", "منتقلی")
}

@Composable
fun TransactionsScreen(
    bundle: DashboardBundle,
    language: AppLanguage,
    strings: UiStrings,
    onAddTransactionClick: () -> Unit,
    onOpenReceiptScanner: () -> Unit,
    onSaveAccount: (FinancialAccount) -> Unit,
    onDeleteAccount: (String) -> Unit,
    onMarkIncomeReceived: (MoneyTransaction) -> Unit,
    onDeleteTransaction: (MoneyTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(TxFilterTab.ALL) }
    var pageLimit by remember { mutableIntStateOf(25) }
    var editingAccount by remember { mutableStateOf<FinancialAccount?>(null) }
    var showAddAccountDialog by remember { mutableStateOf(false) }

    val filteredTransactions = remember(bundle.transactions, searchQuery, selectedTab) {
        bundle.transactions.filter { tx ->
            val matchesTab = when (selectedTab) {
                TxFilterTab.ALL -> true
                TxFilterTab.EXPENSE -> TransactionType.fromRaw(tx.type) == TransactionType.EXPENSE
                TxFilterTab.INCOME -> TransactionType.fromRaw(tx.type) == TransactionType.INCOME &&
                    TransactionStatus.fromRaw(tx.status) != TransactionStatus.EXPECTED
                TxFilterTab.EXPECTED -> TransactionType.fromRaw(tx.type) == TransactionType.INCOME &&
                    (TransactionStatus.fromRaw(tx.status) == TransactionStatus.EXPECTED ||
                        TransactionStatus.fromRaw(tx.status) == TransactionStatus.OVERDUE)
                TxFilterTab.TRANSFER -> TransactionType.fromRaw(tx.type) == TransactionType.TRANSFER
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                tx.title.lowercase().contains(q) ||
                tx.category.lowercase().contains(q) ||
                tx.merchant.orEmpty().lowercase().contains(q) ||
                tx.notes.orEmpty().lowercase().contains(q)
            matchesTab && matchesQuery
        }
    }

    val pagedTransactions = remember(filteredTransactions, pageLimit) {
        filteredTransactions.take(pageLimit)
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
                Text(
                    text = if (language == AppLanguage.UR) "اکاؤنٹس اور لین دین" else "Wallets & PKR Ledger",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onOpenReceiptScanner,
                        modifier = Modifier.testTag("ledger_scan_button")
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (language == AppLanguage.UR) "رسید" else "Scan")
                    }
                    Button(
                        onClick = onAddTransactionClick,
                        modifier = Modifier.testTag("ledger_add_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (language == AppLanguage.UR) "نیا" else "Add")
                    }
                }
            }
        }

        // Accounts / Wallets strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                bundle.accounts.forEach { account ->
                    val type = AccountType.fromRaw(account.accountType)
                    Card(
                        modifier = Modifier
                            .width(164.dp)
                            .clickable { editingAccount = account },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = if (type.liquidCash) EmeraldPrimary else GoldAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (language == AppLanguage.UR) type.labelUr else type.labelEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = account.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = PkrFormatter.formatPkr(account.balancePkr),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = if (account.balancePkr < 0) CrimsonAlert else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Card(
                    modifier = Modifier
                        .width(132.dp)
                        .height(94.dp)
                        .clickable { showAddAccountDialog = true }
                        .testTag("add_account_card"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add Wallet")
                        Text(
                            text = if (language == AppLanguage.UR) "والٹ شامل کریں" else "Add Wallet",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        // Search bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(if (language == AppLanguage.UR) "تلاش کریں..." else "Search title, merchant, category...") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Filter chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TxFilterTab.entries.forEach { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(if (language == AppLanguage.UR) tab.labelUr else tab.labelEn) }
                    )
                }
            }
        }

        if (pagedTransactions.isEmpty()) {
            item {
                EmptyStateCard(
                    title = if (language == AppLanguage.UR) "کوئی اندراج نہیں ملا" else "No matching transactions",
                    subtitle = strings.emptyTransactions
                )
            }
        } else {
            items(pagedTransactions, key = { it.id }) { tx ->
                TransactionRowCard(
                    tx = tx,
                    language = language,
                    onMarkReceived = { onMarkIncomeReceived(tx) },
                    onDelete = { onDeleteTransaction(tx) }
                )
            }

            if (filteredTransactions.size > pagedTransactions.size) {
                item {
                    OutlinedButton(
                        onClick = { pageLimit += 25 },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Load More (${filteredTransactions.size - pagedTransactions.size} remaining)")
                    }
                }
            }
        }
    }

    if (showAddAccountDialog || editingAccount != null) {
        AccountEditorDialog(
            initial = editingAccount,
            onDismiss = {
                showAddAccountDialog = false
                editingAccount = null
            },
            onSave = { account ->
                onSaveAccount(account)
                showAddAccountDialog = false
                editingAccount = null
            },
            onDelete = if (editingAccount != null) {
                {
                    onDeleteAccount(editingAccount!!.id)
                    editingAccount = null
                }
            } else null
        )
    }
}

@Composable
private fun TransactionRowCard(
    tx: MoneyTransaction,
    language: AppLanguage,
    onMarkReceived: () -> Unit,
    onDelete: () -> Unit
) {
    val txType = TransactionType.fromRaw(tx.type)
    val txStatus = TransactionStatus.fromRaw(tx.status)
    val method = PaymentMethod.fromRaw(tx.paymentMethod)
    val amountColor = when {
        txStatus == TransactionStatus.EXPECTED || txStatus == TransactionStatus.OVERDUE -> GoldAccent
        txType == TransactionType.INCOME -> EmeraldPrimary
        txType == TransactionType.TRANSFER -> MaterialTheme.colorScheme.primary
        else -> CrimsonAlert
    }
    val prefix = when (txType) {
        TransactionType.INCOME -> "+"
        TransactionType.EXPENSE -> "-"
        TransactionType.TRANSFER -> "⇄ "
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tx.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${PakistanCategories.displayCategory(tx.category, language)} • ${if (language == AppLanguage.UR) method.labelUr else method.labelEn} • ${PkrFormatter.formatDate(tx.dateEpochMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "$prefix${PkrFormatter.formatPkr(tx.amountPkr)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        fontWeight = FontWeight.Bold,
                        color = amountColor
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (tx.creditCardRepayment) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "CC Repay",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete transaction",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (txType == TransactionType.INCOME &&
                (txStatus == TransactionStatus.EXPECTED || txStatus == TransactionStatus.OVERDUE)
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onMarkReceived,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (language == AppLanguage.UR) "وصول شدہ درج کریں" else "Mark Salary/Income Received")
                }
            }
        }
    }
}

@Composable
private fun AccountEditorDialog(
    initial: FinancialAccount?,
    onDismiss: () -> Unit,
    onSave: (FinancialAccount) -> Unit,
    onDelete: (() -> Unit)?
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var balanceText by remember { mutableStateOf(initial?.balancePkr?.toString() ?: "0") }
    var selectedType by remember { mutableStateOf(AccountType.fromRaw(initial?.accountType)) }
    var included by remember { mutableStateOf(initial?.includedInSafeToSpend ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add PKR Wallet / Account" else "Edit Wallet") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Account Name (e.g., HBL, JazzCash)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { ch -> balanceText = ch.filter { it.isDigit() || it == '-' }.take(11) },
                    label = { Text("Current Balance (PKR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AccountType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.labelEn) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Include in Safe-to-Spend", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = included, onCheckedChange = { included = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bal = balanceText.toLongOrNull() ?: 0L
                    onSave(
                        (initial ?: FinancialAccount()).copy(
                            name = name.ifBlank { selectedType.labelEn },
                            accountType = selectedType.name,
                            balancePkr = bal,
                            includedInSafeToSpend = included
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
