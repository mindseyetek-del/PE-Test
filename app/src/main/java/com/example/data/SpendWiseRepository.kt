package com.example.data

import android.content.Context
import com.example.R
import com.example.engine.FinancialEngine
import com.example.model.AiChatMessage
import com.example.model.Bill
import com.example.model.BillPaymentStatus
import com.example.model.Budget
import com.example.model.FinancialAccount
import com.example.model.Household
import com.example.model.HouseholdRole
import com.example.model.MoneyTransaction
import com.example.model.PaymentMethod
import com.example.model.SavingsGoal
import com.example.model.SharedHouseholdItem
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class SpendWiseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.logAndRethrow(op: OperationType, path: String, uid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val ex = firestoreError ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(ex, op, path)
            }
            throw error
        }

    // --- Real-Time Observers ---

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.GET, path, uid)
        )
    }

    fun observeAccounts(uid: String): Flow<List<FinancialAccount>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/accounts"
        emitAll(
            userDoc(uid).collection("accounts")
                .snapshots()
                .map { snap -> snap.toObjects(FinancialAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeTransactions(uid: String): Flow<List<MoneyTransaction>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/transactions"
        emitAll(
            userDoc(uid).collection("transactions")
                .orderBy("dateEpochMs", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(MoneyTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeBudgets(uid: String): Flow<List<Budget>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/budgets"
        emitAll(
            userDoc(uid).collection("budgets")
                .snapshots()
                .map { snap -> snap.toObjects(Budget::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeBills(uid: String): Flow<List<Bill>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/bills"
        emitAll(
            userDoc(uid).collection("bills")
                .snapshots()
                .map { snap -> snap.toObjects(Bill::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeGoals(uid: String): Flow<List<SavingsGoal>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/savings_goals"
        emitAll(
            userDoc(uid).collection("savings_goals")
                .snapshots()
                .map { snap -> snap.toObjects(SavingsGoal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeAiMessages(uid: String): Flow<List<AiChatMessage>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/ai_messages"
        emitAll(
            userDoc(uid).collection("ai_messages")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AiChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeHouseholds(uid: String): Flow<List<Household>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "households"
        emitAll(
            db.collection("households")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap -> snap.toObjects(Household::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeSharedHouseholdItems(householdId: String, uid: String): Flow<List<SharedHouseholdItem>> = flow {
        if (uid.isBlank() || householdId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "households/$householdId/shared_items"
        emitAll(
            db.collection("households").document(householdId).collection("shared_items")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap -> snap.toObjects(SharedHouseholdItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    // --- Profile & Onboarding ---

    suspend fun ensureUserInitialized(
        displayName: String,
        email: String?
    ): Result<Unit> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            val snapshot = ref.get().await()
            if (!snapshot.exists()) {
                val initialProfile = UserProfile(
                    userId = uid,
                    displayName = displayName.ifBlank { "SpendWise User" },
                    email = email,
                    onboardingCompleted = false
                )
                ref.set(initialProfile.toCreateMap(uid)).await()

                // Seed default PKR wallets cleanly on first account setup
                val batch = db.batch()
                val cashAcc = FinancialAccount(
                    userId = uid,
                    name = "Cash Wallet",
                    accountType = "CASH",
                    balancePkr = 0L,
                    includedInSafeToSpend = true
                )
                val bankAcc = FinancialAccount(
                    userId = uid,
                    name = "Bank Account",
                    accountType = "BANK",
                    balancePkr = 0L,
                    includedInSafeToSpend = true
                )
                batch.set(ref.collection("accounts").document("cash_default"), cashAcc.toCreateMap(uid))
                batch.set(ref.collection("accounts").document("bank_default"), bankAcc.toCreateMap(uid))
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileFields(fields: Map<String, Any>): Result<Unit> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            val payload = fields.toMutableMap().apply {
                remove("id")
                remove("userId")
                remove("createdAt")
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Accounts ---

    suspend fun saveAccount(account: FinancialAccount): Result<Unit> {
        var docPath = "users/accounts"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("accounts")
            if (account.id.isBlank()) {
                val ref = col.document()
                docPath = ref.path
                ref.set(account.toCreateMap(uid)).await()
            } else {
                val ref = col.document(account.id)
                docPath = ref.path
                ref.update(
                    mapOf(
                        "name" to account.name.trim().take(60),
                        "accountType" to account.accountType,
                        "balancePkr" to account.balancePkr.coerceIn(-1_000_000_000L, 10_000_000_000L),
                        "includedInSafeToSpend" to account.includedInSafeToSpend,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAccount(accountId: String): Result<Unit> {
        var docPath = "users/accounts/$accountId"
        return try {
            val uid = requireUserId()
            require(accountId.isNotBlank())
            val ref = userDoc(uid).collection("accounts").document(accountId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Transactions (with deterministic balance adjustments) ---

    suspend fun addTransaction(tx: MoneyTransaction): Result<Unit> {
        var docPath = "users/transactions"
        return try {
            val uid = requireUserId()
            val txRef = userDoc(uid).collection("transactions").document()
            docPath = txRef.path

            val batch = db.batch()
            batch.set(txRef, tx.toCreateMap(uid))

            applyBalanceDeltaToBatch(
                uid = uid,
                batch = batch,
                tx = tx,
                reverse = false
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markExpectedIncomeReceived(tx: MoneyTransaction): Result<Unit> {
        var docPath = "users/transactions/${tx.id}"
        return try {
            val uid = requireUserId()
            require(tx.id.isNotBlank())
            val txRef = userDoc(uid).collection("transactions").document(tx.id)
            docPath = txRef.path

            val batch = db.batch()
            batch.update(
                txRef,
                mapOf(
                    "status" to TransactionStatus.RECEIVED.name,
                    "dateEpochMs" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (tx.accountId.isNotBlank()) {
                val accRef = userDoc(uid).collection("accounts").document(tx.accountId)
                batch.update(
                    accRef,
                    mapOf(
                        "balancePkr" to FieldValue.increment(tx.amountPkr),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(tx: MoneyTransaction): Result<Unit> {
        var docPath = "users/transactions/${tx.id}"
        return try {
            val uid = requireUserId()
            require(tx.id.isNotBlank())
            val txRef = userDoc(uid).collection("transactions").document(tx.id)
            docPath = txRef.path

            val batch = db.batch()
            applyBalanceDeltaToBatch(uid = uid, batch = batch, tx = tx, reverse = true)
            batch.delete(txRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun applyBalanceDeltaToBatch(
        uid: String,
        batch: com.google.firebase.firestore.WriteBatch,
        tx: MoneyTransaction,
        reverse: Boolean
    ) {
        val status = TransactionStatus.fromRaw(tx.status)
        if (status == TransactionStatus.CANCELLED || status == TransactionStatus.EXPECTED || status == TransactionStatus.OVERDUE) {
            return
        }
        val sign = if (reverse) -1L else 1L
        val accountsCol = userDoc(uid).collection("accounts")

        when (TransactionType.fromRaw(tx.type)) {
            TransactionType.INCOME -> {
                if (tx.accountId.isNotBlank()) {
                    val accSnap = accountsCol.document(tx.accountId).get().await()
                    if (accSnap.exists()) {
                        batch.update(
                            accSnap.reference,
                            mapOf(
                                "balancePkr" to FieldValue.increment(sign * tx.amountPkr),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }
            TransactionType.EXPENSE -> {
                if (tx.accountId.isNotBlank()) {
                    val accSnap = accountsCol.document(tx.accountId).get().await()
                    if (accSnap.exists()) {
                        batch.update(
                            accSnap.reference,
                            mapOf(
                                "balancePkr" to FieldValue.increment(-sign * tx.amountPkr),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }
            TransactionType.TRANSFER -> {
                if (tx.accountId.isNotBlank()) {
                    val fromSnap = accountsCol.document(tx.accountId).get().await()
                    if (fromSnap.exists()) {
                        batch.update(
                            fromSnap.reference,
                            mapOf(
                                "balancePkr" to FieldValue.increment(-sign * tx.amountPkr),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                val targetId = tx.toAccountId
                if (!targetId.isNullOrBlank()) {
                    val toSnap = accountsCol.document(targetId).get().await()
                    if (toSnap.exists()) {
                        batch.update(
                            toSnap.reference,
                            mapOf(
                                "balancePkr" to FieldValue.increment(sign * tx.amountPkr),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }
        }
    }

    // --- Budgets ---

    suspend fun saveBudget(budget: Budget): Result<Unit> {
        var docPath = "users/budgets"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("budgets")
            if (budget.id.isBlank()) {
                val ref = col.document()
                docPath = ref.path
                ref.set(budget.toCreateMap(uid)).await()
            } else {
                val ref = col.document(budget.id)
                docPath = ref.path
                ref.update(
                    mapOf(
                        "name" to budget.name.trim().take(60),
                        "category" to budget.category.trim().take(60),
                        "period" to budget.period,
                        "limitPkr" to budget.limitPkr.coerceIn(1L, 1_000_000_000L),
                        "alertThresholdPct" to budget.alertThresholdPct.coerceIn(10L, 100L),
                        "carryForward" to budget.carryForward,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBudget(budgetId: String): Result<Unit> {
        var docPath = "users/budgets/$budgetId"
        return try {
            val uid = requireUserId()
            require(budgetId.isNotBlank())
            val ref = userDoc(uid).collection("budgets").document(budgetId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Bills ---

    suspend fun saveBill(bill: Bill): Result<Unit> {
        var docPath = "users/bills"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("bills")
            if (bill.id.isBlank()) {
                val ref = col.document()
                docPath = ref.path
                ref.set(bill.toCreateMap(uid)).await()
            } else {
                val ref = col.document(bill.id)
                docPath = ref.path
                ref.update(
                    mapOf(
                        "title" to bill.title.trim().take(80),
                        "category" to bill.category.trim().take(60),
                        "expectedAmountPkr" to bill.expectedAmountPkr.coerceIn(1L, 1_000_000_000L),
                        "actualPaidPkr" to bill.actualPaidPkr.coerceIn(0L, 1_000_000_000L),
                        "dueDayOfMonth" to bill.dueDayOfMonth.coerceIn(1L, 31L),
                        "dueDateEpochMs" to bill.dueDateEpochMs.coerceAtLeast(0L),
                        "frequency" to bill.frequency,
                        "paymentStatus" to bill.paymentStatus,
                        "reminderDaysBefore" to bill.reminderDaysBefore.coerceIn(0L, 30L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markBillPaid(bill: Bill, paidAmountPkr: Long, accountId: String, recordExpenseTx: Boolean): Result<Unit> {
        var docPath = "users/bills/${bill.id}"
        return try {
            val uid = requireUserId()
            require(bill.id.isNotBlank())
            val billRef = userDoc(uid).collection("bills").document(bill.id)
            docPath = billRef.path

            val batch = db.batch()
            batch.update(
                billRef,
                mapOf(
                    "actualPaidPkr" to paidAmountPkr.coerceIn(0L, 1_000_000_000L),
                    "paymentStatus" to BillPaymentStatus.PAID.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (recordExpenseTx && paidAmountPkr > 0L) {
                val txRef = userDoc(uid).collection("transactions").document()
                val tx = MoneyTransaction(
                    userId = uid,
                    type = TransactionType.EXPENSE.name,
                    title = bill.title,
                    amountPkr = paidAmountPkr,
                    categoryGroup = "UTILITIES",
                    category = bill.category,
                    paymentMethod = PaymentMethod.BANK_TRANSFER.name,
                    accountId = accountId.ifBlank { "bank_default" },
                    dateEpochMs = System.currentTimeMillis(),
                    status = TransactionStatus.CONFIRMED.name,
                    essential = true,
                    recurring = true
                )
                batch.set(txRef, tx.toCreateMap(uid))
                applyBalanceDeltaToBatch(uid = uid, batch = batch, tx = tx, reverse = false)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBill(billId: String): Result<Unit> {
        var docPath = "users/bills/$billId"
        return try {
            val uid = requireUserId()
            require(billId.isNotBlank())
            val ref = userDoc(uid).collection("bills").document(billId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Savings Goals ---

    suspend fun saveGoal(goal: SavingsGoal): Result<Unit> {
        var docPath = "users/savings_goals"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("savings_goals")
            if (goal.id.isBlank()) {
                val ref = col.document()
                docPath = ref.path
                ref.set(goal.toCreateMap(uid)).await()
            } else {
                val ref = col.document(goal.id)
                docPath = ref.path
                ref.update(
                    mapOf(
                        "title" to goal.title.trim().take(80),
                        "targetAmountPkr" to goal.targetAmountPkr.coerceIn(1L, 10_000_000_000L),
                        "savedAmountPkr" to goal.savedAmountPkr.coerceIn(0L, 10_000_000_000L),
                        "monthlyContributionPkr" to goal.monthlyContributionPkr.coerceIn(0L, 1_000_000_000L),
                        "targetDateEpochMs" to goal.targetDateEpochMs.coerceAtLeast(0L),
                        "priority" to goal.priority,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun contributeToGoal(goal: SavingsGoal, contributionPkr: Long): Result<Unit> {
        var docPath = "users/savings_goals/${goal.id}"
        return try {
            val uid = requireUserId()
            require(goal.id.isNotBlank())
            val ref = userDoc(uid).collection("savings_goals").document(goal.id)
            docPath = ref.path
            ref.update(
                mapOf(
                    "savedAmountPkr" to FieldValue.increment(contributionPkr.coerceAtLeast(1L)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteGoal(goalId: String): Result<Unit> {
        var docPath = "users/savings_goals/$goalId"
        return try {
            val uid = requireUserId()
            require(goalId.isNotBlank())
            val ref = userDoc(uid).collection("savings_goals").document(goalId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- AI Chat History ---

    suspend fun saveAiMessage(role: String, content: String, languageHint: String): Result<Unit> {
        var docPath = "users/ai_messages"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("ai_messages").document()
            docPath = ref.path
            val msg = AiChatMessage(
                userId = uid,
                role = role,
                content = content,
                languageHint = languageHint
            )
            ref.set(msg.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearAiHistory(messages: List<AiChatMessage>): Result<Unit> {
        var docPath = "users/ai_messages"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            messages.forEach { msg ->
                if (msg.id.isNotBlank()) {
                    batch.delete(userDoc(uid).collection("ai_messages").document(msg.id))
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Family & Household Management ---

    suspend fun createHousehold(name: String, ownerDisplayName: String): Result<String> {
        var docPath = "households"
        return try {
            val uid = requireUserId()
            val householdRef = db.collection("households").document()
            val inviteCode = "PK" + UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
            docPath = householdRef.path

            val batch = db.batch()
            batch.set(
                householdRef,
                mapOf(
                    "name" to name.trim().take(80).ifBlank { "My Family Household" },
                    "ownerId" to uid,
                    "inviteCode" to inviteCode,
                    "memberUids" to listOf(uid),
                    "memberRoles" to mapOf(uid to HouseholdRole.OWNER.name),
                    "memberNames" to mapOf(uid to ownerDisplayName.trim().take(80).ifBlank { "Owner" }),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("household_invites").document(inviteCode),
                mapOf(
                    "householdId" to householdRef.id,
                    "householdName" to name.trim().take(80).ifBlank { "My Family Household" },
                    "ownerId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userDoc(uid),
                mapOf(
                    "activeHouseholdId" to householdRef.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(householdRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinHouseholdByInviteCode(inviteCode: String, memberName: String): Result<String> {
        val cleanCode = inviteCode.trim().uppercase()
        var docPath = "household_invites/$cleanCode"
        return try {
            val uid = requireUserId()
            require(cleanCode.matches(Regex("^[a-zA-Z0-9_\\-]{6,16}$"))) {
                "Invalid invite code format"
            }
            val inviteSnap = db.collection("household_invites").document(cleanCode).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Household invite code not found."))
            }
            val householdId = inviteSnap.getString("householdId")
                ?: return Result.failure(IllegalStateException("Invite record incomplete."))

            docPath = "households/$householdId"
            val householdRef = db.collection("households").document(householdId)
            householdRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "memberRoles.$uid" to HouseholdRole.MEMBER.name,
                    "memberNames.$uid" to memberName.trim().take(80).ifBlank { "Family Member" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            userDoc(uid).update(
                mapOf(
                    "activeHouseholdId" to householdId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(householdId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addSharedHouseholdItem(
        household: Household,
        creatorName: String,
        item: SharedHouseholdItem
    ): Result<Unit> {
        var docPath = "households/${household.id}/shared_items"
        return try {
            val uid = requireUserId()
            val ref = db.collection("households")
                .document(household.id)
                .collection("shared_items")
                .document()
            docPath = ref.path
            val prepared = item.copy(
                householdId = household.id,
                memberUids = household.memberUids
            )
            ref.set(prepared.toCreateMap(uid, creatorName)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleSharedItemPaid(householdId: String, itemId: String, paid: Boolean): Result<Unit> {
        var docPath = "households/$householdId/shared_items/$itemId"
        return try {
            requireUserId()
            val ref = db.collection("households")
                .document(householdId)
                .collection("shared_items")
                .document(itemId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "paid" to paid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMemberRole(household: Household, targetUid: String, newRole: HouseholdRole): Result<Unit> {
        var docPath = "households/${household.id}"
        return try {
            requireUserId()
            val updatedRoles = household.memberRoles.toMutableMap().apply {
                put(targetUid, newRole.name)
            }
            db.collection("households").document(household.id).update(
                mapOf(
                    "memberRoles" to updatedRoles,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            val userRef = userDoc(uid)
            docPath = userRef.path
            val subcollections = listOf("accounts", "transactions", "budgets", "bills", "savings_goals", "ai_messages")
            for (sub in subcollections) {
                val docs = userRef.collection(sub).get().await()
                if (!docs.isEmpty) {
                    val batch = db.batch()
                    docs.documents.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            userRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
