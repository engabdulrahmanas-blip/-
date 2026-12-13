package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.repository.ActionResult
import com.example.data.repository.AiAdviceUiState
import com.example.data.repository.AiAnalystRepository
import com.example.data.repository.AiStreamEvent
import com.example.data.repository.FinanceRepository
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
import com.example.shamcash.ShamCashParser
import com.example.shamcash.ShamCashPendingStore
import com.example.shamcash.ShamCashTransferDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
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

sealed interface ShamCashImportUiState {
    data object Idle : ShamCashImportUiState
    data object Parsing : ShamCashImportUiState
    data class Ready(
        val draft: ShamCashTransferDraft,
        val duplicateTx: TransactionItem?
    ) : ShamCashImportUiState
    data class Error(val message: String) : ShamCashImportUiState
}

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
    val quickMethod: WalletMethod? = null, // null == auto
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
    val storedExpenseCount: Int = 0,
    val chatMessages: List<ChatMessage> = emptyList(),
    val isAssistantBusy: Boolean = false,
    val aiAdviceState: AiAdviceUiState = AiAdviceUiState.Idle,
    val monthlyComparison: MonthlyComparisonReport = FinanceEngine.computeMonthlyComparison(FinanceState())
)

class MeezaniViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val settingsStore = SettingsDataStore(application)
    private val repository = FinanceRepository(database.financeDao(), settingsStore, application.applicationContext)
    private val aiRepository by lazy { AiAnalystRepository() }

    private val _quickInput = MutableStateFlow("")
    private val _quickMethod = MutableStateFlow<WalletMethod?>(null)
    private val _chartMode = MutableStateFlow(ChartMode.LAST_7_DAYS)
    private val _whatIfDaily = MutableStateFlow(0.0)
    private val _historyQuery = MutableStateFlow("")
    private val _historyType = MutableStateFlow(HistoryTypeFilter.ALL)
    private val _historyCategory = MutableStateFlow("")
    private val _historyCurrency = MutableStateFlow<CurrencyCode?>(null)
    private val _historyOnlyUndocumented = MutableStateFlow(false)
    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    private val _isAssistantBusy = MutableStateFlow(false)
    private val _aiAdviceState = MutableStateFlow<AiAdviceUiState>(AiAdviceUiState.Idle)
    private val _shamCashImportState = MutableStateFlow<ShamCashImportUiState>(ShamCashImportUiState.Idle)
    val shamCashImportState: StateFlow<ShamCashImportUiState> = _shamCashImportState.asStateFlow()

    val shamCashPending: StateFlow<List<ShamCashTransferDraft>> = ShamCashPendingStore.pendingFlow
    val shamCashAutoRecord: StateFlow<Boolean> = ShamCashPendingStore.autoRecordIncomingFlow
    val shamCashLastNotification: StateFlow<String> = ShamCashPendingStore.lastCapturedTextFlow

    init {
        ShamCashPendingStore.refresh(application)
    }

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val _localUiControls = combine(
        _quickInput,
        _quickMethod,
        _chartMode,
        _whatIfDaily
    ) { qi, qm, cm, wi -> Quad(qi, qm, cm, wi) }

    private val _historyControls = combine(
        _historyQuery,
        _historyType,
        _historyCategory,
        _historyCurrency,
        _historyOnlyUndocumented
    ) { hq, ht, hcat, hcur, hUndoc -> HistoryControls(hq, ht, hcat, hcur, hUndoc) }

    private val _repoData = combine(
        repository.financeStateFlow,
        repository.expenseCountFlow
    ) { state, expenseCount -> state to expenseCount }

    private val _assistantState = combine(
        _chatMessages,
        _isAssistantBusy,
        _aiAdviceState
    ) { chat, busy, advice -> Triple(chat, busy, advice) }

    val uiState: StateFlow<MeezaniUiState> = combine(
        _repoData,
        _localUiControls,
        _historyControls,
        _assistantState
    ) { repoPair, uiCtrl, histCtrl, assistant ->
        val (state, storedExpenseCount) = repoPair
        val (chat, busy, adviceState) = assistant
        val metrics = FinanceEngine.computeMetrics(state)
        val preview = buildQuickPreview(uiCtrl.a, uiCtrl.b, state)
        val (bars, totalDisp) = buildChartBars(uiCtrl.c, state)

        MeezaniUiState(
            financeState = state,
            metrics = metrics,
            budgetAlerts = FinanceEngine.computeBudgetAlerts(state, metrics),
            insights = FinanceEngine.computeInsights(state, metrics),
            coachSummary = FinanceEngine.computeSmartCoach(state, metrics),
            fxReports = FinanceEngine.computeFxReports(state),
            fxProtectionAlert = FinanceEngine.computeFxProtectionAlert(state),
            currencyShares = FinanceEngine.computeCurrencyShares(state),
            frequentTemplates = FinanceEngine.frequentTemplates(state.transactions, state),
            frequentExpenseNotes = FinanceEngine.frequentExpenseNotes(state.transactions),
            recurringPatterns = FinanceEngine.detectRecurringPatterns(state),
            budgetSuggestions = FinanceEngine.suggestBudgets(state, metrics),
            debtStats = FinanceEngine.computeDebtStats(state),
            undocumentedExpenseCount = state.transactions.count {
                it.type == TransactionType.EXPENSE && it.note.isBlank()
            },
            uncategorizedSuggestions = FinanceEngine.uncategorizedSuggestions(state.transactions),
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
            storedExpenseCount = storedExpenseCount,
            chatMessages = chat,
            isAssistantBusy = busy,
            aiAdviceState = adviceState,
            monthlyComparison = FinanceEngine.computeMonthlyComparison(state)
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
        val onlyUndocumented: Boolean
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
    }

    fun setHistoryType(filter: HistoryTypeFilter) {
        _historyType.value = filter
    }

    fun setHistoryCategory(cat: String) {
        _historyCategory.value = cat
    }

    fun setHistoryCurrency(cur: CurrencyCode?) {
        _historyCurrency.value = cur
    }

    fun setHistoryOnlyUndocumented(only: Boolean) {
        _historyOnlyUndocumented.value = only
        if (only) {
            _historyType.value = HistoryTypeFilter.EXPENSE
        }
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
            emitResult(res) { _quickInput.value = "" }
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
            emitResult(res, onDone)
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
        viewModelScope.launch {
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

    fun importBackupJson(json: String) {
        viewModelScope.launch {
            emitResult(repository.importBackupJson(json))
        }
    }

    fun exportBackupJson(): String = FinanceEngine.exportBackupJson(uiState.value.financeState)

    fun exportTransactionsCsv(): String = FinanceEngine.exportTransactionsCsv(uiState.value.financeState.transactions)

    fun buildMonthlyShareReportText(): String =
        FinanceEngine.buildMonthlyReportText(uiState.value.financeState, uiState.value.monthlyComparison)

    fun exportMonthlyReportCsv(): String =
        FinanceEngine.exportMonthlyReportCsv(uiState.value.financeState, uiState.value.monthlyComparison)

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
            val expenses = repository.getRecentExpensesFromDb(60)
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
                val storedExpenses = repository.getRecentExpensesFromDb(60)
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

    private fun isNetworkAvailable(): Boolean {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    // --- Sham Cash Auto-Import (PDF/Image Receipt Share + Incoming Notification Capture) ---

    fun refreshShamCashPending() {
        val appCtx = getApplication<Application>().applicationContext
        ShamCashPendingStore.refresh(appCtx)
        if (!ShamCashPendingStore.autoRecordIncomingFlow.value) return

        val pendingIncoming = ShamCashPendingStore.pendingFlow.value.filter { !it.isExpense }
        if (pendingIncoming.isEmpty()) return

        viewModelScope.launch {
            val currentTxs = uiState.value.financeState.transactions
            var importedCount = 0
            for (draft in pendingIncoming) {
                val currentState = uiState.value.financeState
                val duplicate = ShamCashParser.findDuplicateByReference(draft.referenceNumber, currentState.transactions)
                if (duplicate != null) {
                    ShamCashPendingStore.remove(appCtx, draft.id)
                    continue
                }
                val res = repository.addExpenseOrIncome(
                    isExpense = false,
                    amount = draft.amount,
                    currency = draft.currency,
                    method = WalletMethod.ELECTRONIC,
                    category = "وارد",
                    note = draft.buildDefaultNote(),
                    date = draft.date,
                    priceAmount = null,
                    priceCurrency = null,
                    state = currentState
                )
                if (res is ActionResult.Success) {
                    ShamCashPendingStore.remove(appCtx, draft.id)
                    importedCount++
                }
            }
            if (importedCount > 0) {
                _toastEvents.tryEmit(
                    if (importedCount == 1) "تم تسجيل وارد شام كاش تلقائياً في المحفظة الإلكترونية ✓"
                    else "تم تسجيل $importedCount حوالات واردة من شام كاش تلقائياً ✓"
                )
            }
        }
    }

    fun setShamCashAutoRecord(enabled: Boolean) {
        val appCtx = getApplication<Application>().applicationContext
        ShamCashPendingStore.setAutoRecordIncoming(appCtx, enabled)
        if (enabled) {
            refreshShamCashPending()
        }
        _toastEvents.tryEmit(
            if (enabled) "تم تفعيل التسجيل التلقائي الفوري للوارد من شام كاش ✓"
            else "سيُعرض الوارد للمراجعة السريعة قبل الحفظ"
        )
    }

    fun importShamCashReceiptUri(uri: Uri, mimeType: String? = null) {
        viewModelScope.launch {
            _shamCashImportState.value = ShamCashImportUiState.Parsing
            val appCtx = getApplication<Application>().applicationContext
            val bitmap = withContext(Dispatchers.IO) {
                ShamCashParser.renderReceiptUriToBitmap(appCtx, uri, mimeType)
            }
            if (bitmap == null) {
                _shamCashImportState.value = ShamCashImportUiState.Error(
                    "تعذر فتح ملف الإيصال. تأكد أنه ملف PDF أو صورة صالحة من شام كاش."
                )
                return@launch
            }

            if (!isNetworkAvailable()) {
                bitmap.recycle()
                _shamCashImportState.value = ShamCashImportUiState.Error(
                    "تحتاج قراءة إيصال PDF/الصورة إلى اتصال بالإنترنت. يمكنك الإدخال يدوياً الآن أو المحاولة عند توفر الإنترنت."
                )
                return@launch
            }

            val state = uiState.value.financeState
            val result = try {
                aiRepository.parseShamCashReceiptBitmap(bitmap, state)
            } finally {
                bitmap.recycle()
            }

            result.fold(
                onSuccess = { draft ->
                    val dup = ShamCashParser.findDuplicateByReference(draft.referenceNumber, state.transactions)
                    _shamCashImportState.value = ShamCashImportUiState.Ready(draft, dup)
                },
                onFailure = { err ->
                    _shamCashImportState.value = ShamCashImportUiState.Error(
                        err.localizedMessage ?: "تعذر قراءة إيصال شام كاش."
                    )
                }
            )
        }
    }

    fun importShamCashSharedText(rawText: String) {
        val state = uiState.value.financeState
        val draft = ShamCashParser.parseShamCashText(
            rawText = rawText,
            source = "نص تحويل شام كاش",
            state = state
        )
        if (draft == null) {
            _shamCashImportState.value = ShamCashImportUiState.Error(
                "لم يتم العثور على مبلغ وعملة واضحين في النص المشترك."
            )
            return
        }
        val dup = ShamCashParser.findDuplicateByReference(draft.referenceNumber, state.transactions)
        _shamCashImportState.value = ShamCashImportUiState.Ready(draft, dup)
    }

    fun openPendingShamCashForReview(draft: ShamCashTransferDraft) {
        val state = uiState.value.financeState
        val enriched = draft.copy(
            suggestedCategory = ShamCashParser.suggestCategory(
                counterparty = draft.counterparty,
                receiptNote = draft.receiptNote,
                isExpense = draft.isExpense,
                state = state
            )
        )
        val dup = ShamCashParser.findDuplicateByReference(draft.referenceNumber, state.transactions)
        _shamCashImportState.value = ShamCashImportUiState.Ready(enriched, dup)
    }

    fun confirmShamCashDraft(
        draft: ShamCashTransferDraft,
        isExpense: Boolean,
        amount: Double,
        currency: CurrencyCode,
        category: String,
        note: String,
        date: String
    ) {
        viewModelScope.launch {
            val res = repository.addExpenseOrIncome(
                isExpense = isExpense,
                amount = amount,
                currency = currency,
                method = WalletMethod.ELECTRONIC,
                category = category,
                note = note,
                date = date,
                priceAmount = null,
                priceCurrency = null,
                state = uiState.value.financeState
            )
            when (res) {
                is ActionResult.Success -> {
                    _toastEvents.tryEmit(res.message)
                    ShamCashPendingStore.remove(getApplication<Application>().applicationContext, draft.id)
                    _shamCashImportState.value = ShamCashImportUiState.Idle
                }
                is ActionResult.Failure -> {
                    _toastEvents.tryEmit(res.message)
                }
            }
        }
    }

    fun quickConfirmPendingShamCash(draft: ShamCashTransferDraft) {
        val state = uiState.value.financeState
        val category = ShamCashParser.suggestCategory(draft.counterparty, draft.receiptNote, draft.isExpense, state)
        confirmShamCashDraft(
            draft = draft,
            isExpense = draft.isExpense,
            amount = draft.amount,
            currency = draft.currency,
            category = category,
            note = draft.buildDefaultNote(),
            date = draft.date
        )
    }

    fun dismissPendingShamCash(draftId: String) {
        ShamCashPendingStore.remove(getApplication<Application>().applicationContext, draftId)
        _toastEvents.tryEmit("تم تجاهل الحوالة الملتقطة")
    }

    fun dismissShamCashImport() {
        _shamCashImportState.value = ShamCashImportUiState.Idle
    }
}
