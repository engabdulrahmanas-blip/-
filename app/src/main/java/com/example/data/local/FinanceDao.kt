package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {
    @Query("SELECT * FROM wallets")
    fun observeWallets(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM transactions ORDER BY seq ASC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM expenses ORDER BY date DESC, createdAt DESC")
    fun observeExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY date DESC, createdAt DESC LIMIT :limit")
    suspend fun getRecentExpenses(limit: Int = 60): List<ExpenseEntity>

    @Query("SELECT COUNT(*) FROM expenses")
    fun observeExpenseCount(): Flow<Int>

    @Query("SELECT * FROM transactions WHERE type = :type ORDER BY seq DESC")
    fun observeTransactionsByType(type: String): Flow<List<TransactionEntity>>

    @Query("SELECT seq FROM transactions WHERE id = :id")
    suspend fun getTransactionSeq(id: String): Long?

    @Query("UPDATE transactions SET category = :category WHERE id = :id")
    suspend fun updateTransactionCategory(id: String, category: String)

    @Query("UPDATE expenses SET category = :category WHERE id = :id")
    suspend fun updateExpenseCategory(id: String, category: String)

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

    @Query("DELETE FROM debts WHERE id = :id")
    suspend fun deleteDebtById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlannedPurchase(item: PlannedPurchaseEntity)

    @Query("DELETE FROM planned_purchases WHERE id = :id")
    suspend fun deletePlannedPurchaseById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: GoalEntity)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun deleteGoalById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE category = :category")
    suspend fun deleteBudgetByCategory(category: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFxLog(entry: FxLogEntity)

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
        updates.forEach { (id, category) ->
            updateTransactionCategory(id, category)
            updateExpenseCategory(id, category)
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

        upsertWallets(wallets)
        upsertTransactions(transactions)
        upsertExpenses(expenses)
        debts.forEach { upsertDebt(it) }
        plans.forEach { upsertPlannedPurchase(it) }
        goals.forEach { upsertGoal(it) }
        budgets.forEach { upsertBudget(it) }
        fxLogs.forEach { upsertFxLog(it) }
    }
}
