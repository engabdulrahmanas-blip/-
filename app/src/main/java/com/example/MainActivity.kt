package com.example

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.CurrencyCode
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
import com.example.ui.screens.HealthCheckScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PayDebtDialog
import com.example.ui.screens.PlansScreen
import com.example.ui.screens.QuickCategoryDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.HeroEnd
import com.example.ui.theme.HeroMid
import com.example.ui.theme.HeroStart
import com.example.ui.theme.MeezaniTheme
import com.example.ui.viewmodel.MeezaniViewModel
import com.example.widget.WidgetDeepLinks
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

object Routes {
    const val HOME = "home"
    const val PLANS = "plans"
    const val DEBTS = "debts"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val ASSISTANT = "assistant"
    const val HEALTH = "health_check"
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

private val primaryTabOrder: Map<String, Int> = primaryTabs
    .mapIndexed { index, tab -> tab.route to index }
    .toMap()

private val secondaryRoutes: Set<String> = setOf(Routes.ASSISTANT, Routes.HEALTH)

private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
private val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

class MainActivity : ComponentActivity() {
    private val pendingWidgetAction = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check before any UI or ViewModel creation.
        configureAppCheck(this, intent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, R.anim.app_enter, R.anim.app_hold_exit)
                overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, R.anim.app_hold_enter, R.anim.app_exit)
            }
        }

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
    val healthState by viewModel.healthState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME
    val isSecondaryScreen = currentRoute == Routes.ASSISTANT || currentRoute == Routes.HEALTH
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var showLaunchSplash by rememberSaveable { mutableStateOf(widgetAction == null) }

    LaunchedEffect(showLaunchSplash) {
        if (showLaunchSplash) {
            delay(550L)
            showLaunchSplash = false
        }
    }

    // Modal / Dialog states
    var showAddSheet by remember { mutableStateOf(false) }
    var addSheetInitialTab by remember { mutableStateOf(0) }
    var addSheetFromCurrency by remember { mutableStateOf<CurrencyCode?>(null) }
    var addSheetToCurrency by remember { mutableStateOf<CurrencyCode?>(null) }
    var addSheetInitialAmount by remember { mutableStateOf<Double?>(null) }
    var editingTx by remember { mutableStateOf<TransactionItem?>(null) }
    var quickCatTx by remember { mutableStateOf<TransactionItem?>(null) }
    var undoTxId by remember { mutableStateOf<String?>(null) }
    var showAddDebt by remember { mutableStateOf(false) }
    var addDebtInitialPerson by remember { mutableStateOf("") }
    var payingDebt by remember { mutableStateOf<DebtItem?>(null) }
    var budgetDialogState by remember { mutableStateOf<Pair<Boolean, String?>>(false to null) }
    var showAddGoal by remember { mutableStateOf(false) }
    var depositingGoal by remember { mutableStateOf<SavingsGoalItem?>(null) }
    var showAddPlan by remember { mutableStateOf(false) }

    // Storage Access Framework launchers offloaded to Dispatchers.IO background jobs
    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) viewModel.exportBackupJsonToUri(uri)
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) viewModel.importBackupJsonFromUri(uri)
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) viewModel.exportTransactionsCsvToUri(uri)
    }

    val exportMonthlyReportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) viewModel.exportMonthlyReportCsvToUri(uri)
    }

    fun shareMonthlyReport() {
        val text = viewModel.buildMonthlyShareReportText()
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "تقرير ميزانيتي — ${uiState.monthlyComparison.currentMonthLabel}")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, "مشاركة التقرير الشهري")
        try {
            context.startActivity(chooser)
        } catch (_: Exception) {
            viewModel.showToast("تعذر فتح نافذة المشاركة")
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(currentRoute) {
        currentRoute?.let { route -> viewModel.recordTabVisit(route) }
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
        showLaunchSplash = false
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

    Box(modifier = Modifier.fillMaxSize()) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            val title = when (currentRoute) {
                                Routes.PLANS -> "التخطيط والميزانيات"
                                Routes.DEBTS -> "الديون والسلف"
                                Routes.HISTORY -> "سجل الحركات"
                                Routes.SETTINGS -> "الإعدادات"
                                Routes.ASSISTANT -> "المساعد المالي"
                                Routes.HEALTH -> "صحة النظام والمراقبة"
                                else -> "ميزانيتي الذكية"
                            }
                            AnimatedContent(
                                targetState = title,
                                transitionSpec = {
                                    (fadeIn(tween(220, easing = EmphasizedDecelerate)) +
                                        slideInVertically(tween(240, easing = EmphasizedDecelerate)) { it / 3 }) togetherWith
                                        (fadeOut(tween(140, easing = EmphasizedAccelerate)) +
                                            slideOutVertically(tween(160, easing = EmphasizedAccelerate)) { -it / 4 })
                                },
                                label = "topbar_title"
                            ) { targetTitle ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!isSecondaryScreen) {
                                        Image(
                                            painter = painterResource(R.drawable.meezani_app_icon_1795975178631),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .border(
                                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                                    RoundedCornerShape(12.dp)
                                                )
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Column {
                                        Text(
                                            text = targetTitle,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (currentRoute == Routes.ASSISTANT) {
                                            Text(
                                                text = "تحليل فوري لليرة السورية والدولار",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        navigationIcon = {
                            if (isSecondaryScreen) {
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
                            if (!isSecondaryScreen) {
                                FilledTonalButton(
                                    onClick = {
                                        navController.navigate(Routes.ASSISTANT) {
                                            launchSingleTop = true
                                        }
                                    },
                                    modifier = Modifier
                                        .padding(end = 10.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("topbar_assistant_button"),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoAwesome,
                                        contentDescription = "استشر المساعد المالي",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "المساعد",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                }
            },
            bottomBar = {
                AnimatedVisibility(
                    visible = !useRail && !isSecondaryScreen,
                    enter = fadeIn(tween(200)) + slideInVertically(tween(240)) { it },
                    exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it }
                ) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            primaryTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        val iconScale by animateFloatAsState(
                                            targetValue = if (selected) 1.14f else 1.0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            ),
                                            label = "nav_icon_scale_${tab.route}"
                                        )
                                        Crossfade(
                                            targetState = selected,
                                            animationSpec = tween(180),
                                            label = "nav_icon_crossfade_${tab.route}",
                                            modifier = Modifier.graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            }
                                        ) { isSelected ->
                                            Icon(
                                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                }
            },
            floatingActionButton = {
                AnimatedVisibility(
                    visible = !isSecondaryScreen,
                    enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.8f, animationSpec = spring(dampingRatio = 0.75f)),
                    exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.8f, animationSpec = tween(160))
                ) {
                    FloatingActionButton(
                        onClick = {
                            addSheetInitialTab = 0
                            addSheetFromCurrency = null
                            addSheetToCurrency = null
                            addSheetInitialAmount = null
                            showAddSheet = true
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("fab_add_transaction"),
                        shape = CircleShape,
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
                AnimatedVisibility(
                    visible = useRail && !isSecondaryScreen,
                    enter = fadeIn(tween(200)) + slideInHorizontally(tween(220)) { it },
                    exit = fadeOut(tween(180)) + slideOutHorizontally(tween(200)) { it }
                ) {
                    NavigationRail {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    val iconScale by animateFloatAsState(
                                        targetValue = if (selected) 1.14f else 1.0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        ),
                                        label = "rail_icon_scale_${tab.route}"
                                    )
                                    Crossfade(
                                        targetState = selected,
                                        animationSpec = tween(180),
                                        label = "rail_icon_crossfade_${tab.route}",
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                    ) { isSelected ->
                                        Icon(
                                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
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
                        enterTransition = {
                            val fromRoute = initialState.destination.route
                            val toRoute = targetState.destination.route
                            val fromIdx = primaryTabOrder[fromRoute]
                            val toIdx = primaryTabOrder[toRoute]
                            when {
                                toRoute in secondaryRoutes -> {
                                    // Vertical depth drill-in for focused secondary screens
                                    fadeIn(tween(260, easing = EmphasizedDecelerate)) +
                                        slideInVertically(tween(290, easing = EmphasizedDecelerate)) { it / 9 } +
                                        scaleIn(initialScale = 0.96f, animationSpec = tween(290, easing = EmphasizedDecelerate))
                                }
                                fromIdx != null && toIdx != null -> {
                                    // RTL direction-aware shared-axis slide:
                                    // Higher tab index sits to the LEFT in RTL, so moving forward enters from LEFT (-x)
                                    val slideFromLeft = toIdx > fromIdx
                                    fadeIn(tween(260, easing = EmphasizedDecelerate)) +
                                        slideInHorizontally(tween(280, easing = EmphasizedDecelerate)) { width ->
                                            if (slideFromLeft) -width / 5 else width / 5
                                        } +
                                        scaleIn(initialScale = 0.985f, animationSpec = tween(260, easing = EmphasizedDecelerate))
                                }
                                else -> {
                                    fadeIn(tween(240, easing = EmphasizedDecelerate)) +
                                        scaleIn(initialScale = 0.97f, animationSpec = tween(240, easing = EmphasizedDecelerate))
                                }
                            }
                        },
                        exitTransition = {
                            val fromRoute = initialState.destination.route
                            val toRoute = targetState.destination.route
                            val fromIdx = primaryTabOrder[fromRoute]
                            val toIdx = primaryTabOrder[toRoute]
                            when {
                                toRoute in secondaryRoutes -> {
                                    fadeOut(tween(190, easing = EmphasizedAccelerate)) +
                                        scaleOut(targetScale = 0.96f, animationSpec = tween(220, easing = EmphasizedAccelerate))
                                }
                                fromIdx != null && toIdx != null -> {
                                    val slideToRight = toIdx > fromIdx
                                    fadeOut(tween(190, easing = EmphasizedAccelerate)) +
                                        slideOutHorizontally(tween(240, easing = EmphasizedAccelerate)) { width ->
                                            if (slideToRight) width / 6 else -width / 6
                                        } +
                                        scaleOut(targetScale = 0.985f, animationSpec = tween(220, easing = EmphasizedAccelerate))
                                }
                                else -> {
                                    fadeOut(tween(180, easing = EmphasizedAccelerate))
                                }
                            }
                        },
                        popEnterTransition = {
                            val fromRoute = initialState.destination.route
                            val toRoute = targetState.destination.route
                            val fromIdx = primaryTabOrder[fromRoute]
                            val toIdx = primaryTabOrder[toRoute]
                            when {
                                fromRoute in secondaryRoutes -> {
                                    fadeIn(tween(260, easing = EmphasizedDecelerate)) +
                                        scaleIn(initialScale = 0.96f, animationSpec = tween(280, easing = EmphasizedDecelerate))
                                }
                                fromIdx != null && toIdx != null -> {
                                    val slideFromLeft = toIdx > fromIdx
                                    fadeIn(tween(240, easing = EmphasizedDecelerate)) +
                                        slideInHorizontally(tween(260, easing = EmphasizedDecelerate)) { width ->
                                            if (slideFromLeft) -width / 5 else width / 5
                                        }
                                }
                                else -> {
                                    fadeIn(tween(220, easing = EmphasizedDecelerate)) +
                                        scaleIn(initialScale = 0.97f, animationSpec = tween(220, easing = EmphasizedDecelerate))
                                }
                            }
                        },
                        popExitTransition = {
                            val fromRoute = initialState.destination.route
                            val toRoute = targetState.destination.route
                            val fromIdx = primaryTabOrder[fromRoute]
                            val toIdx = primaryTabOrder[toRoute]
                            when {
                                fromRoute in secondaryRoutes -> {
                                    fadeOut(tween(210, easing = EmphasizedAccelerate)) +
                                        slideOutVertically(tween(260, easing = EmphasizedAccelerate)) { it / 8 } +
                                        scaleOut(
                                            targetScale = 0.95f,
                                            transformOrigin = TransformOrigin(0.5f, 0.5f),
                                            animationSpec = tween(240, easing = EmphasizedAccelerate)
                                        )
                                }
                                fromIdx != null && toIdx != null -> {
                                    val slideToRight = toIdx > fromIdx
                                    fadeOut(tween(190, easing = EmphasizedAccelerate)) +
                                        slideOutHorizontally(tween(240, easing = EmphasizedAccelerate)) { width ->
                                            if (slideToRight) width / 6 else -width / 6
                                        }
                                }
                                else -> {
                                    fadeOut(tween(190, easing = EmphasizedAccelerate)) +
                                        scaleOut(
                                            targetScale = 0.95f,
                                            transformOrigin = TransformOrigin(0.5f, 0.5f),
                                            animationSpec = tween(210, easing = EmphasizedAccelerate)
                                        )
                                }
                            }
                        },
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
                                onAcceptBudgetSuggestion = viewModel::acceptBudgetSuggestion,
                                onOpenAddModal = {
                                    addSheetInitialTab = 0
                                    addSheetFromCurrency = null
                                    addSheetToCurrency = null
                                    addSheetInitialAmount = null
                                    showAddSheet = true
                                },
                                onOpenTransferModal = { fromCur, suggestedAmt ->
                                    addSheetInitialTab = 2
                                    addSheetFromCurrency = fromCur
                                    addSheetToCurrency = CurrencyCode.USD
                                    addSheetInitialAmount = suggestedAmt
                                    showAddSheet = true
                                },
                                onOpenAddBudgetModal = { budgetDialogState = true to null },
                                onNavigateToSettings = { navigateToTab(Routes.SETTINGS) },
                                onNavigateToAssistant = {
                                    navController.navigate(Routes.ASSISTANT) { launchSingleTop = true }
                                },
                                onNavigateToPlans = { navigateToTab(Routes.PLANS) },
                                onNavigateToHistory = {
                                    viewModel.setHistoryOnlyUndocumented(false)
                                    navigateToTab(Routes.HISTORY)
                                },
                                onNavigateToUndocumentedHistory = {
                                    viewModel.setHistoryOnlyUndocumented(true)
                                    navigateToTab(Routes.HISTORY)
                                },
                                onChartModeChange = viewModel::setChartMode,
                                onEditTransaction = { editingTx = it },
                                onUndoTransaction = { undoTxId = it },
                                onQuickCategory = { quickCatTx = it },
                                onShareMonthlyReport = { shareMonthlyReport() },
                                onExportMonthlyReport = {
                                    exportMonthlyReportLauncher.launch(
                                        "meezani-report-${uiState.monthlyComparison.currentMonthKey}.csv"
                                    )
                                }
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
                                onAddDebtClick = {
                                    addDebtInitialPerson = ""
                                    showAddDebt = true
                                },
                                onQuickAddDebtForPerson = { person ->
                                    addDebtInitialPerson = person
                                    showAddDebt = true
                                },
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
                                },
                                onShareMonthlyReport = { shareMonthlyReport() },
                                onLoadMorePage = viewModel::loadMoreHistoryPage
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
                                onShowMessage = viewModel::showToast,
                                onOpenHealthCheck = {
                                    navController.navigate(Routes.HEALTH) { launchSingleTop = true }
                                },
                                onAdaptationToggle = viewModel::setSmartAdaptationEnabled,
                                onResetAdaptiveMemory = viewModel::resetAdaptiveMemory
                            )
                        }

                        composable(Routes.ASSISTANT) {
                            AssistantScreen(
                                uiState = uiState,
                                onSendQuery = viewModel::askAssistant,
                                onClearChat = viewModel::clearChat,
                                onAddToPlans = viewModel::addAssistantPurchaseToPlans,
                                onBuyNow = viewModel::buyAssistantPurchaseNow,
                                onRequestAiAdvice = viewModel::requestAiExpenseAdvice
                            )
                        }

                        composable(Routes.HEALTH) {
                            HealthCheckScreen(
                                healthState = healthState,
                                onRefresh = viewModel::refreshHealthCheck,
                                onCreateBackupNow = viewModel::createDailyBackupNow,
                                onTestBackupRestore = viewModel::testLatestBackupRestore,
                                onRestoreLatestBackup = viewModel::restoreLatestDailyBackup,
                                onRunCleanupNow = viewModel::runManualCleanupNow,
                                onCompressPhotoToWebp = viewModel::compressReceiptImageToWebp,
                                onResetCircuitBreaker = viewModel::resetAiCircuitBreaker,
                                onUpdateAiCap = viewModel::updateAiDailyCap,
                                onSaveSentryDsn = viewModel::saveSentryDsn,
                                onSendTestMonitorEvent = viewModel::sendTestMonitorEvent
                            )
                        }
                    }
                }
            }
        }
    }

    MeezaniLaunchEntranceOverlay(
        visible = showLaunchSplash,
        onDismiss = { showLaunchSplash = false }
    )
    }

    // --- Modals & Dialogs ---

    if (showAddSheet) {
        AddTransactionSheet(
            state = uiState.financeState,
            frequentNotes = uiState.frequentExpenseNotes,
            frequentTemplates = uiState.frequentTemplates,
            adaptiveProfile = uiState.adaptiveProfile,
            initialTabIndex = addSheetInitialTab,
            initialFromCurrency = addSheetFromCurrency,
            initialToCurrency = addSheetToCurrency,
            initialAmount = addSheetInitialAmount,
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
            },
            onSaveExpenseOrIncomeKeepOpen = { isExp, amt, cur, met, cat, note, date, pa, pc, onSaved ->
                viewModel.addExpenseOrIncome(isExp, amt, cur, met, cat, note, date, pa, pc) {
                    onSaved()
                }
            }
        )
    }

    editingTx?.let { tx ->
        EditTransactionDialog(
            tx = tx,
            frequentNotes = uiState.frequentExpenseNotes,
            transactions = uiState.financeState.transactions,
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
            frequentPeople = uiState.debtStats.frequentPeople,
            initialPerson = addDebtInitialPerson,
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

@Composable
private fun MeezaniLaunchEntranceOverlay(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    val emblemScale = remember { Animatable(0.8f) }
    val textAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        emblemScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }
    LaunchedEffect(Unit) {
        delay(80L)
        textAlpha.animateTo(1f, animationSpec = tween(220))
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(120)),
        exit = fadeOut(tween(260, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 1.05f, animationSpec = tween(260, easing = FastOutSlowInEasing))
    ) {
        val brush = Brush.linearGradient(listOf(HeroStart, HeroMid, HeroEnd))
        val interactionSource = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(brush)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onDismiss
                )
                .drawBehind {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.08f),
                        radius = size.minDimension * 0.42f,
                        center = Offset(size.width * 0.5f, size.height * 0.44f),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.05f),
                        radius = size.minDimension * 0.58f,
                        center = Offset(size.width * 0.5f, size.height * 0.44f),
                        style = Stroke(width = 22.dp.toPx())
                    )
                }
                .testTag("launch_splash_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .graphicsLayer {
                            scaleX = emblemScale.value
                            scaleY = emblemScale.value
                        }
                        .clip(RoundedCornerShape(28.dp))
                        .border(
                            BorderStroke(2.dp, Color(0xFFF0BC5E).copy(alpha = 0.75f)),
                            RoundedCornerShape(28.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.meezani_app_icon_1795975178631),
                        contentDescription = "شعار ميزانيتي الذكية",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer {
                        alpha = textAlpha.value
                        translationY = (1f - textAlpha.value) * 24f
                    }
                ) {
                    Text(
                        text = "ميزانيتي الذكية",
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "محافظك ومصاريفك بذكاء",
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}
