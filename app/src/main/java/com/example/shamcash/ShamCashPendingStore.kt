package com.example.shamcash

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import kotlin.math.abs

object ShamCashPendingStore {

    private const val PREFS_NAME = "meezani_shamcash_store"
    private const val KEY_PENDING = "pending_transfers_json"
    private const val KEY_AUTO_RECORD_INCOMING = "auto_record_incoming"
    private const val KEY_LAST_CAPTURED_TEXT = "last_captured_notification"
    private const val DEDUP_WINDOW_MS = 90_000L

    private val _pendingFlow = MutableStateFlow<List<ShamCashTransferDraft>>(emptyList())
    val pendingFlow: StateFlow<List<ShamCashTransferDraft>> = _pendingFlow.asStateFlow()

    private val _autoRecordIncomingFlow = MutableStateFlow(false)
    val autoRecordIncomingFlow: StateFlow<Boolean> = _autoRecordIncomingFlow.asStateFlow()

    private val _lastCapturedTextFlow = MutableStateFlow("")
    val lastCapturedTextFlow: StateFlow<String> = _lastCapturedTextFlow.asStateFlow()

    fun refresh(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _pendingFlow.value = readPendingList(prefs.getString(KEY_PENDING, null))
        _autoRecordIncomingFlow.value = prefs.getBoolean(KEY_AUTO_RECORD_INCOMING, false)
        _lastCapturedTextFlow.value = prefs.getString(KEY_LAST_CAPTURED_TEXT, "").orEmpty()
    }

    fun setAutoRecordIncoming(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_AUTO_RECORD_INCOMING, enabled).apply()
        _autoRecordIncomingFlow.value = enabled
    }

    fun recordLastNotificationPreview(context: Context, preview: String) {
        val clean = preview.trim().take(200)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LAST_CAPTURED_TEXT, clean).apply()
        _lastCapturedTextFlow.value = clean
    }

    fun enqueue(context: Context, draft: ShamCashTransferDraft): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = readPendingList(prefs.getString(KEY_PENDING, null)).toMutableList()
        val isDuplicate = current.any { existing ->
            val sameRef = draft.referenceNumber.length >= 5 && existing.referenceNumber == draft.referenceNumber
            val sameRecentTransfer = existing.isExpense == draft.isExpense &&
                existing.currency == draft.currency &&
                abs(existing.amount - draft.amount) < 0.005 &&
                abs(existing.capturedAtMs - draft.capturedAtMs) < DEDUP_WINDOW_MS
            sameRef || sameRecentTransfer
        }
        if (isDuplicate) return false

        current.add(0, draft)
        val trimmed = current.take(25)
        savePendingList(prefs, trimmed)
        _pendingFlow.value = trimmed
        return true
    }

    fun remove(context: Context, draftId: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = readPendingList(prefs.getString(KEY_PENDING, null)).filterNot { it.id == draftId }
        savePendingList(prefs, updated)
        _pendingFlow.value = updated
    }

    fun clearAll(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_PENDING).apply()
        _pendingFlow.value = emptyList()
    }

    fun isNotificationAccessEnabled(context: Context): Boolean {
        return try {
            val enabledListeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            val expectedComponent = ComponentName(context, ShamCashNotificationListener::class.java).flattenToString()
            enabledListeners.contains(expectedComponent) ||
                enabledListeners.contains(context.packageName)
        } catch (_: Throwable) {
            false
        }
    }

    fun openNotificationAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun readPendingList(raw: String?): List<ShamCashTransferDraft> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(ShamCashTransferDraft.fromJson(it)) }
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun savePendingList(prefs: android.content.SharedPreferences, items: List<ShamCashTransferDraft>) {
        val arr = JSONArray()
        items.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_PENDING, arr.toString()).apply()
    }
}
