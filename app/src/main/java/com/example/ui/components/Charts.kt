package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.BudgetAlert
import com.example.domain.model.CurrencyCode
import com.example.domain.model.CurrencyShare
import com.example.domain.model.ExpenseCategories
import com.example.domain.model.FinanceSettings
import com.example.domain.model.MonthlyComparisonReport
import com.example.domain.model.ToneLevel
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.ChartBarPoint
import ir.ehsannarmani.compose_charts.ColumnChart
import ir.ehsannarmani.compose_charts.PieChart
import ir.ehsannarmani.compose_charts.models.BarProperties
import ir.ehsannarmani.compose_charts.models.Bars
import ir.ehsannarmani.compose_charts.models.GridProperties
import ir.ehsannarmani.compose_charts.models.HorizontalIndicatorProperties
import ir.ehsannarmani.compose_charts.models.LabelHelperProperties
import ir.ehsannarmani.compose_charts.models.LabelProperties
import ir.ehsannarmani.compose_charts.models.Pie
import ir.ehsannarmani.compose_charts.models.PopupProperties
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SpendingBarChart(
    bars: List<ChartBarPoint>,
    currency: CurrencyCode = CurrencyCode.USD,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    if (bars.isEmpty()) return

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = sem.muted
    val surfaceColor = MaterialTheme.colorScheme.inverseSurface
    val inverseOnSurface = MaterialTheme.colorScheme.inverseOnSurface

    val maxVal = remember(bars) {
        ((bars.map { it.valueDisplay }.filter { it.isFinite() && it > 0.0 }.maxOrNull()?.times(1.18)) ?: 10.0).coerceAtLeast(1.0)
    }

    val chartData = remember(bars, primary, secondary) {
        val normalBrush = Brush.verticalGradient(
            listOf(primary, primary.copy(alpha = 0.55f))
        )
        val currentBrush = Brush.verticalGradient(
            listOf(secondary, primary)
        )
        bars.map { bar ->
            val safeVal = if (bar.valueDisplay.isFinite() && bar.valueDisplay > 0.0) bar.valueDisplay else 0.0
            Bars(
                label = bar.label,
                values = listOf(
                    Bars.Data(
                        label = "المصروف",
                        value = safeVal,
                        color = if (bar.isCurrent) currentBrush else normalBrush
                    )
                )
            )
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            ColumnChart(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp),
                data = chartData,
                maxValue = maxVal,
                minValue = 0.0,
                barProperties = BarProperties(
                    thickness = 18.dp,
                    spacing = 4.dp,
                    cornerRadius = Bars.Data.Radius.Rectangle(topLeft = 7.dp, topRight = 7.dp)
                ),
                labelProperties = LabelProperties(
                    enabled = true,
                    textStyle = TextStyle(
                        color = muted,
                        fontSize = 10.sp,
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.SemiBold
                    )
                ),
                indicatorProperties = HorizontalIndicatorProperties(
                    enabled = true,
                    textStyle = TextStyle(
                        color = muted,
                        fontSize = 10.sp,
                        fontFamily = CairoFontFamily
                    ),
                    contentBuilder = { v ->
                        if (v >= 1000.0) "${(v / 1000.0).let { "%.1f".format(it) }}k"
                        else v.roundToInt().toString()
                    }
                ),
                gridProperties = GridProperties(
                    enabled = true
                ),
                labelHelperProperties = LabelHelperProperties(enabled = false),
                popupProperties = PopupProperties(
                    enabled = true,
                    containerColor = surfaceColor,
                    cornerRadius = 8.dp,
                    textStyle = TextStyle(
                        color = inverseOnSurface,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CairoFontFamily
                    ),
                    contentBuilder = { popup ->
                        FinanceEngine.formatCurrency(popup.value, currency)
                    }
                )
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "اضغط على أي عمود لعرض القيمة بالتفصيل",
                style = MaterialTheme.typography.labelSmall,
                color = sem.muted
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(secondary)
                )
                Text(
                    text = "الفترة الحالية",
                    style = MaterialTheme.typography.labelSmall,
                    color = onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpenseDonutChart(
    categoryTotalsUsd: Map<String, Double>,
    totalSpentUsd: Double,
    settings: FinanceSettings,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    val entries = remember(categoryTotalsUsd) {
        categoryTotalsUsd.entries
            .filter { it.value.isFinite() && it.value > 0.0 }
            .sortedByDescending { it.value }
    }
    if (entries.isEmpty() || totalSpentUsd <= 0.0) {
        Text(
            text = "لا مصاريف هذا الشهر بعد.",
            style = MaterialTheme.typography.bodySmall,
            color = sem.muted
        )
        return
    }

    val colors = ExpenseCategories.chartColors
    var selectedCategory by remember(entries) { mutableStateOf<String?>(null) }
    var isDonutStyle by remember { mutableStateOf(true) }

    val pieData = remember(entries, selectedCategory, colors) {
        entries.mapIndexed { idx, (cat, value) ->
            val baseColor = colors[idx % colors.size]
            Pie(
                label = cat,
                data = value,
                color = baseColor,
                selectedColor = baseColor,
                selected = selectedCategory == cat
            )
        }
    }

    val selectedEntry = remember(entries, selectedCategory) {
        selectedCategory?.let { sel ->
            entries.indexOfFirst { it.key == sel }.takeIf { it >= 0 }?.let { idx ->
                Triple(entries[idx].key, entries[idx].value, colors[idx % colors.size])
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "اضغط على أي شريحة للتفاصيل",
                style = MaterialTheme.typography.labelSmall,
                color = sem.muted
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SelectablePillChip(
                    text = "مجوف",
                    selected = isDonutStyle,
                    onClick = { isDonutStyle = true }
                )
                SelectablePillChip(
                    text = "ممتلئ",
                    selected = !isDonutStyle,
                    onClick = { isDonutStyle = false }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(144.dp),
                contentAlignment = Alignment.Center
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    PieChart(
                        modifier = Modifier.size(134.dp),
                        data = pieData,
                        onPieClick = { clicked ->
                            selectedCategory = if (selectedCategory == clicked.label) null else clicked.label
                        },
                        selectedScale = 1.12f,
                        spaceDegree = if (pieData.size > 1) 3f else 0f,
                        selectedPaddingDegree = if (pieData.size > 1) 4f else 0f,
                        scaleAnimEnterSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        colorAnimEnterSpec = tween(260),
                        style = if (isDonutStyle) Pie.Style.Stroke(width = 21.dp) else Pie.Style.Fill
                    )
                }

                if (isDonutStyle) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = selectedEntry?.first ?: "الشهر",
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        LtrNumberText(
                            text = FinanceEngine.formatDisplayFromUsd(
                                selectedEntry?.second ?: totalSpentUsd,
                                settings
                            ),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = selectedEntry?.third ?: MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                entries.forEachIndexed { idx, (cat, value) ->
                    val pct = (value / totalSpentUsd * 100.0).roundToInt()
                    val sliceColor = colors[idx % colors.size]
                    val isSelected = selectedCategory == cat
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selectedCategory = if (isSelected) null else cat
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = sliceColor.copy(alpha = if (isSelected) 0.22f else 0.09f),
                        border = if (isSelected) BorderStroke(1.2.dp, sliceColor) else null
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(sliceColor)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "$cat $pct٪",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = selectedEntry != null) {
            selectedEntry?.let { (cat, usdVal, color) ->
                val pct = (usdVal / totalSpentUsd * 100.0).roundToInt()
                val (icon, _) = categoryIconAndTint(cat)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = color.copy(alpha = 0.11f),
                    border = BorderStroke(1.dp, color.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconBadge(
                                icon = icon,
                                tint = color,
                                size = 28.dp,
                                iconSize = 15.dp,
                                cornerRadius = 8.dp
                            )
                            Text(
                                text = "$cat ($pct٪ من مصاريف الشهر)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LtrNumberText(
                            text = FinanceEngine.formatDisplayFromUsd(usdVal, settings),
                            color = color,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BudgetVsActualBarChart(
    alerts: List<BudgetAlert>,
    settings: FinanceSettings,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    if (alerts.isEmpty()) return

    val shownAlerts = remember(alerts) { alerts.take(6) }
    val primary = MaterialTheme.colorScheme.primary
    val muted = sem.muted
    val good = sem.good
    val warn = sem.warn
    val alertColor = sem.alert
    val surfaceColor = MaterialTheme.colorScheme.inverseSurface
    val inverseOnSurface = MaterialTheme.colorScheme.inverseOnSurface

    val totalLimitUsd = remember(alerts) { alerts.sumOf { it.limitUsd } }
    val totalSpentUsd = remember(alerts) { alerts.sumOf { it.spentUsd } }
    val totalPct = if (totalLimitUsd > 0.0) ((totalSpentUsd / totalLimitUsd) * 100.0).roundToInt() else 0
    val totalTone = when {
        totalPct >= 100 -> ToneLevel.ALERT
        totalPct >= 80 -> ToneLevel.WARN
        else -> ToneLevel.GOOD
    }

    val chartItems = remember(shownAlerts, settings, primary, good, warn, alertColor) {
        shownAlerts.map { item ->
            val rawLimit = FinanceEngine.inDisplayAmount(item.limitUsd, settings)
            val rawSpent = FinanceEngine.inDisplayAmount(item.spentUsd, settings)
            val limitDisp = if (rawLimit.isFinite() && rawLimit > 0.0) rawLimit else 0.0
            val spentDisp = if (rawSpent.isFinite() && rawSpent > 0.0) rawSpent else 0.0
            val spentColor = when {
                item.isOver -> alertColor
                item.isWarning -> warn
                else -> good
            }
            val shortLabel = item.category.split(" ").firstOrNull()?.take(8) ?: item.category
            Bars(
                label = shortLabel,
                values = listOf(
                    Bars.Data(
                        label = "الميزانية",
                        value = limitDisp,
                        color = SolidColor(primary.copy(alpha = 0.45f))
                    ),
                    Bars.Data(
                        label = "المصروف",
                        value = spentDisp,
                        color = SolidColor(spentColor)
                    )
                )
            )
        }
    }

    val maxDisplayVal = remember(chartItems) {
        ((chartItems.flatMap { it.values }.map { it.value }.filter { it.isFinite() && it > 0.0 }.maxOrNull()?.times(1.18)) ?: 10.0).coerceAtLeast(1.0)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "إجمالي الميزانيات مقابل المصروف",
                    style = MaterialTheme.typography.labelSmall,
                    color = sem.muted
                )
                LtrNumberText(
                    text = "${FinanceEngine.formatDisplayFromUsd(totalSpentUsd, settings)} / ${FinanceEngine.formatDisplayFromUsd(totalLimitUsd, settings)}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            StatusPill(
                text = "المستخدم $totalPct٪",
                color = ToneColor(totalTone)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        ToneProgressBar(progress = (totalPct / 100f).coerceIn(0f, 1f), tone = totalTone, heightDp = 7)
        Spacer(modifier = Modifier.height(12.dp))

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            ColumnChart(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(182.dp),
                data = chartItems,
                maxValue = maxDisplayVal,
                minValue = 0.0,
                barProperties = BarProperties(
                    thickness = 12.dp,
                    spacing = 3.dp,
                    cornerRadius = Bars.Data.Radius.Rectangle(topLeft = 5.dp, topRight = 5.dp)
                ),
                labelProperties = LabelProperties(
                    enabled = true,
                    textStyle = TextStyle(
                        color = muted,
                        fontSize = 10.sp,
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.SemiBold
                    )
                ),
                indicatorProperties = HorizontalIndicatorProperties(
                    enabled = true,
                    textStyle = TextStyle(
                        color = muted,
                        fontSize = 10.sp,
                        fontFamily = CairoFontFamily
                    ),
                    contentBuilder = { v ->
                        if (v >= 1000.0) "${(v / 1000.0).let { "%.1f".format(it) }}k"
                        else v.roundToInt().toString()
                    }
                ),
                gridProperties = GridProperties(enabled = true),
                labelHelperProperties = LabelHelperProperties(enabled = false),
                popupProperties = PopupProperties(
                    enabled = true,
                    containerColor = surfaceColor,
                    cornerRadius = 8.dp,
                    textStyle = TextStyle(
                        color = inverseOnSurface,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CairoFontFamily
                    ),
                    contentBuilder = { popup ->
                        FinanceEngine.formatCurrency(popup.value, settings.displayCurrency)
                    }
                )
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(primary.copy(alpha = 0.45f))
                )
                Text("سقف الميزانية", style = MaterialTheme.typography.labelSmall, color = sem.muted)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(good)
                )
                Text("المصروف الفعلي", style = MaterialTheme.typography.labelSmall, color = sem.muted)
            }
            Spacer(modifier = Modifier.weight(1f))
            Text("اضغط على عمود للتفاصيل", style = MaterialTheme.typography.labelSmall, color = sem.muted)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CurrencyExposureBar(
    shares: List<CurrencyShare>,
    modifier: Modifier = Modifier
) {
    if (shares.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            shares.forEach { share ->
                Box(
                    modifier = Modifier
                        .weight(share.percent.toFloat().coerceAtLeast(0.5f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(share.currency.chartColor)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            shares.forEach { share ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = share.currency.chartColor.copy(alpha = 0.10f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(share.currency.chartColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${share.currency.arabicName} ${share.percent.roundToInt()}٪",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

private enum class CompareBreakdownMode(val label: String) {
    BY_CATEGORY("حسب الفئة"),
    BY_CURRENCY("حسب العملة")
}

@Composable
fun MonthlyComparisonChartsSection(
    report: MonthlyComparisonReport,
    settings: FinanceSettings,
    onShareMonthlyReport: () -> Unit,
    onExportMonthlyReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val muted = sem.muted
    val surfaceColor = MaterialTheme.colorScheme.inverseSurface
    val inverseOnSurface = MaterialTheme.colorScheme.inverseOnSurface

    var mode by rememberSaveable { mutableStateOf(CompareBreakdownMode.BY_CATEGORY) }

    val hasAnyData = report.currentSpentUsd > 0.0 || report.previousSpentUsd > 0.0
    val deltaTone = when {
        report.previousSpentUsd <= 0.0 -> ToneLevel.GOOD
        report.spentDeltaUsd > 0.0 -> ToneLevel.ALERT
        else -> ToneLevel.GOOD
    }
    val deltaBadgeText = when {
        report.previousSpentUsd <= 0.0 && report.currentSpentUsd > 0.0 -> "بداية الشهر"
        report.spentDeltaPercent == null -> "متوازن"
        report.spentDeltaUsd > 0.0 -> "ارتفاع +${report.spentDeltaPercent}٪"
        report.spentDeltaUsd < 0.0 -> "انخفاض ${abs(report.spentDeltaPercent)}٪"
        else -> "ثابت 0٪"
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Month-over-Month headline KPI row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = primary.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, primary.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Text(
                        text = report.currentMonthLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = sem.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    LtrNumberText(
                        text = FinanceEngine.formatDisplayFromUsd(report.currentSpentUsd, settings),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primary
                    )
                }
            }
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Text(
                        text = report.previousMonthLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = sem.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    LtrNumberText(
                        text = FinanceEngine.formatDisplayFromUsd(report.previousSpentUsd, settings),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                text = deltaBadgeText,
                color = ToneColor(deltaTone)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SelectablePillChip(
                    text = CompareBreakdownMode.BY_CATEGORY.label,
                    selected = mode == CompareBreakdownMode.BY_CATEGORY,
                    onClick = { mode = CompareBreakdownMode.BY_CATEGORY },
                    modifier = Modifier.testTag("compare_mode_category")
                )
                SelectablePillChip(
                    text = CompareBreakdownMode.BY_CURRENCY.label,
                    selected = mode == CompareBreakdownMode.BY_CURRENCY,
                    onClick = { mode = CompareBreakdownMode.BY_CURRENCY },
                    modifier = Modifier.testTag("compare_mode_currency")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (!hasAnyData) {
            Text(
                text = "سجّل مصاريف هذا الشهر أو الشهر الماضي لعرض المقارنة التفاعلية حسب الفئة والعملة.",
                style = MaterialTheme.typography.bodySmall,
                color = sem.muted
            )
        } else {
            val prevBrush = SolidColor(secondary.copy(alpha = 0.45f))
            val curBrush = SolidColor(primary)

            val chartBars = remember(report, mode, settings, primary, secondary) {
                when (mode) {
                    CompareBreakdownMode.BY_CATEGORY -> {
                        report.categoryComparisons.take(5).map { item ->
                            val prevVal = FinanceEngine.inDisplayAmount(item.previousMonthUsd, settings)
                                .takeIf { it.isFinite() && it > 0.0 } ?: 0.0
                            val curVal = FinanceEngine.inDisplayAmount(item.currentMonthUsd, settings)
                                .takeIf { it.isFinite() && it > 0.0 } ?: 0.0
                            val shortCat = item.category.split(" ").firstOrNull()?.take(8) ?: item.category
                            Bars(
                                label = shortCat,
                                values = listOf(
                                    Bars.Data(
                                        label = report.previousMonthLabel,
                                        value = prevVal,
                                        color = prevBrush
                                    ),
                                    Bars.Data(
                                        label = report.currentMonthLabel,
                                        value = curVal,
                                        color = curBrush
                                    )
                                )
                            )
                        }
                    }

                    CompareBreakdownMode.BY_CURRENCY -> {
                        report.currencyComparisons.map { item ->
                            val prevVal = FinanceEngine.inDisplayAmount(item.previousUsd, settings)
                                .takeIf { it.isFinite() && it > 0.0 } ?: 0.0
                            val curVal = FinanceEngine.inDisplayAmount(item.currentUsd, settings)
                                .takeIf { it.isFinite() && it > 0.0 } ?: 0.0
                            Bars(
                                label = item.currency.name,
                                values = listOf(
                                    Bars.Data(
                                        label = report.previousMonthLabel,
                                        value = prevVal,
                                        color = SolidColor(item.currency.chartColor.copy(alpha = 0.40f))
                                    ),
                                    Bars.Data(
                                        label = report.currentMonthLabel,
                                        value = curVal,
                                        color = SolidColor(item.currency.chartColor)
                                    )
                                )
                            )
                        }
                    }
                }
            }

            val maxDisplayVal = remember(chartBars) {
                ((chartBars.flatMap { it.values }.map { it.value }.filter { it.isFinite() && it > 0.0 }
                    .maxOrNull()?.times(1.18)) ?: 10.0).coerceAtLeast(1.0)
            }

            if (chartBars.isNotEmpty()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    ColumnChart(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(178.dp),
                        data = chartBars,
                        maxValue = maxDisplayVal,
                        minValue = 0.0,
                        barProperties = BarProperties(
                            thickness = 12.dp,
                            spacing = 3.dp,
                            cornerRadius = Bars.Data.Radius.Rectangle(topLeft = 5.dp, topRight = 5.dp)
                        ),
                        labelProperties = LabelProperties(
                            enabled = true,
                            textStyle = TextStyle(
                                color = muted,
                                fontSize = 10.sp,
                                fontFamily = CairoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            )
                        ),
                        indicatorProperties = HorizontalIndicatorProperties(
                            enabled = true,
                            textStyle = TextStyle(
                                color = muted,
                                fontSize = 10.sp,
                                fontFamily = CairoFontFamily
                            ),
                            contentBuilder = { v ->
                                if (v >= 1000.0) "${(v / 1000.0).let { "%.1f".format(it) }}k"
                                else v.roundToInt().toString()
                            }
                        ),
                        gridProperties = GridProperties(enabled = true),
                        labelHelperProperties = LabelHelperProperties(enabled = false),
                        popupProperties = PopupProperties(
                            enabled = true,
                            containerColor = surfaceColor,
                            cornerRadius = 8.dp,
                            textStyle = TextStyle(
                                color = inverseOnSurface,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = CairoFontFamily
                            ),
                            contentBuilder = { popup ->
                                FinanceEngine.formatCurrency(popup.value, settings.displayCurrency)
                            }
                        )
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(secondary.copy(alpha = 0.55f))
                        )
                        Text("الشهر الماضي", style = MaterialTheme.typography.labelSmall, color = sem.muted)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(primary)
                        )
                        Text("هذا الشهر", style = MaterialTheme.typography.labelSmall, color = sem.muted)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text("اضغط على عمود للتفاصيل", style = MaterialTheme.typography.labelSmall, color = sem.muted)
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            // Detailed breakdown list
            when (mode) {
                CompareBreakdownMode.BY_CATEGORY -> {
                    report.categoryComparisons.take(5).forEach { catItem ->
                        val (catIcon, catTint) = categoryIconAndTint(catItem.category)
                        val catTone = when {
                            catItem.previousMonthUsd <= 0.0 -> ToneLevel.GOOD
                            catItem.deltaUsd > 0.0 -> ToneLevel.ALERT
                            else -> ToneLevel.GOOD
                        }
                        val pctLabel = when {
                            catItem.previousMonthUsd <= 0.0 && catItem.currentMonthUsd > 0.0 -> "جديد"
                            catItem.deltaPercent == null -> "0٪"
                            catItem.deltaPercent > 0 -> "+${catItem.deltaPercent}٪"
                            else -> "${catItem.deltaPercent}٪"
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    IconBadge(
                                        icon = catIcon,
                                        tint = catTint,
                                        size = 28.dp,
                                        iconSize = 15.dp,
                                        cornerRadius = 8.dp
                                    )
                                    Column {
                                        Text(
                                            text = catItem.category,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "السابق: ${FinanceEngine.formatDisplayFromUsd(catItem.previousMonthUsd, settings)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sem.muted
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    LtrNumberText(
                                        text = FinanceEngine.formatDisplayFromUsd(catItem.currentMonthUsd, settings),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = pctLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ToneColor(catTone)
                                    )
                                }
                            }
                        }
                    }
                }

                CompareBreakdownMode.BY_CURRENCY -> {
                    report.currencyComparisons.forEach { curItem ->
                        val curTone = when {
                            curItem.previousAmount <= 0.0 -> ToneLevel.GOOD
                            curItem.deltaUsd > 0.0 -> ToneLevel.ALERT
                            else -> ToneLevel.GOOD
                        }
                        val pctLabel = when {
                            curItem.previousAmount <= 0.0 && curItem.currentAmount > 0.0 -> "جديد"
                            curItem.deltaPercent == null -> "0٪"
                            curItem.deltaPercent > 0 -> "+${curItem.deltaPercent}٪"
                            else -> "${curItem.deltaPercent}٪"
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = curItem.currency.chartColor.copy(alpha = 0.09f),
                            border = BorderStroke(1.dp, curItem.currency.chartColor.copy(alpha = 0.22f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(curItem.currency.chartColor)
                                        )
                                        Text(
                                            text = curItem.currency.arabicName,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "السابق: ${FinanceEngine.formatCurrency(curItem.previousAmount, curItem.currency)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sem.muted
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    LtrNumberText(
                                        text = FinanceEngine.formatCurrency(curItem.currentAmount, curItem.currency),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = curItem.currency.chartColor
                                    )
                                    Text(
                                        text = "≈ ${FinanceEngine.formatDisplayFromUsd(curItem.currentUsd, settings)} ($pctLabel)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ToneColor(curTone)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onShareMonthlyReport,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("monthly_report_share_button"),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "مشاركة التقرير الشهري",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("مشاركة التقرير", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onExportMonthlyReport,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("monthly_report_export_button"),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Download,
                    contentDescription = "تصدير تقرير المقارنة",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("تصدير CSV", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
