package com.jainaadi098.harpal.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.jainaadi098.harpal.data.model.TaskItem
import java.time.Instant

/**
 * Schedules reliable exact wake-up simulated calls via AlarmManager.setExactAndAllowWhileIdle()
 * paired with CallAlarmReceiver + Full-Screen Intent foreground notification.
 */
object CallAlarmScheduler {

    const val EXTRA_TASK_ID = "extra_task_id"
    const val EXTRA_TASK_TITLE = "extra_task_title"
    const val EXTRA_BYPASS_QUIET_HOURS = "extra_bypass_quiet_hours"

    fun canScheduleExactAlarms(context: Context): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun scheduleIncomingCall(
        context: Context,
        triggerAtMillis: Long,
        taskId: String?,
        taskTitle: String?,
        bypassQuietHours: Boolean = false,
    ): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, CallAlarmReceiver::class.java).apply {
            action = CallAlarmReceiver.ACTION_TRIGGER_SCHEDULED_CALL
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_TASK_TITLE, taskTitle)
            putExtra(EXTRA_BYPASS_QUIET_HOURS, bypassQuietHours)
        }
        val requestCode = (taskId ?: "scheduled_simulated_call").hashCode()
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val safeTrigger = triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + 2_000L)

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pendingIntent)
                false
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pendingIntent)
                true
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pendingIntent)
            false
        }
    }

    fun scheduleSimulatedCallInSeconds(
        context: Context,
        delaySeconds: Int,
        taskId: String? = null,
        taskTitle: String? = null,
    ): Boolean {
        val triggerAt = System.currentTimeMillis() + delaySeconds.coerceAtLeast(3) * 1_000L
        return scheduleIncomingCall(
            context = context,
            triggerAtMillis = triggerAt,
            taskId = taskId ?: "manual_sim_call",
            taskTitle = taskTitle,
            bypassQuietHours = true,
        )
    }

    fun scheduleSnooze(
        context: Context,
        taskId: String?,
        taskTitle: String?,
        minutes: Int,
    ): Boolean {
        val clampedMinutes = minutes.coerceIn(1, 1440)
        val triggerAt = System.currentTimeMillis() + clampedMinutes * 60_000L
        return scheduleIncomingCall(
            context = context,
            triggerAtMillis = triggerAt,
            taskId = taskId,
            taskTitle = taskTitle,
            bypassQuietHours = true,
        )
    }

    fun scheduleUpcomingDeadlines(context: Context, tasks: List<TaskItem>) {
        val now = System.currentTimeMillis()
        tasks.filter { !it.isCompleted }.take(5).forEach { task ->
            val dueMillis = runCatching { Instant.parse(task.dueAt).toEpochMilli() }.getOrNull()
                ?: return@forEach
            val reminderAt = dueMillis - 30 * 60_000L
            if (reminderAt > now + 10_000L) {
                scheduleIncomingCall(context, reminderAt, task.id, task.title, bypassQuietHours = false)
            }
        }
    }
}
