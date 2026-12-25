package com.jainaadi098.harpal.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Build
import com.jainaadi098.harpal.data.local.AutomationRoutine
import com.jainaadi098.harpal.data.local.HealthReminder
import java.util.Calendar

/**
 * Schedules time/day-based Automation Routines and Health/Lifestyle Reminders
 * via AlarmManager.setExactAndAllowWhileIdle(). Restored automatically on BOOT_COMPLETED.
 */
object RoutineScheduler {

    const val EXTRA_ROUTINE_ID = "extra_routine_id"
    const val EXTRA_ROUTINE_TITLE = "extra_routine_title"
    const val EXTRA_ROUTINE_ACTION = "extra_routine_action"
    const val EXTRA_IS_HEALTH = "extra_is_health"

    fun scheduleRoutine(context: Context, routine: AutomationRoutine) {
        if (!routine.isEnabled || routine.triggerType != "time") return
        val triggerAt = nextTriggerMillis(routine.timeHHmm)
        scheduleExact(
            context = context,
            requestCode = routine.id.hashCode(),
            triggerAtMillis = triggerAt,
            id = routine.id,
            title = routine.title,
            action = routine.action,
            isHealth = false,
        )
    }

    fun scheduleHealthReminder(context: Context, reminder: HealthReminder) {
        if (!reminder.isEnabled) return
        val triggerAt = nextTriggerMillis(reminder.timeHHmm)
        scheduleExact(
            context = context,
            requestCode = ("health_" + reminder.id).hashCode(),
            triggerAtMillis = triggerAt,
            id = reminder.id,
            title = "${reminder.kind}: ${reminder.label}",
            action = "health_notify",
            isHealth = true,
        )
    }

    fun restoreAll(
        context: Context,
        routines: List<AutomationRoutine>,
        healthReminders: List<HealthReminder>,
    ) {
        routines.filter { it.isEnabled }.forEach { scheduleRoutine(context, it) }
        healthReminders.filter { it.isEnabled }.forEach { scheduleHealthReminder(context, it) }
    }

    fun getCurrentBatteryPercent(context: Context): Int {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
    }

    private fun scheduleExact(
        context: Context,
        requestCode: Int,
        triggerAtMillis: Long,
        id: String,
        title: String,
        action: String,
        isHealth: Boolean,
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, RoutineAlarmReceiver::class.java).apply {
            putExtra(EXTRA_ROUTINE_ID, id)
            putExtra(EXTRA_ROUTINE_TITLE, title)
            putExtra(EXTRA_ROUTINE_ACTION, action)
            putExtra(EXTRA_IS_HEALTH, isHealth)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }
    }

    private fun nextTriggerMillis(hhmm: String): Long {
        val parts = hhmm.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 5_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }
}
