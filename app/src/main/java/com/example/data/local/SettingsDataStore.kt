package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.CurrencyCode
import com.example.domain.model.FinanceSettings
import com.example.domain.model.ThemeMode
import com.example.domain.model.WalletMethod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "meezani_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val DISPLAY_CURRENCY = stringPreferencesKey("display_currency")
        val FX_TRY = doublePreferencesKey("fx_try")
        val FX_SYP = doublePreferencesKey("fx_syp")
        val SAVINGS_PERCENT = intPreferencesKey("savings_percent")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AI_ENABLED = booleanPreferencesKey("ai_enabled")
        val LAST_METHOD = stringPreferencesKey("last_method")
        val LAST_METHOD_BY_CURRENCY = stringPreferencesKey("last_method_by_currency")
        val INITIAL_BALANCES_SET = booleanPreferencesKey("initial_balances_set")
    }

    val settingsFlow: Flow<FinanceSettings> = context.settingsDataStore.data.map { prefs ->
        val lmcJson = prefs[Keys.LAST_METHOD_BY_CURRENCY]
        val lmc = mutableMapOf<CurrencyCode, WalletMethod>()
        if (!lmcJson.isNullOrBlank()) {
            try {
                val obj = JSONObject(lmcJson)
                CurrencyCode.entries.forEach { c ->
                    val v = obj.optString(c.name, "")
                    if (v.isNotBlank()) lmc[c] = WalletMethod.fromKeyOrDefault(v)
                }
            } catch (_: Exception) {
            }
        }
        val storedDisplay = prefs[Keys.DISPLAY_CURRENCY]
        val displayCurrency = if (storedDisplay.isNullOrBlank() || storedDisplay.equals(CurrencyCode.TRY.name, ignoreCase = true)) {
            CurrencyCode.SYP
        } else {
            CurrencyCode.fromNameOrDefault(storedDisplay)
        }
        FinanceSettings(
            displayCurrency = displayCurrency,
            fxTry = prefs[Keys.FX_TRY] ?: 0.0,
            fxSyp = prefs[Keys.FX_SYP] ?: 0.0,
            savingsPercent = (prefs[Keys.SAVINGS_PERCENT] ?: 10).coerceIn(0, 100),
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            aiEnabled = prefs[Keys.AI_ENABLED] ?: true,
            lastMethod = prefs[Keys.LAST_METHOD]?.let { WalletMethod.fromKeyOrDefault(it) },
            lastMethodByCurrency = lmc,
            initialBalancesSet = prefs[Keys.INITIAL_BALANCES_SET] ?: false
        )
    }

    suspend fun updateSettings(settings: FinanceSettings) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_CURRENCY] = settings.displayCurrency.name
            prefs[Keys.FX_TRY] = settings.fxTry
            prefs[Keys.FX_SYP] = settings.fxSyp
            prefs[Keys.SAVINGS_PERCENT] = settings.savingsPercent.coerceIn(0, 100)
            prefs[Keys.THEME_MODE] = settings.themeMode.key
            prefs[Keys.AI_ENABLED] = settings.aiEnabled
            settings.lastMethod?.let { prefs[Keys.LAST_METHOD] = it.key }
            val obj = JSONObject()
            settings.lastMethodByCurrency.forEach { (c, m) -> obj.put(c.name, m.key) }
            prefs[Keys.LAST_METHOD_BY_CURRENCY] = obj.toString()
            prefs[Keys.INITIAL_BALANCES_SET] = settings.initialBalancesSet
        }
    }

    suspend fun updateLastMethod(currency: CurrencyCode, method: WalletMethod) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.LAST_METHOD] = method.key
            if (method != WalletMethod.STASH) {
                val obj = try {
                    JSONObject(prefs[Keys.LAST_METHOD_BY_CURRENCY] ?: "{}")
                } catch (_: Exception) {
                    JSONObject()
                }
                obj.put(currency.name, method.key)
                prefs[Keys.LAST_METHOD_BY_CURRENCY] = obj.toString()
            }
        }
    }

    suspend fun setAiEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.AI_ENABLED] = enabled
        }
    }

    suspend fun markInitialBalancesPrompted() {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.INITIAL_BALANCES_SET] = true
        }
    }
}
