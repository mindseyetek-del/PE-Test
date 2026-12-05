package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.auth.GoogleSignInButton
import com.example.model.AppLanguage
import com.example.model.EmploymentType
import com.example.model.HouseholdStatus
import com.example.model.IncomeFrequency
import com.example.model.UserProfile
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.MidnightNavy

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(MidnightNavy, DeepNavy, MaterialTheme.colorScheme.background)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Surface(
                    color = EmeraldBright.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "PKR Money Intelligence • Pakistan",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldBright,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "SpendWise Pakistan",
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Understand Your Money. Control Your Spending. Build Your Future.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.8f)
                )

                Spacer(modifier = Modifier.height(18.dp))
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(R.drawable.img_pak_fintech_hero_1796386232754)
                        .crossfade(true)
                        .build(),
                    contentDescription = "SpendWise Pakistan financial skyline illustration",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(22.dp))
                )

                Spacer(modifier = Modifier.height(20.dp))
                FeatureHighlightRow(
                    icon = Icons.Filled.Shield,
                    title = "Safe-to-Spend & Payday Predictor",
                    subtitle = "Know what you can safely spend today after LESCO, SNGPL, rent & school fees."
                )
                FeatureHighlightRow(
                    icon = Icons.Filled.AutoAwesome,
                    title = "English, اردو & Roman Urdu AI",
                    subtitle = "Ask real questions about your PKR finances & scan Pakistani store receipts."
                )
                FeatureHighlightRow(
                    icon = Icons.Filled.Groups,
                    title = "Family Household & Privacy Controls",
                    subtitle = "Share household expenses with role permissions while keeping personal wallets private."
                )
                FeatureHighlightRow(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    title = "PKR-Exclusive & Zero-Trust Secured",
                    subtitle = "Never asks for bank passwords, PINs, CVVs, or OTPs."
                )
            }

            Column(modifier = Modifier.padding(top = 18.dp)) {
                if (!errorMessage.isNullOrBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                GoogleSignInButton(
                    label = "Sign in with Google",
                    onAuthSuccess = {
                        errorMessage = null
                        onAuthSuccess()
                    },
                    onAuthError = { msg -> errorMessage = msg }
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Encrypted cloud sync • Asia/Karachi • PKR",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureHighlightRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            color = EmeraldBright.copy(alpha = 0.16f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = EmeraldBright,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    profile: UserProfile,
    onComplete: (fields: Map<String, Any>, initialCashPkr: Long?, initialBankPkr: Long?) -> Unit,
    onSkip: () -> Unit
) {
    var language by remember { mutableStateOf(AppLanguage.fromRaw(profile.preferredLanguage)) }
    var employment by remember { mutableStateOf(EmploymentType.fromRaw(profile.employmentType)) }
    var householdStatus by remember { mutableStateOf(HouseholdStatus.fromRaw(profile.householdStatus)) }
    var incomeFreq by remember { mutableStateOf(IncomeFrequency.fromRaw(profile.incomeFrequency)) }
    var salaryDayText by remember { mutableStateOf(profile.salaryDay.toString()) }
    var householdSizeText by remember { mutableStateOf(profile.householdSize.toString()) }
    var emergencyBufferText by remember { mutableStateOf(profile.emergencyBufferPkr.toString()) }
    var initialCashText by remember { mutableStateOf("") }
    var initialBankText by remember { mutableStateOf("") }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (language == AppLanguage.UR) "خوش آمدید!" else "Assalam-o-Alaikum!",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (language == AppLanguage.UR) "اپنا PKR مالی پروفائل سیٹ کریں" else "Set up your PKR financial profile (optional)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text(if (language == AppLanguage.UR) "بعد میں" else "Skip")
                }
            }

            Text(
                text = "Interface Language / زبان",
                style = MaterialTheme.typography.titleSmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = language == lang,
                        onClick = { language = lang },
                        label = { Text(lang.label) }
                    )
                }
            }

            Text(
                text = if (language == AppLanguage.UR) "گھرانے کی نوعیت" else "Household Status",
                style = MaterialTheme.typography.titleSmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HouseholdStatus.entries.take(2).forEach { status ->
                    FilterChip(
                        selected = householdStatus == status,
                        onClick = { householdStatus = status },
                        label = { Text(if (language == AppLanguage.UR) status.labelUr else status.labelEn) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HouseholdStatus.entries.drop(2).forEach { status ->
                    FilterChip(
                        selected = householdStatus == status,
                        onClick = { householdStatus = status },
                        label = { Text(if (language == AppLanguage.UR) status.labelUr else status.labelEn) }
                    )
                }
            }

            Text(
                text = if (language == AppLanguage.UR) "روزگار کی قسم" else "Employment Type",
                style = MaterialTheme.typography.titleSmall
            )
            EmploymentType.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { emp ->
                        FilterChip(
                            selected = employment == emp,
                            onClick = { employment = emp },
                            label = { Text(if (language == AppLanguage.UR) emp.labelUr else emp.labelEn) }
                        )
                    }
                }
            }

            Text(
                text = if (language == AppLanguage.UR) "آمدنی کا شیڈول" else "Income Frequency",
                style = MaterialTheme.typography.titleSmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IncomeFrequency.entries.take(2).forEach { freq ->
                    FilterChip(
                        selected = incomeFreq == freq,
                        onClick = { incomeFreq = freq },
                        label = { Text(if (language == AppLanguage.UR) freq.labelUr else freq.labelEn) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IncomeFrequency.entries.drop(2).forEach { freq ->
                    FilterChip(
                        selected = incomeFreq == freq,
                        onClick = { incomeFreq = freq },
                        label = { Text(if (language == AppLanguage.UR) freq.labelUr else freq.labelEn) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = salaryDayText,
                    onValueChange = { salaryDayText = it.filter(Char::isDigit).take(2) },
                    label = { Text(if (language == AppLanguage.UR) "تنخواہ کی تاریخ (1-31)" else "Salary Day (1-31)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = householdSizeText,
                    onValueChange = { householdSizeText = it.filter(Char::isDigit).take(2) },
                    label = { Text(if (language == AppLanguage.UR) "افراد خانہ" else "Household Size") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = emergencyBufferText,
                onValueChange = { emergencyBufferText = it.filter(Char::isDigit).take(9) },
                label = { Text(if (language == AppLanguage.UR) "ہنگامی بفر (PKR)" else "Emergency Buffer (Rs.)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = initialCashText,
                    onValueChange = { initialCashText = it.filter(Char::isDigit).take(9) },
                    label = { Text(if (language == AppLanguage.UR) "موجودہ نقد (Rs.)" else "Cash Wallet (Rs.)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = initialBankText,
                    onValueChange = { initialBankText = it.filter(Char::isDigit).take(9) },
                    label = { Text(if (language == AppLanguage.UR) "بینک بیلنس (Rs.)" else "Bank Balance (Rs.)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    val fields = mapOf<String, Any>(
                        "preferredLanguage" to language.name,
                        "householdStatus" to householdStatus.name,
                        "employmentType" to employment.name,
                        "incomeFrequency" to incomeFreq.name,
                        "salaryDay" to (salaryDayText.toLongOrNull() ?: 1L).coerceIn(1L, 31L),
                        "householdSize" to (householdSizeText.toLongOrNull() ?: 1L).coerceIn(1L, 30L),
                        "emergencyBufferPkr" to (emergencyBufferText.toLongOrNull() ?: 20_000L).coerceAtLeast(0L)
                    )
                    onComplete(
                        fields,
                        initialCashText.toLongOrNull(),
                        initialBankText.toLongOrNull()
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("onboarding_continue_button")
            ) {
                Text(
                    text = if (language == AppLanguage.UR) "شروع کریں" else "Start Managing My PKR",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}
