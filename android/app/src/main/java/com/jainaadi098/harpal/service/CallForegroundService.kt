package com.jainaadi098.harpal.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.jainaadi098.harpal.HarPalApp
import com.jainaadi098.harpal.R
import com.jainaadi098.harpal.data.model.CallPhase
import com.jainaadi098.harpal.data.remote.GeminiLiveClient
import com.jainaadi098.harpal.data.remote.GeminiLiveListener
import com.jainaadi098.harpal.ui.call.CallActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * High-priority foreground call service handling:
 * - Full-screen incoming call notifications (USE_FULL_SCREEN_INTENT) using the saved assistant name
 * - Looping ringtone + vibration + WakeLock while ringing
 * - AudioFocusManager so Spotify/YouTube/media pauses cleanly
 * - Active Gemini Live voice session & in-call tool execution
 */
class CallForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var audioFocusManager: AudioFocusManager
    private lateinit var actionExecutor: DeviceActionExecutor
    private var geminiLiveClient: GeminiLiveClient? = null
    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var timerJob: Job? = null

    private var currentTaskId: String? = null
    private var currentTaskTitle: String? = null

    override fun onCreate() {
        super.onCreate()
        val app = application as HarPalApp
        audioFocusManager = AudioFocusManager(this)
        actionExecutor = DeviceActionExecutor(this, app.taskRepository)
        createCallNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_INCOMING_CALL -> {
                currentTaskId = intent.getStringExtra(EXTRA_TASK_ID)
                currentTaskTitle = intent.getStringExtra(EXTRA_TASK_TITLE)
                handleIncomingCall()
            }

            ACTION_START_ACTIVE_CALL -> {
                currentTaskId = intent.getStringExtra(EXTRA_TASK_ID) ?: currentTaskId
                currentTaskTitle = intent.getStringExtra(EXTRA_TASK_TITLE) ?: currentTaskTitle
                handleAnswerCall()
            }

            ACTION_ANSWER -> handleAnswerCall()
            ACTION_TOGGLE_MUTE -> handleToggleMute()
            ACTION_TOGGLE_SPEAKER -> handleToggleSpeaker()
            ACTION_MARK_CURRENT_DONE -> handleMarkCurrentDone()
            ACTION_DECLINE, ACTION_END_CALL -> {
                stopCallAndSelf()
                return START_NOT_STICKY
            }
        }
        return START_NOT_STICKY
    }

    private fun handleIncomingCall() {
        val app = application as HarPalApp
        val callerName = app.preferences.getAssistantName()

        CallSessionManager.setIncoming(
            assistantName = callerName,
            taskId = currentTaskId,
            taskTitle = currentTaskTitle,
        )

        acquireWakeLock()
        val notification = buildIncomingCallNotification(callerName, currentTaskTitle)
        startCallForeground(notification, includeMicrophone = false)
        startRingtoneAndVibration()
        launchCallActivity()
    }

    private fun handleAnswerCall() {
        val app = application as HarPalApp
        val settings = app.preferences.current
        val callerName = app.preferences.getAssistantName()

        stopRingtoneAndVibration()
        audioFocusManager.requestCallAudioFocus()
        audioFocusManager.setSpeakerphoneEnabled(true)

        CallSessionManager.setConnecting(
            assistantName = callerName,
            taskId = currentTaskId,
            taskTitle = currentTaskTitle,
        )

        val notification = buildActiveCallNotification(callerName, currentTaskTitle)
        startCallForeground(notification, includeMicrophone = true)
        launchCallActivity()

        startDurationTimer()
        connectGeminiLive(
            apiKey = settings.geminiApiKey,
            assistantName = callerName,
            language = settings.language,
            taskContext = app.taskRepository.buildTaskContextSummary(),
        )
    }

    private fun connectGeminiLive(
        apiKey: String,
        assistantName: String,
        language: com.jainaadi098.harpal.data.model.AppLanguage,
        taskContext: String,
    ) {
        geminiLiveClient?.stop()
        geminiLiveClient = GeminiLiveClient(
            listener = object : GeminiLiveListener {
                override fun onConnected() {
                    CallSessionManager.update {
                        it.copy(
                            phase = CallPhase.ACTIVE,
                            statusLabel = "Listening",
                        )
                    }
                }

                override fun onUserAmplitude(amplitude: Float) {
                    CallSessionManager.update {
                        it.copy(
                            userAmplitude = amplitude,
                            isUserSpeaking = amplitude > 0.08f,
                        )
                    }
                }

                override fun onAssistantAmplitude(amplitude: Float) {
                    CallSessionManager.update {
                        it.copy(
                            assistantAmplitude = amplitude,
                            isAssistantSpeaking = amplitude > 0.05f,
                        )
                    }
                }

                override fun onCaption(text: String) {
                    CallSessionManager.update { it.copy(liveCaption = text) }
                }

                override fun onStatus(status: String) {
                    CallSessionManager.update { it.copy(statusLabel = status) }
                }

                override fun onToolAction(toolName: String, summary: String) {
                    CallSessionManager.update { it.copy(lastActionMessage = summary) }
                }

                override fun onDisconnected(reason: String?) {
                    CallSessionManager.update {
                        if (it.phase != CallPhase.IDLE && it.phase != CallPhase.ENDED) {
                            it.copy(
                                statusLabel = reason ?: "Disconnected",
                                phase = CallPhase.ACTIVE,
                            )
                        } else it
                    }
                }
            },
            onToolCall = { name, args ->
                actionExecutor.execute(name, args)
            },
        )
        geminiLiveClient?.start(
            apiKey = apiKey,
            assistantName = assistantName,
            language = language,
            taskContext = taskContext,
            activeTaskId = currentTaskId,
            activeTaskTitle = currentTaskTitle,
        )
    }

    private fun handleToggleMute() {
        val next = !CallSessionManager.state.value.isMuted
        geminiLiveClient?.setMuted(next)
        CallSessionManager.update { it.copy(isMuted = next) }
    }

    private fun handleToggleSpeaker() {
        val next = !CallSessionManager.state.value.isSpeakerOn
        audioFocusManager.setSpeakerphoneEnabled(next)
        CallSessionManager.update { it.copy(isSpeakerOn = next) }
    }

    private fun handleMarkCurrentDone() {
        val app = application as HarPalApp
        val targetId = currentTaskId ?: app.taskRepository.nextPendingDeadline()?.id ?: return
        serviceScope.launch {
            app.taskRepository.markTaskDone(targetId)
            CallSessionManager.update {
                it.copy(lastActionMessage = "Marked done")
            }
        }
    }

    private fun startDurationTimer() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            var seconds = 0L
            while (isActive) {
                delay(1_000L)
                seconds++
                CallSessionManager.update { it.copy(durationSeconds = seconds) }
            }
        }
    }

    private fun startRingtoneAndVibration() {
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val r = RingtoneManager.getRingtone(this, uri)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                r.isLooping = true
            }
            r.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            r.play()
            ringtone = r
        }

        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            val pattern = longArrayOf(0, 800, 600, 800, 600)
            vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
            vibrator = vib
        }
    }

    private fun stopRingtoneAndVibration() {
        runCatching { ringtone?.stop() }
        ringtone = null
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (wakeLock?.isHeld == true) return
        @Suppress("DEPRECATION")
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "HarPal::IncomingCallWakeLock",
        ).apply {
            acquire(60_000L)
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    private fun launchCallActivity() {
        val intent = Intent(this, CallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        runCatching { startActivity(intent) }
    }

    private fun buildIncomingCallNotification(callerName: String, taskTitle: String?): Notification {
        val fullScreenIntent = Intent(this, CallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            100,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val answerIntent = Intent(this, CallForegroundService::class.java).apply {
            action = ACTION_ANSWER
        }
        val answerPendingIntent = PendingIntent.getService(
            this,
            101,
            answerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val declineIntent = Intent(this, CallForegroundService::class.java).apply {
            action = ACTION_DECLINE
        }
        val declinePendingIntent = PendingIntent.getService(
            this,
            102,
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val bodyText = if (!taskTitle.isNullOrBlank()) {
            "Incoming call • $taskTitle"
        } else {
            "Incoming call"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID_CALLS)
            .setSmallIcon(R.drawable.ic_stat_harpal)
            .setContentTitle(callerName)
            .setContentText(bodyText)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Decline", declinePendingIntent)
            .addAction(android.R.drawable.ic_menu_call, "Answer", answerPendingIntent)
            .build()
    }

    private fun buildActiveCallNotification(callerName: String, taskTitle: String?): Notification {
        val openIntent = Intent(this, CallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            103,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val endIntent = Intent(this, CallForegroundService::class.java).apply {
            action = ACTION_END_CALL
        }
        val endPendingIntent = PendingIntent.getService(
            this,
            104,
            endIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val content = if (!taskTitle.isNullOrBlank()) "Active call • $taskTitle" else "Active voice call"
        return NotificationCompat.Builder(this, CHANNEL_ID_CALLS)
            .setSmallIcon(R.drawable.ic_stat_harpal)
            .setContentTitle(callerName)
            .setContentText(content)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(openPendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "End Call", endPendingIntent)
            .build()
    }

    private fun createCallNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID_CALLS,
            getString(R.string.channel_calls_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = getString(R.string.channel_calls_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            setSound(null, null) // Service manages looping ringtone directly
        }
        manager.createNotificationChannel(channel)
    }

    private fun startCallForeground(notification: Notification, includeMicrophone: Boolean) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val hasMic = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (includeMicrophone && hasMic) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
            }
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    private fun stopCallAndSelf() {
        timerJob?.cancel()
        stopRingtoneAndVibration()
        geminiLiveClient?.stop()
        geminiLiveClient = null
        audioFocusManager.releaseCallAudioFocus()
        releaseWakeLock()
        CallSessionManager.update { it.copy(phase = CallPhase.ENDED) }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        timerJob?.cancel()
        stopRingtoneAndVibration()
        geminiLiveClient?.stop()
        audioFocusManager.releaseCallAudioFocus()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID_CALLS = "harpal_incoming_calls"
        const val NOTIFICATION_ID = 4201

        const val ACTION_INCOMING_CALL = "com.jainaadi098.harpal.ACTION_INCOMING_CALL"
        const val ACTION_START_ACTIVE_CALL = "com.jainaadi098.harpal.ACTION_START_ACTIVE_CALL"
        const val ACTION_ANSWER = "com.jainaadi098.harpal.ACTION_ANSWER"
        const val ACTION_DECLINE = "com.jainaadi098.harpal.ACTION_DECLINE"
        const val ACTION_END_CALL = "com.jainaadi098.harpal.ACTION_END_CALL"
        const val ACTION_TOGGLE_MUTE = "com.jainaadi098.harpal.ACTION_TOGGLE_MUTE"
        const val ACTION_TOGGLE_SPEAKER = "com.jainaadi098.harpal.ACTION_TOGGLE_SPEAKER"
        const val ACTION_MARK_CURRENT_DONE = "com.jainaadi098.harpal.ACTION_MARK_CURRENT_DONE"

        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"

        fun startDirectCall(context: Context, taskId: String? = null, taskTitle: String? = null) {
            val intent = Intent(context, CallForegroundService::class.java).apply {
                action = ACTION_START_ACTIVE_CALL
                putExtra(EXTRA_TASK_ID, taskId)
                putExtra(EXTRA_TASK_TITLE, taskTitle)
            }
            context.startForegroundService(intent)
        }

        fun triggerIncomingCall(context: Context, taskId: String? = null, taskTitle: String? = null) {
            val intent = Intent(context, CallForegroundService::class.java).apply {
                action = ACTION_INCOMING_CALL
                putExtra(EXTRA_TASK_ID, taskId)
                putExtra(EXTRA_TASK_TITLE, taskTitle)
            }
            context.startForegroundService(intent)
        }

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, CallForegroundService::class.java).apply {
                this.action = action
            }
            context.startService(intent)
        }
    }
}
