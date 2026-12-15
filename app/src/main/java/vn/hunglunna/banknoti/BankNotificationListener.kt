package vn.hunglunna.banknoti

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class BankNotificationListener : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
        WorkerScheduler.enqueuePending(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || SettingsStore.isPaused(this)) return
        if (sbn.packageName !in SettingsStore.allowedPackages(this)) return

        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bodyParts = mutableListOf<String>()

        extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?.takeIf { it.isNotBlank() }?.let(bodyParts::add)
        extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?.takeIf { it.isNotBlank() }?.let(bodyParts::add)
        extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.map { it.toString() }
            ?.filter { it.isNotBlank() }
            ?.let(bodyParts::addAll)

        val body = bodyParts.distinct().joinToString("\n").take(2_000)
        val appLabel = runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName,0)).toString() }.getOrDefault("")

        val envelope = NotificationEnvelope(
            packageName = sbn.packageName,
            appLabel = appLabel,
            title = title.take(300),
            body = body,
            postedAt = sbn.postTime,
            eventKey = sbn.key
        )

        // Only normalized fields and a filtered memo are encrypted locally. Raw notification is never queued.
        val parsed = TransactionParser.parse(envelope) ?: return

        serviceScope.launch {
            runCatching {
                if (SettingsStore.isPaused(this@BankNotificationListener) || sbn.packageName !in SettingsStore.allowedPackages(this@BankNotificationListener)) return@launch
                val json = org.json.JSONObject().put("transactionNumber", parsed.transactionNumber).put("amount", parsed.amount).put("type", parsed.type).put("transactionDate", parsed.transactionDate).put("sourcePackage", sbn.packageName)
                parsed.description?.let { json.put("description",it) }
                if(appLabel.isNotBlank()) json.put("sourceLabel",appLabel.take(80))
                val encrypted = SecureStore.encrypt(json.toString())
                val inserted = BankNotiDatabase.get(this@BankNotificationListener)
                    .queueDao()
                    .insertIgnore(
                        QueuedTransaction(
                            transactionId = parsed.transactionNumber,
                            encryptedPayload = encrypted
                        )
                    )

                if (inserted != -1L && SettingsStore.syncEnabled(this@BankNotificationListener)) {
                    WorkerScheduler.enqueue(this@BankNotificationListener, parsed.transactionNumber)
                }
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        NotificationListenerService.requestRebind(ComponentName(this, BankNotificationListener::class.java))
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
