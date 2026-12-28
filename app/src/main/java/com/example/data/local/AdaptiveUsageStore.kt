package com.example.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AdaptiveUsageSnapshot(
    val enabled: Boolean = true,
    val totalInteractions: Int = 0,
    val tabVisits: Map<String, Int> = emptyMap()
) {
    val mostVisitedTabLabel: String?
        get() {
            val topRoute = tabVisits.maxByOrNull { it.value }
                ?.takeIf { it.value >= 2 }
                ?.key
                ?: return null
            return when (topRoute) {
                "home" -> "الرئيسية"
                "plans" -> "التخطيط"
                "debts" -> "الديون"
                "history" -> "السجل"
                "settings" -> "الإعدادات"
                "assistant" -> "المساعد المالي"
                else -> null
            }
        }
}

class AdaptiveUsageStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _snapshot = MutableStateFlow(readSnapshot())
    val snapshot: StateFlow<AdaptiveUsageSnapshot> = _snapshot.asStateFlow()

    private fun readSnapshot(): AdaptiveUsageSnapshot {
        val enabled = prefs.getBoolean(KEY_ENABLED, true)
        val total = prefs.getInt(KEY_TOTAL_INTERACTIONS, 0)
        val visits = mutableMapOf<String, Int>()
        KNOWN_TABS.forEach { route ->
            val count = prefs.getInt(tabKey(route), 0)
            if (count > 0) visits[route] = count
        }
        return AdaptiveUsageSnapshot(
            enabled = enabled,
            totalInteractions = total,
            tabVisits = visits
        )
    }

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        _snapshot.value = readSnapshot()
    }

    fun recordTabVisit(route: String) {
        if (route !in KNOWN_TABS) return
        val current = prefs.getInt(tabKey(route), 0)
        val total = prefs.getInt(KEY_TOTAL_INTERACTIONS, 0)
        prefs.edit()
            .putInt(tabKey(route), current + 1)
            .putInt(KEY_TOTAL_INTERACTIONS, total + 1)
            .apply()
        _snapshot.value = readSnapshot()
    }

    fun recordSmartSave() {
        val total = prefs.getInt(KEY_TOTAL_INTERACTIONS, 0)
        prefs.edit()
            .putInt(KEY_TOTAL_INTERACTIONS, total + 1)
            .apply()
        _snapshot.value = readSnapshot()
    }

    fun resetMemory() {
        val editor = prefs.edit()
        editor.putInt(KEY_TOTAL_INTERACTIONS, 0)
        KNOWN_TABS.forEach { route -> editor.remove(tabKey(route)) }
        editor.apply()
        _snapshot.value = readSnapshot()
    }

    private fun tabKey(route: String) = "tab_visit_$route"

    companion object {
        private const val PREFS_NAME = "meezani_adaptive_usage"
        private const val KEY_ENABLED = "smart_adaptation_enabled"
        private const val KEY_TOTAL_INTERACTIONS = "total_interactions"
        private val KNOWN_TABS = listOf("home", "plans", "debts", "history", "settings", "assistant")
    }
}
