package com.jainaadi098.harpal.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.jainaadi098.harpal.HarPalApp
import com.jainaadi098.harpal.data.local.CapturedNotification
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

/**
 * Monitors incoming Gmail/Email and WhatsApp notifications ONLY when the user explicitly
 * enables Notification Access in Android Settings. Extracts sender, preview, and timestamp
 * to surface priority/urgent alerts and approval-gated "Create Task" / "Draft Reply" actions.
 */
class HarPalNotificationListenerService : NotificationListenerService() {

    private val timeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.US)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val statusBar = sbn ?: return
        val pkg = statusBar.packageName ?: return
        val notification = statusBar.notification ?: return

        val source = when {
            pkg in WHATSAPP_PACKAGES -> "WhatsApp"
            pkg in EMAIL_PACKAGES || notification.category == Notification.CATEGORY_EMAIL -> "Email"
            else -> return
        }

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
        val preview = (bigText?.takeIf { it.isNotBlank() } ?: text.orEmpty()).take(280)

        if (title.isBlank() && preview.isBlank()) return
        // Skip generic summary notifications like "3 new messages"
        if (preview.matches(Regex("^\\d+\\s+new\\s+messages?.*$", RegexOption.IGNORE_CASE))) return

        val app = applicationContext as? HarPalApp ?: return
        val sender = title.ifBlank { source }
        val isPriority = app.priorityContactsStore.isPrioritySender(sender)
        val isUrgent = isPriority || containsUrgentKeyword("$title $preview")

        app.notificationInboxStore.add(
            CapturedNotification(
                id = UUID.randomUUID().toString(),
                source = source,
                sender = sender,
                title = title,
                preview = preview,
                timestamp = LocalTime.now().format(timeFormatter),
                isUrgent = isUrgent,
                isPriorityContact = isPriority,
            )
        )
    }

    private fun containsUrgentKeyword(raw: String): Boolean {
        val lower = raw.lowercase(Locale.ROOT)
        return URGENT_KEYWORDS.any { lower.contains(it) }
    }

    companion object {
        private val WHATSAPP_PACKAGES = setOf(
            "com.whatsapp",
            "com.whatsapp.w4b",
        )
        private val EMAIL_PACKAGES = setOf(
            "com.google.android.gm",
            "com.microsoft.office.outlook",
            "com.yahoo.mobile.client.android.mail",
            "com.samsung.android.email.provider",
        )
        private val URGENT_KEYWORDS = listOf(
            "urgent",
            "asap",
            "deadline",
            "due today",
            "submit",
            "exam",
            "emergency",
            "important",
            "call me",
            "tomorrow",
        )

        fun isEnabled(context: Context): Boolean {
            val enabledListeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners",
            ).orEmpty()
            val expected = ComponentName(context, HarPalNotificationListenerService::class.java).flattenToString()
            return enabledListeners.contains(expected)
        }

        fun openSettings(context: Context) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { context.startActivity(intent) }
        }
    }
}
