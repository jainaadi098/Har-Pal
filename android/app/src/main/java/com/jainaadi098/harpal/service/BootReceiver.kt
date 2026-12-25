package com.jainaadi098.harpal.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jainaadi098.harpal.HarPalApp

/**
 * Restores scheduled deadline call alarms, automation routines, and health reminders
 * automatically after device restart (BOOT_COMPLETED).
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as? HarPalApp ?: return
        if (app.preferences.current.callAlertsEnabled) {
            CallAlarmScheduler.scheduleUpcomingDeadlines(context, app.taskRepository.tasks.value)
        }
        RoutineScheduler.restoreAll(
            context = context,
            routines = app.routinesStore.routines.value,
            healthReminders = app.healthStore.reminders.value,
        )
        app.actionLogStore.record("boot_recovery", "Restored alarms and routines after reboot", "success")
    }
}
