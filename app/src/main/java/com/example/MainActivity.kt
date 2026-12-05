package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.SpendWiseAiService
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOut
import com.example.data.SpendWiseRepository
import com.example.data.configureAppCheck
import com.example.model.AppLanguage
import com.example.ui.components.LocalizedStrings
import com.example.ui.screens.AddTransactionBottomSheet
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BillsScreen
import com.example.ui.screens.BudgetsScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.HouseholdScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReceiptScannerBottomSheet
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SavingsGoalsScreen
import com.example.ui.screens.SmartNotificationsBottomSheet
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.SpendWiseTheme
import com.example.viewmodel.SpendWiseViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

private enum class SpendWiseDestination(
    val isPrimaryTab: Boolean,
    val icon: ImageVector? = null
) {
    HOME(true, Icons.Filled.Home),
    LEDGER(true, Icons.Filled.AccountBalanceWallet),
    BUDGETS(true, Icons.Filled.PieChart),
    AI_GUIDE(true, Icons.Filled.AutoAwesome),
    PROFILE(true, Icons.Filled.Person),
    BILLS(false),
    GOALS(false),
    HOUSEHOLD(false),
    REPORTS(false)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must configure App Check before any Firebase service calls or Compose ViewModels
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            SpendWiseRootApp()
        }
    }
}

@Composable
private fun SpendWiseRootApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val systemDark = isSystemInDarkTheme()
    var darkOverride by remember { mutableStateOf<Boolean?>(null) }

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            // Let the first Compose frame commit cleanly before starting CredentialManager IPC.
            withFrameNanos { }
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    SpendWiseTheme(darkTheme = darkOverride ?: systemDark) {
        val signedInUser = currentUser
        when {
            signedInUser == null -> {
                AuthScreen(
                    onAuthSuccess = {
                        currentUser = Firebase.auth.currentUser
                    }
                )
            }
            else -> {
                key(signedInUser.uid) {
                    AuthenticatedSpendWiseApp(
                        user = signedInUser,
                        isDarkTheme = darkOverride ?: systemDark,
                        onThemeChanged = { darkOverride = it },
                        onSignOut = {
                            signOut(
                                credentialManager = credentialManager,
                                scope = scope,
                                onSignOutComplete = { currentUser = null }
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedSpendWiseApp(
    user: FirebaseUser,
    isDarkTheme: Boolean,
    onThemeChanged: (Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val viewModel: SpendWiseViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                SpendWiseViewModel(
                    repository = SpendWiseRepository(appContext),
                    aiService = SpendWiseAiService(),
                    currentUserId = user.uid,
                    initialDisplayName = user.displayName ?: "SpendWise User",
                    initialEmail = user.email
                )
            }
        }
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val aiMessagesState by viewModel.aiMessagesState.collectAsStateWithLifecycle()
    val aiStreamState by viewModel.aiStreamState.collectAsStateWithLifecycle()
    val receiptScanState by viewModel.receiptScanState.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearActionMessage()
        }
    }

    var currentDestination by remember { mutableStateOf(SpendWiseDestination.HOME) }
    var previousTab by remember { mutableStateOf(SpendWiseDestination.HOME) }
    var showAddTxSheet by remember { mutableStateOf(false) }
    var showReceiptScanner by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }

    fun navigateToSubScreen(dest: SpendWiseDestination) {
        if (currentDestination.isPrimaryTab) previousTab = currentDestination
        currentDestination = dest
    }

    when (val state = dashboardState) {
        UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Loading your PKR workspace...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(state.message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                    Button(onClick = onSignOut) {
                        Text("Sign Out")
                    }
                }
            }
        }
        is UiState.Success -> {
            val bundle = state.data
            val profile = bundle.profile
            if (profile != null && !profile.onboardingCompleted) {
                OnboardingScreen(
                    profile = profile,
                    onComplete = { fields, cash, bank ->
                        viewModel.completeOnboarding(fields, cash, bank)
                    },
                    onSkip = {
                        viewModel.updateProfileFields(mapOf("onboardingCompleted" to true))
                    }
                )
                return
            }

            val language = AppLanguage.fromRaw(profile?.preferredLanguage)
            val strings = LocalizedStrings.forLanguage(language)
            val showFab = currentDestination == SpendWiseDestination.HOME ||
                currentDestination == SpendWiseDestination.LEDGER ||
                currentDestination == SpendWiseDestination.BUDGETS

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    floatingActionButton = {
                        if (showFab) {
                            ExtendedFloatingActionButton(
                                onClick = { showAddTxSheet = true },
                                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                                text = { Text(strings.quickAdd) },
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.testTag("fab_quick_add")
                            )
                        }
                    },
                    bottomBar = {
                        if (!useNavigationRail && currentDestination.isPrimaryTab) {
                            NavigationBar {
                                SpendWiseDestination.entries.filter { it.isPrimaryTab }.forEach { dest ->
                                    val label = when (dest) {
                                        SpendWiseDestination.HOME -> strings.navHome
                                        SpendWiseDestination.LEDGER -> strings.navTransactions
                                        SpendWiseDestination.BUDGETS -> strings.navBudgets
                                        SpendWiseDestination.AI_GUIDE -> strings.navAiAssistant
                                        SpendWiseDestination.PROFILE -> strings.navProfile
                                        else -> ""
                                    }
                                    NavigationBarItem(
                                        selected = currentDestination == dest,
                                        onClick = { currentDestination = dest },
                                        icon = { Icon(dest.icon!!, contentDescription = label) },
                                        label = { Text(label, maxLines = 1) },
                                        modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavigationRail && currentDestination.isPrimaryTab) {
                            NavigationRail(modifier = Modifier.fillMaxHeight()) {
                                SpendWiseDestination.entries.filter { it.isPrimaryTab }.forEach { dest ->
                                    val label = when (dest) {
                                        SpendWiseDestination.HOME -> strings.navHome
                                        SpendWiseDestination.LEDGER -> strings.navTransactions
                                        SpendWiseDestination.BUDGETS -> strings.navBudgets
                                        SpendWiseDestination.AI_GUIDE -> strings.navAiAssistant
                                        SpendWiseDestination.PROFILE -> strings.navProfile
                                        else -> ""
                                    }
                                    NavigationRailItem(
                                        selected = currentDestination == dest,
                                        onClick = { currentDestination = dest },
                                        icon = { Icon(dest.icon!!, contentDescription = label) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxSize()) {
                                when (currentDestination) {
                                    SpendWiseDestination.HOME -> HomeDashboardScreen(
                                        bundle = bundle,
                                        language = language,
                                        strings = strings,
                                        onToggleLanguage = {
                                            val next = if (language == AppLanguage.EN) AppLanguage.UR else AppLanguage.EN
                                            viewModel.setLanguage(next)
                                        },
                                        onSelectDateFilter = { f, s, e -> viewModel.setDateFilter(f, s, e) },
                                        onOpenProfile = { currentDestination = SpendWiseDestination.PROFILE },
                                        onOpenNotifications = { showNotificationsSheet = true },
                                        onOpenReceiptScanner = { showReceiptScanner = true },
                                        onOpenBills = { navigateToSubScreen(SpendWiseDestination.BILLS) },
                                        onOpenGoals = { navigateToSubScreen(SpendWiseDestination.GOALS) },
                                        onOpenHousehold = { navigateToSubScreen(SpendWiseDestination.HOUSEHOLD) },
                                        onOpenReports = { navigateToSubScreen(SpendWiseDestination.REPORTS) },
                                        onOpenBudgets = { currentDestination = SpendWiseDestination.BUDGETS }
                                    )

                                    SpendWiseDestination.LEDGER -> TransactionsScreen(
                                        bundle = bundle,
                                        language = language,
                                        strings = strings,
                                        onAddTransactionClick = { showAddTxSheet = true },
                                        onOpenReceiptScanner = { showReceiptScanner = true },
                                        onSaveAccount = { viewModel.saveAccount(it) },
                                        onDeleteAccount = { viewModel.deleteAccount(it) },
                                        onMarkIncomeReceived = { viewModel.markExpectedIncomeReceived(it) },
                                        onDeleteTransaction = { viewModel.deleteTransaction(it) }
                                    )

                                    SpendWiseDestination.BUDGETS -> BudgetsScreen(
                                        bundle = bundle,
                                        language = language,
                                        strings = strings,
                                        onSaveBudget = { viewModel.saveBudget(it) },
                                        onDeleteBudget = { viewModel.deleteBudget(it) },
                                        onOpenBills = { navigateToSubScreen(SpendWiseDestination.BILLS) },
                                        onOpenGoals = { navigateToSubScreen(SpendWiseDestination.GOALS) }
                                    )

                                    SpendWiseDestination.AI_GUIDE -> AiAssistantScreen(
                                        messagesState = aiMessagesState,
                                        streamState = aiStreamState,
                                        language = language,
                                        strings = strings,
                                        onSendPrompt = { viewModel.askAiAssistant(it) },
                                        onClearChat = { viewModel.clearAiConversation() }
                                    )

                                    SpendWiseDestination.PROFILE -> ProfileScreen(
                                        bundle = bundle,
                                        language = language,
                                        isDarkTheme = isDarkTheme,
                                        onToggleTheme = onThemeChanged,
                                        onSelectLanguage = { viewModel.setLanguage(it) },
                                        onUpdateProfileFields = { fields, msg -> viewModel.updateProfileFields(fields, msg) },
                                        onSelectPlanTier = { viewModel.updatePlanTier(it) },
                                        onOpenHousehold = { navigateToSubScreen(SpendWiseDestination.HOUSEHOLD) },
                                        onOpenReports = { navigateToSubScreen(SpendWiseDestination.REPORTS) },
                                        onDeleteAccountAndData = { viewModel.deleteAccountAndSignOut(onDeleted = onSignOut) },
                                        onSignOut = onSignOut,
                                        onNotify = { /* Snackbars handled on ViewModel or chooser errors */ }
                                    )

                                    SpendWiseDestination.BILLS -> BillsScreen(
                                        bundle = bundle,
                                        language = language,
                                        strings = strings,
                                        onBack = { currentDestination = previousTab },
                                        onSaveBill = { viewModel.saveBill(it) },
                                        onMarkBillPaid = { bill, amt, accId, rec ->
                                            viewModel.markBillPaid(bill, amt, accId, rec)
                                        },
                                        onDeleteBill = { viewModel.deleteBill(it) }
                                    )

                                    SpendWiseDestination.GOALS -> SavingsGoalsScreen(
                                        bundle = bundle,
                                        language = language,
                                        strings = strings,
                                        onBack = { currentDestination = previousTab },
                                        onSaveGoal = { viewModel.saveGoal(it) },
                                        onContributeGoal = { goal, amt -> viewModel.contributeToGoal(goal, amt) },
                                        onDeleteGoal = { viewModel.deleteGoal(it) }
                                    )

                                    SpendWiseDestination.HOUSEHOLD -> HouseholdScreen(
                                        bundle = bundle,
                                        currentUserId = viewModel.currentUserId,
                                        language = language,
                                        onBack = { currentDestination = previousTab },
                                        onCreateHousehold = { viewModel.createHousehold(it) },
                                        onJoinHousehold = { viewModel.joinHousehold(it) },
                                        onAddSharedItem = { hh, item -> viewModel.addSharedItem(hh, item) },
                                        onToggleSharedItemPaid = { hhId, itemId, paid ->
                                            viewModel.toggleSharedItemPaid(hhId, itemId, paid)
                                        },
                                        onUpdateMemberRole = { hh, targetUid, role ->
                                            viewModel.updateMemberRole(hh, targetUid, role)
                                        }
                                    )

                                    SpendWiseDestination.REPORTS -> ReportsScreen(
                                        bundle = bundle,
                                        language = language,
                                        strings = strings,
                                        onBack = { currentDestination = previousTab },
                                        onNotify = { /* handled cleanly */ }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showAddTxSheet) {
                AddTransactionBottomSheet(
                    accounts = bundle.accounts,
                    language = language,
                    onDismiss = { showAddTxSheet = false },
                    onSave = { tx ->
                        viewModel.addTransaction(tx)
                        showAddTxSheet = false
                    }
                )
            }

            if (showReceiptScanner) {
                ReceiptScannerBottomSheet(
                    scanState = receiptScanState,
                    accounts = bundle.accounts,
                    language = language,
                    parseDateMs = { viewModel.parseDdMmYyyyOrNow(it) },
                    onScanBitmap = { bmp -> viewModel.scanReceiptBitmap(bmp) },
                    onConfirmSave = { tx ->
                        viewModel.addTransaction(tx)
                        viewModel.dismissReceiptScan()
                        showReceiptScanner = false
                    },
                    onDismiss = {
                        viewModel.dismissReceiptScan()
                        showReceiptScanner = false
                    }
                )
            }

            if (showNotificationsSheet) {
                SmartNotificationsBottomSheet(
                    insights = bundle.summary.smartInsights,
                    language = language,
                    onDismiss = { showNotificationsSheet = false }
                )
            }
        }
    }
}
