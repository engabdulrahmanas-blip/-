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

class WalletsFxWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WalletsFxWidget()
}

class WalletsFxWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(RESPONSIVE_SIZES)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = MeezaniWidgetDataLoader.loadSnapshot(context)
        provideContent {
            MeezaniWidgetTheme {
                WalletsFxContent(context = context, snapshot = snapshot)
            }
        }
    }

    @Composable
    private fun WalletsFxContent(context: Context, snapshot: WidgetSnapshot) {
        val size = LocalSize.current
        val isWide = size.width >= 240.dp
        val isTall = size.height >= 175.dp
        val settings = snapshot.state.settings

        val fxText = buildString {
            append("1$ = ")
            append(if (settings.fxTry > 0) "${formatRate(settings.fxTry)} ₺" else "— ₺")
            append(" · ")
            append(if (settings.fxSyp > 0) "${formatRate(settings.fxSyp)} ل.س" else "— ل.س")
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .appWidgetBackground()
                .background(GlanceTheme.colors.widgetBackground)
                .clickable(WidgetDeepLinks.launchMainAction(context, WidgetDeepLinks.ACTION_SETTINGS))
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Header
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(28.dp)
                        .cornerRadius(8.dp)
                        .background(GlanceTheme.colors.tertiary),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_wallet),
                        contentDescription = "المحافظ والصرف",
                        modifier = GlanceModifier.size(16.dp),
                        colorFilter = ColorFilter.tint(GlanceTheme.colors.onTertiary)
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = "المحافظ والصرف",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = fxText,
                        style = TextStyle(
                            color = GlanceTheme.colors.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }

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
            }

            Spacer(modifier = GlanceModifier.height(8.dp))

            // 3 Currency Balance Rows
            CurrencyCode.entries.forEachIndexed { idx, cur ->
                val wb = snapshot.state.wallets[cur] ?: WalletBalance(cur)
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .cornerRadius(10.dp)
                        .background(WidgetPalette.softSurface)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = cur.arabicName,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    if (isWide && (wb.cash > 0.0 || wb.electronic > 0.0)) {
                        Text(
                            text = "نقدي ${formatPlain(wb.cash)} · بنك ${formatPlain(wb.electronic)}",
                            style = TextStyle(
                                color = WidgetPalette.mutedText,
                                fontSize = 10.sp
                            ),
                            maxLines = 1
                        )
                        Spacer(modifier = GlanceModifier.width(8.dp))
                    }
                    Text(
                        text = formatWidgetCompactCurrency(wb.liquid, cur),
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
                if (idx < CurrencyCode.entries.lastIndex) {
                    Spacer(modifier = GlanceModifier.height(5.dp))
                }
            }

            if (isTall) {
                Spacer(modifier = GlanceModifier.defaultWeight())
                val hasRates = settings.rate(settings.displayCurrency) > 0.0
                val recStr = if (hasRates) FinanceEngine.formatDisplayFromUsd(snapshot.receivableUsd, settings) else "—"
                val payStr = if (hasRates) FinanceEngine.formatDisplayFromUsd(snapshot.payableUsd, settings) else "—"
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .cornerRadius(10.dp)
                        .background(WidgetPalette.accentSurface)
                        .clickable(WidgetDeepLinks.launchMainAction(context, WidgetDeepLinks.ACTION_PLANS))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "أهداف: ${snapshot.activeGoalsCount}",
                        style = TextStyle(
                            color = GlanceTheme.colors.onPrimaryContainer,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Text(
                        text = "لك $recStr · عليك $payStr",
                        style = TextStyle(
                            color = GlanceTheme.colors.onPrimaryContainer,
                            fontSize = 11.sp
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }

    private fun formatRate(rate: Double): String {
        return if (kotlin.math.abs(rate - rate.toLong()) < 0.005) {
            rate.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", rate).trimEnd('0').trimEnd('.')
        }
    }

    private fun formatPlain(amount: Double): String {
        return if (kotlin.math.abs(amount - amount.toLong()) < 0.005) {
            amount.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.1f", amount)
        }
    }

    companion object {
        private val RESPONSIVE_SIZES = setOf(
            DpSize(180.dp, 110.dp),
            DpSize(250.dp, 155.dp),
            DpSize(300.dp, 200.dp)
        )
    }
}
