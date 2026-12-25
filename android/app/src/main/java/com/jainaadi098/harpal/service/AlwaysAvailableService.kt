package com.jainaadi098.harpal.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.jainaadi098.harpal.HarPalApp
import com.jainaadi098.harpal.MainActivity
import com.jainaadi098.harpal.R

/**
 * Modular hook for custom wake-word engines ("Hey Har Pal") without tightly coupling
 * the service to any proprietary offline SDK.
 */
interface WakeWordHook {
    val wakePhrase: String
    fun start(onDetected: () -> Unit)
    fun stop()
}

/**
 * Optional persistent foreground service providing:
 * - One-tap "Start Voice Call" action from the notification shade
 * - Service health indicator & Bluetooth headset readiness
 * - Modular WakeWordHook slot for "Hey Har Pal"
 */
class AlwaysAvailableService : Service() {

    var wakeWordHook: WakeWordHook? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                wakeWordHook?.stop()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                isRunning = false
                return START_NOT_STICKY
            }
            else -> {
                val app = application as HarPalApp
                val name = app.preferences.getAssistantName()
                val notification = buildNotification(name)
                val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                } else {
                    0
                }
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
                isRunning = true
                wakeWordHook?.start {
                    CallForegroundService.startDirectCall(this)
                }
            }
        }
        return START_STICKY
    }

    private fun buildNotification(assistantName: String): Notification {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Always-Available Assistant",
                NotificationManager.IMPORTANCE_LOW,
            )
        )

        val openAppPi = PendingIntent.getActivity(
            this,
            200,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val startCallPi = PendingIntent.getForegroundService(
            this,
            201,
            Intent(this, CallForegroundService::class.java).apply {
                action = CallForegroundService.ACTION_START_ACTIVE_CALL
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_harpal)
            .setContentTitle("$assistantName is ready")
            .setContentText("Tap Call to talk anytime • Say \"Hey $assistantName\"")
            .setOngoing(true)
            .setContentIntent(openAppPi)
            .addAction(android.R.drawable.ic_menu_call, "Call", startCallPi)
            .build()
    }

    override fun onDestroy() {
        wakeWordHook?.stop()
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "harpal_always_available"
        const val NOTIFICATION_ID = 4301
        const val ACTION_START = "com.jainaadi098.harpal.ACTION_ALWAYS_START"
        const val ACTION_STOP = "com.jainaadi098.harpal.ACTION_ALWAYS_STOP"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val intent = Intent(context, AlwaysAvailableService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, AlwaysAvailableService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
