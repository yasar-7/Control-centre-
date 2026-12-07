package com.example.service

import android.app.Notification
import android.content.Intent
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.data.SonicRepository
import com.example.model.SonicNotificationItem
import java.lang.ref.WeakReference

class SonicNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        instanceRef = WeakReference(this)
        publishNotifications()
    }

    override fun onListenerDisconnected() {
        instanceRef = null
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        publishNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        publishNotifications()
    }

    fun publishNotifications() {
        val repo = SonicRepository.get(applicationContext)
        // In Resource Mode, avoid repeated notification processing
        if (repo.resourceModeState.value.isActive) return

        val pm = applicationContext.packageManager
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val items = active
            .filter { it.packageName != applicationContext.packageName }
            .map { sbn ->
                val notif = sbn.notification
                val extras = notif.extras
                val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
                val appLabel = runCatching {
                    val ai = pm.getApplicationInfo(sbn.packageName, 0)
                    pm.getApplicationLabel(ai).toString()
                }.getOrDefault(sbn.packageName)
                val actionTitles = notif.actions?.mapNotNull { it.title?.toString() } ?: emptyList()
                val isPriority = notif.category == Notification.CATEGORY_CALL ||
                    notif.category == Notification.CATEGORY_MESSAGE ||
                    notif.category == Notification.CATEGORY_ALARM ||
                    (Build.VERSION.SDK_INT < Build.VERSION_CODES.O && @Suppress("DEPRECATION") (notif.priority >= Notification.PRIORITY_HIGH))

                SonicNotificationItem(
                    key = sbn.key,
                    packageName = sbn.packageName,
                    appName = appLabel,
                    title = title.ifEmpty { appLabel },
                    text = text,
                    postTimeMs = sbn.postTime,
                    isOngoing = sbn.isOngoing,
                    isClearable = sbn.isClearable,
                    isPriority = isPriority,
                    actionTitles = actionTitles
                )
            }
            .sortedByDescending { it.postTimeMs }
        repo.updateActiveNotifications(items)
    }

    fun dismissByKey(key: String) {
        runCatching { cancelNotification(key) }
    }

    fun dismissEligible(filteredPackages: Set<String>) {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        active.forEach { sbn ->
            if (sbn.isClearable && !sbn.isOngoing && !filteredPackages.contains(sbn.packageName)) {
                runCatching { cancelNotification(sbn.key) }
            }
        }
    }

    fun invokeAction(key: String, actionIndex: Int): Boolean {
        val active = runCatching { activeNotifications }.getOrNull() ?: return false
        val target = active.firstOrNull { it.key == key } ?: return false
        val action = target.notification.actions?.getOrNull(actionIndex) ?: return false
        return runCatching {
            action.actionIntent.send()
            true
        }.getOrDefault(false)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instanceRef = null
        return super.onUnbind(intent)
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<SonicNotificationListenerService>? = null

        fun current(): SonicNotificationListenerService? = instanceRef?.get()
    }
}
