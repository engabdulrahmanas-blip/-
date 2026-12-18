package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class ExpenseSummaryTuple(
    val amount: Double,
    val category: String,
    val date: String,
    val description: String,
    val currency: String,
    val method: String
)

data class TransactionSlimTuple(
    val id: String,
    val type: String,
    val amount: Double,
    val currency: String,
    val method: String,
    val usdValue: Double,
    val date: String,
    val createdAt: String,
    val category: String?,
    val note: String,
    val person: String?
)

@Dao
interface FinanceDao {
    @Query("SELECT 1")
    suspend fun ping(): Int

    @Query("SELECT * FROM wallets")
    fun observeWallets(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM transactions ORDER BY seq ASC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT id, type, amount, currency, method, usdValue, date, createdAt, category, note, person
        FROM transactions
        WHERE (:type IS NULL OR type = :type)
          AND (:currency IS NULL OR currency = :currency)
          AND (:category IS NULL OR category = :category)
        ORDER BY date DESC, createdAt DESC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getTransactionsPageSlim(
        type: String? = null,
        currency: String? = null,
        category: String? = null,
        limit: Int = 20,
        offset: Int = 0
    ): List<TransactionSlimTuple>

    @Query(
        """
        SELECT * FROM transactions
        WHERE (:type IS NULL OR type = :type)
          AND (:currency IS NULL OR currency = :currency)
          AND (:category IS NULL OR category = :category)
          AND (:searchLike IS NULL OR note LIKE :searchLike OR category LIKE :searchLike OR person LIKE :searchLike)
        ORDER BY date DESC, createdAt DESC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getTransactionsPageFiltered(
        type: String? = null,
        currency: String? = null,
        category: String? = null,
        searchLike: String? = null,
        limit: Int = 20,
        offset: Int = 0
    ): List<TransactionEntity>

    @Query("SELECT * FROM expenses ORDER BY date DESC, createdAt DESC")
    fun observeExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT amount, category, date, description, currency, method FROM expenses ORDER BY date DESC, createdAt DESC LIMIT :limit")
    suspend fun getRecentExpenseSummaries(limit: Int = 60): List<ExpenseSummaryTuple>

    @Query("SELECT COUNT(*) FROM expenses")
    fun observeExpenseCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun countTransactions(): Int

    @Query("SELECT COUNT(*) FROM debts")
    suspend fun countDebts(): Int

    @Query("SELECT * FROM transactions WHERE type = :type ORDER BY seq DESC LIMIT :limit OFFSET :offset")
    suspend fun getTransactionsByTypePage(type: String, limit: Int = 20, offset: Int = 0): List<TransactionEntity>

    @Query("SELECT seq FROM transactions WHERE id = :id")
    suspend fun getTransactionSeq(id: String): Long?

    @Query("UPDATE transactions SET category = :category WHERE id = :id")
    suspend fun updateTransactionCategory(id: String, category: String)

    @Query("UPDATE expenses SET category = :category WHERE id = :id")
    suspend fun updateExpenseCategory(id: String, category: String)

    @Query("UPDATE transactions SET category = :category WHERE id IN (:ids)")
    suspend fun updateTransactionsCategoryBulk(ids: List<String>, category: String)

    @Query("UPDATE expenses SET category = :category WHERE id IN (:ids)")
    suspend fun updateExpensesCategoryBulk(ids: List<String>, category: String)

    @Query("SELECT COALESCE(MAX(seq), 0) FROM transactions")
    suspend fun maxTransactionSeq(): Long

    @Query("SELECT * FROM debts")
    fun observeDebts(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM planned_purchases")
    fun observePlannedPurchases(): Flow<List<PlannedPurchaseEntity>>

    @Query("SELECT * FROM goals")
    fun observeGoals(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM budgets")
    fun observeBudgets(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM fx_log ORDER BY date ASC")
    fun observeFxLog(): Flow<List<FxLogEntity>>

    @Query("SELECT date FROM fx_log ORDER BY date DESC LIMIT 1 OFFSET :keepCount")
    suspend fun getFxLogCutoffDate(keepCount: Int = 365): String?

    @Query("DELETE FROM fx_log WHERE date <= :cutoffDate")
    suspend fun pruneFxLogBefore(cutoffDate: String): Int

    // --- AI Response Cache ---
    @Query("SELECT responseText, createdAtMs, expiresAtMs FROM ai_cache WHERE cacheKey = :key LIMIT 1")
    suspend fun getAiCacheEntry(key: String): AiCacheHit?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiCache(entry: AiCacheEntity)

    @Query("DELETE FROM ai_cache WHERE expiresAtMs < :nowMs")
    suspend fun pruneExpiredAiCache(nowMs: Long): Int

    @Query("SELECT COUNT(*) FROM ai_cache")
    suspend fun countAiCache(): Int

    // --- Telemetry / Error Events ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTelemetryEvent(event: TelemetryEventEntity)

    @Query("SELECT id, level, tag, message, timestampMs FROM telemetry_events ORDER BY timestampMs DESC LIMIT :limit")
    suspend fun getRecentTelemetrySummaries(limit: Int = 30): List<TelemetrySummaryTuple>

    @Query("SELECT COUNT(*) FROM telemetry_events WHERE level = 'ERROR'")
    suspend fun countErrorEvents(): Int

    @Query("DELETE FROM telemetry_events WHERE timestampMs < :cutoffMs")
    suspend fun pruneOldTelemetry(cutoffMs: Long): Int

    @Query("DELETE FROM telemetry_events WHERE id NOT IN (SELECT id FROM telemetry_events ORDER BY timestampMs DESC LIMIT :maxKeep)")
    suspend fun trimTelemetryToMax(maxKeep: Int = 100): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWallet(wallet: WalletEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWallets(wallets: List<WalletEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(tx: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(txs: List<TransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpenses(expenses: List<ExpenseEntity>)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: String)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpenseById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDebt(debt: DebtEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDebts(debts: List<DebtEntity>)

    @Query("DELETE FROM debts WHERE id = :id")
    suspend fun deleteDebtById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlannedPurchase(item: PlannedPurchaseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlannedPurchases(items: List<PlannedPurchaseEntity>)

    @Query("DELETE FROM planned_purchases WHERE id = :id")
    suspend fun deletePlannedPurchaseById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: GoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoals(goals: List<GoalEntity>)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun deleteGoalById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(budget: BudgetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudgets(budgets: List<BudgetEntity>)

    @Query("DELETE FROM budgets WHERE category = :category")
    suspend fun deleteBudgetByCategory(category: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFxLog(entry: FxLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFxLogs(entries: List<FxLogEntity>)

    @Query("DELETE FROM wallets")
    suspend fun clearWallets()

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("DELETE FROM expenses")
    suspend fun clearExpenses()

    @Query("DELETE FROM debts")
    suspend fun clearDebts()

    @Query("DELETE FROM planned_purchases")
    suspend fun clearPlannedPurchases()

    @Query("DELETE FROM goals")
    suspend fun clearGoals()

    @Query("DELETE FROM budgets")
    suspend fun clearBudgets()

    @Query("DELETE FROM fx_log")
    suspend fun clearFxLog()

    @Transaction
    suspend fun saveWalletsAndTransaction(
        wallets: List<WalletEntity>,
        tx: TransactionEntity,
        expense: ExpenseEntity? = null
    ) {
        upsertWallets(wallets)
        upsertTransaction(tx)
        if (expense != null) upsertExpense(expense)
    }

    @Transaction
    suspend fun saveExecutedPlannedPurchase(
        wallet: WalletEntity,
        tx: TransactionEntity,
        planId: String,
        expense: ExpenseEntity? = null
    ) {
        upsertWallet(wallet)
        upsertTransaction(tx)
        if (expense != null) upsertExpense(expense)
        deletePlannedPurchaseById(planId)
    }

    @Transaction
    suspend fun saveDebtAndOptionalTx(
        debt: DebtEntity,
        wallet: WalletEntity?,
        tx: TransactionEntity?
    ) {
        upsertDebt(debt)
        if (wallet != null) upsertWallet(wallet)
        if (tx != null) upsertTransaction(tx)
    }

    @Transaction
    suspend fun saveDebtPayment(
        wallet: WalletEntity,
        debt: DebtEntity,
        tx: TransactionEntity
    ) {
        upsertWallet(wallet)
        upsertDebt(debt)
        upsertTransaction(tx)
    }

    @Transaction
    suspend fun saveGoalDeposit(
        wallet: WalletEntity,
        goal: GoalEntity,
        tx: TransactionEntity
    ) {
        upsertWallet(wallet)
        upsertGoal(goal)
        upsertTransaction(tx)
    }

    @Transaction
    suspend fun undoTransactionAtomic(
        txId: String,
        wallets: List<WalletEntity>,
        deleteDebtId: String? = null,
        updatedDebt: DebtEntity? = null,
        updatedGoal: GoalEntity? = null
    ) {
        if (deleteDebtId != null) deleteDebtById(deleteDebtId)
        if (updatedDebt != null) upsertDebt(updatedDebt)
        if (updatedGoal != null) upsertGoal(updatedGoal)
        upsertWallets(wallets)
        deleteTransactionById(txId)
        deleteExpenseById(txId)
    }

    @Transaction
    suspend fun recategorizeTransactionAtomic(id: String, category: String) {
        updateTransactionCategory(id, category)
        updateExpenseCategory(id, category)
    }

    @Transaction
    suspend fun autoCategorizeBatch(updates: List<Pair<String, String>>) {
        // Group IDs by target category to eliminate N+1 individual UPDATE statements
        val grouped = updates.groupBy({ it.second }, { it.first })
        grouped.forEach { (category, ids) ->
            ids.chunked(200).forEach { chunk ->
                updateTransactionsCategoryBulk(chunk, category)
                updateExpensesCategoryBulk(chunk, category)
            }
        }
    }

    @Transaction
    suspend fun replaceAll(
        wallets: List<WalletEntity>,
        transactions: List<TransactionEntity>,
        expenses: List<ExpenseEntity>,
        debts: List<DebtEntity>,
        plans: List<PlannedPurchaseEntity>,
        goals: List<GoalEntity>,
        budgets: List<BudgetEntity>,
        fxLogs: List<FxLogEntity>
    ) {
        clearWallets()
        clearTransactions()
        clearExpenses()
        clearDebts()
        clearPlannedPurchases()
        clearGoals()
        clearBudgets()
        clearFxLog()

        // Bulk batch inserts instead of per-row N+1 loops
        if (wallets.isNotEmpty()) upsertWallets(wallets)
        if (transactions.isNotEmpty()) upsertTransactions(transactions)
        if (expenses.isNotEmpty()) upsertExpenses(expenses)
        if (debts.isNotEmpty()) upsertDebts(debts)
        if (plans.isNotEmpty()) upsertPlannedPurchases(plans)
        if (goals.isNotEmpty()) upsertGoals(goals)
        if (budgets.isNotEmpty()) upsertBudgets(budgets)
        if (fxLogs.isNotEmpty()) upsertFxLogs(fxLogs)
    }
}

data class AiCacheHit(
    val responseText: String,
    val createdAtMs: Long,
    val expiresAtMs: Long
)

data class TelemetrySummaryTuple(
    val id: String,
    val level: String,
    val tag: String,
    val message: String,
    val timestampMs: Long
)
