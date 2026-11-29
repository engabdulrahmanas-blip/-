package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.DebtItem
import com.example.domain.model.SavingsGoalItem
import com.example.domain.model.TransactionItem
import com.example.firebase.configureAppCheck
import com.example.ui.screens.AddDebtDialog
import com.example.ui.screens.AddGoalDialog
import com.example.ui.screens.AddPlanDialog
import com.example.ui.screens.AddTransactionSheet
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.BudgetDialog
import com.example.ui.screens.DebtsScreen
import com.example.ui.screens.DepositGoalDialog
import com.example.ui.screens.EditTransactionDialog
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PayDebtDialog
import com.example.ui.screens.PlansScreen
import com.example.ui.screens.QuickCategoryDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MeezaniTheme
import com.example.ui.viewmodel.MeezaniViewModel
import com.example.widget.WidgetDeepLinks
import kotlinx.coroutines.flow.MutableStateFlow

object Routes {
    const val HOME = "home"
    const val PLANS = "plans"
    const val DEBTS = "debts"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val ASSISTANT = "assistant"
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val primaryTabs = listOf(
    NavTab(Routes.HOME, "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
    NavTab(Routes.PLANS, "التخطيط", Icons.Filled.TrackChanges, Icons.Outlined.TrackChanges),
    NavTab(Routes.DEBTS, "الديون", Icons.Filled.Handshake, Icons.Outlined.Handshake),
    NavTab(Routes.HISTORY, "السجل", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
    NavTab(Routes.SETTINGS, "الإعدادات", Icons.Filled.Settings, Icons.Outlined.Settings)
)

class MainActivity : ComponentActivity() {
    private val pendingWidgetAction = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check before any UI or ViewModel creation.
        configureAppCheck(this, intent)
        consumeWidgetAction(intent)

        enableEdgeToEdge()
        setContent {
            val viewModel: MeezaniViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val widgetAction by pendingWidgetAction.collectAsStateWithLifecycle()

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MeezaniTheme(themeMode = uiState.financeState.settings.themeMode) {
                    MeezaniAppRoot(
                        viewModel = viewModel,
                        widgetAction = widgetAction,
                        onWidgetActionHandled = { pendingWidgetAction.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
        consumeWidgetAction(intent)
    }

    private fun consumeWidgetAction(intent: android.content.Intent?) {
        val action = intent?.action ?: return
        if (action.startsWith("com.example.widget.")) {
            pendingWidgetAction.value = action
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeezaniAppRoot(
    viewModel: MeezaniViewModel,
    widgetAction: String? = null,
    onWidgetActionHandled: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    // Modal / Dialog states
    var showAddSheet by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<TransactionItem?>(null) }
    var quickCatTx by remember { mutableStateOf<TransactionItem?>(null) }
    var undoTxId by remember { mutableStateOf<String?>(null) }
    var showAddDebt by remember { mutableStateOf(false) }
    var payingDebt by remember { mutableStateOf<DebtItem?>(null) }
    var budgetDialogState by remember { mutableStateOf<Pair<Boolean, String?>>(false to null) }
    var showAddGoal by remember { mutableStateOf(false) }
    var depositingGoal by remember { mutableStateOf<SavingsGoalItem?>(null) }
    var showAddPlan by remember { mutableStateOf(false) }

    // Storage Access Framework launchers for JSON Backup & CSV Export (zero permissions required)
    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(viewModel.exportBackupJson().toByteArray(Charsets.UTF_8))
                }
                viewModel.showToast("تم تصدير النسخة الاحتياطية ✓")
            } catch (_: Exception) {
                viewModel.showToast("تعذر حفظ الملف")
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!json.isNullOrBlank()) {
                    viewModel.importBackupJson(json)
                }
            } catch (_: Exception) {
                viewModel.showToast("ملف غير صالح")
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(viewModel.exportTransactionsCsv().toByteArray(Charsets.UTF_8))
                }
                viewModel.showToast("تم تصدير ملف CSV ✓")
            } catch (_: Exception) {
                viewModel.showToast("تعذر تصدير الملف")
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(widgetAction) {
        val action = widgetAction ?: return@LaunchedEffect
        when (action) {
            WidgetDeepLinks.ACTION_ADD -> {
                navigateToTab(Routes.HOME)
                showAddSheet = true
            }
            WidgetDeepLinks.ACTION_ASSISTANT -> {
                navController.navigate(Routes.ASSISTANT) { launchSingleTop = true }
            }
            WidgetDeepLinks.ACTION_HISTORY -> navigateToTab(Routes.HISTORY)
            WidgetDeepLinks.ACTION_SETTINGS -> navigateToTab(Routes.SETTINGS)
            WidgetDeepLinks.ACTION_PLANS -> navigateToTab(Routes.PLANS)
            WidgetDeepLinks.ACTION_HOME -> navigateToTab(Routes.HOME)
        }
        onWidgetActionHandled()
    }

    if (currentRoute == Routes.ASSISTANT) {
        BackHandler {
            navController.popBackStack()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        val title = when (currentRoute) {
                            Routes.PLANS -> "التخطيط والميزانيات"
                            Routes.DEBTS -> "الديون والسلف"
                            Routes.HISTORY -> "سجل الحركات"
                            Routes.SETTINGS -> "الإعدادات"
                            Routes.ASSISTANT -> "المساعد المالي"
                            else -> "ميزانيتي الذكية"
                        }
                        Text(title, fontWeight = FontWeight.ExtraBold)
                    },
                    navigationIcon = {
                        if (currentRoute == Routes.ASSISTANT) {
                            IconButton(
                                onClick = { navController.popBackStack() },
                                modifier = Modifier.testTag("assistant_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "رجوع"
                                )
                            }
                        }
                    },
                    actions = {
                        if (currentRoute != Routes.ASSISTANT) {
                            FilledTonalButton(
                                onClick = {
                                    navController.navigate(Routes.ASSISTANT) {
                                        launchSingleTop = true
                                    }
                                },
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("topbar_assistant_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = "استشر المساعد المالي"
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("المساعد")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail && currentRoute != Routes.ASSISTANT) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (currentRoute != Routes.ASSISTANT) {
                    FloatingActionButton(
                        onClick = { showAddSheet = true },
                        modifier = Modifier.testTag("fab_add_transaction"),
                        shape = RoundedCornerShape(18.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "إضافة حركة")
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && currentRoute != Routes.ASSISTANT) {
                    NavigationRail {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                        composable(Routes.HOME) {
                            HomeScreen(
                                uiState = uiState,
                                onQuickInputChange = viewModel::setQuickInput,
                                onQuickMethodChange = viewModel::setQuickMethod,
                                onQuickSave = viewModel::submitQuickEntry,
                                onAutoCategorize = viewModel::autoCategorizeAll,
                                onOpenAddModal = { showAddSheet = true },
                                onOpenAddBudgetModal = { budgetDialogState = true to null },
                                onNavigateToSettings = { navigateToTab(Routes.SETTINGS) },
                                onNavigateToAssistant = {
                                    navController.navigate(Routes.ASSISTANT) { launchSingleTop = true }
                                },
                                onNavigateToPlans = { navigateToTab(Routes.PLANS) },
                                onNavigateToHistory = { navigateToTab(Routes.HISTORY) },
                                onChartModeChange = viewModel::setChartMode,
                                onEditTransaction = { editingTx = it },
                                onUndoTransaction = { undoTxId = it },
                                onQuickCategory = { quickCatTx = it }
                            )
                        }

                        composable(Routes.PLANS) {
                            PlansScreen(
                                uiState = uiState,
                                onAddBudgetClick = { budgetDialogState = true to null },
                                onEditBudgetClick = { cat -> budgetDialogState = true to cat },
                                onDeleteBudget = viewModel::deleteBudget,
                                onAcceptBudgetSuggestion = viewModel::acceptBudgetSuggestion,
                                onAddGoalClick = { showAddGoal = true },
                                onDepositGoalClick = { depositingGoal = it },
                                onDeleteGoal = viewModel::deleteGoal,
                                onAddPlanClick = { showAddPlan = true },
                                onExecutePlan = viewModel::executePlannedPurchase,
                                onDeletePlan = viewModel::deletePlannedPurchase,
                                onWhatIfChange = viewModel::setWhatIfDaily
                            )
                        }

                        composable(Routes.DEBTS) {
                            DebtsScreen(
                                uiState = uiState,
                                onAddDebtClick = { showAddDebt = true },
                                onPayDebtClick = { payingDebt = it },
                                onDeleteDebt = viewModel::deleteDebt
                            )
                        }

                        composable(Routes.HISTORY) {
                            HistoryScreen(
                                uiState = uiState,
                                onQueryChange = viewModel::setHistoryQuery,
                                onTypeFilterChange = viewModel::setHistoryType,
                                onCategoryFilterChange = viewModel::setHistoryCategory,
                                onCurrencyFilterChange = viewModel::setHistoryCurrency,
                                onOnlyUndocumentedChange = viewModel::setHistoryOnlyUndocumented,
                                onEditTransaction = { editingTx = it },
                                onUndoTransaction = { undoTxId = it },
                                onQuickCategory = { quickCatTx = it },
                                onExportCsvClick = {
                                    exportCsvLauncher.launch("transactions-${FinanceEngine.todayStr()}.csv")
                                }
                            )
                        }

                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                uiState = uiState,
                                onAiToggle = viewModel::setAiEnabled,
                                onSaveSettings = viewModel::saveSettings,
                                onUpdateWallets = viewModel::updateWallets,
                                onExportJsonClick = {
                                    exportJsonLauncher.launch("meezani-backup-${FinanceEngine.todayStr()}.json")
                                },
                                onImportJsonClick = {
                                    importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                onShowMessage = viewModel::showToast
                            )
                        }

                        composable(Routes.ASSISTANT) {
                            AssistantScreen(
                                uiState = uiState,
                                onSendQuery = viewModel::askAssistant,
                                onClearChat = viewModel::clearChat,
                                onAddToPlans = viewModel::addAssistantPurchaseToPlans,
                                onBuyNow = viewModel::buyAssistantPurchaseNow
                            )
                        }
                    }
                }
            }
        }
    }

    // --- Modals & Dialogs ---

    if (showAddSheet) {
        AddTransactionSheet(
            state = uiState.financeState,
            onDismiss = { showAddSheet = false },
            onSaveExpenseOrIncome = { isExp, amt, cur, met, cat, note, date, pa, pc ->
                viewModel.addExpenseOrIncome(isExp, amt, cur, met, cat, note, date, pa, pc) {
                    showAddSheet = false
                }
            },
            onSaveTransfer = { amt, fc, tc, fm, tm, fee ->
                viewModel.addTransfer(amt, fc, tc, fm, tm, fee) {
                    showAddSheet = false
                }
            }
        )
    }

    editingTx?.let { tx ->
        EditTransactionDialog(
            tx = tx,
            onDismiss = { editingTx = null },
            onSave = { amt, cur, met, cat, note, date ->
                viewModel.editTransaction(tx.id, amt, cur, met, cat, note, date) {
                    editingTx = null
                }
            }
        )
    }

    quickCatTx?.let { tx ->
        QuickCategoryDialog(
            tx = tx,
            onDismiss = { quickCatTx = null },
            onSelectCategory = { cat ->
                viewModel.recategorizeTransaction(tx.id, cat)
                quickCatTx = null
            }
        )
    }

    undoTxId?.let { id ->
        AlertDialog(
            onDismissRequest = { undoTxId = null },
            title = { Text("تراجع عن الحركة") },
            text = { Text("التراجع عن هذه الحركة وإعادة الرصيد؟") },
            confirmButton = {
                Button(onClick = {
                    viewModel.undoTransaction(id)
                    undoTxId = null
                }) { Text("تراجع") }
            },
            dismissButton = {
                TextButton(onClick = { undoTxId = null }) { Text("إلغاء") }
            }
        )
    }

    if (showAddDebt) {
        AddDebtDialog(
            defaultCurrency = uiState.financeState.settings.displayCurrency,
            onDismiss = { showAddDebt = false },
            onSave = { type, person, amt, cur, met, due, affect ->
                viewModel.addDebt(type, person, amt, cur, met, due, affect) {
                    showAddDebt = false
                }
            }
        )
    }

    payingDebt?.let { debt ->
        PayDebtDialog(
            debt = debt,
            onDismiss = { payingDebt = null },
            onSave = { amt, met ->
                viewModel.recordDebtPayment(debt.id, amt, met) {
                    payingDebt = null
                }
            }
        )
    }

    if (budgetDialogState.first) {
        val editCat = budgetDialogState.second
        val existing = editCat?.let { uiState.financeState.budgets[it] }
        BudgetDialog(
            editCategory = editCat,
            existingAmount = existing?.amount,
            existingCurrency = existing?.currency ?: uiState.financeState.settings.displayCurrency,
            onDismiss = { budgetDialogState = false to null },
            onSave = { cat, amt, cur ->
                viewModel.saveBudget(cat, amt, cur) {
                    budgetDialogState = false to null
                }
            }
        )
    }

    if (showAddGoal) {
        AddGoalDialog(
            defaultCurrency = uiState.financeState.settings.displayCurrency,
            onDismiss = { showAddGoal = false },
            onSave = { name, target, cur, deadline ->
                viewModel.addSavingsGoal(name, target, cur, deadline) {
                    showAddGoal = false
                }
            }
        )
    }

    depositingGoal?.let { goal ->
        DepositGoalDialog(
            goal = goal,
            onDismiss = { depositingGoal = null },
            onSave = { amt, met ->
                viewModel.depositToGoal(goal.id, amt, met) {
                    depositingGoal = null
                }
            }
        )
    }

    if (showAddPlan) {
        AddPlanDialog(
            defaultCurrency = uiState.financeState.settings.displayCurrency,
            onDismiss = { showAddPlan = false },
            onSave = { name, amt, cur, prio, cat ->
                viewModel.addPlannedPurchase(name, amt, cur, prio, cat) {
                    showAddPlan = false
                }
            }
        )
    }
}
