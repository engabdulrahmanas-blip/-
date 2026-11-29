package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.CurrencyCode
import com.example.domain.model.ToneLevel
import com.example.domain.model.TransactionItem
import com.example.domain.model.WalletBalance
import com.example.domain.model.WalletMethod
import com.example.ui.components.CurrencyExposureBar
import com.example.ui.components.ExpenseDonutChart
import com.example.ui.components.LtrNumberText
import com.example.ui.components.MeezaniCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.SelectablePillChip
import com.example.ui.components.SpendingBarChart
import com.example.ui.components.ToneColor
import com.example.ui.components.ToneProgressBar
import com.example.ui.components.TransactionRow
import com.example.ui.theme.HeroEnd
import com.example.ui.theme.HeroMid
import com.example.ui.theme.HeroStart
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.ChartMode
import com.example.ui.viewmodel.MeezaniUiState
import kotlin.math.roundToInt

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
    onQuickCategory: (TransactionItem) -> Unit
) {
    val state = uiState.financeState
    val settings = state.settings
    val metrics = uiState.metrics
    val sem = LocalSemanticColors.current

    val hasMoney = metrics.liquidUsd + metrics.stashUsd > 0.0
    val needFx = listOf(CurrencyCode.TRY, CurrencyCode.SYP).any { c ->
        settings.rate(c) <= 0.0 && (state.wallets[c]?.total ?: 0.0) > 0.0
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        // 1. Quick Natural Language Entry Card
        item {
            MeezaniCard {
                Text(
                    text = "✨ سجّل بجملة واحدة",
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.muted
                )
                Spacer(modifier = Modifier.height(6.dp))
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
                                "فروج 2 كيلو 1080 سوري · قهوة 3$",
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onQuickSave() })
                    )
                    Button(
                        onClick = onQuickSave,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("quick_entry_save_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("حفظ")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "الوسيلة:",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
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
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "متكرر:",
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.muted,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        uiState.frequentTemplates.forEach { tpl ->
                            val t = tpl.lastTransaction
                            val formatted = FinanceEngine.formatCurrency(t.amount, t.currency)
                            SelectablePillChip(
                                text = "${tpl.label} ($formatted)",
                                selected = false,
                                onClick = {
                                    val methodHint = tpl.predictedMethod?.arabicLabel?.let { " $it" } ?: ""
                                    onQuickInputChange("${t.note} ${t.amount} ${t.currency.name}$methodHint")
                                }
                            )
                        }
                    }
                }

                if (uiState.quickPreviewText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = uiState.quickPreviewText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("quick_entry_preview")
                    )
                }
            }
        }

        // 2. Onboarding / Missing FX / Auto-Categorize Banners
        if (!hasMoney) {
            item {
                MeezaniCard(
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.07f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                ) {
                    Text("👋 ابدأ بخطوتين", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "أدخل أرصدتك الحالية (نقدي، إلكتروني، مخبأ) وأسعار الصرف، ثم سجّل مصاريفك بجملة واحدة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted
                    )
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
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.07f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                ) {
                    Text("💱 أسعار الصرف ناقصة", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "لديك رصيد بعملة بلا سعر صرف، فلن يكتمل حساب مجموعك.",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted
                    )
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
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.07f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("🧹 تصنيف ذكي للسجل", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "وجدنا ${uiState.uncategorizedSuggestions.size} حركات في «أخرى» يمكن تصنيفها أدق (مثل: $sample).",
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
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("تصنيف تلقائي")
                        }
                    }
                }
            }
        }

        // 3. Hero Total Balance Card
        item {
            val heroBrush = Brush.linearGradient(listOf(HeroStart, HeroMid, HeroEnd))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.extraLarge)
                    .background(heroBrush)
                    .drawBehind {
                        val center = Offset(size.width * 0.12f, size.height * 0.08f)
                        drawCircle(
                            color = Color.White.copy(alpha = 0.16f),
                            radius = 85.dp.toPx(),
                            center = center,
                            style = Stroke(width = 1.dp.toPx())
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.08f),
                            radius = 115.dp.toPx(),
                            center = center,
                            style = Stroke(width = 22.dp.toPx())
                        )
                    }
                    .padding(20.dp)
            ) {
                Column {
                    Text(
                        text = "إجمالي أموالك (سيولة + مخبأ)",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LtrNumberText(
                        text = FinanceEngine.formatDisplayFromUsd(metrics.liquidUsd + metrics.stashUsd, settings),
                        color = Color.White,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "سيولة: ${FinanceEngine.formatDisplayFromUsd(metrics.liquidUsd, settings)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.95f)
                        )
                        Text(
                            text = "مخبأ: ${FinanceEngine.formatDisplayFromUsd(metrics.stashUsd, settings)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.95f)
                        )
                        Text(
                            text = "الأيام المتبقية: ${metrics.daysLeft}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.95f)
                        )
                    }
                }
            }
        }

        // 4. Safe Daily Spend & Month Spend 2-Column Grid
        item {
            val pct = if (metrics.projectedMonthSpendUsd > 0 && metrics.liquidUsd > 0) {
                (metrics.spentUsd / (metrics.spentUsd + metrics.liquidUsd)).toFloat().coerceIn(0f, 1f)
            } else 0f

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                MeezaniCard(modifier = Modifier.weight(1f)) {
                    Text("آمن للإنفاق يومياً", style = MaterialTheme.typography.bodySmall, color = sem.muted)
                    Spacer(modifier = Modifier.height(4.dp))
                    LtrNumberText(
                        text = FinanceEngine.formatDisplayFromUsd(metrics.safeDailyUsd, settings),
                        color = sem.good,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (metrics.rawSafeDailyUsd > metrics.safeDailyUsd * 1.8) "يحفظ رصيد الشهر القادم" else "لباقي ${metrics.daysLeft} يوماً",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted
                    )
                }
                MeezaniCard(modifier = Modifier.weight(1f)) {
                    Text("أنفقت هذا الشهر", style = MaterialTheme.typography.bodySmall, color = sem.muted)
                    Spacer(modifier = Modifier.height(4.dp))
                    LtrNumberText(
                        text = FinanceEngine.formatDisplayFromUsd(metrics.spentUsd, settings),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ToneProgressBar(progress = pct)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "وارد: ${FinanceEngine.formatDisplayFromUsd(metrics.incomeUsd, settings)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted
                    )
                }
            }
        }

        // 5. Category Budgets Summary
        if (uiState.budgetAlerts.isNotEmpty()) {
            item {
                MeezaniCard {
                    SectionHeaderRow(
                        title = "📊 ميزانيات الفئات",
                        actionLabel = "+ ميزانية",
                        actionTestTag = "home_add_budget_button",
                        onActionClick = onOpenAddBudgetModal
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    uiState.budgetAlerts.forEach { alert ->
                        val tone = when {
                            alert.isOver -> ToneLevel.ALERT
                            alert.isWarning -> ToneLevel.WARN
                            else -> ToneLevel.GOOD
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(alert.category, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            LtrNumberText(
                                text = "${FinanceEngine.formatDisplayFromUsd(alert.spentUsd, settings)} / ${FinanceEngine.formatCurrency(alert.budget.amount, alert.budget.currency)} (${alert.percent}٪)",
                                color = ToneColor(tone),
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        ToneProgressBar(progress = (alert.percent / 100f).coerceIn(0f, 1f), tone = tone)
                    }
                }
            }
        }

        // 6. Smart Monitor Coach Card
        item {
            val coach = uiState.coachSummary
            MeezaniCard(
                containerColor = MaterialTheme.colorScheme.surface,
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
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
                        Text(
                            text = "مساعدك المالي الشخصي",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text("المراقب الذكي", style = MaterialTheme.typography.titleSmall)
                        Text("تحليل تلقائي لبياناتك المسجلة", style = MaterialTheme.typography.bodySmall, color = sem.muted)
                    }
                    Text(
                        text = coach.status,
                        style = MaterialTheme.typography.labelMedium,
                        color = ToneColor(coach.tone),
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(coach.message, style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("مصروف آخر 7 أيام", style = MaterialTheme.typography.labelSmall, color = sem.muted)
                        LtrNumberText(
                            text = FinanceEngine.formatDisplayFromUsd(coach.last7DaysUsd, settings),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("مصروف اليوم", style = MaterialTheme.typography.labelSmall, color = sem.muted)
                        LtrNumberText(
                            text = FinanceEngine.formatDisplayFromUsd(coach.todaySpendUsd, settings),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                coach.tips.forEach { tip ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        shape = RoundedCornerShape(13.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("✧", color = MaterialTheme.colorScheme.primary)
                            Text(tip, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onOpenAddModal,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("coach_add_button"),
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Text("＋ تسجيل حركة", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onNavigateToAssistant,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("coach_ask_button"),
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Text("🤖 استشر المساعد", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onNavigateToPlans,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("coach_plans_button"),
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Text("🎯 الميزانيات والخطط", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onNavigateToHistory,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("coach_history_button"),
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Text("▤ مراجعة السجل", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // 7. 7-Day / Monthly Bar Chart
        if (uiState.chartBars.isNotEmpty()) {
            item {
                MeezaniCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (uiState.chartMode == ChartMode.LAST_7_DAYS) "آخر 7 أيام" else "إنفاق الشهر أسبوعياً",
                            style = MaterialTheme.typography.titleMedium
                        )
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
                    Spacer(modifier = Modifier.height(4.dp))
                    val avgText = if (uiState.chartMode == ChartMode.LAST_7_DAYS) {
                        val avg = FinanceEngine.formatCurrency(uiState.chartTotalDisplay / 7.0, settings.displayCurrency)
                        " · المتوسط $avg/يوم"
                    } else ""
                    Text(
                        text = "المجموع: ${FinanceEngine.formatCurrency(uiState.chartTotalDisplay, settings.displayCurrency)}$avgText",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SpendingBarChart(bars = uiState.chartBars)
                }
            }
        }

        // 8. Smart Insights
        item {
            MeezaniCard {
                Text("🧠 رؤى ذكية", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                uiState.insights.forEach { item ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        shape = RoundedCornerShape(13.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(11.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(item.icon, fontSize = 16.sp)
                            Text(item.text, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        // 8b. Detected Recurring Patterns
        if (uiState.recurringPatterns.isNotEmpty()) {
            item {
                MeezaniCard {
                    Text("🔁 أنماط وتكرارات مكتشفة", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "مصاريف تتكرر في سجلك مع متوسط مدتها ووسيلتها المعتادة:",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    uiState.recurringPatterns.forEach { pattern ->
                        val intervalText = pattern.averageIntervalDays?.let { "كل ≈ $it يوماً" } ?: "${pattern.count} مرات"
                        val lastAmtText = FinanceEngine.formatCurrency(pattern.lastAmount, pattern.lastCurrency)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            shape = RoundedCornerShape(13.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = if (pattern.isDueSoon) BorderStroke(1.dp, sem.warn) else null
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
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
                                            Text(
                                                text = "مستحق قريباً",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = sem.warn,
                                                fontWeight = FontWeight.Bold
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

        // 9. Expense Breakdown Donut Chart
        item {
            MeezaniCard {
                Text("توزيع مصاريف الشهر", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                ExpenseDonutChart(
                    categoryTotalsUsd = metrics.categoryTotalsUsd,
                    totalSpentUsd = metrics.spentUsd,
                    settings = settings
                )
            }
        }

        // 10. Wallets Card
        item {
            MeezaniCard {
                Text("المحافظ", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                CurrencyCode.entries.forEachIndexed { idx, c ->
                    val wb = state.wallets[c] ?: WalletBalance(c)
                    val usd = FinanceEngine.toUsd(wb.total, c, settings)
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(c.arabicName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            LtrNumberText(
                                text = "≈ ${FinanceEngine.formatDisplayFromUsd(usd, settings)}",
                                color = sem.muted,
                                fontSize = 13.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "${WalletMethod.CASH.arabicLabel} ${FinanceEngine.formatCurrency(wb.cash, c)} · " +
                                "${WalletMethod.ELECTRONIC.arabicLabel} ${FinanceEngine.formatCurrency(wb.electronic, c)} · " +
                                "${WalletMethod.STASH.arabicLabel} ${FinanceEngine.formatCurrency(wb.stash, c)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.muted
                        )
                    }
                    if (idx < CurrencyCode.entries.lastIndex) {
                        HorizontalDivider(color = sem.cardBorder)
                    }
                }
            }
        }

        // 11. Recent Transactions
        item {
            MeezaniCard {
                SectionHeaderRow(
                    title = "آخر الحركات",
                    actionLabel = "كل السجل",
                    actionTestTag = "home_all_history_button",
                    onActionClick = onNavigateToHistory
                )
                Spacer(modifier = Modifier.height(6.dp))
                val recent = state.transactions.takeLast(5).reversed()
                if (recent.isEmpty()) {
                    Text(
                        text = "لا حركات بعد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    recent.forEachIndexed { idx, tx ->
                        TransactionRow(
                            tx = tx,
                            onEdit = { onEditTransaction(tx) },
                            onUndo = { onUndoTransaction(tx.id) },
                            onQuickCategory = { onQuickCategory(tx) }
                        )
                        if (idx < recent.lastIndex) {
                            HorizontalDivider(color = sem.cardBorder)
                        }
                    }
                }
            }
        }

        // 12. Currency Exposure & Purchasing Power Protection
        if (uiState.fxReports.isNotEmpty() || uiState.currencyShares.isNotEmpty()) {
            item {
                MeezaniCard {
                    Text("💱 توزيع العملات وحماية القيمة", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    CurrencyExposureBar(shares = uiState.currencyShares)
                    if (uiState.fxReports.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        uiState.fxReports.forEach { rep ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                shape = RoundedCornerShape(13.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(if (rep.adviceText != null) "📉" else "ℹ️")
                                    Text(rep.summaryText, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    Text(
                        text = "حدّث أسعار الصرف دورياً من الإعدادات لتتبع القوة الشرائية.",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted
                    )
                }
            }
        }
    }
}
