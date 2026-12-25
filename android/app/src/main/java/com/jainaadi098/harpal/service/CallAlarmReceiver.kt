package com.jainaadi098.harpal.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jainaadi098.harpal.HarPalApp

/**
 * Triggered by AlarmManager for upcoming deadlines or snoozed reminders.
 * Respects Call Alerts toggle and Quiet Hours before launching the full-screen incoming call.
 */
class CallAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? HarPalApp ?: return
        val prefs = app.preferences
        if (!prefs.current.callAlertsEnabled) return
        if (prefs.isInsideQuietHours()) return

        val taskId = intent.getStringExtra(CallAlarmScheduler.EXTRA_TASK_ID)
        val taskTitle = intent.getStringExtra(CallAlarmScheduler.EXTRA_TASK_TITLE)
        CallForegroundService.triggerIncomingCall(context, taskId, taskTitle)
    }
}
