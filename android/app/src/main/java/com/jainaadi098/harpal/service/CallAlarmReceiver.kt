package com.jainaadi098.harpal.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.jainaadi098.harpal.HarPalApp

/**
 * Triggered by AlarmManager.setExactAndAllowWhileIdle for scheduled simulated calls,
 * upcoming deadlines, or snoozed reminders. Uses a brief WakeLock + goAsync() so OEM
 * battery savers (e.g. Realme UI / ColorOS) do not kill the broadcast before the
 * full-screen incoming call foreground service starts.
 */
class CallAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        @Suppress("DEPRECATION")
        val wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "HarPal::AlarmReceiverWakeLock",
        ).apply {
            acquire(15_000L)
        }

        try {
            val app = context.applicationContext as? HarPalApp ?: return
            val prefs = app.preferences
            if (!prefs.current.callAlertsEnabled) return

            val bypassQuietHours = intent.getBooleanExtra(CallAlarmScheduler.EXTRA_BYPASS_QUIET_HOURS, false)
            if (!bypassQuietHours && prefs.isInsideQuietHours()) return

            val taskId = intent.getStringExtra(CallAlarmScheduler.EXTRA_TASK_ID)
            val taskTitle = intent.getStringExtra(CallAlarmScheduler.EXTRA_TASK_TITLE)
            CallForegroundService.triggerIncomingCall(
                context = context,
                taskId = taskId,
                taskTitle = taskTitle,
                isScheduledCall = true,
            )
        } finally {
            runCatching {
                if (wakeLock.isHeld) wakeLock.release()
            }
            pendingResult.finish()
        }
    }

    companion object {
        const val ACTION_TRIGGER_SCHEDULED_CALL = "com.jainaadi098.harpal.ACTION_TRIGGER_SCHEDULED_CALL"
    }
}
