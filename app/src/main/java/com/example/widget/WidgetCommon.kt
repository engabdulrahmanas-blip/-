package com.example.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceTheme
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.color.ColorProvider
import androidx.glance.material3.ColorProviders
import androidx.glance.unit.ColorProvider as GlanceColorProvider
import com.example.MainActivity
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.repository.ActionResult
import com.example.data.repository.FinanceRepository
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.CurrencyCode
import com.example.domain.model.DebtType
import com.example.domain.model.FinanceMetrics
import com.example.domain.model.FinanceState
import com.example.domain.model.FrequentTemplate
import com.example.domain.model.TransactionType
import com.example.ui.theme.AmberDark
import com.example.ui.theme.AmberLight
import com.example.ui.theme.CoralDark
import com.example.ui.theme.CoralLight
import com.example.ui.theme.DarkMuted
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldLight
import com.example.ui.theme.LightMuted
import com.example.ui.theme.LightSurfaceVariant
import com.example.ui.theme.MeezaniDarkColors
import com.example.ui.theme.MeezaniLightColors
import kotlinx.coroutines.flow.first

object WidgetDeepLinks {
    const val ACTION_HOME = "com.example.widget.OPEN_HOME"
    const val ACTION_ADD = "com.example.widget.OPEN_ADD"
    const val ACTION_ASSISTANT = "com.example.widget.OPEN_ASSISTANT"
    const val ACTION_HISTORY = "com.example.widget.OPEN_HISTORY"
    const val ACTION_SETTINGS = "com.example.widget.OPEN_SETTINGS"
    const val ACTION_PLANS = "com.example.widget.OPEN_PLANS"

    fun launchMainAction(context: Context, action: String): Action {
        val intent = Intent(context, MainActivity::class.java).apply {
            this.action = action
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return actionStartActivity(intent)
    }
}

object WidgetPalette {
    val colors = ColorProviders(
        light = MeezaniLightColors,
        dark = MeezaniDarkColors
    )
    val goodText: GlanceColorProvider = ColorProvider(EmeraldLight, EmeraldDark)
    val alertText: GlanceColorProvider = ColorProvider(CoralLight, CoralDark)
    val warnText: GlanceColorProvider = ColorProvider(AmberLight, AmberDark)
    val mutedText: GlanceColorProvider = ColorProvider(LightMuted, DarkMuted)
    val softSurface: GlanceColorProvider = ColorProvider(LightSurfaceVariant, DarkSurfaceVariant)
    val accentSurface: GlanceColorProvider = ColorProvider(Color(0xFFE0E6FF), Color(0xFF24336E))
    val goodSurface: GlanceColorProvider = ColorProvider(Color(0xFFD2F5E8), Color(0xFF0E4733))
    val alertSurface: GlanceColorProvider = ColorProvider(Color(0xFFFDE8EC), Color(0xFF471822))
    val warnSurface: GlanceColorProvider = ColorProvider(Color(0xFFFEF3D8), Color(0xFF473714))
}

@Composable
fun MeezaniWidgetTheme(content: @Composable () -> Unit) {
    GlanceTheme(colors = WidgetPalette.colors, content = content)
}

data class WidgetSnapshot(
    val state: FinanceState,
    val metrics: FinanceMetrics,
    val todaySpentUsd: Double,
    val templates: List<FrequentTemplate>,
    val activeGoalsCount: Int,
    val receivableUsd: Double,
    val payableUsd: Double
)

object MeezaniWidgetDataLoader {
    suspend fun loadSnapshot(context: Context): WidgetSnapshot {
        val db = AppDatabase.getInstance(context.applicationContext)
        val settingsStore = SettingsDataStore(context.applicationContext)
        val repository = FinanceRepository(db.financeDao(), settingsStore, context.applicationContext)
        val state = repository.financeStateFlow.first()
        val metrics = FinanceEngine.computeMetrics(state)
        val todayStr = FinanceEngine.todayStr()
        val todaySpentUsd = state.transactions
            .filter { it.type == TransactionType.EXPENSE && it.date == todayStr }
            .sumOf { FinanceEngine.txUsd(it, state.settings) }
        val templates = FinanceEngine.frequentTemplates(state.transactions, state)
        val activeGoals = state.goals.count { it.saved < it.target }
        val receivableUsd = state.debts
            .filter { it.type == DebtType.RECEIVABLE && it.remaining > 0.0 }
            .sumOf { FinanceEngine.toUsd(it.remaining, it.currency, state.settings) }
        val payableUsd = state.debts
            .filter { it.type == DebtType.PAYABLE && it.remaining > 0.0 }
            .sumOf { FinanceEngine.toUsd(it.remaining, it.currency, state.settings) }

        return WidgetSnapshot(
            state = state,
            metrics = metrics,
            todaySpentUsd = todaySpentUsd,
            templates = templates,
            activeGoalsCount = activeGoals,
            receivableUsd = receivableUsd,
            payableUsd = payableUsd
        )
    }
}

object MeezaniWidgetUpdater {
    suspend fun updateAll(context: Context) {
        val appContext = context.applicationContext
        runCatching { SummaryBalanceWidget().updateAll(appContext) }
        runCatching { QuickEntryWidget().updateAll(appContext) }
        runCatching { WalletsFxWidget().updateAll(appContext) }
    }
}

fun formatWidgetCompactCurrency(amount: Double, currency: CurrencyCode): String {
    val clean = if (kotlin.math.abs(amount - amount.toLong()) < 0.005) {
        amount.toLong().toString()
    } else {
        String.format(java.util.Locale.US, "%.2f", amount).trimEnd('0').trimEnd('.')
    }
    return when (currency) {
        CurrencyCode.USD -> "$$clean"
        CurrencyCode.TRY -> "$clean ₺"
        CurrencyCode.SYP -> "$clean ل.س"
    }
}

class RefreshWidgetsAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        MeezaniWidgetUpdater.updateAll(context)
    }
}

class QuickLogTemplateAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val query = parameters[KEY_QUERY].orEmpty()
        val label = parameters[KEY_LABEL].orEmpty()
        if (query.isBlank()) return

        val appContext = context.applicationContext
        val db = AppDatabase.getInstance(appContext)
        val settingsStore = SettingsDataStore(appContext)
        val repository = FinanceRepository(db.financeDao(), settingsStore, appContext)
        val state = repository.financeStateFlow.first()

        val result = repository.quickSave(query, null, state)
        val (statusMsg, isOk) = when (result) {
            is ActionResult.Success -> "✓ $label: ${result.message}" to true
            is ActionResult.Failure -> "⚠ ${result.message}" to false
        }

        updateAppWidgetState(appContext, glanceId) { prefs ->
            prefs[KEY_STATUS_MSG] = statusMsg
            prefs[KEY_STATUS_TYPE] = if (isOk) "ok" else "err"
            prefs[KEY_STATUS_TS] = System.currentTimeMillis()
        }
        MeezaniWidgetUpdater.updateAll(appContext)
    }

    companion object {
        val KEY_QUERY = ActionParameters.Key<String>("template_query")
        val KEY_LABEL = ActionParameters.Key<String>("template_label")
        val KEY_STATUS_MSG = stringPreferencesKey("quick_widget_status_msg")
        val KEY_STATUS_TYPE = stringPreferencesKey("quick_widget_status_type")
        val KEY_STATUS_TS = longPreferencesKey("quick_widget_status_ts")
    }
}
