package com.example.shamcash

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

private const val TAG = "ShamCashNotifListener"

class ShamCashNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val packageName = sbn.packageName.orEmpty()
        if (packageName == this.packageName) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val body = if (bigText.length > text.length) bigText else text

        if (!ShamCashParser.isShamCashNotification(packageName, title, body)) {
            return
        }

        val combined = listOf(title, body).filter { it.isNotBlank() }.joinToString("\n")
        ShamCashPendingStore.recordLastNotificationPreview(applicationContext, combined)

        val draft = ShamCashParser.parseShamCashText(
            rawText = combined,
            source = "إشعار شام كاش"
        ) ?: run {
            Log.d(TAG, "Sham Cash notification did not contain a parseable transfer amount.")
            return
        }

        val added = ShamCashPendingStore.enqueue(applicationContext, draft)
        if (added) {
            Log.d(TAG, "Captured Sham Cash transfer: ${draft.amount} ${draft.currency} expense=${draft.isExpense}")
        }
    }
}
