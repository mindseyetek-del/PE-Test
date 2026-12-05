package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ExtractedReceiptDraft
import com.example.ai.SpendWiseAiService
import com.example.data.SpendWiseRepository
import com.example.engine.DashboardSummary
import com.example.engine.FinancialEngine
import com.example.engine.PkrFormatter
import com.example.model.AiChatMessage
import com.example.model.AppLanguage
import com.example.model.Bill
import com.example.model.Budget
import com.example.model.DateRangeFilter
import com.example.model.FinancialAccount
import com.example.model.Household
import com.example.model.HouseholdRole
import com.example.model.MoneyTransaction
import com.example.model.PlanTier
import com.example.model.SavingsGoal
import com.example.model.SharedHouseholdItem
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val TAG = "SpendWiseVM"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class Streaming(val text: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

sealed interface ReceiptScanState {
    data object Idle : ReceiptScanState
    data object Scanning : ReceiptScanState
    data class DraftReady(
        val draft: ExtractedReceiptDraft,
        val duplicateWarning: MoneyTransaction?
    ) : ReceiptScanState
    data class Error(val message: String) : ReceiptScanState
}

data class DashboardBundle(
    val profile: UserProfile?,
    val accounts: List<FinancialAccount>,
    val transactions: List<MoneyTransaction>,
    val budgets: List<Budget>,
    val bills: List<Bill>,
    val goals: List<SavingsGoal>,
    val households: List<Household>,
    val sharedItems: List<SharedHouseholdItem>,
    val summary: DashboardSummary,
    val dateFilter: DateRangeFilter,
    val customStartDate: LocalDate?,
    val customEndDate: LocalDate?
)

private data class CoreFinancialData(
    val profile: UserProfile?,
    val accounts: List<FinancialAccount>,
    val transactions: List<MoneyTransaction>,
    val budgets: List<Budget>,
    val bills: List<Bill>,
    val goals: List<SavingsGoal>
)

@OptIn(ExperimentalCoroutinesApi::class)
class SpendWiseViewModel(
    private val repository: SpendWiseRepository,
    private val aiService: SpendWiseAiService,
    val currentUserId: String,
    initialDisplayName: String,
    initialEmail: String?
) : ViewModel() {

    private val _dateFilter = MutableStateFlow(DateRangeFilter.THIS_MONTH)
    private val _customStartDate = MutableStateFlow<LocalDate?>(null)
    private val _customEndDate = MutableStateFlow<LocalDate?>(null)
    private val _darkThemeOverride = MutableStateFlow<Boolean?>(null)
    val darkThemeOverride: StateFlow<Boolean?> = _darkThemeOverride.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _aiStreamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val aiStreamState: StateFlow<AiStreamState> = _aiStreamState.asStateFlow()

    private val _receiptScanState = MutableStateFlow<ReceiptScanState>(ReceiptScanState.Idle)
    val receiptScanState: StateFlow<ReceiptScanState> = _receiptScanState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserInitialized(initialDisplayName, initialEmail)
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Failed to initialize profile."
                }
        }
    }

    private fun <T> Flow<T>.unwrapFirestoreErrors(label: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }

    private val coreFinancialFlow: Flow<CoreFinancialData> = combine(
        repository.observeProfile(currentUserId),
        repository.observeAccounts(currentUserId),
        repository.observeTransactions(currentUserId),
        repository.observeBudgets(currentUserId),
        repository.observeBills(currentUserId),
        repository.observeGoals(currentUserId)
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        CoreFinancialData(
            profile = arr[0] as UserProfile?,
            accounts = arr[1] as List<FinancialAccount>,
            transactions = arr[2] as List<MoneyTransaction>,
            budgets = arr[3] as List<Budget>,
            bills = arr[4] as List<Bill>,
            goals = arr[5] as List<SavingsGoal>
        )
    }

    private val householdsFlow: Flow<List<Household>> = repository.observeHouseholds(currentUserId)

    private val activeSharedItemsFlow: Flow<List<SharedHouseholdItem>> =
        combine(coreFinancialFlow, householdsFlow) { core, households ->
            val activeId = core.profile?.activeHouseholdId
            households.firstOrNull { it.id == activeId } ?: households.firstOrNull()
        }.flatMapLatest { household ->
            if (household == null) flowOf(emptyList())
            else repository.observeSharedHouseholdItems(household.id, currentUserId)
        }

    val dashboardState: StateFlow<UiState<DashboardBundle>> = combine(
        coreFinancialFlow,
        householdsFlow,
        activeSharedItemsFlow,
        _dateFilter,
        _customStartDate,
        _customEndDate
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val core = arr[0] as CoreFinancialData
        @Suppress("UNCHECKED_CAST")
        val households = arr[1] as List<Household>
        @Suppress("UNCHECKED_CAST")
        val sharedItems = arr[2] as List<SharedHouseholdItem>
        val filter = arr[3] as DateRangeFilter
        val customStart = arr[4] as LocalDate?
        val customEnd = arr[5] as LocalDate?

        val summary = FinancialEngine.buildDashboardSummary(
            profile = core.profile,
            accounts = core.accounts,
            transactions = core.transactions,
            budgets = core.budgets,
            bills = core.bills,
            goals = core.goals,
            dateFilter = filter,
            customStart = customStart,
            customEnd = customEnd
        )

        DashboardBundle(
            profile = core.profile,
            accounts = core.accounts,
            transactions = core.transactions,
            budgets = core.budgets,
            bills = core.bills,
            goals = core.goals,
            households = households,
            sharedItems = sharedItems,
            summary = summary,
            dateFilter = filter,
            customStartDate = customStart,
            customEndDate = customEnd
        )
    }.unwrapFirestoreErrors("financial dashboard")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val aiMessagesState: StateFlow<UiState<List<AiChatMessage>>> =
        repository.observeAiMessages(currentUserId)
            .unwrapFirestoreErrors("AI messages")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun setDateFilter(filter: DateRangeFilter, customStart: LocalDate? = null, customEnd: LocalDate? = null) {
        _dateFilter.value = filter
        if (filter == DateRangeFilter.CUSTOM) {
            _customStartDate.value = customStart
            _customEndDate.value = customEnd
        }
    }

    fun toggleDarkTheme(isDark: Boolean) {
        _darkThemeOverride.value = isDark
    }

    // --- Profile & Settings Mutations ---

    fun completeOnboarding(fields: Map<String, Any>, initialCashPkr: Long?, initialBankPkr: Long?) {
        viewModelScope.launch {
            repository.updateProfileFields(fields + ("onboardingCompleted" to true))
                .onSuccess {
                    if (initialCashPkr != null && initialCashPkr > 0L) {
                        val cashAccount = (dashboardState.value as? UiState.Success)?.data?.accounts
                            ?.firstOrNull { it.id == "cash_default" }
                        if (cashAccount != null) {
                            repository.saveAccount(cashAccount.copy(balancePkr = initialCashPkr))
                        }
                    }
                    if (initialBankPkr != null && initialBankPkr > 0L) {
                        val bankAccount = (dashboardState.value as? UiState.Success)?.data?.accounts
                            ?.firstOrNull { it.id == "bank_default" }
                        if (bankAccount != null) {
                            repository.saveAccount(bankAccount.copy(balancePkr = initialBankPkr))
                        }
                    }
                    _actionMessage.value = "SpendWise Pakistan setup complete!"
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Could not save onboarding."
                }
        }
    }

    fun updateProfileFields(fields: Map<String, Any>, successMsg: String? = null) {
        viewModelScope.launch {
            repository.updateProfileFields(fields)
                .onSuccess { if (successMsg != null) _actionMessage.value = successMsg }
                .onFailure { err -> _actionMessage.value = err.localizedMessage ?: "Failed to update profile." }
        }
    }

    fun setLanguage(language: AppLanguage) {
        updateProfileFields(mapOf("preferredLanguage" to language.name))
    }

    fun updatePlanTier(tier: PlanTier) {
        updateProfileFields(
            mapOf("planTier" to tier.name),
            successMsg = "Plan updated to ${tier.labelEn}."
        )
    }

    // --- Accounts ---

    fun saveAccount(account: FinancialAccount) {
        viewModelScope.launch {
            repository.saveAccount(account)
                .onSuccess { _actionMessage.value = "${account.name} saved." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to save account." }
        }
    }

    fun deleteAccount(accountId: String) {
        viewModelScope.launch {
            repository.deleteAccount(accountId)
                .onSuccess { _actionMessage.value = "Account removed." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to delete account." }
        }
    }

    // --- Transactions ---

    fun addTransaction(tx: MoneyTransaction) {
        viewModelScope.launch {
            repository.addTransaction(tx)
                .onSuccess { _actionMessage.value = "${tx.title} (${PkrFormatter.formatPkr(tx.amountPkr)}) recorded." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to save transaction." }
        }
    }

    fun markExpectedIncomeReceived(tx: MoneyTransaction) {
        viewModelScope.launch {
            repository.markExpectedIncomeReceived(tx)
                .onSuccess { _actionMessage.value = "${tx.title} marked as received in cash." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update income." }
        }
    }

    fun deleteTransaction(tx: MoneyTransaction) {
        viewModelScope.launch {
            repository.deleteTransaction(tx)
                .onSuccess { _actionMessage.value = "Transaction deleted and balance updated." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to delete transaction." }
        }
    }

    // --- Budgets ---

    fun saveBudget(budget: Budget) {
        viewModelScope.launch {
            repository.saveBudget(budget)
                .onSuccess { _actionMessage.value = "${budget.name} budget saved." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to save budget." }
        }
    }

    fun deleteBudget(budgetId: String) {
        viewModelScope.launch {
            repository.deleteBudget(budgetId)
                .onSuccess { _actionMessage.value = "Budget deleted." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to delete budget." }
        }
    }

    // --- Bills ---

    fun saveBill(bill: Bill) {
        viewModelScope.launch {
            repository.saveBill(bill)
                .onSuccess { _actionMessage.value = "${bill.title} bill saved." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to save bill." }
        }
    }

    fun markBillPaid(bill: Bill, paidAmountPkr: Long, accountId: String, recordExpenseTx: Boolean) {
        viewModelScope.launch {
            repository.markBillPaid(bill, paidAmountPkr, accountId, recordExpenseTx)
                .onSuccess { _actionMessage.value = "${bill.title} marked paid (${PkrFormatter.formatPkr(paidAmountPkr)})." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to mark bill paid." }
        }
    }

    fun deleteBill(billId: String) {
        viewModelScope.launch {
            repository.deleteBill(billId)
                .onSuccess { _actionMessage.value = "Bill deleted." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to delete bill." }
        }
    }

    // --- Savings Goals ---

    fun saveGoal(goal: SavingsGoal) {
        viewModelScope.launch {
            repository.saveGoal(goal)
                .onSuccess { _actionMessage.value = "${goal.title} goal saved." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to save goal." }
        }
    }

    fun contributeToGoal(goal: SavingsGoal, amountPkr: Long) {
        viewModelScope.launch {
            repository.contributeToGoal(goal, amountPkr)
                .onSuccess { _actionMessage.value = "Added ${PkrFormatter.formatPkr(amountPkr)} to ${goal.title}." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to add contribution." }
        }
    }

    fun deleteGoal(goalId: String) {
        viewModelScope.launch {
            repository.deleteGoal(goalId)
                .onSuccess { _actionMessage.value = "Savings goal deleted." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to delete goal." }
        }
    }

    // --- Family & Household ---

    fun createHousehold(name: String) {
        val displayName = (dashboardState.value as? UiState.Success)?.data?.profile?.displayName ?: "Owner"
        viewModelScope.launch {
            repository.createHousehold(name, displayName)
                .onSuccess { _actionMessage.value = "Household '$name' created." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to create household." }
        }
    }

    fun joinHousehold(inviteCode: String) {
        val displayName = (dashboardState.value as? UiState.Success)?.data?.profile?.displayName ?: "Family Member"
        viewModelScope.launch {
            repository.joinHouseholdByInviteCode(inviteCode, displayName)
                .onSuccess { _actionMessage.value = "Joined household successfully." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Invalid or expired invite code." }
        }
    }

    fun addSharedItem(household: Household, item: SharedHouseholdItem) {
        val displayName = (dashboardState.value as? UiState.Success)?.data?.profile?.displayName ?: "Member"
        viewModelScope.launch {
            repository.addSharedHouseholdItem(household, displayName, item)
                .onSuccess { _actionMessage.value = "Shared '${item.title}' with ${household.name}." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Permission denied or failed to add." }
        }
    }

    fun toggleSharedItemPaid(householdId: String, itemId: String, paid: Boolean) {
        viewModelScope.launch {
            repository.toggleSharedItemPaid(householdId, itemId, paid)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update shared item." }
        }
    }

    fun updateMemberRole(household: Household, targetUid: String, role: HouseholdRole) {
        viewModelScope.launch {
            repository.updateMemberRole(household, targetUid, role)
                .onSuccess { _actionMessage.value = "Role updated to ${role.labelEn}." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update role." }
        }
    }

    // --- AI Financial Assistant (Gemini via Firebase AI Logic) ---

    fun askAiAssistant(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return

        val bundle = (dashboardState.value as? UiState.Success)?.data ?: return
        val history = (aiMessagesState.value as? UiState.Success)?.data.orEmpty()
        val langHint = when {
            trimmed.any { it in '\u0600'..'\u06FF' } -> "UR"
            trimmed.lowercase().contains("kya") ||
                trimmed.lowercase().contains("kitna") ||
                trimmed.lowercase().contains("kharch") ||
                trimmed.lowercase().contains("mahina") ||
                trimmed.lowercase().contains("sakta") -> "ROMAN_UR"
            else -> "EN"
        }

        viewModelScope.launch {
            _aiStreamState.value = AiStreamState.Loading
            repository.saveAiMessage("USER", trimmed, langHint)
            try {
                val contextBlock = aiService.buildVerifiedContext(
                    profile = bundle.profile,
                    summary = bundle.summary,
                    recentTransactions = bundle.transactions
                )
                val fullReply = aiService.streamAssistantReply(
                    question = trimmed,
                    history = history,
                    verifiedContext = contextBlock,
                    onChunk = { partial ->
                        _aiStreamState.value = AiStreamState.Streaming(partial)
                    }
                )
                if (fullReply.isNotBlank()) {
                    repository.saveAiMessage("ASSISTANT", fullReply, langHint)
                    _aiStreamState.value = AiStreamState.Idle
                } else {
                    _aiStreamState.value = AiStreamState.Error("AI returned an empty response. Please try again.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI assistant timed out", e)
                _aiStreamState.value = AiStreamState.Error("AI request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI assistant failed", e)
                _aiStreamState.value = AiStreamState.Error(
                    e.localizedMessage ?: "AI assistant failed. Please check your connection."
                )
            }
        }
    }

    fun clearAiConversation() {
        val messages = (aiMessagesState.value as? UiState.Success)?.data.orEmpty()
        if (messages.isEmpty()) return
        viewModelScope.launch {
            repository.clearAiHistory(messages)
                .onSuccess { _actionMessage.value = "Chat history cleared." }
        }
    }

    // --- AI Receipt Scanner ---

    fun scanReceiptBitmap(bitmap: Bitmap) {
        val existing = (dashboardState.value as? UiState.Success)?.data?.transactions.orEmpty()
        viewModelScope.launch {
            _receiptScanState.value = ReceiptScanState.Scanning
            try {
                val draft = aiService.extractReceipt(bitmap)
                val parsedDate = parseDdMmYyyyOrNow(draft.dateDdMmYyyy)
                val sig = FinancialEngine.computeReceiptSignature(
                    merchant = draft.merchantName,
                    amountPkr = draft.totalAmountPkr,
                    dateEpochMs = parsedDate
                )
                val duplicate = FinancialEngine.isDuplicateReceipt(sig, existing)
                _receiptScanState.value = ReceiptScanState.DraftReady(
                    draft = draft,
                    duplicateWarning = duplicate
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Receipt scan timed out", e)
                _receiptScanState.value = ReceiptScanState.Error("Receipt scan timed out. Try a clearer photo.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Receipt scan failed", e)
                _receiptScanState.value = ReceiptScanState.Error(
                    e.localizedMessage ?: "Could not read receipt. Please try again or enter manually."
                )
            }
        }
    }

    fun dismissReceiptScan() {
        _receiptScanState.value = ReceiptScanState.Idle
    }

    fun deleteAccountAndSignOut(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAllUserData()
                .onSuccess { onDeleted() }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to delete user data." }
        }
    }

    fun parseDdMmYyyyOrNow(text: String): Long {
        val match = Regex("(\\d{2})-(\\d{2})-(\\d{4})").find(text.trim()) ?: return System.currentTimeMillis()
        return try {
            val d = match.groupValues[1].toInt()
            val m = match.groupValues[2].toInt()
            val y = match.groupValues[3].toInt()
            val localDate = LocalDate.of(y, m, d)
            PkrFormatter.startOfDayEpochMs(localDate)
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
    }
}
