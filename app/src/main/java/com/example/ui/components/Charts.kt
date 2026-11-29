package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.CurrencyShare
import com.example.domain.model.ExpenseCategories
import com.example.domain.model.FinanceSettings
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.ChartBarPoint
import kotlin.math.roundToInt

@Composable
fun SpendingBarChart(
    bars: List<ChartBarPoint>,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    val maxVal = bars.maxOfOrNull { it.valueDisplay }?.coerceAtLeast(1.0) ?: 1.0
    val barBrush = Brush.verticalGradient(
        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(112.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        bars.forEach { bar ->
            val ratio = (bar.valueDisplay / maxVal).toFloat().coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                if (bar.valueDisplay > 0) {
                    Text(
                        text = bar.valueDisplay.roundToInt().toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((ratio * 62f).dp.coerceAtLeast(4.dp))
                        .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                        .background(barBrush)
                        .let {
                            if (bar.isCurrent) it.border(
                                BorderStroke(2.dp, sem.warn),
                                RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 3.dp, bottomEnd = 3.dp)
                            ) else it
                        }
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = bar.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = sem.muted,
                    textAlign = TextAlign.Center,
                    maxLines = 1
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
    val entries = categoryTotalsUsd.entries.sortedByDescending { it.value }
    if (entries.isEmpty() || totalSpentUsd <= 0.0) {
        Text(
            text = "لا مصاريف هذا الشهر بعد.",
            style = MaterialTheme.typography.bodySmall,
            color = LocalSemanticColors.current.muted
        )
        return
    }

    val colors = ExpenseCategories.chartColors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(
            modifier = Modifier
                .size(124.dp)
                .padding(4.dp)
        ) {
            val strokePx = 18.dp.toPx()
            val diameter = size.minDimension - strokePx
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            var startAngle = -90f
            entries.forEachIndexed { idx, (_, value) ->
                val sweep = (value / totalSpentUsd * 360.0).toFloat()
                drawArc(
                    color = colors[idx % colors.size],
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                )
                startAngle += sweep
            }
        }

        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            entries.forEachIndexed { idx, (cat, value) ->
                val pct = (value / totalSpentUsd * 100.0).roundToInt()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(colors[idx % colors.size])
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "$cat $pct٪ (${FinanceEngine.formatDisplayFromUsd(value, settings)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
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
                .height(11.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            shares.forEach { share ->
                Box(
                    modifier = Modifier
                        .weight(share.percent.toFloat().coerceAtLeast(0.5f))
                        .fillMaxHeight()
                        .background(share.currency.chartColor)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            shares.forEach { share ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(share.currency.chartColor)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "${share.currency.arabicName} ${share.percent.roundToInt()}٪",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
