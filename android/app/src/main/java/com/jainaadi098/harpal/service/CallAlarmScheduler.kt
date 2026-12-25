package com.jainaadi098.harpal.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.jainaadi098.harpal.data.model.TaskItem
import java.time.Instant

/**
 * Schedules exact wake-up incoming call alarms via AlarmManager for deadlines and snoozed calls.
 */
object CallAlarmScheduler {

    const val EXTRA_TASK_ID = "extra_task_id"
    const val EXTRA_TASK_TITLE = "extra_task_title"

    fun scheduleIncomingCall(
        context: Context,
        triggerAtMillis: Long,
        taskId: String?,
        taskTitle: String?,
    ): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, CallAlarmReceiver::class.java).apply {
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_TASK_TITLE, taskTitle)
        }
        val requestCode = (taskId ?: "direct_call").hashCode()
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val safeTrigger = triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + 1_000L)

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pendingIntent)
            }
            true
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pendingIntent)
            false
        }
    }

    fun scheduleSnooze(
        context: Context,
        taskId: String?,
        taskTitle: String?,
        minutes: Int,
    ): Boolean {
        val clampedMinutes = minutes.coerceIn(1, 1440)
        val triggerAt = System.currentTimeMillis() + clampedMinutes * 60_000L
        return scheduleIncomingCall(context, triggerAt, taskId, taskTitle)
    }

    fun scheduleUpcomingDeadlines(context: Context, tasks: List<TaskItem>) {
        val now = System.currentTimeMillis()
        tasks.filter { !it.isCompleted }.take(5).forEach { task ->
            val dueMillis = runCatching { Instant.parse(task.dueAt).toEpochMilli() }.getOrNull()
                ?: return@forEach
            // Remind 30 minutes before deadline if still in the future
            val reminderAt = dueMillis - 30 * 60_000L
            if (reminderAt > now + 10_000L) {
                scheduleIncomingCall(context, reminderAt, task.id, task.title)
            }
        }
    }
}
