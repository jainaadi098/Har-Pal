package com.jainaadi098.harpal.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jainaadi098.harpal.HarPalApp

/**
 * Reschedules upcoming deadline call alarms after the device restarts.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as? HarPalApp ?: return
        if (!app.preferences.current.callAlertsEnabled) return
        CallAlarmScheduler.scheduleUpcomingDeadlines(context, app.taskRepository.tasks.value)
    }
}
