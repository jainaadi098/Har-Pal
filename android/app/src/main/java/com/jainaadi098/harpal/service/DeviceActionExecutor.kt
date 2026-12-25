package com.jainaadi098.harpal.service

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import com.jainaadi098.harpal.data.repository.TaskRepository
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Executes real Android & backend actions invoked by Gemini Live function calling:
 * - set_alarm(hour, minute, label)
 * - set_timer(seconds, label)
 * - mark_task_done(task_id)
 * - snooze_call(task_id, minutes)
 */
class DeviceActionExecutor(
    private val context: Context,
    private val taskRepository: TaskRepository,
) {
    suspend fun execute(name: String, args: JsonObject): String {
        return when (name) {
            "set_alarm" -> setAlarm(
                hour = args["hour"]?.jsonPrimitive?.intOrNull ?: 8,
                minute = args["minute"]?.jsonPrimitive?.intOrNull ?: 0,
                label = args["label"]?.jsonPrimitive?.content ?: "Reminder",
            )

            "set_timer" -> setTimer(
                seconds = args["seconds"]?.jsonPrimitive?.intOrNull ?: 60,
                label = args["label"]?.jsonPrimitive?.content ?: "Timer",
            )

            "mark_task_done" -> {
                val taskId = args["task_id"]?.jsonPrimitive?.content.orEmpty()
                if (taskId.isBlank()) {
                    "Missing task_id"
                } else {
                    taskRepository.markTaskDone(taskId)
                    "Task $taskId marked as completed"
                }
            }

            "snooze_call" -> {
                val taskId = args["task_id"]?.jsonPrimitive?.content
                val minutes = (args["minutes"]?.jsonPrimitive?.intOrNull ?: 15).coerceIn(1, 1440)
                val taskTitle = taskRepository.tasks.value.firstOrNull { it.id == taskId }?.title
                if (!taskId.isNullOrBlank()) {
                    taskRepository.snoozeTask(taskId, minutes)
                }
                CallAlarmScheduler.scheduleSnooze(context, taskId, taskTitle, minutes)
                "Call snoozed for $minutes minutes"
            }

            else -> "Unknown tool: $name"
        }
    }

    private fun setAlarm(hour: Int, minute: Int, label: String): String {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra(AlarmClock.EXTRA_HOUR, safeHour)
            putExtra(AlarmClock.EXTRA_MINUTES, safeMinute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        }
        return runCatching {
            context.startActivity(intent)
            String.format("Alarm set for %02d:%02d (%s)", safeHour, safeMinute, label)
        }.getOrElse {
            "Could not launch clock app to set alarm: ${it.localizedMessage}"
        }
    }

    private fun setTimer(seconds: Int, label: String): String {
        val safeSeconds = seconds.coerceAtLeast(1)
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra(AlarmClock.EXTRA_LENGTH, safeSeconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        }
        return runCatching {
            context.startActivity(intent)
            "Timer set for $safeSeconds seconds ($label)"
        }.getOrElse {
            "Could not launch clock app to set timer: ${it.localizedMessage}"
        }
    }
}
