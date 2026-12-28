package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AdaptiveUsageStore
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.local.TelemetrySummaryTuple
import com.example.data.repository.ActionResult
import com.example.data.repository.AiAdviceUiState
import com.example.data.repository.AiAnalystRepository
import com.example.data.repository.AiOpsStatus
import com.example.data.repository.AiStreamEvent
import com.example.data.repository.CircuitBreakerState
import com.example.data.repository.DbHealthReport
import com.example.data.repository.FinanceRepository
import com.example.domain.engine.AdaptiveLearningEngine
import com.example.domain.engine.AdaptiveProfile
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.BudgetAlert
import com.example.domain.model.BudgetSuggestion
import com.example.domain.model.ChatMessage
import com.example.domain.model.CoachSummary
import com.example.domain.model.CurrencyCode
import com.example.domain.model.CurrencyShare
import com.example.domain.model.DebtRepaymentStats
import com.example.domain.model.DebtType
import com.example.domain.model.FinanceMetrics
import com.example.domain.model.FinanceState
import com.example.domain.model.FrequentTemplate
import com.example.domain.model.FxExposureReport
import com.example.domain.model.FxProtectionAlert
import com.example.domain.model.InsightItem
import com.example.domain.model.MonthlyComparisonReport
import com.example.domain.model.PurchaseActionPayload
import com.example.domain.model.PurchasePriority
import com.example.domain.model.RecurringPattern
import com.example.domain.model.ThemeMode
import com.example.domain.model.TransactionItem
import com.example.domain.model.TransactionType
import com.example.domain.model.WalletBalance
import com.example.domain.model.WalletMethod
import com.example.ops.CompressedMediaResult
import com.example.ops.DailyBackupInfo
import com.example.ops.DailyBackupManager
import com.example.ops.ErrorMonitor
import com.example.ops.MediaOptimizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ChartMode { LAST_7_DAYS, MONTH_WEEKLY }
enum class HistoryTypeFilter(val label: String) {
    ALL("الكل"),
    EXPENSE("مصروف"),
    INCOME("وارد"),
    TRANSFER("تحويل"),
    DEBT("ديون")
}

data class ChartBarPoint(
    val label: String,
    val valueDisplay: Double,
    val isCurrent: Boolean
)

data class SystemHealthUiState(
    val isLoading: Boolean = false,
    val checkedAtIso: String = "",
    val dbHealth: DbHealthReport? = null,
    val aiOpsStatus: AiOpsStatus = AiOpsStatus(
        circuitState = CircuitBreakerState.CLOSED,
        consecutiveFailures = 0,
        dailyRequestsUsed = 0,
        dailyRequestCap = 40,
        cacheHits = 0,
        cacheMisses = 0,
        memoryCacheSize = 0
    ),
    val dailyBackups: List<DailyBackupInfo> = emptyList(),
    val recentTelemetry: List<TelemetrySummaryTuple> = emptyList(),
    val sentryDsn: String = "",
    val sentryConfigured: Boolean = false,
    val lastBackupTestMessage: String? = null,
    val lastCleanupMessage: String? = null,
    val lastWebpTestMessage: String? = null
)

private data class CachedAnalyticsBundle(
    val financeState: FinanceState = FinanceState(),
    val storedExpenseCount: Int = 0,
    val metrics: FinanceMetrics = FinanceEngine.computeMetrics(FinanceState()),
    val budgetAlerts: List<BudgetAlert> = emptyList(),
    val insights: List<InsightItem> = emptyList(),
    val coachSummary: CoachSummary = FinanceEngine.computeSmartCoach(FinanceState(), FinanceEngine.computeMetrics(FinanceState())),
    val fxReports: List<FxExposureReport> = emptyList(),
    val fxProtectionAlert: FxProtectionAlert? = null,
    val currencyShares: List<CurrencyShare> = emptyList(),
    val frequentTemplates: List<FrequentTemplate> = emptyList(),
    val frequentExpenseNotes: List<String> = emptyList(),
    val recurringPatterns: List<RecurringPattern> = emptyList(),
    val budgetSuggestions: List<BudgetSuggestion> = emptyList(),
    val debtStats: DebtRepaymentStats = DebtRepaymentStats(0, null, emptyList()),
    val undocumentedExpenseCount: Int = 0,
    val uncategorizedSuggestions: List<TransactionItem> = emptyList(),
    val monthlyComparison: MonthlyComparisonReport = FinanceEngine.computeMonthlyComparison(FinanceState()),
    val adaptiveProfile: AdaptiveProfile = AdaptiveProfile()
)

data class MeezaniUiState(
    val financeState: FinanceState = FinanceState(),
    val metrics: FinanceMetrics = FinanceEngine.computeMetrics(FinanceState()),
    val budgetAlerts: List<BudgetAlert> = emptyList(),
    val insights: List<InsightItem> = emptyList(),
    val coachSummary: CoachSummary = FinanceEngine.computeSmartCoach(FinanceState(), FinanceEngine.computeMetrics(FinanceState())),
    val fxReports: List<FxExposureReport> = emptyList(),
    val fxProtectionAlert: FxProtectionAlert? = null,
    val currencyShares: List<CurrencyShare> = emptyList(),
    val frequentTemplates: List<FrequentTemplate> = emptyList(),
    val frequentExpenseNotes: List<String> = emptyList(),
    val recurringPatterns: List<RecurringPattern> = emptyList(),
    val budgetSuggestions: List<BudgetSuggestion> = emptyList(),
    val debtStats: DebtRepaymentStats = DebtRepaymentStats(0, null, emptyList()),
    val undocumentedExpenseCount: Int = 0,
    val uncategorizedSuggestions: List<TransactionItem> = emptyList(),
    val quickInput: String = "",
    val quickMethod: WalletMethod? = null,
    val quickPreviewText: String = "",
    val chartMode: ChartMode = ChartMode.LAST_7_DAYS,
    val chartBars: List<ChartBarPoint> = emptyList(),
    val chartTotalDisplay: Double = 0.0,
    val whatIfDailyDisplay: Double = 0.0,
    val historyQuery: String = "",
    val historyTypeFilter: HistoryTypeFilter = HistoryTypeFilter.ALL,
    val historyCategoryFilter: String = "",
    val historyCurrencyFilter: CurrencyCode? = null,
    val historyOnlyUndocumented: Boolean = false,
    val historyVisibleLimit: Int = 20,
    val storedExpenseCount: Int = 0,
    val chatMessages: List<ChatMessage> = emptyList(),
    val isAssistantBusy: Boolean = false,
    val aiAdviceState: AiAdviceUiState = AiAdviceUiState.Idle,
    val monthlyComparison: MonthlyComparisonReport = FinanceEngine.computeMonthlyComparison(FinanceState()),
    val adaptiveProfile: AdaptiveProfile = AdaptiveProfile()
)

class MeezaniViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val settingsStore = SettingsDataStore(application)
    private val adaptiveUsageStore = AdaptiveUsageStore(application)
    private val repository = FinanceRepository(database.financeDao(), settingsStore, application.applicationContext)
    private val aiRepository by lazy {
        AiAnalystRepository(application.applicationContext, database.financeDao())
    }

    private val _quickInput = MutableStateFlow("")
    private val _quickMethod = MutableStateFlow<WalletMethod?>(null)
    private val _chartMode = MutableStateFlow(ChartMode.LAST_7_DAYS)
    private val _whatIfDaily = MutableStateFlow(0.0)
    private val _historyQuery = MutableStateFlow("")
    private val _historyType = MutableStateFlow(HistoryTypeFilter.ALL)
    private val _historyCategory = MutableStateFlow("")
    private val _historyCurrency = MutableStateFlow<CurrencyCode?>(null)
    private val _historyOnlyUndocumented = MutableStateFlow(false)
    private val _historyVisibleLimit = MutableStateFlow(20)
    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    private val _isAssistantBusy = MutableStateFlow(false)
    private val _aiAdviceState = MutableStateFlow<AiAdviceUiState>(AiAdviceUiState.Idle)

    private val _healthState = MutableStateFlow(
        SystemHealthUiState(
            sentryDsn = ErrorMonitor.getSavedSentryDsn(application),
            sentryConfigured = ErrorMonitor.isSentryConfigured(application)
        )
    )
    val healthState: StateFlow<SystemHealthUiState> = _healthState.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    init {
        ErrorMonitor.install(application)
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.runRetentionCleanup() }
            runCatching {
                val state = repository.financeStateFlow.first()
                DailyBackupManager.ensureTodayBackup(application.applicationContext, state, force = false)
            }
        }
    }

    // Memoized analytics pipeline: runs ONLY when DB state or adaptive usage changes (not on every keystroke)
    private val _cachedAnalytics = combine(
        repository.financeStateFlow,
        repository.expenseCountFlow,
        adaptiveUsageStore.snapshot
    ) { state, expenseCount, usage -> Triple(state, expenseCount, usage) }
        .distinctUntilChanged()
        .map { (state, storedExpenseCount, usage) ->
            val metrics = FinanceEngine.computeMetrics(state)
            val templates = FinanceEngine.frequentTemplates(state.transactions, state)
            val recurring = FinanceEngine.detectRecurringPatterns(state)
            val adaptive = AdaptiveLearningEngine.buildProfile(
                state = state,
                frequentTemplates = templates,
                recurringPatterns = recurring,
                enabled = usage.enabled,
                totalInteractions = usage.totalInteractions,
                mostVisitedTabLabel = usage.mostVisitedTabLabel
            )
            CachedAnalyticsBundle(
                financeState = state,
                storedExpenseCount = storedExpenseCount,
                metrics = metrics,
                budgetAlerts = FinanceEngine.computeBudgetAlerts(state, metrics),
                insights = FinanceEngine.computeInsights(state, metrics),
                coachSummary = FinanceEngine.computeSmartCoach(state, metrics),
                fxReports = FinanceEngine.computeFxReports(state),
                fxProtectionAlert = FinanceEngine.computeFxProtectionAlert(state),
                currencyShares = FinanceEngine.computeCurrencyShares(state),
                frequentTemplates = if (adaptive.enabled) adaptive.timeMatchedTemplates else templates,
                frequentExpenseNotes = FinanceEngine.frequentExpenseNotes(state.transactions),
                recurringPatterns = recurring,
                budgetSuggestions = FinanceEngine.suggestBudgets(state, metrics),
                debtStats = FinanceEngine.computeDebtStats(state),
                undocumentedExpenseCount = state.transactions.count {
                    it.type == TransactionType.EXPENSE && it.note.isBlank()
                },
                uncategorizedSuggestions = FinanceEngine.uncategorizedSuggestions(state.transactions),
                monthlyComparison = FinanceEngine.computeMonthlyComparison(state),
                adaptiveProfile = adaptive
            )
        }
        .flowOn(Dispatchers.Default)

    private val _localUiControls = combine(
        _quickInput,
        _quickMethod,
        _chartMode,
        _whatIfDaily
    ) { qi, qm, cm, wi -> Quad(qi, qm, cm, wi) }

    private val _historyPrimaryControls = combine(
        _historyQuery,
        _historyType,
        _historyCategory
    ) { query, typeFilter, categoryFilter ->
        Triple(query, typeFilter, categoryFilter)
    }

    private val _historySecondaryControls = combine(
        _historyCurrency,
        _historyOnlyUndocumented,
        _historyVisibleLimit
    ) { currencyFilter, onlyUndocumented, visibleLimit ->
        Triple(currencyFilter, onlyUndocumented, visibleLimit)
    }

    private val _historyControls = combine(
        _historyPrimaryControls,
        _historySecondaryControls
    ) { (query, typeFilter, categoryFilter), (currencyFilter, onlyUndocumented, visibleLimit) ->
        HistoryControls(
            query = query,
            typeFilter = typeFilter,
            categoryFilter = categoryFilter,
            currencyFilter = currencyFilter,
            onlyUndocumented = onlyUndocumented,
            visibleLimit = visibleLimit
        )
    }

    private val _assistantState = combine(
        _chatMessages,
        _isAssistantBusy,
        _aiAdviceState
    ) { chat, busy, advice -> Triple(chat, busy, advice) }

    private var lastChartKey: String = ""
    private var lastChartResult: Pair<List<ChartBarPoint>, Double> = emptyList<ChartBarPoint>() to 0.0

    val uiState: StateFlow<MeezaniUiState> = combine(
        _cachedAnalytics,
        _localUiControls,
        _historyControls,
        _assistantState
    ) { analytics, uiCtrl, histCtrl, assistant ->
        val state = analytics.financeState
        val (chat, busy, adviceState) = assistant
        val preview = buildQuickPreview(uiCtrl.a, uiCtrl.b, state)

        val chartKey = "${uiCtrl.c.name}_${state.transactions.size}_${state.transactions.lastOrNull()?.createdAt}_${state.settings.displayCurrency}_${state.settings.fxTry}_${state.settings.fxSyp}"
        val (bars, totalDisp) = if (chartKey == lastChartKey) {
            lastChartResult
        } else {
            buildChartBars(uiCtrl.c, state).also {
                lastChartKey = chartKey
                lastChartResult = it
            }
        }

        MeezaniUiState(
            financeState = state,
            metrics = analytics.metrics,
            budgetAlerts = analytics.budgetAlerts,
            insights = analytics.insights,
            coachSummary = analytics.coachSummary,
            fxReports = analytics.fxReports,
            fxProtectionAlert = analytics.fxProtectionAlert,
            currencyShares = analytics.currencyShares,
            frequentTemplates = analytics.frequentTemplates,
            frequentExpenseNotes = analytics.frequentExpenseNotes,
            recurringPatterns = analytics.recurringPatterns,
            budgetSuggestions = analytics.budgetSuggestions,
            debtStats = analytics.debtStats,
            undocumentedExpenseCount = analytics.undocumentedExpenseCount,
            uncategorizedSuggestions = analytics.uncategorizedSuggestions,
            quickInput = uiCtrl.a,
            quickMethod = uiCtrl.b,
            quickPreviewText = preview,
            chartMode = uiCtrl.c,
            chartBars = bars,
            chartTotalDisplay = totalDisp,
            whatIfDailyDisplay = uiCtrl.d,
            historyQuery = histCtrl.query,
            historyTypeFilter = histCtrl.typeFilter,
            historyCategoryFilter = histCtrl.categoryFilter,
            historyCurrencyFilter = histCtrl.currencyFilter,
            historyOnlyUndocumented = histCtrl.onlyUndocumented,
            historyVisibleLimit = histCtrl.visibleLimit,
            storedExpenseCount = analytics.storedExpenseCount,
            chatMessages = chat,
            isAssistantBusy = busy,
            aiAdviceState = adviceState,
            monthlyComparison = analytics.monthlyComparison,
            adaptiveProfile = analytics.adaptiveProfile
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MeezaniUiState()
    )

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
    private data class HistoryControls(
        val query: String,
        val typeFilter: HistoryTypeFilter,
        val categoryFilter: String,
        val currencyFilter: CurrencyCode?,
        val onlyUndocumented: Boolean,
        val visibleLimit: Int
    )

    private fun buildQuickPreview(raw: String, forced: WalletMethod?, state: FinanceState): String {
        if (raw.isBlank()) return ""
        val parsed = FinanceEngine.parseQuickEntry(raw, state.settings.displayCurrency, state.transactions)
            ?: return "اكتب المبلغ أيضاً، مثال: فروج 2 كيلو 1080 سوري"
        val m = parsed.forcedMethod
            ?: forced
            ?: FinanceEngine.predictMethod(
                note = parsed.note,
                category = parsed.category,
                currency = parsed.currency,
                amount = parsed.amount,
                isIncome = parsed.isIncome,
                state = state
            )
        val kind = if (parsed.isIncome) "وارد" else "مصروف"
        val amtStr = FinanceEngine.formatCurrency(parsed.amount, parsed.currency)
        val methodStr = m?.let { " · ${it.arabicLabel}" } ?: ""
        val catStr = if (parsed.isIncome) "" else " · ${parsed.category}"
        val dateStr = if (parsed.date != FinanceEngine.todayStr()) " · أمس" else ""
        return "$kind · $amtStr$methodStr$catStr · ${parsed.note}$dateStr"
    }

    private fun buildChartBars(mode: ChartMode, state: FinanceState): Pair<List<ChartBarPoint>, Double> {
        val settings = state.settings
        if (mode == ChartMode.MONTH_WEEKLY) {
            val mk = FinanceEngine.monthKey()
            val (day, _) = FinanceEngine.currentDayAndMonthLength()
            val ranges = listOf(
                Triple("أسبوع 1", 1, 7),
                Triple("أسبوع 2", 8, 14),
                Triple("أسبوع 3", 15, 21),
                Triple("أسبوع 4+", 22, 31)
            )
            val bars = ranges.map { (label, a, b) ->
                val usd = state.transactions
                    .filter {
                        it.type == TransactionType.EXPENSE &&
                            it.date.startsWith(mk) &&
                            (it.date.drop(8).toIntOrNull() ?: 0) in a..b
                    }
                    .sumOf { FinanceEngine.txUsd(it, settings) }
                ChartBarPoint(label, FinanceEngine.inDisplayAmount(usd, settings), day in a..b)
            }
            val tot = bars.sumOf { it.valueDisplay }
            return if (bars.any { it.valueDisplay > 0 }) bars to tot else emptyList<ChartBarPoint>() to 0.0
        } else {
            val dayNames = listOf("الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")
            val bars = (6 downTo 0).map { i ->
                val ds = FinanceEngine.daysAgoStr(i)
                val usd = state.transactions
                    .filter { it.type == TransactionType.EXPENSE && it.date == ds }
                    .sumOf { FinanceEngine.txUsd(it, settings) }
                val idx = FinanceEngine.dayOfWeekIndex(ds).coerceIn(0, 6)
                ChartBarPoint(dayNames[idx].take(3), FinanceEngine.inDisplayAmount(usd, settings), i == 0)
            }
            val tot = bars.sumOf { it.valueDisplay }
            return if (bars.any { it.valueDisplay > 0 }) bars to tot else emptyList<ChartBarPoint>() to 0.0
        }
    }

    private fun emitResult(result: ActionResult, onSuccess: () -> Unit = {}) {
        when (result) {
            is ActionResult.Success -> {
                onSuccess()
                _toastEvents.tryEmit(result.message)
            }
            is ActionResult.Failure -> _toastEvents.tryEmit(result.message)
        }
    }

    fun showToast(msg: String) {
        _toastEvents.tryEmit(msg)
    }

    fun setQuickInput(text: String) {
        _quickInput.value = text
    }

    fun setQuickMethod(method: WalletMethod?) {
        _quickMethod.value = method
    }

    fun setChartMode(mode: ChartMode) {
        _chartMode.value = mode
    }

    fun setWhatIfDaily(value: Double) {
        _whatIfDaily.value = value.coerceAtLeast(0.0)
    }

    fun setHistoryQuery(query: String) {
        _historyQuery.value = query
        _historyVisibleLimit.value = 20
    }

    fun setHistoryType(filter: HistoryTypeFilter) {
        _historyType.value = filter
        _historyVisibleLimit.value = 20
    }

    fun setHistoryCategory(cat: String) {
        _historyCategory.value = cat
        _historyVisibleLimit.value = 20
    }

    fun setHistoryCurrency(cur: CurrencyCode?) {
        _historyCurrency.value = cur
        _historyVisibleLimit.value = 20
    }

    fun setHistoryOnlyUndocumented(only: Boolean) {
        _historyOnlyUndocumented.value = only
        _historyVisibleLimit.value = 20
        if (only) {
            _historyType.value = HistoryTypeFilter.EXPENSE
        }
    }

    fun loadMoreHistoryPage() {
        _historyVisibleLimit.value += 20
    }

    fun acceptBudgetSuggestion(suggestion: BudgetSuggestion) {
        viewModelScope.launch {
            emitResult(repository.saveBudget(suggestion.category, suggestion.suggestedAmount, suggestion.currency))
        }
    }

    fun submitQuickEntry() {
        val input = _quickInput.value
        val method = _quickMethod.value
        val state = uiState.value.financeState
        viewModelScope.launch {
            val res = repository.quickSave(input, method, state)
            emitResult(res) {
                adaptiveUsageStore.recordSmartSave()
                _quickInput.value = ""
            }
        }
    }

    fun addExpenseOrIncome(
        isExpense: Boolean,
        amount: Double,
        currency: CurrencyCode,
        method: WalletMethod,
        category: String,
        note: String,
        date: String,
        priceAmount: Double?,
        priceCurrency: CurrencyCode?,
        onDone: () -> Unit
    ) {
        val state = uiState.value.financeState
        viewModelScope.launch {
            val res = repository.addExpenseOrIncome(
                isExpense, amount, currency, method, category, note, date, priceAmount, priceCurrency, state
            )
            emitResult(res) {
                adaptiveUsageStore.recordSmartSave()
                onDone()
            }
        }
    }

    fun addTransfer(
        amount: Double,
        fromCurrency: CurrencyCode,
        toCurrency: CurrencyCode,
        fromMethod: WalletMethod,
        toMethod: WalletMethod,
        feePercent: Double,
        onDone: () -> Unit
    ) {
        val state = uiState.value.financeState
        viewModelScope.launch {
            val res = repository.addTransfer(amount, fromCurrency, toCurrency, fromMethod, toMethod, feePercent, state)
            emitResult(res, onDone)
        }
    }

    fun editTransaction(
        txId: String,
        newAmount: Double,
        newCurrency: CurrencyCode,
        newMethod: WalletMethod,
        newCategory: String?,
        newNote: String,
        newDate: String,
        onDone: () -> Unit
    ) {
        val state = uiState.value.financeState
        viewModelScope.launch {
            val res = repository.editTransaction(txId, newAmount, newCurrency, newMethod, newCategory, newNote, newDate, state)
            emitResult(res, onDone)
        }
    }

    fun undoTransaction(txId: String) {
        val state = uiState.value.financeState
        viewModelScope.launch {
            emitResult(repository.undoTransaction(txId, state))
        }
    }

    fun recategorizeTransaction(txId: String, category: String) {
        val state = uiState.value.financeState
        viewModelScope.launch {
            emitResult(repository.recategorizeTransaction(txId, category, state))
        }
    }

    fun autoCategorizeAll() {
        val state = uiState.value.financeState
        viewModelScope.launch(Dispatchers.Default) {
            emitResult(repository.autoCategorizeAll(state))
        }
    }

    fun addDebt(
        type: DebtType,
        person: String,
        amount: Double,
        currency: CurrencyCode,
        method: WalletMethod,
        dueDate: String?,
        affectWallet: Boolean,
        onDone: () -> Unit
    ) {
        val state = uiState.value.financeState
        viewModelScope.launch {
            val res = repository.addDebt(type, person, amount, currency, method, dueDate, affectWallet, state)
            emitResult(res, onDone)
        }
    }

    fun recordDebtPayment(debtId: String, amount: Double, method: WalletMethod, onDone: () -> Unit) {
        val state = uiState.value.financeState
        viewModelScope.launch {
            val res = repository.recordDebtPayment(debtId, amount, method, state)
            emitResult(res, onDone)
        }
    }

    fun deleteDebt(debtId: String) {
        viewModelScope.launch {
            repository.deleteDebt(debtId)
            _toastEvents.tryEmit("تم حذف سجل الدين")
        }
    }

    fun addPlannedPurchase(
        name: String,
        amount: Double,
        currency: CurrencyCode,
        priority: PurchasePriority,
        category: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            emitResult(repository.addPlannedPurchase(name, amount, currency, priority, category), onDone)
        }
    }

    fun executePlannedPurchase(planId: String) {
        val state = uiState.value.financeState
        viewModelScope.launch {
            emitResult(repository.executePlannedPurchase(planId, state))
        }
    }

    fun deletePlannedPurchase(planId: String) {
        viewModelScope.launch {
            repository.deletePlannedPurchase(planId)
        }
    }

    fun addSavingsGoal(
        name: String,
        target: Double,
        currency: CurrencyCode,
        deadline: String?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            emitResult(repository.addSavingsGoal(name, target, currency, deadline), onDone)
        }
    }

    fun depositToGoal(goalId: String, amount: Double, fromMethod: WalletMethod, onDone: () -> Unit) {
        val state = uiState.value.financeState
        viewModelScope.launch {
            emitResult(repository.depositToGoal(goalId, amount, fromMethod, state), onDone)
        }
    }

    fun deleteGoal(goalId: String) {
        viewModelScope.launch {
            repository.deleteGoal(goalId)
        }
    }

    fun saveBudget(category: String, amount: Double, currency: CurrencyCode, onDone: () -> Unit) {
        viewModelScope.launch {
            emitResult(repository.saveBudget(category, amount, currency), onDone)
        }
    }

    fun deleteBudget(category: String) {
        viewModelScope.launch {
            repository.deleteBudget(category)
            _toastEvents.tryEmit("تم حذف الميزانية")
        }
    }

    fun saveSettings(
        fxTry: Double,
        fxSyp: Double,
        displayCurrency: CurrencyCode,
        themeMode: ThemeMode,
        savingsPercent: Int
    ) {
        val current = uiState.value.financeState.settings
        viewModelScope.launch {
            emitResult(repository.saveSettings(fxTry, fxSyp, displayCurrency, themeMode, savingsPercent, current))
        }
    }

    fun updateWallets(wallets: Map<CurrencyCode, WalletBalance>) {
        viewModelScope.launch {
            emitResult(repository.updateWallets(wallets))
        }
    }

    fun setAiEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAiEnabled(enabled)
        }
    }

    // --- Background Job File Exports & Imports (Item 9) ---

    fun exportBackupJsonToUri(uri: Uri) {
        val state = uiState.value.financeState
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val json = FinanceEngine.exportBackupJson(state)
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("تعذر فتح الملف")
            }.onSuccess {
                _toastEvents.tryEmit("تم تصدير النسخة الاحتياطية في الخلفية ✓")
            }.onFailure { err ->
                ErrorMonitor.captureException("ExportBackupJson", err)
                _toastEvents.tryEmit("تعذر حفظ الملف")
            }
        }
    }

    fun importBackupJsonFromUri(uri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val json = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalArgumentException("ملف فارغ")
                if (json.isBlank()) throw IllegalArgumentException("ملف فارغ")
                repository.importBackupJson(json)
            }.getOrElse { err ->
                ErrorMonitor.captureException("ImportBackupJson", err)
                ActionResult.Failure("ملف غير صالح")
            }
            emitResult(result)
        }
    }

    fun exportTransactionsCsvToUri(uri: Uri) {
        val txs = uiState.value.financeState.transactions
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val csv = FinanceEngine.exportTransactionsCsv(txs)
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                } ?: error("تعذر فتح الملف")
            }.onSuccess {
                _toastEvents.tryEmit("تم تصدير ملف CSV في الخلفية ✓")
            }.onFailure { err ->
                ErrorMonitor.captureException("ExportCsv", err)
                _toastEvents.tryEmit("تعذر تصدير الملف")
            }
        }
    }

    fun exportMonthlyReportCsvToUri(uri: Uri) {
        val state = uiState.value.financeState
        val comp = uiState.value.monthlyComparison
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val csv = FinanceEngine.exportMonthlyReportCsv(state, comp)
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                } ?: error("تعذر فتح الملف")
            }.onSuccess {
                _toastEvents.tryEmit("تم تصدير التقرير الشهري ✓")
            }.onFailure { err ->
                ErrorMonitor.captureException("ExportMonthlyCsv", err)
                _toastEvents.tryEmit("تعذر تصدير التقرير")
            }
        }
    }

    fun buildMonthlyShareReportText(): String =
        FinanceEngine.buildMonthlyReportText(uiState.value.financeState, uiState.value.monthlyComparison)

    // --- Health Check, Backups, WebP Media, Cleanup, Quota & Sentry ---

    fun refreshHealthCheck() {
        val ctx = getApplication<Application>()
        _healthState.value = _healthState.value.copy(isLoading = true)
        viewModelScope.launch(Dispatchers.IO) {
            val dbHealth = repository.probeDatabaseHealth()
            val telemetry = repository.getRecentTelemetrySummaries(15)
            val backups = DailyBackupManager.listBackups(ctx)
            val aiOps = aiRepository.getAiOpsStatus()
            _healthState.value = _healthState.value.copy(
                isLoading = false,
                checkedAtIso = FinanceEngine.isoNow(),
                dbHealth = dbHealth,
                aiOpsStatus = aiOps,
                dailyBackups = backups,
                recentTelemetry = telemetry,
                sentryDsn = ErrorMonitor.getSavedSentryDsn(ctx),
                sentryConfigured = ErrorMonitor.isSentryConfigured(ctx)
            )
        }
    }

    fun createDailyBackupNow() {
        val ctx = getApplication<Application>()
        val state = uiState.value.financeState
        viewModelScope.launch(Dispatchers.IO) {
            val info = DailyBackupManager.ensureTodayBackup(ctx, state, force = true)
            _toastEvents.tryEmit(
                if (info != null) "تم إنشاء النسخة اليومية (${info.sizeBytes / 1024} KB) ✓"
                else "تعذر إنشاء النسخة"
            )
            refreshHealthCheck()
        }
    }

    fun testLatestBackupRestore() {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val json = DailyBackupManager.readLatestBackupJson(ctx)
            if (json == null) {
                _healthState.value = _healthState.value.copy(
                    lastBackupTestMessage = "لا توجد نسخة يومية بعد — أنشئ واحدة أولاً ثم جرّب."
                )
                return@launch
            }
            val verified = DailyBackupManager.verifyBackupIntegrity(json)
            val msg = verified.fold(
                onSuccess = { s ->
                    "اختبار الاستعادة ناجح ✓ (${s.transactionsCount} حركة، ${s.debtsCount} ديون، ${s.goalsCount} أهداف، ${s.budgetsCount} ميزانيات)"
                },
                onFailure = { err ->
                    ErrorMonitor.captureException("BackupVerifyTest", err)
                    "فشل اختبار الاستعادة: ملف النسخة تالف"
                }
            )
            _healthState.value = _healthState.value.copy(lastBackupTestMessage = msg)
        }
    }

    fun restoreLatestDailyBackup() {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val json = DailyBackupManager.readLatestBackupJson(ctx)
            if (json == null) {
                _toastEvents.tryEmit("لا توجد نسخة احتياطية يومية للاستعادة")
                return@launch
            }
            val res = repository.importBackupJson(json)
            emitResult(res)
            refreshHealthCheck()
        }
    }

    fun runManualCleanupNow() {
        viewModelScope.launch(Dispatchers.IO) {
            val res = repository.runRetentionCleanup()
            val msg = "تم حذف ${res.expiredAiCacheRemoved} كاش AI منتهي، ${res.prunedTelemetryRows} سجل قديم، ${res.prunedFxLogs} سعر صرف، ${res.deletedTempFiles} ملف مؤقت ✓"
            _healthState.value = _healthState.value.copy(lastCleanupMessage = msg)
            _toastEvents.tryEmit("تم تنظيف السجلات والبيانات المؤقتة ✓")
            refreshHealthCheck()
        }
    }

    fun compressReceiptImageToWebp(uri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val res: Result<CompressedMediaResult> = MediaOptimizer.compressUriToWebp(ctx, uri)
            val msg = res.fold(
                onSuccess = { r ->
                    val savedPct = if (r.originalBytes > 0) {
                        (100.0 - (r.compressedBytes * 100.0 / r.originalBytes)).toInt().coerceAtLeast(0)
                    } else 0
                    "تم التحويل إلى WebP ✓ (${r.width}×${r.height}، ${r.originalBytes / 1024}KB ← ${r.compressedBytes / 1024}KB، توفير $savedPct٪، الجودة ${r.qualityUsed})"
                },
                onFailure = { err ->
                    ErrorMonitor.captureException("WebPCompress", err)
                    "تعذر ضغط الصورة: ${err.localizedMessage ?: "خطأ غير معروف"}"
                }
            )
            _healthState.value = _healthState.value.copy(lastWebpTestMessage = msg)
        }
    }

    fun resetAiCircuitBreaker() {
        aiRepository.resetCircuitBreaker()
        _toastEvents.tryEmit("تمت إعادة ضبط قاطع الحماية للمحلل الذكي ✓")
        refreshHealthCheck()
    }

    fun updateAiDailyCap(cap: Int) {
        aiRepository.setDailyQuotaCap(cap)
        _toastEvents.tryEmit("تم ضبط الحد اليومي للذكاء الاصطناعي: $cap طلباً ✓")
        refreshHealthCheck()
    }

    fun saveSentryDsn(dsn: String) {
        val ctx = getApplication<Application>()
        val ok = ErrorMonitor.saveSentryDsn(ctx, dsn)
        _toastEvents.tryEmit(
            if (ok) "تم حفظ إعدادات مراقبة الأخطاء (Sentry) ✓"
            else "صيغة Sentry DSN غير صالحة"
        )
        refreshHealthCheck()
    }

    fun sendTestMonitorEvent() {
        ErrorMonitor.captureWarning("HealthCheckTest", "اختبار نظام مراقبة الأخطاء والتنبيهات")
        _toastEvents.tryEmit("تم تسجيل حدث مراقبة اختباري ✓")
        refreshHealthCheck()
    }

    // --- Assistant ---

    fun clearChat() {
        _chatMessages.value = emptyList()
    }

    fun addAssistantPurchaseToPlans(payload: PurchaseActionPayload) {
        viewModelScope.launch {
            emitResult(
                repository.addPlannedPurchase(
                    payload.name,
                    payload.amount,
                    payload.currency,
                    payload.priority,
                    payload.category
                )
            ) {
                _toastEvents.tryEmit("أُضيفت إلى خطط الشراء")
            }
        }
    }

    fun buyAssistantPurchaseNow(payload: PurchaseActionPayload) {
        val state = uiState.value.financeState
        viewModelScope.launch {
            emitResult(
                repository.buyFromAssistant(
                    payload.name,
                    payload.amount,
                    payload.currency,
                    payload.category,
                    state
                )
            )
        }
    }

    fun requestAiExpenseAdvice() {
        if (_aiAdviceState.value is AiAdviceUiState.Loading) return
        val state = uiState.value.financeState
        if (!state.settings.aiEnabled) {
            _aiAdviceState.value = AiAdviceUiState.Error(
                "المحلل الذكي متوقف حالياً. فعّله من الإعدادات للحصول على نصائح Gemini."
            )
            return
        }
        if (!isNetworkAvailable()) {
            _aiAdviceState.value = AiAdviceUiState.Error(
                "لا يوجد اتصال بالإنترنت حالياً لتحليل المصاريف عبر Gemini."
            )
            return
        }

        _aiAdviceState.value = AiAdviceUiState.Loading
        viewModelScope.launch {
            val expenses = withContext(Dispatchers.IO) {
                repository.getRecentExpenseSummaries(60)
            }
            val result = aiRepository.generateStructuredExpenseAdvice(
                state = state,
                storedExpenses = expenses
            )
            result.onSuccess { advice ->
                _aiAdviceState.value = AiAdviceUiState.Success(advice)
            }.onFailure { err ->
                _aiAdviceState.value = AiAdviceUiState.Error(
                    err.localizedMessage ?: "تعذر تحليل المصاريف حالياً."
                )
            }
        }
    }

    fun askAssistant(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isBlank() || _isAssistantBusy.value) return

        val state = uiState.value.financeState
        val localReply = FinanceEngine.answerLocally(query, state)
        val userMsg = ChatMessage(id = FinanceEngine.uid(), isUser = true, userText = query)

        val useCloudAi = state.settings.aiEnabled && isNetworkAvailable()
        if (!useCloudAi) {
            val botMsg = ChatMessage(
                id = FinanceEngine.uid(),
                isUser = false,
                localReply = localReply
            )
            _chatMessages.value = (_chatMessages.value + userMsg + botMsg).takeLast(24)
            return
        }

        val botId = FinanceEngine.uid()
        val loadingMsg = ChatMessage(
            id = botId,
            isUser = false,
            isLoading = true,
            localReply = localReply
        )
        val historySnapshot = _chatMessages.value
        _chatMessages.value = (historySnapshot + userMsg + loadingMsg).takeLast(24)
        _isAssistantBusy.value = true

        val hint = if (localReply.actionPayload != null) {
            (listOf(localReply.title) + localReply.lines).joinToString(" ")
        } else {
            ""
        }

        viewModelScope.launch {
            try {
                val storedExpenses = withContext(Dispatchers.IO) {
                    repository.getRecentExpenseSummaries(60)
                }
                aiRepository.streamAnalysis(
                    query = query,
                    history = historySnapshot,
                    state = state,
                    storedExpenses = storedExpenses,
                    localHint = hint
                ).collect { event ->
                    when (event) {
                        is AiStreamEvent.Streaming -> {
                            updateBotMessage(botId) {
                                it.copy(
                                    isLoading = false,
                                    isStreaming = true,
                                    aiText = event.text,
                                    aiError = null
                                )
                            }
                        }
                        is AiStreamEvent.Success -> {
                            updateBotMessage(botId) {
                                it.copy(
                                    isLoading = false,
                                    isStreaming = false,
                                    aiText = event.text,
                                    aiError = null
                                )
                            }
                        }
                        is AiStreamEvent.Error -> {
                            updateBotMessage(botId) {
                                it.copy(
                                    isLoading = false,
                                    isStreaming = false,
                                    aiText = null,
                                    aiError = event.message
                                )
                            }
                        }
                    }
                }
            } finally {
                _isAssistantBusy.value = false
            }
        }
    }

    private fun updateBotMessage(botId: String, transform: (ChatMessage) -> ChatMessage) {
        _chatMessages.value = _chatMessages.value.map { msg ->
            if (msg.id == botId) transform(msg) else msg
        }
    }

    fun recordTabVisit(route: String) {
        adaptiveUsageStore.recordTabVisit(route)
    }

    fun setSmartAdaptationEnabled(enabled: Boolean) {
        adaptiveUsageStore.setEnabled(enabled)
        _toastEvents.tryEmit(
            if (enabled) "تم تفعيل التطوّر الذكي حسب استخدامك"
            else "تم إيقاف التكيّف التلقائي مؤقتاً"
        )
    }

    fun resetAdaptiveMemory() {
        adaptiveUsageStore.resetMemory()
        _toastEvents.tryEmit("تم تصفير ذاكرة عادات التصفّح بنجاح")
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
