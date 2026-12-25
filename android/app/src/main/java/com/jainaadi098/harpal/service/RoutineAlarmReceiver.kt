package com.jainaadi098.harpal.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.jainaadi098.harpal.HarPalApp
import com.jainaadi098.harpal.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class RoutineAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val app = context.applicationContext as? HarPalApp ?: run {
            pendingResult.finish()
            return
        }
        val id = intent.getStringExtra(RoutineScheduler.EXTRA_ROUTINE_ID).orEmpty()
        val title = intent.getStringExtra(RoutineScheduler.EXTRA_ROUTINE_TITLE) ?: "Routine"
        val action = intent.getStringExtra(RoutineScheduler.EXTRA_ROUTINE_ACTION) ?: "silent"
        val isHealth = intent.getBooleanExtra(RoutineScheduler.EXTRA_IS_HEALTH, false)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (isHealth) {
                    postReminderNotification(context, title, app.preferences.getAssistantName())
                    app.actionLogStore.record("health_reminder", title, "success")
                    app.healthStore.reminders.value.firstOrNull { it.id == id }?.let {
                        RoutineScheduler.scheduleHealthReminder(context, it)
                    }
                } else {
                    val executor = DeviceActionExecutor(context, app.taskRepository, app.notesStore, app.actionLogStore)
                    val result = when (action) {
                        "silent", "ring", "vibrate" ->
                            executor.execute("set_sound_mode", buildJsonObject { put("mode", action) })
                        "dnd_on" ->
                            executor.execute("set_dnd", buildJsonObject { put("enabled", true) })
                        "dnd_off" ->
                            executor.execute("set_dnd", buildJsonObject { put("enabled", false) })
                        "battery_alert" -> {
                            val pct = RoutineScheduler.getCurrentBatteryPercent(context)
                            postReminderNotification(context, "Battery at $pct% — consider Battery Saver", app.preferences.getAssistantName())
                            "Battery alert posted ($pct%)"
                        }
                        else -> "Routine executed"
                    }
                    app.routinesStore.updateStatus(id, result)
                    app.routinesStore.routines.value.firstOrNull { it.id == id }?.let {
                        RoutineScheduler.scheduleRoutine(context, it)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postReminderNotification(context: Context, text: String, title: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "harpal_reminders"
        manager.createNotificationChannel(
            NotificationChannel(channelId, "Reminders & Routines", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_harpal)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        manager.notify(text.hashCode(), notif)
    }
}
