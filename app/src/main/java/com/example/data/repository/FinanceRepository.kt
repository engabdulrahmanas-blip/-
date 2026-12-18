package com.example.data.repository

import android.content.Context
import com.example.data.local.BudgetEntity
import com.example.data.local.DebtEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ExpenseSummaryTuple
import com.example.data.local.FinanceDao
import com.example.data.local.FxLogEntity
import com.example.data.local.GoalEntity
import com.example.data.local.PlannedPurchaseEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.TelemetrySummaryTuple
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionSlimTuple
import com.example.data.local.WalletEntity
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.CategoryBudgetItem
import com.example.domain.model.CurrencyCode
import com.example.domain.model.DebtItem
import com.example.domain.model.DebtType
import com.example.domain.model.FinanceSettings
import com.example.domain.model.FinanceState
import com.example.domain.model.FxLogEntry
import com.example.domain.model.PlannedPurchaseItem
import com.example.domain.model.PurchasePriority
import com.example.domain.model.SavingsGoalItem
import com.example.domain.model.ThemeMode
import com.example.domain.model.TransactionItem
import com.example.domain.model.TransactionType
import com.example.domain.model.WalletBalance
import com.example.domain.model.WalletMethod
import com.example.ops.DailyBackupManager
import com.example.widget.MeezaniWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.io.File

sealed class ActionResult {
    data class Success(val message: String) : ActionResult()
    data class Failure(val message: String) : ActionResult()
}

data class RetentionCleanupResult(
    val expiredAiCacheRemoved: Int,
    val prunedFxLogs: Int,
    val prunedTelemetryRows: Int,
    val deletedTempFiles: Int
)

data class DbHealthReport(
    val pingOk: Boolean,
    val pingLatencyMs: Long,
    val walEnabled: Boolean,
    val transactionCount: Int,
    val debtCount: Int,
    val aiCacheEntries: Int,
    val errorEventCount: Int,
    val dbSizeKb: Long,
    val walSizeKb: Long
)

class FinanceRepository(
    private val dao: FinanceDao,
    private val settingsStore: SettingsDataStore,
    private val appContext: Context? = null
) {
    private suspend fun notifyWidgets() {
        appContext?.let { MeezaniWidgetUpdater.updateAll(it) }
    }
    private val coreCollectionsFlow = combine(
        dao.observeWallets(),
        dao.observeTransactions(),
        dao.observeDebts(),
        dao.observePlannedPurchases(),
        dao.observeGoals()
    ) { wallets, txs, debts, plans, goals ->
        CoreCollections(wallets, txs, debts, plans, goals)
    }

    val financeStateFlow: Flow<FinanceState> = combine(
        settingsStore.settingsFlow,
        coreCollectionsFlow,
        dao.observeBudgets(),
        dao.observeFxLog()
    ) { settings, core, budgets, fxLog ->
        val walletMap = CurrencyCode.entries.associateWith { c ->
            core.wallets.firstOrNull { it.currency == c.name }?.toDomain() ?: WalletBalance(c)
        }
        FinanceState(
            settings = settings,
            wallets = walletMap,
            transactions = core.txs.map { it.toDomain() },
            debts = core.debts.map { it.toDomain() },
            plannedPurchases = core.plans.map { it.toDomain() },
            goals = core.goals.map { it.toDomain() },
            budgets = budgets.associate { it.category to it.toDomain() },
            fxLog = fxLog.map { it.toDomain() }
        )
    }

    val expenseCountFlow: Flow<Int> = dao.observeExpenseCount()

    // Projection-only (no unused id/createdAt columns)
    suspend fun getRecentExpenseSummaries(limit: Int = 60): List<ExpenseSummaryTuple> =
        dao.getRecentExpenseSummaries(limit)

    // True DB pagination (20 rows per page)
    suspend fun getTransactionsPageSlim(
        type: TransactionType? = null,
        currency: CurrencyCode? = null,
        category: String? = null,
        page: Int = 0,
        pageSize: Int = 20
    ): List<TransactionSlimTuple> {
        val offset = (page.coerceAtLeast(0)) * pageSize.coerceIn(1, 50)
        return dao.getTransactionsPageSlim(
            type = type?.key,
            currency = currency?.name,
            category = category?.ifBlank { null },
            limit = pageSize,
            offset = offset
        )
    }

    suspend fun getTransactionsPageFiltered(
        type: TransactionType? = null,
        currency: CurrencyCode? = null,
        category: String? = null,
        query: String? = null,
        page: Int = 0,
        pageSize: Int = 20
    ): List<TransactionItem> {
        val offset = (page.coerceAtLeast(0)) * pageSize.coerceIn(1, 50)
        val cleanQuery = query?.trim()?.takeIf { it.isNotEmpty() }?.let { "%$it%" }
        return dao.getTransactionsPageFiltered(
            type = type?.key,
            currency = currency?.name,
            category = category?.ifBlank { null },
            searchLike = cleanQuery,
            limit = pageSize,
            offset = offset
        ).map { it.toDomain() }
    }

    suspend fun probeDatabaseHealth(): DbHealthReport = withContext(Dispatchers.IO) {
        val startNs = System.nanoTime()
        val pingOk = runCatching { dao.ping() == 1 }.getOrDefault(false)
        val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
        val txCount = runCatching { dao.countTransactions() }.getOrDefault(0)
        val debtCount = runCatching { dao.countDebts() }.getOrDefault(0)
        val cacheCount = runCatching { dao.countAiCache() }.getOrDefault(0)
        val errCount = runCatching { dao.countErrorEvents() }.getOrDefault(0)
        val dbFile = appContext?.getDatabasePath("meezani_finance.db")
        val walFile = dbFile?.let { File("${it.absolutePath}-wal") }
        DbHealthReport(
            pingOk = pingOk,
            pingLatencyMs = latencyMs,
            walEnabled = true,
            transactionCount = txCount,
            debtCount = debtCount,
            aiCacheEntries = cacheCount,
            errorEventCount = errCount,
            dbSizeKb = (dbFile?.takeIf { it.exists() }?.length() ?: 0L) / 1024L,
            walSizeKb = (walFile?.takeIf { it.exists() }?.length() ?: 0L) / 1024L
        )
    }

    suspend fun getRecentTelemetrySummaries(limit: Int = 20): List<TelemetrySummaryTuple> =
        dao.getRecentTelemetrySummaries(limit)

    suspend fun runRetentionCleanup(
        nowMs: Long = System.currentTimeMillis()
    ): RetentionCleanupResult = withContext(Dispatchers.IO) {
        val expiredAi = runCatching { dao.pruneExpiredAiCache(nowMs) }.getOrDefault(0)
        val fxCutoff = runCatching { dao.getFxLogCutoffDate(365) }.getOrNull()
        val prunedFx = if (fxCutoff != null) {
            runCatching { dao.pruneFxLogBefore(fxCutoff) }.getOrDefault(0)
        } else 0
        val telemetryCutoffMs = nowMs - 14L * 86_400_000L
        val prunedOldTel = runCatching { dao.pruneOldTelemetry(telemetryCutoffMs) }.getOrDefault(0)
        val trimmedTel = runCatching { dao.trimTelemetryToMax(100) }.getOrDefault(0)
        val deletedTemp = appContext?.let { ctx ->
            val tempCutoff = nowMs - 7L * 86_400_000L
            var removed = 0
            ctx.cacheDir?.listFiles()?.forEach { f ->
                if (f.isFile && f.lastModified() < tempCutoff && f.delete()) {
                    removed++
                }
            }
            removed += DailyBackupManager.pruneOldBackups(ctx, maxKeep = 7)
            removed
        } ?: 0
        RetentionCleanupResult(
            expiredAiCacheRemoved = expiredAi,
            prunedFxLogs = prunedFx,
            prunedTelemetryRows = prunedOldTel + trimmedTel,
            deletedTempFiles = deletedTemp
        )
    }

    private data class CoreCollections(
        val wallets: List<WalletEntity>,
        val txs: List<TransactionEntity>,
        val debts: List<DebtEntity>,
        val plans: List<PlannedPurchaseEntity>,
        val goals: List<GoalEntity>
    )

    private suspend fun nextSeq(): Long = dao.maxTransactionSeq() + 1L

    suspend fun quickSave(
        rawInput: String,
        preferredMethod: WalletMethod?,
        state: FinanceState
    ): ActionResult {
        val parsed = FinanceEngine.parseQuickEntry(
            raw = rawInput,
            displayCurrency = state.settings.displayCurrency,
            transactions = state.transactions
        ) ?: return ActionResult.Failure("اكتب المبلغ مع الوصف، مثال: قهوة 3 دولار")

        val type = if (parsed.isIncome) TransactionType.INCOME else TransactionType.EXPENSE
        val c = parsed.currency
        val method = parsed.forcedMethod
            ?: preferredMethod
            ?: FinanceEngine.predictMethod(
                note = parsed.note,
                category = parsed.category,
                currency = c,
                amount = parsed.amount,
                isIncome = parsed.isIncome,
                state = state
            )

        val wb = state.wallets[c] ?: WalletBalance(c)
        if (type == TransactionType.EXPENSE && (method == null || wb.amountFor(method) < parsed.amount)) {
            val methodHint = method?.let { " (${it.arabicLabel})" } ?: ""
            return ActionResult.Failure("الرصيد غير كافٍ في ${c.arabicName}$methodHint. غيّر الوسيلة أو حدّث الأرصدة")
        }
        val finalMethod = method ?: WalletMethod.CASH

        val delta = if (type == TransactionType.INCOME) parsed.amount else -parsed.amount
        val updatedWallet = wb.updated(finalMethod, wb.amountFor(finalMethod) + delta)

        val tx = TransactionItem(
            id = FinanceEngine.uid(),
            type = type,
            amount = parsed.amount,
            currency = c,
            method = finalMethod,
            usdValue = FinanceEngine.toUsd(parsed.amount, c, state.settings),
            date = parsed.date,
            createdAt = FinanceEngine.isoNow(),
            category = if (type == TransactionType.EXPENSE) parsed.category else null,
            note = parsed.note,
            fxSnapshotTry = state.settings.fxTry,
            fxSnapshotSyp = state.settings.fxSyp
        )
        dao.saveWalletsAndTransaction(
            wallets = listOf(WalletEntity.fromDomain(updatedWallet)),
            tx = TransactionEntity.fromDomain(tx, nextSeq()),
            expense = ExpenseEntity.fromTransaction(tx)
        )
        settingsStore.updateLastMethod(c, finalMethod)
        notifyWidgets()

        val updatedState = state.copy(
            wallets = state.wallets + (c to updatedWallet),
            transactions = state.transactions + tx
        )
        val metrics = FinanceEngine.computeMetrics(updatedState)
        val todayStr = FinanceEngine.todayStr()
        val todaySpent = updatedState.transactions
            .filter { it.type == TransactionType.EXPENSE && it.date == todayStr }
            .sumOf { FinanceEngine.txUsd(it, updatedState.settings) }

        val msg = if (type == TransactionType.INCOME) {
            "تم تسجيل الوارد ✓ (${finalMethod.arabicLabel})"
        } else if (metrics.safeDailyUsd > 0 && updatedState.settings.rate(updatedState.settings.displayCurrency) > 0) {
            val leftToday = (metrics.safeDailyUsd - todaySpent).coerceAtLeast(0.0)
            "تم (${finalMethod.arabicLabel}) ✓ · المتبقي اليوم ≈ ${FinanceEngine.formatDisplayFromUsd(leftToday, updatedState.settings)}"
        } else {
            "تم تسجيل المصروف ✓"
        }
        return ActionResult.Success(msg)
    }

    suspend fun addExpenseOrIncome(
        isExpense: Boolean,
        amount: Double,
        currency: CurrencyCode,
        method: WalletMethod,
        category: String,
        note: String,
        date: String,
        priceAmount: Double?,
        priceCurrency: CurrencyCode?,
        state: FinanceState
    ): ActionResult {
        if (amount <= 0.0) return ActionResult.Failure("أدخل مبلغاً صحيحاً")
        val wb = state.wallets[currency] ?: WalletBalance(currency)
        if (isExpense && wb.amountFor(method) < amount) {
            return ActionResult.Failure("الرصيد غير كافٍ في هذه المحفظة")
        }
        val delta = if (isExpense) -amount else amount
        val updatedWallet = wb.updated(method, wb.amountFor(method) + delta)

        val tx = TransactionItem(
            id = FinanceEngine.uid(),
            type = if (isExpense) TransactionType.EXPENSE else TransactionType.INCOME,
            amount = amount,
            currency = currency,
            method = method,
            usdValue = FinanceEngine.toUsd(amount, currency, state.settings),
            date = date.ifBlank { FinanceEngine.todayStr() },
            createdAt = FinanceEngine.isoNow(),
            category = if (isExpense) category else null,
            note = note.trim().ifBlank { if (!isExpense) "مبلغ وارد" else "" },
            priceAmount = if (isExpense && priceAmount != null && priceAmount > 0) priceAmount else null,
            priceCurrency = if (isExpense && priceAmount != null && priceAmount > 0) priceCurrency else null,
            fxSnapshotTry = state.settings.fxTry,
            fxSnapshotSyp = state.settings.fxSyp
        )
        dao.saveWalletsAndTransaction(
            wallets = listOf(WalletEntity.fromDomain(updatedWallet)),
            tx = TransactionEntity.fromDomain(tx, nextSeq()),
            expense = ExpenseEntity.fromTransaction(tx)
        )
        settingsStore.updateLastMethod(currency, method)
        notifyWidgets()
        return ActionResult.Success("تم الحفظ ✓")
    }

    suspend fun addTransfer(
        amount: Double,
        fromCurrency: CurrencyCode,
        toCurrency: CurrencyCode,
        fromMethod: WalletMethod,
        toMethod: WalletMethod,
        feePercent: Double,
        state: FinanceState
    ): ActionResult {
        if (amount <= 0.0) return ActionResult.Failure("أدخل مبلغاً صحيحاً")
        val converted = FinanceEngine.convert(amount, fromCurrency, toCurrency, state.settings)
            ?: return ActionResult.Failure("أدخل أسعار الصرف أولاً")
        val fromWb = state.wallets[fromCurrency] ?: WalletBalance(fromCurrency)
        if (fromWb.amountFor(fromMethod) < amount) {
            return ActionResult.Failure("الرصيد غير كافٍ")
        }
        val net = converted * (1.0 - feePercent.coerceIn(0.0, 99.0) / 100.0)
        if (fromCurrency == toCurrency && fromMethod == toMethod) {
            return ActionResult.Failure("اختر محفظة أو عملة مختلفة للتحويل")
        }

        val updatedWallets = if (fromCurrency == toCurrency) {
            val updated = fromWb
                .updated(fromMethod, fromWb.amountFor(fromMethod) - amount)
                .let { it.updated(toMethod, it.amountFor(toMethod) + net) }
            listOf(WalletEntity.fromDomain(updated))
        } else {
            val toWb = state.wallets[toCurrency] ?: WalletBalance(toCurrency)
            listOf(
                WalletEntity.fromDomain(fromWb.updated(fromMethod, fromWb.amountFor(fromMethod) - amount)),
                WalletEntity.fromDomain(toWb.updated(toMethod, toWb.amountFor(toMethod) + net))
            )
        }

        val tx = TransactionItem(
            id = FinanceEngine.uid(),
            type = TransactionType.TRANSFER,
            amount = amount,
            currency = fromCurrency,
            method = fromMethod,
            usdValue = FinanceEngine.toUsd(amount, fromCurrency, state.settings),
            date = FinanceEngine.todayStr(),
            createdAt = FinanceEngine.isoNow(),
            targetAmount = net,
            targetCurrency = toCurrency,
            targetMethod = toMethod,
            feePercent = feePercent,
            fxSnapshotTry = state.settings.fxTry,
            fxSnapshotSyp = state.settings.fxSyp
        )
        dao.saveWalletsAndTransaction(updatedWallets, TransactionEntity.fromDomain(tx, nextSeq()))
        notifyWidgets()
        return ActionResult.Success("تم التحويل ✓")
    }

    suspend fun editTransaction(
        txId: String,
        newAmount: Double,
        newCurrency: CurrencyCode,
        newMethod: WalletMethod,
        newCategory: String?,
        newNote: String,
        newDate: String,
        state: FinanceState
    ): ActionResult {
        if (newAmount <= 0.0) return ActionResult.Failure("أدخل مبلغاً صحيحاً")
        val old = state.transactions.firstOrNull { it.id == txId }
            ?: return ActionResult.Failure("الحركة غير موجودة")
        if (old.type != TransactionType.EXPENSE && old.type != TransactionType.INCOME) {
            return ActionResult.Failure("لا يمكن تعديل هذا النوع من الحركات")
        }

        val sign = if (old.type == TransactionType.EXPENSE) 1.0 else -1.0
        val tempWallets = state.wallets.toMutableMap()
        val oldWb = tempWallets[old.currency] ?: WalletBalance(old.currency)
        tempWallets[old.currency] = oldWb.updated(old.method, oldWb.amountFor(old.method) + sign * old.amount)

        val targetWb = tempWallets[newCurrency] ?: WalletBalance(newCurrency)
        val afterTarget = targetWb.amountFor(newMethod) - sign * newAmount
        tempWallets[newCurrency] = targetWb.updated(newMethod, afterTarget)

        if (tempWallets[newCurrency]!!.amountFor(newMethod) < 0.0 ||
            tempWallets[old.currency]!!.amountFor(old.method) < 0.0
        ) {
            return ActionResult.Failure("الرصيد لا يكفي لهذا التعديل")
        }

        val walletsToSave = buildList {
            add(WalletEntity.fromDomain(tempWallets[old.currency]!!))
            if (newCurrency != old.currency) {
                add(WalletEntity.fromDomain(tempWallets[newCurrency]!!))
            }
        }

        val newUsd = if (newAmount != old.amount || newCurrency != old.currency) {
            FinanceEngine.toUsd(newAmount, newCurrency, state.settings)
        } else {
            old.usdValue
        }
        val seq = dao.getTransactionSeq(txId) ?: nextSeq()
        val updated = old.copy(
            amount = newAmount,
            currency = newCurrency,
            method = newMethod,
            usdValue = newUsd,
            date = newDate.ifBlank { old.date },
            note = newNote.trim(),
            category = if (old.type == TransactionType.EXPENSE) (newCategory ?: old.category) else null
        )
        dao.saveWalletsAndTransaction(
            wallets = walletsToSave,
            tx = TransactionEntity.fromDomain(updated, seq),
            expense = ExpenseEntity.fromTransaction(updated)
        )
        notifyWidgets()
        return ActionResult.Success("تم تعديل الحركة وتحديث الرصيد")
    }

    suspend fun undoTransaction(txId: String, state: FinanceState): ActionResult {
        val t = state.transactions.firstOrNull { it.id == txId }
            ?: return ActionResult.Failure("الحركة غير موجودة")
        val wallets = state.wallets.toMutableMap()

        fun adjustWallet(c: CurrencyCode, m: WalletMethod, delta: Double) {
            val wb = wallets[c] ?: WalletBalance(c)
            val upd = wb.updated(m, wb.amountFor(m) + delta)
            wallets[c] = upd
        }

        var deleteDebtId: String? = null
        var updatedDebt: DebtEntity? = null

        when (t.type) {
            TransactionType.EXPENSE -> adjustWallet(t.currency, t.method, t.amount)
            TransactionType.INCOME -> adjustWallet(t.currency, t.method, -t.amount)
            TransactionType.TRANSFER -> {
                adjustWallet(t.currency, t.method, t.amount)
                val tc = t.targetCurrency ?: t.currency
                val tm = t.targetMethod ?: t.method
                val ta = t.targetAmount ?: t.amount
                adjustWallet(tc, tm, -ta)
            }
            TransactionType.LOAN_OUT -> {
                adjustWallet(t.currency, t.method, t.amount)
                deleteDebtId = t.debtId
            }
            TransactionType.DEBT_PAYMENT -> {
                t.debtId?.let { debtId ->
                    state.debts.firstOrNull { it.id == debtId }?.let { debt ->
                        updatedDebt = DebtEntity.fromDomain(debt.copy(remaining = debt.remaining + t.amount))
                    }
                }
                val delta = if (t.debtType == DebtType.RECEIVABLE) -t.amount else t.amount
                adjustWallet(t.currency, t.method, delta)
            }
        }

        val updatedGoal = t.goalId?.let { goalId ->
            state.goals.firstOrNull { it.id == goalId }?.let { goal ->
                GoalEntity.fromDomain(goal.copy(saved = (goal.saved - t.amount).coerceAtLeast(0.0)))
            }
        }

        dao.undoTransactionAtomic(
            txId = txId,
            wallets = wallets.values.map { WalletEntity.fromDomain(it) },
            deleteDebtId = deleteDebtId,
            updatedDebt = updatedDebt,
            updatedGoal = updatedGoal
        )
        notifyWidgets()
        return ActionResult.Success("تم التراجع وإعادة الرصيد")
    }

    suspend fun recategorizeTransaction(txId: String, category: String, state: FinanceState): ActionResult {
        if (state.transactions.none { it.id == txId }) return ActionResult.Failure("الحركة غير موجودة")
        dao.recategorizeTransactionAtomic(txId, category)
        notifyWidgets()
        return ActionResult.Success("تم تغيير الفئة ✓")
    }

    suspend fun autoCategorizeAll(state: FinanceState): ActionResult {
        val learnedIndex = FinanceEngine.buildLearnedCategoryIndex(state.transactions)
        val list = FinanceEngine.uncategorizedSuggestions(state.transactions)
        val updates = list.mapNotNull { tx ->
            val guessed = FinanceEngine.guessCategoryWithIndex(tx.note, learnedIndex)
            if (guessed != "أخرى") tx.id to guessed else null
        }
        if (updates.isNotEmpty()) {
            dao.autoCategorizeBatch(updates)
            notifyWidgets()
        }
        return ActionResult.Success("تم تصنيف ${updates.size} حركات بنجاح ✓")
    }

    suspend fun addDebt(
        type: DebtType,
        person: String,
        amount: Double,
        currency: CurrencyCode,
        method: WalletMethod,
        dueDate: String?,
        affectWallet: Boolean,
        state: FinanceState
    ): ActionResult {
        val cleanPerson = person.trim()
        if (cleanPerson.isBlank() || amount <= 0.0) {
            return ActionResult.Failure("أدخل اسماً ومبلغاً")
        }
        val wb = state.wallets[currency] ?: WalletBalance(currency)
        if (type == DebtType.RECEIVABLE && affectWallet && wb.amountFor(method) < amount) {
            return ActionResult.Failure("الرصيد غير كافٍ")
        }
        val id = FinanceEngine.uid()
        val debt = DebtItem(
            id = id,
            type = type,
            person = cleanPerson,
            total = amount,
            remaining = amount,
            currency = currency,
            date = FinanceEngine.todayStr(),
            dueDate = dueDate?.ifBlank { null },
            disbursed = type == DebtType.RECEIVABLE && affectWallet,
            disbursementMethod = method,
            createdAt = FinanceEngine.isoNow()
        )
        val updatedWallet = if (affectWallet) {
            val delta = if (type == DebtType.RECEIVABLE) -amount else amount
            WalletEntity.fromDomain(wb.updated(method, wb.amountFor(method) + delta))
        } else null
        val txEntity = if (affectWallet && type == DebtType.RECEIVABLE) {
            val tx = TransactionItem(
                id = FinanceEngine.uid(),
                type = TransactionType.LOAN_OUT,
                amount = amount,
                currency = currency,
                method = method,
                usdValue = FinanceEngine.toUsd(amount, currency, state.settings),
                date = FinanceEngine.todayStr(),
                createdAt = FinanceEngine.isoNow(),
                person = cleanPerson,
                debtId = id,
                note = "تسليم سلفة",
                fxSnapshotTry = state.settings.fxTry,
                fxSnapshotSyp = state.settings.fxSyp
            )
            TransactionEntity.fromDomain(tx, nextSeq())
        } else null
        dao.saveDebtAndOptionalTx(
            debt = DebtEntity.fromDomain(debt),
            wallet = updatedWallet,
            tx = txEntity
        )
        notifyWidgets()
        return ActionResult.Success("تم تسجيل الدين")
    }

    suspend fun recordDebtPayment(
        debtId: String,
        rawAmount: Double,
        method: WalletMethod,
        state: FinanceState
    ): ActionResult {
        val debt = state.debts.firstOrNull { it.id == debtId }
            ?: return ActionResult.Failure("الدين غير موجود")
        val amount = rawAmount.coerceAtMost(debt.remaining)
        if (amount <= 0.0) return ActionResult.Failure("مبلغ غير صحيح")
        val wb = state.wallets[debt.currency] ?: WalletBalance(debt.currency)
        if (debt.type == DebtType.PAYABLE && wb.amountFor(method) < amount) {
            return ActionResult.Failure("الرصيد غير كافٍ")
        }
        val delta = if (debt.type == DebtType.RECEIVABLE) amount else -amount
        val tx = TransactionItem(
            id = FinanceEngine.uid(),
            type = TransactionType.DEBT_PAYMENT,
            amount = amount,
            currency = debt.currency,
            method = method,
            usdValue = FinanceEngine.toUsd(amount, debt.currency, state.settings),
            date = FinanceEngine.todayStr(),
            createdAt = FinanceEngine.isoNow(),
            person = debt.person,
            debtId = debt.id,
            debtType = debt.type,
            fxSnapshotTry = state.settings.fxTry,
            fxSnapshotSyp = state.settings.fxSyp
        )
        dao.saveDebtPayment(
            wallet = WalletEntity.fromDomain(wb.updated(method, wb.amountFor(method) + delta)),
            debt = DebtEntity.fromDomain(debt.copy(remaining = FinanceEngine.round2((debt.remaining - amount).coerceAtLeast(0.0)))),
            tx = TransactionEntity.fromDomain(tx, nextSeq())
        )
        notifyWidgets()
        return ActionResult.Success("تم تسجيل الدفعة")
    }

    suspend fun deleteDebt(debtId: String) {
        dao.deleteDebtById(debtId)
        notifyWidgets()
    }

    suspend fun addPlannedPurchase(
        name: String,
        amount: Double,
        currency: CurrencyCode,
        priority: PurchasePriority,
        category: String
    ): ActionResult {
        val cleanName = name.trim()
        if (cleanName.isBlank() || amount <= 0.0) return ActionResult.Failure("أدخل الاسم والتكلفة")
        dao.upsertPlannedPurchase(
            PlannedPurchaseEntity.fromDomain(
                PlannedPurchaseItem(
                    id = FinanceEngine.uid(),
                    name = cleanName,
                    amount = amount,
                    currency = currency,
                    priority = priority,
                    category = category
                )
            )
        )
        notifyWidgets()
        return ActionResult.Success("تم حساب الوقت المناسب")
    }

    suspend fun executePlannedPurchase(planId: String, state: FinanceState): ActionResult {
        val plan = state.plannedPurchases.firstOrNull { it.id == planId }
            ?: return ActionResult.Failure("الخطة غير موجودة")
        val method = FinanceEngine.pickMethod(plan.currency, plan.amount, isIncome = false, state = state)
            ?: return ActionResult.Failure("الرصيد غير كافٍ بنفس العملة؛ حوّل أولاً من صفحة الصرافة")
        val wb = state.wallets[plan.currency] ?: WalletBalance(plan.currency)
        val updatedWallet = WalletEntity.fromDomain(wb.updated(method, wb.amountFor(method) - plan.amount))

        val tx = TransactionItem(
            id = FinanceEngine.uid(),
            type = TransactionType.EXPENSE,
            amount = plan.amount,
            currency = plan.currency,
            method = method,
            usdValue = FinanceEngine.toUsd(plan.amount, plan.currency, state.settings),
            date = FinanceEngine.todayStr(),
            createdAt = FinanceEngine.isoNow(),
            category = plan.category.ifBlank { "أخرى" },
            note = plan.name,
            fxSnapshotTry = state.settings.fxTry,
            fxSnapshotSyp = state.settings.fxSyp
        )
        dao.saveExecutedPlannedPurchase(
            wallet = updatedWallet,
            tx = TransactionEntity.fromDomain(tx, nextSeq()),
            planId = planId,
            expense = ExpenseEntity.fromTransaction(tx)
        )
        notifyWidgets()
        return ActionResult.Success("سُجّل كمصروف وخُصم من ${method.arabicLabel}")
    }

    suspend fun buyFromAssistant(
        name: String,
        amount: Double,
        currency: CurrencyCode,
        category: String,
        state: FinanceState
    ): ActionResult {
        val method = FinanceEngine.pickMethod(currency, amount, isIncome = false, state = state)
            ?: return ActionResult.Failure("الرصيد غير كافٍ بنفس العملة؛ حوّل أولاً من صفحة الصرافة")
        val wb = state.wallets[currency] ?: WalletBalance(currency)
        val updatedWallet = WalletEntity.fromDomain(wb.updated(method, wb.amountFor(method) - amount))
        val tx = TransactionItem(
            id = FinanceEngine.uid(),
            type = TransactionType.EXPENSE,
            amount = amount,
            currency = currency,
            method = method,
            usdValue = FinanceEngine.toUsd(amount, currency, state.settings),
            date = FinanceEngine.todayStr(),
            createdAt = FinanceEngine.isoNow(),
            category = category.ifBlank { "أخرى" },
            note = name,
            fxSnapshotTry = state.settings.fxTry,
            fxSnapshotSyp = state.settings.fxSyp
        )
        dao.saveWalletsAndTransaction(
            wallets = listOf(updatedWallet),
            tx = TransactionEntity.fromDomain(tx, nextSeq()),
            expense = ExpenseEntity.fromTransaction(tx)
        )
        notifyWidgets()
        return ActionResult.Success("سُجّل كمصروف وخُصم من ${method.arabicLabel}")
    }

    suspend fun deletePlannedPurchase(planId: String) {
        dao.deletePlannedPurchaseById(planId)
        notifyWidgets()
    }

    suspend fun addSavingsGoal(
        name: String,
        target: Double,
        currency: CurrencyCode,
        deadline: String?
    ): ActionResult {
        val cleanName = name.trim()
        if (cleanName.isBlank() || target <= 0.0) return ActionResult.Failure("أدخل الاسم والمبلغ")
        dao.upsertGoal(
            GoalEntity.fromDomain(
                SavingsGoalItem(
                    id = FinanceEngine.uid(),
                    name = cleanName,
                    target = target,
                    currency = currency,
                    saved = 0.0,
                    deadline = deadline?.ifBlank { null }
                )
            )
        )
        notifyWidgets()
        return ActionResult.Success("تمت إضافة الهدف")
    }

    suspend fun depositToGoal(
        goalId: String,
        amount: Double,
        fromMethod: WalletMethod,
        state: FinanceState
    ): ActionResult {
        if (amount <= 0.0) return ActionResult.Failure("مبلغ غير صحيح")
        val goal = state.goals.firstOrNull { it.id == goalId }
            ?: return ActionResult.Failure("الهدف غير موجود")
        val wb = state.wallets[goal.currency] ?: WalletBalance(goal.currency)
        if (wb.amountFor(fromMethod) < amount) return ActionResult.Failure("الرصيد غير كافٍ")

        val updatedWallet = wb
            .updated(fromMethod, wb.amountFor(fromMethod) - amount)
            .let { it.updated(WalletMethod.STASH, it.stash + amount) }

        val tx = TransactionItem(
            id = FinanceEngine.uid(),
            type = TransactionType.TRANSFER,
            amount = amount,
            currency = goal.currency,
            method = fromMethod,
            usdValue = FinanceEngine.toUsd(amount, goal.currency, state.settings),
            date = FinanceEngine.todayStr(),
            createdAt = FinanceEngine.isoNow(),
            targetAmount = amount,
            targetCurrency = goal.currency,
            targetMethod = WalletMethod.STASH,
            feePercent = 0.0,
            goalId = goal.id,
            note = "ادخار: ${goal.name}",
            fxSnapshotTry = state.settings.fxTry,
            fxSnapshotSyp = state.settings.fxSyp
        )
        dao.saveGoalDeposit(
            wallet = WalletEntity.fromDomain(updatedWallet),
            goal = GoalEntity.fromDomain(goal.copy(saved = FinanceEngine.round2(goal.saved + amount))),
            tx = TransactionEntity.fromDomain(tx, nextSeq())
        )
        notifyWidgets()
        return ActionResult.Success("تم الإيداع")
    }

    suspend fun deleteGoal(goalId: String) {
        dao.deleteGoalById(goalId)
        notifyWidgets()
    }

    suspend fun saveBudget(category: String, amount: Double, currency: CurrencyCode): ActionResult {
        if (amount <= 0.0) return ActionResult.Failure("أدخل مبلغاً صحيحاً")
        dao.upsertBudget(BudgetEntity.fromDomain(CategoryBudgetItem(category, amount, currency)))
        notifyWidgets()
        return ActionResult.Success("تم حفظ الميزانية")
    }

    suspend fun deleteBudget(category: String) {
        dao.deleteBudgetByCategory(category)
        notifyWidgets()
    }

    suspend fun saveSettings(
        fxTry: Double,
        fxSyp: Double,
        displayCurrency: CurrencyCode,
        themeMode: ThemeMode,
        savingsPercent: Int,
        currentSettings: FinanceSettings
    ): ActionResult {
        val newSettings = currentSettings.copy(
            fxTry = fxTry.coerceAtLeast(0.0),
            fxSyp = fxSyp.coerceAtLeast(0.0),
            displayCurrency = displayCurrency,
            themeMode = themeMode,
            savingsPercent = savingsPercent.coerceIn(0, 100),
            initialBalancesSet = true
        )
        settingsStore.updateSettings(newSettings)
        dao.upsertFxLog(FxLogEntity(FinanceEngine.todayStr(), newSettings.fxTry, newSettings.fxSyp))
        notifyWidgets()
        return ActionResult.Success("تم حفظ الإعدادات")
    }

    suspend fun updateWallets(wallets: Map<CurrencyCode, WalletBalance>): ActionResult {
        dao.upsertWallets(wallets.values.map { WalletEntity.fromDomain(it) })
        settingsStore.markInitialBalancesPrompted()
        notifyWidgets()
        return ActionResult.Success("تم تحديث الأرصدة")
    }

    suspend fun setAiEnabled(enabled: Boolean) {
        settingsStore.setAiEnabled(enabled)
    }

    suspend fun importBackupJson(json: String): ActionResult {
        return try {
            val imported = FinanceEngine.parseBackupJson(json)
            settingsStore.updateSettings(imported.settings)
            dao.replaceAll(
                wallets = imported.wallets.values.map { WalletEntity.fromDomain(it) },
                transactions = imported.transactions.mapIndexed { i, t -> TransactionEntity.fromDomain(t, i.toLong() + 1L) },
                expenses = imported.transactions.mapNotNull { ExpenseEntity.fromTransaction(it) },
                debts = imported.debts.map { DebtEntity.fromDomain(it) },
                plans = imported.plannedPurchases.map { PlannedPurchaseEntity.fromDomain(it) },
                goals = imported.goals.map { GoalEntity.fromDomain(it) },
                budgets = imported.budgets.values.map { BudgetEntity.fromDomain(it) },
                fxLogs = imported.fxLog.map { FxLogEntity.fromDomain(it) }
            )
            notifyWidgets()
            ActionResult.Success("تم الاستيراد بنجاح ✓")
        } catch (e: Exception) {
            com.example.ops.ErrorMonitor.captureException("FinanceRepository.importBackup", e)
            ActionResult.Failure("ملف غير صالح")
        }
    }
}
