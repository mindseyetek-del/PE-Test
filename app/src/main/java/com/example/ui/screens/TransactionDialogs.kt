package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.ai.ExtractedReceiptDraft
import com.example.engine.FinancialEngine
import com.example.engine.PkrFormatter
import com.example.model.AppLanguage
import com.example.model.FinancialAccount
import com.example.model.MoneyTransaction
import com.example.model.PakistanCategories
import com.example.model.PaymentMethod
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import com.example.viewmodel.ReceiptScanState
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionBottomSheet(
    accounts: List<FinancialAccount>,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (MoneyTransaction) -> Unit
) {
    var txType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Groceries") }
    var selectedIncomeCategory by remember { mutableStateOf("Monthly Salary") }
    var selectedMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: "cash_default") }
    var targetAccountId by remember { mutableStateOf(accounts.getOrNull(1)?.id ?: accounts.firstOrNull()?.id ?: "bank_default") }
    var merchant by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var essential by remember { mutableStateOf(true) }
    var recurring by remember { mutableStateOf(false) }
    var expectedIncome by remember { mutableStateOf(false) }
    var creditCardRepayment by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (language == AppLanguage.UR) "نیا PKR اندراج" else "Record PKR Transaction",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TransactionType.entries.forEach { t ->
                    FilterChip(
                        selected = txType == t,
                        onClick = { txType = t },
                        label = { Text(if (language == AppLanguage.UR) t.labelUr else t.labelEn) },
                        modifier = Modifier.testTag("tx_type_${t.name.lowercase()}")
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter(Char::isDigit).take(10) },
                label = { Text("Amount (Rs. / PKR)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_amount_input")
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(if (txType == TransactionType.INCOME) "Income Source (e.g., Monthly Salary)" else "Title (e.g., Imtiaz Groceries)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_title_input")
            )

            if (txType == TransactionType.INCOME) {
                Text("Income Category", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PakistanCategories.incomeCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedIncomeCategory == cat.nameEn,
                            onClick = { selectedIncomeCategory = cat.nameEn },
                            label = { Text(if (language == AppLanguage.UR) cat.nameUr else cat.nameEn) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Expected / Future Income", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Not added to Available Cash until received",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = expectedIncome, onCheckedChange = { expectedIncome = it })
                }
            } else if (txType == TransactionType.EXPENSE) {
                Text("Expense Category", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PakistanCategories.expenseCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat.nameEn,
                            onClick = {
                                selectedCategory = cat.nameEn
                                essential = cat.defaultEssential
                            },
                            label = { Text(if (language == AppLanguage.UR) cat.nameUr else cat.nameEn) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Essential Expense", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = essential, onCheckedChange = { essential = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Credit Card Bill Repayment (Avoid double-count)", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = creditCardRepayment, onCheckedChange = { creditCardRepayment = it })
                }
            }

            Text("Account / Wallet", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                accounts.forEach { acc ->
                    FilterChip(
                        selected = selectedAccountId == acc.id,
                        onClick = { selectedAccountId = acc.id },
                        label = { Text("${acc.name} (${PkrFormatter.formatCompactPkr(acc.balancePkr)})") }
                    )
                }
            }

            if (txType == TransactionType.TRANSFER && accounts.size > 1) {
                Text("To Destination Account", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    accounts.filter { it.id != selectedAccountId }.forEach { acc ->
                        FilterChip(
                            selected = targetAccountId == acc.id,
                            onClick = { targetAccountId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }
            }

            Text("Payment Method", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PaymentMethod.entries.forEach { method ->
                    FilterChip(
                        selected = selectedMethod == method,
                        onClick = { selectedMethod = method },
                        label = { Text(if (language == AppLanguage.UR) method.labelUr else method.labelEn) }
                    )
                }
            }

            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                label = { Text("Merchant / Payee (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recurring Monthly", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = recurring, onCheckedChange = { recurring = it })
            }

            if (validationError != null) {
                Text(validationError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Button(
                onClick = {
                    val amount = amountText.toLongOrNull() ?: 0L
                    if (amount <= 0L) {
                        validationError = "Please enter an amount greater than Rs. 0."
                        return@Button
                    }
                    val catDef = PakistanCategories.findExpenseCategory(selectedCategory)
                    val categoryName = when (txType) {
                        TransactionType.INCOME -> selectedIncomeCategory
                        TransactionType.EXPENSE -> catDef.nameEn
                        TransactionType.TRANSFER -> "Self Transfer"
                    }
                    val groupName = when (txType) {
                        TransactionType.INCOME -> "INCOME"
                        TransactionType.EXPENSE -> catDef.group
                        TransactionType.TRANSFER -> "FINANCIAL"
                    }
                    val status = when {
                        txType == TransactionType.INCOME && expectedIncome -> TransactionStatus.EXPECTED.name
                        txType == TransactionType.INCOME -> TransactionStatus.RECEIVED.name
                        else -> TransactionStatus.CONFIRMED.name
                    }
                    onSave(
                        MoneyTransaction(
                            type = txType.name,
                            title = title.trim().ifBlank { categoryName },
                            amountPkr = amount,
                            categoryGroup = groupName,
                            category = categoryName,
                            paymentMethod = selectedMethod.name,
                            accountId = selectedAccountId,
                            toAccountId = if (txType == TransactionType.TRANSFER) targetAccountId else null,
                            merchant = merchant.trim().takeIf { it.isNotEmpty() },
                            notes = notes.trim().takeIf { it.isNotEmpty() },
                            dateEpochMs = System.currentTimeMillis(),
                            status = status,
                            essential = essential,
                            recurring = recurring,
                            creditCardRepayment = creditCardRepayment
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("tx_save_button")
            ) {
                Text("Save PKR Entry")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptScannerBottomSheet(
    scanState: ReceiptScanState,
    accounts: List<FinancialAccount>,
    language: AppLanguage,
    parseDateMs: (String) -> Long,
    onScanBitmap: (android.graphics.Bitmap) -> Unit,
    onConfirmSave: (MoneyTransaction) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }

    fun decodeAndScan(uri: Uri) {
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bmp = BitmapFactory.decodeStream(stream)
                if (bmp != null) {
                    onScanBitmap(bmp)
                } else {
                    permissionMessage = "Unable to decode selected receipt image."
                }
            }
        } catch (e: Exception) {
            permissionMessage = e.localizedMessage ?: "Failed to read image."
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) decodeAndScan(uri)
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraUri
        if (success && uri != null) decodeAndScan(uri)
    }

    fun launchCamera() {
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val file = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        cameraUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionMessage = null
            launchCamera()
        } else {
            permissionMessage = "Camera permission is optional — you can also upload a receipt photo from your gallery without permission."
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (language == AppLanguage.UR) "اے آئی رسید اسکینر" else "AI Receipt Scanner (PKR)",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Supports Imtiaz, Metro, Al-Fatah, restaurants, pharmacies, LESCO/SNGPL bills & local receipts. Review and edit before saving.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) launchCamera() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("scanner_camera_button")
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Camera")
                }

                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("scanner_gallery_button")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Upload Photo")
                }
            }

            if (permissionMessage != null) {
                Text(permissionMessage!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            when (scanState) {
                ReceiptScanState.Idle -> Unit
                ReceiptScanState.Scanning -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Extracting merchant, PKR total & items with Gemini AI...")
                    }
                }
                is ReceiptScanState.Error -> {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Text(
                            text = scanState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                is ReceiptScanState.DraftReady -> {
                    ReceiptDraftEditor(
                        draft = scanState.draft,
                        duplicateWarning = scanState.duplicateWarning,
                        accounts = accounts,
                        parseDateMs = parseDateMs,
                        onConfirmSave = onConfirmSave
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ReceiptDraftEditor(
    draft: ExtractedReceiptDraft,
    duplicateWarning: MoneyTransaction?,
    accounts: List<FinancialAccount>,
    parseDateMs: (String) -> Long,
    onConfirmSave: (MoneyTransaction) -> Unit
) {
    var merchant by remember(draft) { mutableStateOf(draft.merchantName) }
    var amountText by remember(draft) { mutableStateOf(draft.totalAmountPkr.toString()) }
    var dateText by remember(draft) { mutableStateOf(draft.dateDdMmYyyy.ifBlank { PkrFormatter.formatDate(System.currentTimeMillis()) }) }
    var category by remember(draft) { mutableStateOf(draft.suggestedCategory) }
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: "cash_default") }

    if (duplicateWarning != null) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            shape = RoundedCornerShape(14.dp)
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Possible duplicate receipt detected: '${duplicateWarning.title}' (${PkrFormatter.formatPkr(duplicateWarning.amountPkr)}) on ${PkrFormatter.formatDate(duplicateWarning.dateEpochMs)}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }

    OutlinedTextField(
        value = merchant,
        onValueChange = { merchant = it },
        label = { Text("Merchant Name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it.filter(Char::isDigit).take(10) },
            label = { Text("Total (PKR)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = dateText,
            onValueChange = { dateText = it },
            label = { Text("Date (DD-MM-YYYY)") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
    }

    if (draft.taxAmountPkr > 0L || draft.discountAmountPkr > 0L) {
        Text(
            text = "Detected Tax: ${PkrFormatter.formatPkr(draft.taxAmountPkr)} | Discount: ${PkrFormatter.formatPkr(draft.discountAmountPkr)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    if (draft.items.isNotEmpty()) {
        Text(
            text = "Items: ${draft.items.take(6).joinToString(", ")}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PakistanCategories.expenseCategories.take(15).forEach { cat ->
            FilterChip(
                selected = category == cat.nameEn,
                onClick = { category = cat.nameEn },
                label = { Text(cat.nameEn) }
            )
        }
    }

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

    Button(
        onClick = {
            val amount = (amountText.toLongOrNull() ?: 1L).coerceAtLeast(1L)
            val dateMs = parseDateMs(dateText)
            val catDef = PakistanCategories.findExpenseCategory(category)
            val sig = FinancialEngine.computeReceiptSignature(merchant, amount, dateMs)
            onConfirmSave(
                MoneyTransaction(
                    type = TransactionType.EXPENSE.name,
                    title = merchant.ifBlank { catDef.nameEn },
                    amountPkr = amount,
                    categoryGroup = catDef.group,
                    category = catDef.nameEn,
                    paymentMethod = PaymentMethod.CASH.name,
                    accountId = selectedAccountId,
                    merchant = merchant.trim().takeIf { it.isNotEmpty() },
                    notes = draft.items.takeIf { it.isNotEmpty() }?.joinToString(", ")?.take(280),
                    dateEpochMs = dateMs,
                    status = TransactionStatus.CONFIRMED.name,
                    essential = draft.essential,
                    recurring = false,
                    creditCardRepayment = false,
                    receiptSignature = sig
                )
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("confirm_scanned_receipt_button")
    ) {
        Text("Confirm & Save Receipt Transaction")
    }
}
