package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.engine.FinancialWarningLevel
import com.example.engine.PkrFormatter
import com.example.engine.ReportExporter
import com.example.engine.SmartInsightItem
import com.example.model.AppLanguage
import com.example.model.EmploymentType
import com.example.model.HouseholdStatus
import com.example.model.IncomeFrequency
import com.example.model.PlanTier
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.viewmodel.DashboardBundle

@Composable
fun ProfileScreen(
    bundle: DashboardBundle,
    language: AppLanguage,
    isDarkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onUpdateProfileFields: (Map<String, Any>, String?) -> Unit,
    onSelectPlanTier: (PlanTier) -> Unit,
    onOpenHousehold: () -> Unit,
    onOpenReports: () -> Unit,
    onDeleteAccountAndData: () -> Unit,
    onSignOut: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val profile = bundle.profile

    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "") }
    var phone by remember(profile?.phoneNumber) { mutableStateOf(profile?.phoneNumber ?: "") }
    var salaryDayText by remember(profile?.salaryDay) { mutableStateOf((profile?.salaryDay ?: 1L).toString()) }
    var householdSizeText by remember(profile?.householdSize) { mutableStateOf((profile?.householdSize ?: 1L).toString()) }
    var emergencyBufferText by remember(profile?.emergencyBufferPkr) { mutableStateOf((profile?.emergencyBufferPkr ?: 20_000L).toString()) }
    var employment by remember(profile?.employmentType) { mutableStateOf(EmploymentType.fromRaw(profile?.employmentType)) }
    var householdStatus by remember(profile?.householdStatus) { mutableStateOf(HouseholdStatus.fromRaw(profile?.householdStatus)) }
    var incomeFrequency by remember(profile?.incomeFrequency) { mutableStateOf(IncomeFrequency.fromRaw(profile?.incomeFrequency)) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val activeTier = PlanTier.fromRaw(profile?.planTier)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Identity Header
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = EmeraldPrimary.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = "User profile",
                            tint = EmeraldPrimary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile?.displayName ?: "SpendWise User",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = profile?.email ?: "Google Signed-In • PKR",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = EmeraldPrimary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = activeTier.labelEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Language & Theme Settings
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (language == AppLanguage.UR) "زبان اور ظاہری شکل" else "Language & Appearance",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = language == lang,
                                onClick = { onSelectLanguage(lang) },
                                label = { Text(lang.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Dark Theme", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = isDarkTheme,
                            onCheckedChange = onToggleTheme,
                            modifier = Modifier.testTag("theme_toggle_switch")
                        )
                    }
                }
            }
        }

        // Editable Profile & Safe-to-Spend Parameters
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Pakistan Financial Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone Number (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = salaryDayText,
                            onValueChange = { salaryDayText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Salary Day (1-31)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = householdSizeText,
                            onValueChange = { householdSizeText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Household Size") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = emergencyBufferText,
                        onValueChange = { emergencyBufferText = it.filter(Char::isDigit).take(9) },
                        label = { Text("Emergency Buffer (Rs. / PKR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HouseholdStatus.entries.forEach { st ->
                            FilterChip(selected = householdStatus == st, onClick = { householdStatus = st }, label = { Text(st.labelEn) })
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EmploymentType.entries.forEach { emp ->
                            FilterChip(selected = employment == emp, onClick = { employment = emp }, label = { Text(emp.labelEn) })
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IncomeFrequency.entries.forEach { freq ->
                            FilterChip(selected = incomeFrequency == freq, onClick = { incomeFrequency = freq }, label = { Text(freq.labelEn) })
                        }
                    }

                    Button(
                        onClick = {
                            val fields = mutableMapOf<String, Any>(
                                "displayName" to displayName.trim().ifBlank { "SpendWise User" },
                                "salaryDay" to (salaryDayText.toLongOrNull() ?: 1L).coerceIn(1L, 31L),
                                "householdSize" to (householdSizeText.toLongOrNull() ?: 1L).coerceIn(1L, 30L),
                                "emergencyBufferPkr" to (emergencyBufferText.toLongOrNull() ?: 20_000L).coerceAtLeast(0L),
                                "householdStatus" to householdStatus.name,
                                "employmentType" to employment.name,
                                "incomeFrequency" to incomeFrequency.name
                            )
                            if (phone.isNotBlank()) fields["phoneNumber"] = phone.trim()
                            onUpdateProfileFields(fields, "Financial profile updated.")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_profile_button")
                    ) {
                        Text("Save Profile Changes")
                    }
                }
            }
        }

        // Notification Preferences
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Notification Preferences", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    PreferenceSwitchRow(
                        label = "Smart Financial Insights",
                        checked = profile?.notificationsEnabled ?: true,
                        onCheckedChange = { onUpdateProfileFields(mapOf("notificationsEnabled" to it), null) }
                    )
                    PreferenceSwitchRow(
                        label = "Bill Due Reminders (LESCO, SNGPL, Rent)",
                        checked = profile?.billRemindersEnabled ?: true,
                        onCheckedChange = { onUpdateProfileFields(mapOf("billRemindersEnabled" to it), null) }
                    )
                    PreferenceSwitchRow(
                        label = "Budget Threshold Alerts (50% - 100%)",
                        checked = profile?.budgetAlertsEnabled ?: true,
                        onCheckedChange = { onUpdateProfileFields(mapOf("budgetAlertsEnabled" to it), null) }
                    )
                }
            }
        }

        // Freemium Plans (PKR)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SpendWise Pakistan Plans", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Annual billing offers 20% savings. Core ledger, Safe-to-Spend & bills remain free.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PlanTier.entries.forEach { tier ->
                        val selected = activeTier == tier
                        Surface(
                            onClick = { onSelectPlanTier(tier) },
                            color = if (selected) EmeraldPrimary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tier.labelEn, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    val perk = when (tier) {
                                        PlanTier.FREE -> "Core PKR tracking, Safe-to-Spend, budgets & bills"
                                        PlanTier.PREMIUM -> "Unlimited receipt scans, AI insights & PDF exports"
                                        PlanTier.FAMILY -> "Multi-member shared household + role controls"
                                    }
                                    Text(perk, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = if (tier.monthlyPricePkr == 0L) "Free" else "${PkrFormatter.formatPkr(tier.monthlyPricePkr)}/mo",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) EmeraldPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Security, Household, Export & Account Controls
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = EmeraldPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Privacy, Data & Account", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "SpendWise Pakistan never requests bank passwords, PINs, CVVs, or OTPs. Your PKR records are encrypted and private.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onOpenHousehold, modifier = Modifier.weight(1f)) {
                            Text("Household")
                        }
                        OutlinedButton(onClick = onOpenReports, modifier = Modifier.weight(1f)) {
                            Text("Reports")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            try {
                                val uri = ReportExporter.exportCsv(context, bundle.transactions)
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/csv"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "Export PKR Backup CSV"))
                            } catch (e: Exception) {
                                onNotify(e.localizedMessage ?: "Export failed.")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download All Transactions (CSV)")
                    }
                    HorizontalDivider()
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                    Button(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("delete_account_data_button")
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete Account & PKR Data")
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete All SpendWise Data?") },
            text = {
                Text("This permanently deletes your PKR wallets, transactions, budgets, bills, goals, and AI messages from SpendWise Pakistan and signs you out.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccountAndData()
                    }
                ) { Text("Delete Permanently") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PreferenceSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartNotificationsBottomSheet(
    insights: List<SmartInsightItem>,
    language: AppLanguage,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Notifications, contentDescription = null, tint = EmeraldPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (language == AppLanguage.UR) "ذہین الرٹس اور مشورے" else "Smart Alerts & Savings Insights",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            if (insights.isEmpty()) {
                Text(
                    text = if (language == AppLanguage.UR) "ابھی کوئی نیا الرٹ موجود نہیں ہے۔" else "No active warnings. Your Safe-to-Spend and upcoming PKR bills look clear.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                insights.forEach { item ->
                    val color = when (item.severity) {
                        FinancialWarningLevel.CRITICAL -> CrimsonAlert
                        FinancialWarningLevel.CAUTION -> GoldAccent
                        else -> EmeraldPrimary
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (language == AppLanguage.UR) item.titleUr else item.titleEn,
                                style = MaterialTheme.typography.titleSmall,
                                color = color,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (language == AppLanguage.UR) item.detailUr else item.detailEn,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
