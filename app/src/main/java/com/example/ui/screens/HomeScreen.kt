package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.CurrencyCode
import com.example.domain.model.ToneLevel
import com.example.domain.model.TransactionItem
import com.example.domain.model.WalletBalance
import com.example.domain.model.WalletMethod
import com.example.ui.components.AnimatedEntrance
import com.example.ui.components.BudgetVsActualBarChart
import com.example.ui.components.CurrencyExposureBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExpenseDonutChart
import com.example.ui.components.IconBadge
import com.example.ui.components.LtrNumberText
import com.example.ui.components.MeezaniCard
import com.example.ui.components.MonthlyComparisonChartsSection
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.SelectablePillChip
import com.example.ui.components.SpendingBarChart
import com.example.ui.components.StatusPill
import com.example.ui.components.ToneColor
import com.example.ui.components.ToneProgressBar
import com.example.ui.components.TransactionRow
import com.example.ui.components.categoryIconAndTint
import com.example.ui.theme.HeroEnd
import com.example.ui.theme.HeroMid
import com.example.ui.theme.HeroStart
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.ChartMode
import com.example.ui.viewmodel.MeezaniUiState

private enum class HomeViewMode(val label: String) {
    DASHBOARD("العرض الشامل"),
    BUDGET_SUMMARY("ملخص الميزانية")
}

private enum class AnalyticsTab(val label: String) {
    TIMELINE("الإنفاق"),
    MONTHLY_COMPARE("مقارنة شهرية"),
    CATEGORIES("الفئات"),
    BUDGETS("الميزانية"),
    CURRENCIES("العملات")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    uiState: MeezaniUiState,
    onQuickInputChange: (String) -> Unit,
    onQuickMethodChange: (WalletMethod?) -> Unit,
    onQuickSave: () -> Unit,
    onAutoCategorize: () -> Unit,
    onOpenAddModal: () -> Unit,
    onOpenAddBudgetModal: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToAssistant: () -> Unit,
    onNavigateToPlans: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onChartModeChange: (ChartMode) -> Unit,
    onEditTransaction: (TransactionItem) -> Unit,
    onUndoTransaction: (String) -> Unit,
    onQuickCategory: (TransactionItem) -> Unit,
    onShareMonthlyReport: () -> Unit,
    onExportMonthlyReport: () -> Unit
) {
    val state = uiState.financeState
    val settings = state.settings
    val metrics = uiState.metrics
    val sem = LocalSemanticColors.current

    val hasMoney = metrics.liquidUsd + metrics.stashUsd > 0.0
    val needFx = listOf(CurrencyCode.TRY, CurrencyCode.SYP).any { c ->
        settings.rate(c) <= 0.0 && (state.wallets[c]?.total ?: 0.0) > 0.0
    }
    var selectedViewMode by rememberSaveable { mutableStateOf(HomeViewMode.DASHBOARD) }
    var selectedAnalyticsTab by rememberSaveable { mutableStateOf(AnalyticsTab.TIMELINE) }
    var expandInsights by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 0. Home View Mode Switcher (Full Dashboard vs Simple Budget Summary)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, sem.cardBorder.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HomeViewMode.entries.forEach { mode ->
                        val selected = selectedViewMode == mode
                        SelectablePillChip(
                            text = mode.label,
                            selected = selected,
                            onClick = { selectedViewMode = mode },
                            leadingIcon = if (mode == HomeViewMode.BUDGET_SUMMARY) {
                                Icons.Rounded.TrackChanges
                            } else {
                                Icons.Rounded.AccountBalanceWallet
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }
        // 1. Contextual Action Banners (only when needed)
        if (!hasMoney) {
            item {
                MeezaniCard(
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.07f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IconBadge(
                            icon = Icons.Rounded.Wallet,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ابدأ بخطوتين", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "أدخل أرصدتك الحالية وأسعار الصرف لتتبع إنفاقك بدقة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = sem.muted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onNavigateToSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("start_balances_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("إدخال الأرصدة")
                    }
                }
            }
        } else if (needFx) {
            item {
                MeezaniCard(
                    containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f),
                    borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IconBadge(
                            icon = Icons.Rounded.CurrencyExchange,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("أسعار الصرف ناقصة", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "لديك رصيد بعملة بلا سعر صرف؛ أضفه ليكتمل حساب مجموعك.",
                                style = MaterialTheme.typography.bodySmall,
                                color = sem.muted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onNavigateToSettings,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("أدخل السعر")
                    }
                }
            }
        }

        if (uiState.uncategorizedSuggestions.isNotEmpty()) {
            item {
                val sample = uiState.uncategorizedSuggestions.take(3).joinToString("، ") { it.note }
                MeezaniCard(
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBadge(
                            icon = Icons.Rounded.AutoFixHigh,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("تصنيف ذكي للسجل", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${uiState.uncategorizedSuggestions.size} حركات في «أخرى» يمكن تصنيفها (مثل: $sample).",
                                style = MaterialTheme.typography.bodySmall,
                                color = sem.muted
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onAutoCategorize,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("auto_categorize_button"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("تصنيف", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        if (selectedViewMode == HomeViewMode.BUDGET_SUMMARY) {
            item {
                val totalBudgetLimitUsd = uiState.budgetAlerts.sumOf { it.limitUsd }
                val totalBudgetSpentUsd = uiState.budgetAlerts.sumOf { it.spentUsd }
                val hasBudgets = totalBudgetLimitUsd > 0.0
                val remainingUsd = if (hasBudgets) {
                    totalBudgetLimitUsd - totalBudgetSpentUsd
                } else {
                    metrics.liquidUsd
                }
                val usedPct = if (hasBudgets) {
                    ((totalBudgetSpentUsd / totalBudgetLimitUsd) * 100.0).toInt().coerceAtLeast(0)
                } else if (metrics.spentUsd + metrics.liquidUsd > 0.0) {
                    ((metrics.spentUsd / (metrics.spentUsd + metrics.liquidUsd)) * 100.0).toInt().coerceAtLeast(0)
                } else {
                    0
                }
                val tone = when {
                    remainingUsd < 0.0 || usedPct >= 100 -> ToneLevel.ALERT
                    usedPct >= 80 -> ToneLevel.WARN
                    else -> ToneLevel.GOOD
                }
                val statusLabel = when {
                    remainingUsd < 0.0 || usedPct >= 100 -> "تجاوز الميزانية"
                    usedPct >= 80 -> "اقترب من السقف"
                    else -> "ضمن المسار الآمن"
                }

                MeezaniCard(
                    modifier = Modifier.testTag("budget_summary_remaining_card"),
                    containerColor = MaterialTheme.colorScheme.surface,
                    borderColor = ToneColor(tone).copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconBadge(
                                icon = Icons.Rounded.TrackChanges,
                                tint = ToneColor(tone),
                                size = 34.dp,
                                iconSize = 18.dp,
                                cornerRadius = 10.dp
                            )
                            Column {
                                Text(
                                    text = if (hasBudgets) "المتبقي من ميزانية هذا الشهر" else "الرصيد المتبقي لهذا الشهر",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "متبقي ${metrics.daysLeft} يوم في الشهر",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sem.muted
                                )
                            }
                        }
                        StatusPill(text = statusLabel, color = ToneColor(tone))
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    LtrNumberText(
                        text = FinanceEngine.formatDisplayFromUsd(remainingUsd, settings),
                        color = ToneColor(tone),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    ToneProgressBar(
                        progress = (usedPct / 100f).coerceIn(0f, 1f),
                        tone = tone,
                        heightDp = 8
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (hasBudgets) {
                            "المصروف ${FinanceEngine.formatDisplayFromUsd(totalBudgetSpentUsd, settings)} من أصل ${FinanceEngine.formatDisplayFromUsd(totalBudgetLimitUsd, settings)} ($usedPct٪)"
                        } else {
                            "السيولة المتاحة الآن للإنفاق حتى نهاية الشهر ($usedPct٪ مستهلك)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SimpleSummaryStatCard(
                        title = "السيولة المتاحة",
                        value = FinanceEngine.formatDisplayFromUsd(metrics.liquidUsd, settings),
                        subtitle = "نقدي + إلكتروني",
                        icon = Icons.Rounded.Wallet,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    SimpleSummaryStatCard(
                        title = "مصروف هذا الشهر",
                        value = FinanceEngine.formatDisplayFromUsd(metrics.spentUsd, settings),
                        subtitle = "الوارد: ${FinanceEngine.formatDisplayFromUsd(metrics.incomeUsd, settings)}",
                        icon = Icons.Rounded.TrendingDown,
                        tint = sem.warn,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SimpleSummaryStatCard(
                        title = "آمن يومياً",
                        value = FinanceEngine.formatDisplayFromUsd(metrics.safeDailyUsd, settings),
                        subtitle = "لباقي ${metrics.daysLeft} يوماً",
                        icon = Icons.Rounded.VerifiedUser,
                        tint = sem.good,
                        modifier = Modifier.weight(1f)
                    )
                    SimpleSummaryStatCard(
                        title = "المخبأ والادخار",
                        value = FinanceEngine.formatDisplayFromUsd(metrics.stashUsd, settings),
                        subtitle = "صافي الشهر: ${FinanceEngine.formatDisplayFromUsd(metrics.incomeUsd - metrics.spentUsd, settings)}",
                        icon = Icons.Rounded.Savings,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (uiState.budgetAlerts.isNotEmpty()) {
                item {
                    MeezaniCard {
                        SectionHeaderRow(
                            title = "رصيد كل ميزانية هذا الشهر",
                            icon = Icons.Rounded.TrackChanges,
                            actionLabel = "+ ميزانية",
                            actionTestTag = "summary_add_budget_button",
                            onActionClick = onOpenAddBudgetModal
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        uiState.budgetAlerts.forEach { alert ->
                            val catRemainingUsd = alert.limitUsd - alert.spentUsd
                            val catTone = when {
                                alert.isOver -> ToneLevel.ALERT
                                alert.isWarning -> ToneLevel.WARN
                                else -> ToneLevel.GOOD
                            }
                            val (catIcon, catTint) = categoryIconAndTint(alert.category)
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            IconBadge(
                                                icon = catIcon,
                                                tint = catTint,
                                                size = 28.dp,
                                                iconSize = 15.dp,
                                                cornerRadius = 8.dp
                                            )
                                            Text(
                                                text = alert.category,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        LtrNumberText(
                                            text = "المتبقي: ${FinanceEngine.formatDisplayFromUsd(catRemainingUsd, settings)}",
                                            color = ToneColor(catTone),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    ToneProgressBar(
                                        progress = (alert.percent / 100f).coerceIn(0f, 1f),
                                        tone = catTone,
                                        heightDp = 6
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "مصروف ${FinanceEngine.formatDisplayFromUsd(alert.spentUsd, settings)} من ${FinanceEngine.formatCurrency(alert.budget.amount, alert.budget.currency)} (${alert.percent}٪)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sem.muted
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    MeezaniCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("أضف ميزانيات للفئات", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "حدد سقفاً شهرياً للطعام أو المواصلات لمتابعة المتبقي من كل فئة.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sem.muted
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = onOpenAddBudgetModal,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("summary_empty_add_budget_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("+ ميزانية")
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenAddModal,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("summary_add_tx_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("تسجيل حركة")
                    }
                    OutlinedButton(
                        onClick = { selectedViewMode = HomeViewMode.DASHBOARD },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("summary_back_to_dashboard_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("العرض الشامل")
                    }
                }
            }
        } else {
        // 2. Hero Wealth Card (Emerald Vault & Warm Gold)
        item {
            AnimatedEntrance(delayMillis = 20) {
                val heroBrush = Brush.linearGradient(listOf(HeroStart, HeroMid, HeroEnd))
                val goldAccent = Color(0xFFF0BC5E)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.extraLarge)
                        .background(heroBrush)
                        .drawBehind {
                            val center = Offset(size.width * 0.12f, size.height * 0.10f)
                            drawCircle(
                                color = goldAccent.copy(alpha = 0.22f),
                                radius = 78.dp.toPx(),
                                center = center,
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.07f),
                                radius = 112.dp.toPx(),
                                center = center,
                                style = Stroke(width = 24.dp.toPx())
                            )
                        }
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = goldAccent.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.45f))
                                ) {
                                    Box(
                                        modifier = Modifier.padding(6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AccountBalanceWallet,
                                            contentDescription = null,
                                            tint = goldAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "إجمالي أموالك (سيولة + مخبأ)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.90f),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarToday,
                                        contentDescription = null,
                                        tint = goldAccent,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "${metrics.daysLeft} يوم متبقي",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        LtrNumberText(
                            text = FinanceEngine.formatDisplayFromUsd(metrics.liquidUsd + metrics.stashUsd, settings),
                            color = Color.White,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            goldAccent.copy(alpha = 0.55f),
                                            Color.White.copy(alpha = 0.18f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HeroSubStatTile(
                                label = "سيولة متاحة",
                                value = FinanceEngine.formatDisplayFromUsd(metrics.liquidUsd, settings),
                                icon = Icons.Rounded.Wallet,
                                modifier = Modifier.weight(1f)
                            )
                            HeroSubStatTile(
                                label = "المخبأ والادخار",
                                value = FinanceEngine.formatDisplayFromUsd(metrics.stashUsd, settings),
                                icon = Icons.Rounded.Savings,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 3. 2-Column Core KPI Tiles
        item {
            AnimatedEntrance(delayMillis = 55) {
                val pct = if (metrics.projectedMonthSpendUsd > 0 && metrics.liquidUsd > 0) {
                    (metrics.spentUsd / (metrics.spentUsd + metrics.liquidUsd)).toFloat().coerceIn(0f, 1f)
                } else 0f

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    MeezaniCard(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconBadge(
                                icon = Icons.Rounded.VerifiedUser,
                                tint = sem.good,
                                size = 28.dp,
                                iconSize = 15.dp,
                                cornerRadius = 8.dp
                            )
                            Text(
                                text = "آمن يومياً",
                                style = MaterialTheme.typography.bodySmall,
                                color = sem.muted,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LtrNumberText(
                            text = FinanceEngine.formatDisplayFromUsd(metrics.safeDailyUsd, settings),
                            color = sem.good,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (metrics.rawSafeDailyUsd > metrics.safeDailyUsd * 1.8) "يحفظ الشهر القادم" else "لباقي ${metrics.daysLeft} يوماً",
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.muted
                        )
                    }

                    MeezaniCard(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconBadge(
                                icon = Icons.Rounded.TrendingDown,
                                tint = sem.warn,
                                size = 28.dp,
                                iconSize = 15.dp,
                                cornerRadius = 8.dp
                            )
                            Text(
                                text = "مصروف الشهر",
                                style = MaterialTheme.typography.bodySmall,
                                color = sem.muted,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LtrNumberText(
                            text = FinanceEngine.formatDisplayFromUsd(metrics.spentUsd, settings),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        ToneProgressBar(progress = pct, heightDp = 6)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "الوارد: ${FinanceEngine.formatDisplayFromUsd(metrics.incomeUsd, settings)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 4. Quick Action Dock (Accessible 1-tap shortcuts)
        item {
            AnimatedEntrance(delayMillis = 85) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionTile(
                        label = "حركة جديدة",
                        icon = Icons.Rounded.AddCircleOutline,
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onOpenAddModal,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("coach_add_button")
                    )
                    QuickActionTile(
                        label = "المساعد",
                        icon = Icons.Outlined.AutoAwesome,
                        tint = MaterialTheme.colorScheme.secondary,
                        onClick = onNavigateToAssistant,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("coach_ask_button")
                    )
                    QuickActionTile(
                        label = "الميزانيات",
                        icon = Icons.Rounded.TrackChanges,
                        tint = MaterialTheme.colorScheme.tertiary,
                        onClick = onNavigateToPlans,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("coach_plans_button")
                    )
                    QuickActionTile(
                        label = "السجل",
                        icon = Icons.Rounded.ReceiptLong,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = onNavigateToHistory,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("coach_history_button")
                    )
                }
            }
        }

        // 5. Smart Quick Natural Language Entry Card
        item {
            AnimatedEntrance(delayMillis = 110) {
                MeezaniCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconBadge(
                                icon = Icons.Rounded.Bolt,
                                tint = MaterialTheme.colorScheme.secondary,
                                size = 30.dp,
                                iconSize = 17.dp,
                                cornerRadius = 9.dp
                            )
                            Text(
                                text = "تسجيل سريع بجملة واحدة",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Text(
                            text = "إدخال ذكي",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = uiState.quickInput,
                            onValueChange = onQuickInputChange,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_entry_input"),
                            placeholder = {
                                Text(
                                    "مثال: فروج 1080 سوري · قهوة 3$",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                unfocusedBorderColor = sem.cardBorder
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { onQuickSave() })
                        )
                        Button(
                            onClick = onQuickSave,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(52.dp)
                                .testTag("quick_entry_save_button"),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 18.dp)
                        ) {
                            Text("حفظ", fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SelectablePillChip(
                            text = "تلقائي ذكي",
                            selected = uiState.quickMethod == null,
                            onClick = { onQuickMethodChange(null) },
                            modifier = Modifier.testTag("quick_method_auto")
                        )
                        SelectablePillChip(
                            text = WalletMethod.CASH.arabicLabel,
                            selected = uiState.quickMethod == WalletMethod.CASH,
                            onClick = { onQuickMethodChange(WalletMethod.CASH) },
                            modifier = Modifier.testTag("quick_method_cash")
                        )
                        SelectablePillChip(
                            text = WalletMethod.ELECTRONIC.arabicLabel,
                            selected = uiState.quickMethod == WalletMethod.ELECTRONIC,
                            onClick = { onQuickMethodChange(WalletMethod.ELECTRONIC) },
                            modifier = Modifier.testTag("quick_method_electronic")
                        )
                    }

                    if (uiState.frequentTemplates.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "قوالب متكررة (اضغط للتعبئة):",
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.muted
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(uiState.frequentTemplates, key = { it.label }) { tpl ->
                                val t = tpl.lastTransaction
                                val formatted = FinanceEngine.formatCurrency(t.amount, t.currency)
                                SelectablePillChip(
                                    text = "${tpl.label} · $formatted",
                                    selected = false,
                                    onClick = {
                                        val methodHint = tpl.predictedMethod?.arabicLabel?.let { " $it" } ?: ""
                                        onQuickInputChange("${t.note} ${t.amount} ${t.currency.name}$methodHint")
                                    }
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = uiState.quickPreviewText.isNotBlank()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .testTag("quick_entry_preview"),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = uiState.quickPreviewText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Smart Monitor Coach & Insights Card
        item {
            val coach = uiState.coachSummary
            val allInsights = remember(coach.tips, uiState.insights) {
                (coach.tips.map { "✧" to it } + uiState.insights.map { it.icon to it.text })
                    .distinctBy { it.second }
            }
            val shownInsights = if (expandInsights) allInsights else allInsights.take(3)

            MeezaniCard(
                containerColor = MaterialTheme.colorScheme.surface,
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = "المراقب الذكي",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("المراقب الذكي والرؤى", style = MaterialTheme.typography.titleSmall)
                        Text("ملخص وتوجيه مبني على أرقامك", style = MaterialTheme.typography.bodySmall, color = sem.muted)
                    }
                    StatusPill(
                        text = coach.status,
                        color = ToneColor(coach.tone)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = coach.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(13.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("آخر 7 أيام", style = MaterialTheme.typography.labelSmall, color = sem.muted)
                            Spacer(modifier = Modifier.height(2.dp))
                            LtrNumberText(
                                text = FinanceEngine.formatDisplayFromUsd(coach.last7DaysUsd, settings),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(13.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("مصروف اليوم", style = MaterialTheme.typography.labelSmall, color = sem.muted)
                            Spacer(modifier = Modifier.height(2.dp))
                            LtrNumberText(
                                text = FinanceEngine.formatDisplayFromUsd(coach.todaySpendUsd, settings),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                if (shownInsights.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    shownInsights.forEach { (_, text) ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lightbulb,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(16.dp)
                                )
                                Text(text, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if (allInsights.size > 3) {
                        TextButton(
                            onClick = { expandInsights = !expandInsights },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                text = if (expandInsights) "إخفاء التفاصيل" else "عرض المزيد (${allInsights.size - 3})",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = if (expandInsights) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // 7. Consolidated Interactive Analytics Hub (Charts & Exposure)
        item {
            MeezaniCard {
                SectionHeaderRow(
                    title = "التحليلات والتوزيع",
                    icon = when (selectedAnalyticsTab) {
                        AnalyticsTab.TIMELINE -> Icons.Rounded.Insights
                        AnalyticsTab.MONTHLY_COMPARE -> Icons.Rounded.CompareArrows
                        AnalyticsTab.CATEGORIES -> Icons.Rounded.PieChart
                        AnalyticsTab.BUDGETS -> Icons.Rounded.TrackChanges
                        AnalyticsTab.CURRENCIES -> Icons.Rounded.CurrencyExchange
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(AnalyticsTab.entries) { tab ->
                        SelectablePillChip(
                            text = tab.label,
                            selected = selectedAnalyticsTab == tab,
                            onClick = { selectedAnalyticsTab = tab },
                            modifier = Modifier.testTag("analytics_tab_${tab.name.lowercase()}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                AnimatedContent(
                    targetState = selectedAnalyticsTab,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                    },
                    label = "analytics_hub_content"
                ) { tab ->
                    Column {
                        when (tab) {
                            AnalyticsTab.TIMELINE -> {
                                if (uiState.chartBars.isEmpty()) {
                                    Text(
                                        text = "لا توجد مصاريف لعرض الرسم البياني بعد.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sem.muted
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val avgText = if (uiState.chartMode == ChartMode.LAST_7_DAYS) {
                                            val avg = FinanceEngine.formatCurrency(uiState.chartTotalDisplay / 7.0, settings.displayCurrency)
                                            " · متوسط $avg/يوم"
                                        } else ""
                                        Text(
                                            text = "المجموع: ${FinanceEngine.formatCurrency(uiState.chartTotalDisplay, settings.displayCurrency)}$avgText",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = sem.muted,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            SelectablePillChip(
                                                text = "7 أيام",
                                                selected = uiState.chartMode == ChartMode.LAST_7_DAYS,
                                                onClick = { onChartModeChange(ChartMode.LAST_7_DAYS) }
                                            )
                                            SelectablePillChip(
                                                text = "الشهر",
                                                selected = uiState.chartMode == ChartMode.MONTH_WEEKLY,
                                                onClick = { onChartModeChange(ChartMode.MONTH_WEEKLY) }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    SpendingBarChart(
                                        bars = uiState.chartBars,
                                        currency = settings.displayCurrency
                                    )
                                }
                            }

                            AnalyticsTab.MONTHLY_COMPARE -> {
                                MonthlyComparisonChartsSection(
                                    report = uiState.monthlyComparison,
                                    settings = settings,
                                    onShareMonthlyReport = onShareMonthlyReport,
                                    onExportMonthlyReport = onExportMonthlyReport
                                )
                            }

                            AnalyticsTab.CATEGORIES -> {
                                ExpenseDonutChart(
                                    categoryTotalsUsd = metrics.categoryTotalsUsd,
                                    totalSpentUsd = metrics.spentUsd,
                                    settings = settings
                                )
                            }

                            AnalyticsTab.BUDGETS -> {
                                if (uiState.budgetAlerts.isEmpty()) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.Start
                                    ) {
                                        Text(
                                            text = "لم تحدد ميزانيات للفئات بعد. أضف ميزانية لمقارنة السقف بالإنفاق الفعلي بالأعمدة التفاعلية.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = sem.muted
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        OutlinedButton(
                                            onClick = onOpenAddBudgetModal,
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("+ إضافة ميزانية")
                                        }
                                    }
                                } else {
                                    BudgetVsActualBarChart(
                                        alerts = uiState.budgetAlerts,
                                        settings = settings
                                    )
                                }
                            }

                            AnalyticsTab.CURRENCIES -> {
                                if (uiState.currencyShares.isEmpty() && uiState.fxReports.isEmpty()) {
                                    Text(
                                        text = "أضف أرصدة العملات من الإعدادات لعرض توزيع القوة الشرائية.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sem.muted
                                    )
                                } else {
                                    CurrencyExposureBar(shares = uiState.currencyShares)
                                    if (uiState.fxReports.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        uiState.fxReports.forEach { rep ->
                                            Surface(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(bottom = 6.dp),
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                            ) {
                                                Text(
                                                    text = rep.summaryText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier.padding(10.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "حدّث أسعار الصرف دورياً من الإعدادات لتتبع القوة الشرائية.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sem.muted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 8. Category Budgets Summary
        if (uiState.budgetAlerts.isNotEmpty()) {
            item {
                MeezaniCard {
                    SectionHeaderRow(
                        title = "ميزانيات الفئات",
                        icon = Icons.Rounded.TrackChanges,
                        actionLabel = "+ ميزانية",
                        actionTestTag = "home_add_budget_button",
                        onActionClick = onOpenAddBudgetModal
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    uiState.budgetAlerts.forEach { alert ->
                        val tone = when {
                            alert.isOver -> ToneLevel.ALERT
                            alert.isWarning -> ToneLevel.WARN
                            else -> ToneLevel.GOOD
                        }
                        val (catIcon, catTint) = categoryIconAndTint(alert.category)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconBadge(
                                    icon = catIcon,
                                    tint = catTint,
                                    size = 26.dp,
                                    iconSize = 14.dp,
                                    cornerRadius = 8.dp
                                )
                                Text(alert.category, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                            LtrNumberText(
                                text = "${FinanceEngine.formatDisplayFromUsd(alert.spentUsd, settings)} / ${FinanceEngine.formatCurrency(alert.budget.amount, alert.budget.currency)} (${alert.percent}٪)",
                                color = ToneColor(tone),
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        ToneProgressBar(progress = (alert.percent / 100f).coerceIn(0f, 1f), tone = tone)
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        }

        // 9. Detected Recurring Patterns
        if (uiState.recurringPatterns.isNotEmpty()) {
            item {
                MeezaniCard {
                    SectionHeaderRow(
                        title = "أنماط وتكرارات مكتشفة",
                        icon = Icons.Rounded.Repeat,
                        iconTint = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "مصاريف تتكرر في سجلك؛ اضغط على المبلغ لإدخالها سريعاً:",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    uiState.recurringPatterns.forEach { pattern ->
                        val intervalText = pattern.averageIntervalDays?.let { "كل ≈ $it يوماً" } ?: "${pattern.count} مرات"
                        val lastAmtText = FinanceEngine.formatCurrency(pattern.lastAmount, pattern.lastCurrency)
                        val (catIcon, catTint) = categoryIconAndTint(pattern.category)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            border = if (pattern.isDueSoon) BorderStroke(1.dp, sem.warn) else null
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 11.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconBadge(
                                    icon = catIcon,
                                    tint = catTint,
                                    size = 34.dp,
                                    iconSize = 17.dp,
                                    cornerRadius = 10.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = pattern.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (pattern.isDueSoon) {
                                            StatusPill(
                                                text = "قريباً",
                                                color = sem.warn,
                                                icon = Icons.Rounded.Schedule
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${pattern.category} · $intervalText · ${pattern.preferredMethod.arabicLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sem.muted
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        onQuickInputChange("${pattern.label} ${pattern.lastAmount} ${pattern.lastCurrency.name} ${pattern.preferredMethod.arabicLabel}")
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("recurring_fill_${pattern.label}"),
                                    shape = RoundedCornerShape(11.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(lastAmtText, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 10. Wallets Card
        item {
            MeezaniCard {
                SectionHeaderRow(
                    title = "توزيع المحافظ",
                    icon = Icons.Rounded.Wallet
                )
                Spacer(modifier = Modifier.height(8.dp))
                CurrencyCode.entries.forEachIndexed { idx, c ->
                    val wb = state.wallets[c] ?: WalletBalance(c)
                    val usd = FinanceEngine.toUsd(wb.total, c, settings)
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = c.chartColor.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = c.name,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = c.chartColor
                                    )
                                }
                                Text(c.arabicName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            }
                            LtrNumberText(
                                text = "≈ ${FinanceEngine.formatDisplayFromUsd(usd, settings)}",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 13.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            WalletMethodMiniChip(
                                label = WalletMethod.CASH.arabicLabel,
                                value = FinanceEngine.formatCurrency(wb.cash, c),
                                modifier = Modifier.weight(1f)
                            )
                            WalletMethodMiniChip(
                                label = WalletMethod.ELECTRONIC.arabicLabel,
                                value = FinanceEngine.formatCurrency(wb.electronic, c),
                                modifier = Modifier.weight(1f)
                            )
                            WalletMethodMiniChip(
                                label = WalletMethod.STASH.arabicLabel,
                                value = FinanceEngine.formatCurrency(wb.stash, c),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (idx < CurrencyCode.entries.lastIndex) {
                        HorizontalDivider(color = sem.cardBorder.copy(alpha = 0.65f))
                    }
                }
            }
        }

        // 11. Recent Transactions
        item {
            val recent = state.transactions.takeLast(5).reversed()
            if (recent.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "لا حركات مسجلة بعد",
                    subtitle = "جرّب التسجيل السريع بالأعلى أو اضغط زر الإضافة لتسجيل أول حركة."
                )
            } else {
                MeezaniCard {
                    SectionHeaderRow(
                        title = "آخر الحركات",
                        icon = Icons.Rounded.ReceiptLong,
                        actionLabel = "كل السجل",
                        actionTestTag = "home_all_history_button",
                        onActionClick = onNavigateToHistory
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    recent.forEachIndexed { idx, tx ->
                        TransactionRow(
                            tx = tx,
                            onEdit = { onEditTransaction(tx) },
                            onUndo = { onUndoTransaction(tx.id) },
                            onQuickCategory = { onQuickCategory(tx) }
                        )
                        if (idx < recent.lastIndex) {
                            HorizontalDivider(color = sem.cardBorder.copy(alpha = 0.65f))
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun HeroSubStatTile(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color(0xFFF0BC5E),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            LtrNumberText(
                text = value,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalSemanticColors.current.cardBorder.copy(alpha = 0.7f)),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            IconBadge(
                icon = icon,
                tint = tint,
                size = 34.dp,
                iconSize = 18.dp,
                cornerRadius = 11.dp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SimpleSummaryStatCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    MeezaniCard(modifier = modifier, contentPadding = 14.dp) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconBadge(
                icon = icon,
                tint = tint,
                size = 28.dp,
                iconSize = 15.dp,
                cornerRadius = 8.dp
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = sem.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        LtrNumberText(
            text = value,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = sem.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WalletMethodMiniChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = sem.muted, maxLines = 1)
            LtrNumberText(
                text = value,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
