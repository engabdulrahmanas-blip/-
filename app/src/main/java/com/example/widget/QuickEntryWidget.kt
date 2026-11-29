package com.example.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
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
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.R
import com.example.domain.model.FrequentTemplate

class QuickEntryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickEntryWidget()
}

class QuickEntryWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Responsive(RESPONSIVE_SIZES)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = MeezaniWidgetDataLoader.loadSnapshot(context)
        provideContent {
            MeezaniWidgetTheme {
                QuickEntryContent(context = context, snapshot = snapshot)
            }
        }
    }

    @Composable
    private fun QuickEntryContent(context: Context, snapshot: WidgetSnapshot) {
        val prefs = currentState<Preferences>()
        val statusMsg = prefs[QuickLogTemplateAction.KEY_STATUS_MSG]
        val statusType = prefs[QuickLogTemplateAction.KEY_STATUS_TYPE]
        val statusTs = prefs[QuickLogTemplateAction.KEY_STATUS_TS] ?: 0L
        val showStatus = !statusMsg.isNullOrBlank() &&
            (System.currentTimeMillis() - statusTs) < 60_000L

        val size = LocalSize.current
        val isTall = size.height >= 145.dp
        val isExtraTall = size.height >= 185.dp
        val templates = snapshot.templates.take(4)

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .appWidgetBackground()
                .background(GlanceTheme.colors.widgetBackground)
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
                        .background(GlanceTheme.colors.secondary),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_bolt),
                        contentDescription = "تسجيل سريع",
                        modifier = GlanceModifier.size(16.dp),
                        colorFilter = ColorFilter.tint(GlanceTheme.colors.onSecondary)
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Text(
                    text = "تسجيل سريع بلمسة",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.defaultWeight())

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
                        contentDescription = "إدخال مخصص",
                        modifier = GlanceModifier.size(15.dp),
                        colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary)
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Text(
                        text = "مخصص",
                        style = TextStyle(
                            color = GlanceTheme.colors.onPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }

            if (showStatus && statusMsg != null) {
                Spacer(modifier = GlanceModifier.height(6.dp))
                val isOk = statusType != "err"
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .cornerRadius(9.dp)
                        .background(if (isOk) WidgetPalette.goodSurface else WidgetPalette.alertSurface)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = statusMsg,
                        style = TextStyle(
                            color = if (isOk) WidgetPalette.goodText else WidgetPalette.alertText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(8.dp))

            if (templates.isEmpty()) {
                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .cornerRadius(12.dp)
                        .background(WidgetPalette.softSurface)
                        .clickable(WidgetDeepLinks.launchMainAction(context, WidgetDeepLinks.ACTION_ADD))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "سجّل مصاريفك الأولى لتظهر أزرار التسجيل السريع هنا",
                        style = TextStyle(
                            color = WidgetPalette.mutedText,
                            fontSize = 11.sp
                        ),
                        maxLines = 2
                    )
                }
            } else {
                val firstRow = templates.take(2)
                TemplateRow(firstRow)

                if (isTall && templates.size > 2) {
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    TemplateRow(templates.drop(2).take(2))
                }
            }

            if (isExtraTall) {
                Spacer(modifier = GlanceModifier.defaultWeight())
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .height(34.dp)
                            .cornerRadius(10.dp)
                            .background(WidgetPalette.accentSurface)
                            .clickable(WidgetDeepLinks.launchMainAction(context, WidgetDeepLinks.ACTION_ASSISTANT))
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_assistant),
                            contentDescription = "اسأل المساعد",
                            modifier = GlanceModifier.size(14.dp),
                            colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimaryContainer)
                        )
                        Spacer(modifier = GlanceModifier.width(4.dp))
                        Text(
                            text = "اسأل المساعد",
                            style = TextStyle(
                                color = GlanceTheme.colors.onPrimaryContainer,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Box(
                        modifier = GlanceModifier
                            .size(34.dp)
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
            }
        }
    }

    @Composable
    private fun TemplateRow(items: List<FrequentTemplate>) {
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            items.forEachIndexed { idx, tpl ->
                val tx = tpl.lastTransaction
                val amtStr = formatWidgetCompactCurrency(tx.amount, tx.currency)
                val methodLabel = tpl.predictedMethod?.arabicLabel?.let { " · $it" } ?: ""
                val amtPlain = if (kotlin.math.abs(tx.amount - tx.amount.toLong()) < 0.005) {
                    tx.amount.toLong().toString()
                } else {
                    tx.amount.toString()
                }
                val query = "${tx.note.ifBlank { tpl.label }} $amtPlain ${tx.currency.name}"
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .cornerRadius(12.dp)
                        .background(WidgetPalette.softSurface)
                        .clickable(
                            actionRunCallback<QuickLogTemplateAction>(
                                actionParametersOf(
                                    QuickLogTemplateAction.KEY_QUERY to query,
                                    QuickLogTemplateAction.KEY_LABEL to tpl.label
                                )
                            )
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tpl.label,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = "$amtStr$methodLabel",
                        style = TextStyle(
                            color = GlanceTheme.colors.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
                if (idx < items.lastIndex) {
                    Spacer(modifier = GlanceModifier.width(6.dp))
                }
            }
            if (items.size == 1) {
                Spacer(modifier = GlanceModifier.width(6.dp))
                Box(modifier = GlanceModifier.defaultWeight()) {}
            }
        }
    }

    companion object {
        private val RESPONSIVE_SIZES = setOf(
            DpSize(180.dp, 100.dp),
            DpSize(250.dp, 145.dp),
            DpSize(300.dp, 195.dp)
        )
    }
}
