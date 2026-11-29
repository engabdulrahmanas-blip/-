package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.BudgetSuggestion
import com.example.domain.model.SavingsGoalItem
import com.example.domain.model.ToneLevel
import com.example.ui.components.LtrNumberText
import com.example.ui.components.MeezaniCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.ToneColor
import com.example.ui.components.ToneProgressBar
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        // 1. Category Budgets Section
        item {
            SectionHeaderRow(
                title = "📊 الميزانيات الشهرية للفئات",
                actionLabel = "+ ميزانية",
                actionTestTag = "plans_add_budget_button",
                onActionClick = onAddBudgetClick
            )
        }
        if (uiState.budgetAlerts.isEmpty()) {
            item {
                MeezaniCard {
                    Text(
                        text = "لم تحدد ميزانيات للفئات بعد (مثال: سقف 100$ للطعام).",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted
                    )
                }
            }
        } else {
            itemsIndexed(uiState.budgetAlerts, key = { _, item -> "b_${item.category}" }) { _, alert ->
                val tone = when {
                    alert.isOver -> ToneLevel.ALERT
                    alert.isWarning -> ToneLevel.WARN
                    else -> ToneLevel.GOOD
                }
                val dailyLeft = (alert.limitUsd - alert.spentUsd) / metrics.daysLeft
                MeezaniCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(alert.category, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${alert.percent}٪",
                            color = ToneColor(tone),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LtrNumberText(
                        text = "${FinanceEngine.formatDisplayFromUsd(alert.spentUsd, settings)} / ${FinanceEngine.formatCurrency(alert.budget.amount, alert.budget.currency)}",
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ToneProgressBar(progress = (alert.percent / 100f).coerceIn(0f, 1f), tone = tone)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (alert.isOver) {
                                "تجاوزت الحد بـ ${FinanceEngine.formatDisplayFromUsd(alert.spentUsd - alert.limitUsd, settings)}"
                            } else {
                                "متبقي ${FinanceEngine.formatDisplayFromUsd(alert.limitUsd - alert.spentUsd, settings)} (${FinanceEngine.formatDisplayFromUsd(dailyLeft, settings)}/يوم)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.muted,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { onEditBudgetClick(alert.category) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("تعديل", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = { onDeleteBudget(alert.category) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("حذف", style = MaterialTheme.typography.labelSmall, color = sem.alert)
                            }
                        }
                    }
                }
            }
        }

        if (uiState.budgetSuggestions.isNotEmpty()) {
            item {
                MeezaniCard(
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                ) {
                    Text("💡 ميزانيات مقترحة لبياناتك", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "بنود صرفت عليها بشكل متكرر بدون سقف محدد بعد:",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    uiState.budgetSuggestions.forEach { sug ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sug.category, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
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
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("اعتماد", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Savings Goals Section
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeaderRow(
                title = "🏦 أهداف الادخار",
                actionLabel = "+ هدف",
                actionTestTag = "plans_add_goal_button",
                onActionClick = onAddGoalClick
            )
        }
        if (state.goals.isEmpty()) {
            item {
                MeezaniCard {
                    Text(
                        text = "لا أهداف بعد (مثل: صندوق طوارئ).",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted
                    )
                }
            }
        } else {
            itemsIndexed(state.goals, key = { _, g -> "g_${g.id}" }) { _, goal ->
                val left = max(0.0, goal.target - goal.saved)
                val pct = min(100.0, if (goal.target > 0) goal.saved / goal.target * 100.0 else 0.0)
                val lu = FinanceEngine.toUsd(left, goal.currency, settings)
                val etaText = buildString {
                    if (left <= 0.0) {
                        append("🎉 تحقق الهدف!")
                    } else {
                        if (netDaily > 0 && lu > 0) {
                            append("بمعدل ادخارك الحالي تصل بعد ≈ ${ceil(lu / netDaily).toInt()} يوماً.")
                        } else {
                            append("لا فائض حالياً لتحديد موعد.")
                        }
                        if (!goal.deadline.isNullOrBlank()) {
                            val daysToDeadline = FinanceEngine.ceilDaysUntil(goal.deadline, FinanceEngine.todayStr())
                            val weeks = max(1, ceil(daysToDeadline / 7.0).toInt())
                            append(" للوصول بحلول ${goal.deadline} ادخر ≈ ${FinanceEngine.formatCurrency(left / weeks, goal.currency)} أسبوعياً.")
                        }
                    }
                }

                MeezaniCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(goal.name, style = MaterialTheme.typography.titleSmall)
                        Text("${pct.roundToInt()}٪", style = MaterialTheme.typography.bodySmall, color = sem.muted)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LtrNumberText(
                        text = "${FinanceEngine.formatCurrency(goal.saved, goal.currency)} / ${FinanceEngine.formatCurrency(goal.target, goal.currency)}",
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ToneProgressBar(progress = (pct / 100.0).toFloat(), tone = ToneLevel.GOOD)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(etaText, style = MaterialTheme.typography.bodySmall, color = sem.muted)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Button(
                            onClick = { onDepositGoalClick(goal) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("goal_deposit_${goal.id}"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("إيداع للهدف", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onDeleteGoal(goal.id) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("حذف", style = MaterialTheme.typography.labelMedium, color = sem.alert)
                        }
                    }
                }
            }
        }

        // 3. Planned Purchases & Outings Section
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionHeaderRow(
                title = "🛒 خطط الشراء والمشاوير",
                actionLabel = "+ شراء أو مشوار",
                actionTestTag = "plans_add_purchase_button",
                onActionClick = onAddPlanClick
            )
        }
        item {
            MeezaniCard {
                Text(
                    text = "أضف ما تنوي شراءه، وسأحدد الوقت المناسب مع حفظ احتياط الشهر القادم حتى لا يتركك الشراء في ضائقة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.muted
                )
            }
        }
        item {
            MeezaniCard {
                Text(
                    text = "🔮 ماذا لو وفّرت يومياً (${settings.displayCurrency.symbol})؟",
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.muted
                )
                Spacer(modifier = Modifier.height(6.dp))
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
                    placeholder = { Text("0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(13.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "غيّر الرقم لترى كيف تقترب المواعيد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.muted
                )
            }
        }

        if (orderedPlans.isEmpty()) {
            item {
                MeezaniCard {
                    Text(
                        text = "لا خطط بعد. اضغط «+ شراء أو مشوار» لتبدأ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted
                    )
                }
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
                MeezaniCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${index + 1}. ${plan.name}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = plan.priority.arabicLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.muted
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LtrNumberText(
                        text = FinanceEngine.formatCurrency(plan.amount, plan.currency),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ToneProgressBar(progress = (advice.percent / 100.0).toFloat(), tone = advice.level)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = advice.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = ToneColor(advice.level)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Button(
                            onClick = { onExecutePlan(plan.id) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("plan_execute_${plan.id}"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("تم التنفيذ", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onDeletePlan(plan.id) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("حذف", style = MaterialTheme.typography.labelMedium, color = sem.alert)
                        }
                    }
                }
            }
        }
    }
}
