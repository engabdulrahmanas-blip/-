package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.BudgetAlert
import com.example.domain.model.BudgetSuggestion
import com.example.domain.model.FinanceSettings
import com.example.domain.model.SavingsGoalItem
import com.example.domain.model.ToneLevel
import com.example.ui.components.BudgetVsActualBarChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExpenseDonutChart
import com.example.ui.components.GoalProgressRing
import com.example.ui.components.IconBadge
import com.example.ui.components.LtrNumberText
import com.example.ui.components.MeezaniCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.components.ToneColor
import com.example.ui.components.ToneContainerColor
import com.example.ui.components.ToneOnContainerColor
import com.example.ui.components.ToneProgressBar
import com.example.ui.components.categoryIconAndTint
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.MeezaniUiState
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun PlansScreen(
    uiState: MeezaniUiState,
    onAddBudgetClick: () -> Unit,
    onEditBudgetClick: (String) -> Unit,
    onDeleteBudget: (String) -> Unit,
    onAcceptBudgetSuggestion: (BudgetSuggestion) -> Unit,
    onAddGoalClick: () -> Unit,
    onDepositGoalClick: (SavingsGoalItem) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onAddPlanClick: () -> Unit,
    onExecutePlan: (String) -> Unit,
    onDeletePlan: (String) -> Unit,
    onWhatIfChange: (Double) -> Unit
) {
    val state = uiState.financeState
    val settings = state.settings
    val metrics = uiState.metrics
    val sem = LocalSemanticColors.current

    val orderedPlans = remember(state.plannedPurchases, settings) {
        FinanceEngine.planOrder(state)
    }
    val goalPairs = remember(state.goals) {
        state.goals.chunked(2)
    }
    val netDaily = remember(state.transactions, settings, uiState.whatIfDailyDisplay) {
        FinanceEngine.netDailyUsd(state) + FinanceEngine.toUsd(
            uiState.whatIfDailyDisplay,
            settings.displayCurrency,
            settings
        )
    }
    var whatIfText by remember(uiState.whatIfDailyDisplay) {
        mutableStateOf(
            if (uiState.whatIfDailyDisplay > 0) {
                if (uiState.whatIfDailyDisplay % 1.0 == 0.0) uiState.whatIfDailyDisplay.toLong().toString()
                else uiState.whatIfDailyDisplay.toString()
            } else ""
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Category Budgets Section
        item {
            SectionHeaderRow(
                title = "ميزانيات الفئات",
                icon = Icons.Rounded.TrackChanges,
                actionLabel = "+ ميزانية",
                actionTestTag = "plans_add_budget_button",
                onActionClick = onAddBudgetClick
            )
        }

        if (uiState.budgetAlerts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.TrackChanges,
                    title = "لا ميزانيات محددة بعد",
                    subtitle = "حدد سقفاً شهرياً للفئات مثل الطعام أو المواصلات لتلقي تنبيهات مبكرة."
                )
            }
        } else {
            // Stitch Horizontal Scrollable Category Budget Carousel
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(uiState.budgetAlerts, key = { "b_card_${it.category}" }) { alert ->
                        CategoryBudgetCarouselCard(
                            alert = alert,
                            daysLeft = metrics.daysLeft,
                            settings = settings,
                            onEdit = { onEditBudgetClick(alert.category) },
                            onDelete = { onDeleteBudget(alert.category) }
                        )
                    }
                }
            }

            item {
                MeezaniCard {
                    BudgetVsActualBarChart(
                        alerts = uiState.budgetAlerts,
                        settings = settings
                    )
                }
            }

            if (metrics.spentUsd > 0.0) {
                item {
                    MeezaniCard {
                        Text(
                            text = "توزيع مصاريف الشهر حسب الفئة",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        ExpenseDonutChart(
                            categoryTotalsUsd = metrics.categoryTotalsUsd,
                            totalSpentUsd = metrics.spentUsd,
                            settings = settings
                        )
                    }
                }
            }
        }

        if (uiState.budgetSuggestions.isNotEmpty()) {
            item {
                MeezaniCard(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                    borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.30f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconBadge(
                            icon = Icons.Rounded.Lightbulb,
                            tint = MaterialTheme.colorScheme.secondary,
                            containerColor = MaterialTheme.colorScheme.surface,
                            size = 36.dp,
                            iconSize = 18.dp,
                            cornerRadius = 12.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ميزانيات مقترحة لبياناتك",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "بنود صرفت عليها بشكل متكرر بدون سقف محدد بعد",
                                style = MaterialTheme.typography.bodySmall,
                                color = sem.muted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    uiState.budgetSuggestions.forEach { sug ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, sem.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = sug.category,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "صرفت ${FinanceEngine.formatDisplayFromUsd(sug.currentSpentUsd, settings)} (${sug.txCount} حركات) · المقترح ${FinanceEngine.formatCurrency(sug.suggestedAmount, sug.currency)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sem.muted
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { onAcceptBudgetSuggestion(sug) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("accept_budget_sug_${sug.category}"),
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text("اعتماد", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Savings Goals Section (Stitch 2-Column Ring Grid)
        item {
            Spacer(modifier = Modifier.height(2.dp))
            SectionHeaderRow(
                title = "أهداف الادخار",
                icon = Icons.Rounded.Savings,
                iconTint = sem.good,
                actionLabel = "+ هدف",
                actionTestTag = "plans_add_goal_button",
                onActionClick = onAddGoalClick
            )
        }

        if (state.goals.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Savings,
                    title = "لا أهداف ادخار بعد",
                    subtitle = "أضف هدفاً مثل صندوق الطوارئ أو جهاز جديد وسنحسب لك موعد الوصول."
                )
            }
        } else {
            itemsIndexed(goalPairs, key = { idx, pair -> "gp_${idx}_${pair.first().id}" }) { rowIndex, pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEachIndexed { colIndex, goal ->
                        val useGoldAccent = (rowIndex * 2 + colIndex) % 2 == 1
                        SavingsGoalRingCard(
                            goal = goal,
                            netDailyUsd = netDaily,
                            settings = settings,
                            useGoldAccent = useGoldAccent,
                            onDeposit = { onDepositGoalClick(goal) },
                            onDelete = { onDeleteGoal(goal.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // 3. Planned Purchases & Outings Section
        item {
            Spacer(modifier = Modifier.height(2.dp))
            SectionHeaderRow(
                title = "المشتريات المخططة",
                icon = Icons.Rounded.ShoppingBag,
                iconTint = MaterialTheme.colorScheme.secondary,
                actionLabel = "+ شراء أو مشوار",
                actionTestTag = "plans_add_purchase_button",
                onActionClick = onAddPlanClick
            )
        }

        // What-If Simulator Card
        item {
            MeezaniCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconBadge(
                        icon = Icons.Rounded.AutoGraph,
                        tint = MaterialTheme.colorScheme.secondary,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        size = 40.dp,
                        iconSize = 20.dp,
                        cornerRadius = 13.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "محاكي التوفير اليومي (${settings.displayCurrency.symbol})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "جرّب إدخال مبلغ توفير يومي لترى كيف تقترب مواعيد الشراء بأمان.",
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.muted
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = whatIfText,
                    onValueChange = { raw ->
                        whatIfText = raw
                        val normalized = FinanceEngine.normalizeDigitsOnly(raw).replace(',', '.')
                        onWhatIfChange(normalized.toDoubleOrNull() ?: 0.0)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("what_if_daily_input"),
                    placeholder = { Text("مثال: 5") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedBorderColor = sem.cardBorder,
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }

        if (orderedPlans.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ShoppingBag,
                    title = "لا خطط شراء بعد",
                    subtitle = "اضغط «+ شراء أو مشوار» وسأخبرك بالوقت الآمن لتنفيذها دون ضائقة."
                )
            }
        } else {
            itemsIndexed(orderedPlans, key = { _, pair -> "p_${pair.first.id}" }) { index, (plan, priorUsd) ->
                val advice = FinanceEngine.advisePlan(
                    plan = plan,
                    priorUsd = priorUsd,
                    whatIfDailyDisplay = uiState.whatIfDailyDisplay,
                    state = state,
                    metrics = metrics
                )
                val (planIcon, _) = categoryIconAndTint(plan.category)
                val badgeBg = ToneContainerColor(advice.level)
                val badgeFg = ToneOnContainerColor(advice.level)
                val (affordLabel, affordIcon) = when (advice.level) {
                    ToneLevel.GOOD -> "مناسب الآن" to Icons.Rounded.CheckCircle
                    ToneLevel.WARN -> "يفضّل التأجيل" to Icons.Rounded.Schedule
                    ToneLevel.ALERT -> "غير مناسب الآن" to Icons.Rounded.WarningAmber
                }

                MeezaniCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            IconBadge(
                                icon = planIcon,
                                tint = badgeFg,
                                containerColor = badgeBg,
                                size = 44.dp,
                                iconSize = 22.dp,
                                cornerRadius = 14.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${index + 1}. ${plan.name}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${plan.category} · ${plan.priority.arabicLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sem.muted
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPill(
                            text = affordLabel,
                            color = badgeFg,
                            containerColor = badgeBg,
                            icon = affordIcon
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LtrNumberText(
                            text = FinanceEngine.formatCurrency(plan.amount, plan.currency),
                            fontSize = 21.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        LtrNumberText(
                            text = "${advice.percent.roundToInt().coerceIn(0, 100)}%",
                            color = ToneColor(advice.level),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    ToneProgressBar(
                        progress = (advice.percent / 100.0).toFloat(),
                        tone = advice.level
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = badgeBg.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = advice.message,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = badgeFg
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { onExecutePlan(plan.id) },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("plan_execute_${plan.id}"),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("تم التنفيذ", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = { onDeletePlan(plan.id) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("plan_delete_${plan.id}"),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, sem.cardBorder)
                        ) {
                            Text("حذف", style = MaterialTheme.typography.labelMedium, color = sem.alert)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryBudgetCarouselCard(
    alert: BudgetAlert,
    daysLeft: Int,
    settings: FinanceSettings,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val sem = LocalSemanticColors.current
    val tone = when {
        alert.isOver -> ToneLevel.ALERT
        alert.isWarning -> ToneLevel.WARN
        else -> ToneLevel.GOOD
    }
    val (catIcon, _) = categoryIconAndTint(alert.category)
    val toneBg = ToneContainerColor(tone)
    val toneFg = ToneOnContainerColor(tone)
    val dailyLeft = (alert.limitUsd - alert.spentUsd) / max(1, daysLeft)

    MeezaniCard(
        modifier = Modifier.width(256.dp),
        contentPadding = 16.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconBadge(
                    icon = catIcon,
                    tint = toneFg,
                    containerColor = toneBg,
                    size = 38.dp,
                    iconSize = 19.dp,
                    cornerRadius = 13.dp
                )
                Text(
                    text = alert.category,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            StatusPill(
                text = "${alert.percent}٪",
                color = toneFg,
                containerColor = toneBg
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "الفعلي / المخطط",
                style = MaterialTheme.typography.labelSmall,
                color = sem.muted
            )
            LtrNumberText(
                text = "${FinanceEngine.formatDisplayFromUsd(alert.spentUsd, settings)} / ${FinanceEngine.formatCurrency(alert.budget.amount, alert.budget.currency)}",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Dual progress indicator: semantic actual bar + subtle planned baseline bar
        ToneProgressBar(
            progress = (alert.percent / 100f).coerceIn(0f, 1f),
            tone = tone,
            heightDp = 6
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(50))
                .background(sem.cardBorder)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (alert.isOver) {
                    "تجاوز ${FinanceEngine.formatDisplayFromUsd(alert.spentUsd - alert.limitUsd, settings)}"
                } else {
                    "متبقي ${FinanceEngine.formatDisplayFromUsd(dailyLeft, settings)}/يوم"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (alert.isOver) sem.alert else sem.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("budget_edit_${alert.category}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "تعديل ميزانية ${alert.category}",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("budget_delete_${alert.category}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "حذف ميزانية ${alert.category}",
                        tint = sem.alert,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SavingsGoalRingCard(
    goal: SavingsGoalItem,
    netDailyUsd: Double,
    settings: FinanceSettings,
    useGoldAccent: Boolean,
    onDeposit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    val left = max(0.0, goal.target - goal.saved)
    val pct = min(100.0, if (goal.target > 0) goal.saved / goal.target * 100.0 else 0.0)
    val lu = FinanceEngine.toUsd(left, goal.currency, settings)
    val ringColor = if (useGoldAccent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary

    val etaShort = when {
        left <= 0.0 -> "تحقق الهدف بالكامل!"
        netDailyUsd > 0 && lu > 0 -> "الوصول بعد ≈ ${ceil(lu / netDailyUsd).toInt()} يوم"
        !goal.deadline.isNullOrBlank() -> "الموعد: ${goal.deadline}"
        else -> "أضف إيداعاً لتسريع الوصول"
    }

    MeezaniCard(
        modifier = modifier,
        contentPadding = 14.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GoalProgressRing(
                progress = (pct / 100.0).toFloat(),
                percentText = "${pct.roundToInt()}%",
                ringColor = ringColor,
                size = 78.dp,
                strokeWidth = 7.dp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = goal.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            LtrNumberText(
                text = "${FinanceEngine.formatCurrency(goal.saved, goal.currency)} / ${FinanceEngine.formatCurrency(goal.target, goal.currency)}",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = sem.muted
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = etaShort,
                style = MaterialTheme.typography.labelSmall,
                color = if (left <= 0.0) sem.good else sem.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onDeposit,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("goal_deposit_${goal.id}"),
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (useGoldAccent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("إيداع", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("goal_delete_${goal.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "حذف هدف ${goal.name}",
                        tint = sem.alert,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
