package com.example.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.R
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.CurrencyCode
import com.example.domain.model.WalletBalance

class SummaryBalanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SummaryBalanceWidget()
}

class SummaryBalanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(RESPONSIVE_SIZES)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = MeezaniWidgetDataLoader.loadSnapshot(context)
        provideContent {
            MeezaniWidgetTheme {
                SummaryBalanceContent(context = context, snapshot = snapshot)
            }
        }
    }

    @Composable
    private fun SummaryBalanceContent(context: Context, snapshot: WidgetSnapshot) {
        val size = LocalSize.current
        val isWide = size.width >= 240.dp
        val isTall = size.height >= 170.dp
        val settings = snapshot.state.settings
        val metrics = snapshot.metrics

        val totalUsd = metrics.liquidUsd + metrics.stashUsd
        val totalDisplay = if (settings.rate(settings.displayCurrency) > 0.0) {
            FinanceEngine.formatDisplayFromUsd(totalUsd, settings)
        } else {
            val usdWb = snapshot.state.wallets[CurrencyCode.USD] ?: WalletBalance(CurrencyCode.USD)
            formatWidgetCompactCurrency(usdWb.total, CurrencyCode.USD)
        }

        val hasDailyLimit = metrics.safeDailyUsd > 0.0 && settings.rate(settings.displayCurrency) > 0.0
        val dailyLimitStr = if (hasDailyLimit) {
            FinanceEngine.formatDisplayFromUsd(metrics.safeDailyUsd, settings)
        } else {
            "—"
        }
        val todaySpentStr = if (settings.rate(settings.displayCurrency) > 0.0) {
            FinanceEngine.formatDisplayFromUsd(snapshot.todaySpentUsd, settings)
        } else {
            "—"
        }

        val dailyRatio = if (metrics.safeDailyUsd > 0.0) snapshot.todaySpentUsd / metrics.safeDailyUsd else 0.0
        val statusText = when {
            !hasDailyLimit -> "سجّل أرصدتك"
            dailyRatio > 1.0 -> "تجاوز اليوم"
            dailyRatio >= 0.8 -> "قرب الحد"
            else -> "ضمن الحد ✓"
        }
        val statusTextColor = when {
            !hasDailyLimit -> WidgetPalette.mutedText
            dailyRatio > 1.0 -> WidgetPalette.alertText
            dailyRatio >= 0.8 -> WidgetPalette.warnText
            else -> WidgetPalette.goodText
        }
        val statusBgColor = when {
            !hasDailyLimit -> WidgetPalette.softSurface
            dailyRatio > 1.0 -> WidgetPalette.alertSurface
            dailyRatio >= 0.8 -> WidgetPalette.warnSurface
            else -> WidgetPalette.goodSurface
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .appWidgetBackground()
                .background(GlanceTheme.colors.widgetBackground)
                .clickable(WidgetDeepLinks.launchMainAction(context, WidgetDeepLinks.ACTION_HOME))
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Header Row
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(28.dp)
                        .cornerRadius(8.dp)
                        .background(GlanceTheme.colors.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_wallet),
                        contentDescription = "ميزانيتي",
                        modifier = GlanceModifier.size(16.dp),
                        colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary)
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Text(
                    text = if (isWide) "ميزانيتي الذكية" else "ميزانيتي",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.defaultWeight())

                Box(
                    modifier = GlanceModifier
                        .size(32.dp)
                        .cornerRadius(10.dp)
                        .background(WidgetPalette.softSurface)
                        .clickable(actionRunCallback<RefreshWidgetsAction>()),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_refresh),
                        contentDescription = "تحديث",
                        modifier = GlanceModifier.size(16.dp),
                        colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurfaceVariant)
                    )
                }

                Spacer(modifier = GlanceModifier.width(6.dp))

                Row(
                    modifier = GlanceModifier
                        .height(32.dp)
                        .cornerRadius(10.dp)
                        .background(GlanceTheme.colors.primary)
                        .clickable(WidgetDeepLinks.launchMainAction(context, WidgetDeepLinks.ACTION_ADD))
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_add),
                        contentDescription = "إضافة حركة",
                        modifier = GlanceModifier.size(16.dp),
                        colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary)
                    )
                    if (isWide) {
                        Spacer(modifier = GlanceModifier.width(4.dp))
                        Text(
                            text = "إضافة",
                            style = TextStyle(
                                color = GlanceTheme.colors.onPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = GlanceModifier.height(8.dp))

            // Main Balance + Daily Status
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = "الرصيد الإجمالي",
                        style = TextStyle(
                            color = WidgetPalette.mutedText,
                            fontSize = 11.sp
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = totalDisplay,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = if (isWide) 20.sp else 17.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }

                Box(
                    modifier = GlanceModifier
                        .cornerRadius(10.dp)
                        .background(statusBgColor)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = statusText,
                        style = TextStyle(
                            color = statusTextColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            // Daily Limit vs Today Spent bar
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .cornerRadius(10.dp)
                    .background(WidgetPalette.softSurface)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "الحد الآمن: $dailyLimitStr",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = "اليوم: $todaySpentStr",
                    style = TextStyle(
                        color = statusTextColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }

            if (isTall) {
                Spacer(modifier = GlanceModifier.height(8.dp))

                // Quick Currency Liquid Breakdown
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    CurrencyCode.activeCurrencies.forEachIndexed { idx, cur ->
                        val wb = snapshot.state.wallets[cur] ?: WalletBalance(cur)
                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .cornerRadius(10.dp)
                                .background(WidgetPalette.accentSurface)
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = cur.name,
                                style = TextStyle(
                                    color = GlanceTheme.colors.onPrimaryContainer,
                                    fontSize = 10.sp
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = formatWidgetCompactCurrency(wb.liquid, cur),
                                style = TextStyle(
                                    color = GlanceTheme.colors.onPrimaryContainer,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                        if (idx < CurrencyCode.activeCurrencies.lastIndex) {
                            Spacer(modifier = GlanceModifier.width(6.dp))
                        }
                    }
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                // Quick Shortcuts Row
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .height(34.dp)
                            .cornerRadius(10.dp)
                            .background(WidgetPalette.softSurface)
                            .clickable(WidgetDeepLinks.launchMainAction(context, WidgetDeepLinks.ACTION_ASSISTANT))
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_assistant),
                            contentDescription = "المساعد المالي",
                            modifier = GlanceModifier.size(14.dp),
                            colorFilter = ColorFilter.tint(GlanceTheme.colors.primary)
                        )
                        Spacer(modifier = GlanceModifier.width(4.dp))
                        Text(
                            text = "المساعد",
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurface,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(6.dp))

                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .height(34.dp)
                            .cornerRadius(10.dp)
                            .background(WidgetPalette.softSurface)
                            .clickable(WidgetDeepLinks.launchMainAction(context, WidgetDeepLinks.ACTION_HISTORY))
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "السجل",
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurface,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(6.dp))

                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .height(34.dp)
                            .cornerRadius(10.dp)
                            .background(WidgetPalette.softSurface)
                            .clickable(WidgetDeepLinks.launchMainAction(context, WidgetDeepLinks.ACTION_PLANS))
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "الميزانيات",
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurface,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    companion object {
        private val RESPONSIVE_SIZES = setOf(
            DpSize(140.dp, 100.dp),
            DpSize(240.dp, 120.dp),
            DpSize(290.dp, 190.dp)
        )
    }
}
