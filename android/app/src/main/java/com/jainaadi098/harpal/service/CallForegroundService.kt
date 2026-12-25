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
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.jainaadi098.harpal.HarPalApp
import com.jainaadi098.harpal.R
import com.jainaadi098.harpal.data.model.AppLanguage
import com.jainaadi098.harpal.data.model.AudioOutputRoute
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
import java.util.Locale

/**
 * High-priority foreground call service handling:
 * - Reliable full-screen incoming call notifications (USE_FULL_SCREEN_INTENT) using saved assistant name
 * - Looping ringtone + vibration + WakeLock while ringing
 * - Spoken greeting ("Hello Sir, ek important baat hai.") via TTS on scheduled simulated calls
 * - Bluetooth / Speaker / Earpiece audio route switching via AudioFocusManager
 * - Live scrolling transcript & post-call summary
 * - Active Gemini Live voice session with Google Search grounding & in-call tool execution
 */
class CallForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var audioFocusManager: AudioFocusManager
    private lateinit var actionExecutor: DeviceActionExecutor
    private var geminiLiveClient: GeminiLiveClient? = null
    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var textToSpeech: TextToSpeech? = null
    private var timerJob: Job? = null
    private var routeObserverJob: Job? = null

    private var currentTaskId: String? = null
    private var currentTaskTitle: String? = null
    private var currentIsScheduledCall: Boolean = false

    override fun onCreate() {
        super.onCreate()
        val app = application as HarPalApp
        audioFocusManager = AudioFocusManager(this)
        actionExecutor = DeviceActionExecutor(
            context = this,
            taskRepository = app.taskRepository,
            notesStore = app.notesStore,
            actionLogStore = app.actionLogStore,
        )
        createCallNotificationChannel()
        observeAudioRoutes()
    }

    private fun observeAudioRoutes() {
        routeObserverJob?.cancel()
        routeObserverJob = serviceScope.launch {
            audioFocusManager.availableRoutes.collect { routes ->
                CallSessionManager.update { it.copy(availableRoutes = routes) }
            }
        }
        serviceScope.launch {
            audioFocusManager.currentRoute.collect { route ->
                CallSessionManager.update {
                    it.copy(
                        audioRoute = route,
                        isSpeakerOn = route == AudioOutputRoute.SPEAKER,
                    )
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_INCOMING_CALL -> {
                currentTaskId = intent.getStringExtra(EXTRA_TASK_ID)
                currentTaskTitle = intent.getStringExtra(EXTRA_TASK_TITLE)
                currentIsScheduledCall = intent.getBooleanExtra(EXTRA_IS_SCHEDULED_CALL, false)
                handleIncomingCall()
            }

            ACTION_START_ACTIVE_CALL -> {
                currentTaskId = intent.getStringExtra(EXTRA_TASK_ID) ?: currentTaskId
                currentTaskTitle = intent.getStringExtra(EXTRA_TASK_TITLE) ?: currentTaskTitle
                currentIsScheduledCall = intent.getBooleanExtra(EXTRA_IS_SCHEDULED_CALL, false)
                handleAnswerCall()
            }

            ACTION_ANSWER -> handleAnswerCall()
            ACTION_TOGGLE_MUTE -> handleToggleMute()
            ACTION_TOGGLE_SPEAKER -> handleToggleSpeaker()
            ACTION_SET_AUDIO_ROUTE -> {
                val rawRoute = intent.getStringExtra(EXTRA_AUDIO_ROUTE)
                val target = AudioOutputRoute.entries.firstOrNull { it.name == rawRoute }
                if (target != null) {
                    audioFocusManager.setAudioRoute(target)
                }
            }
            ACTION_MARK_CURRENT_DONE -> handleMarkCurrentDone()
            ACTION_DECLINE -> {
                stopCallAndSelf(showPostCallSummary = false)
                return START_NOT_STICKY
            }
            ACTION_END_CALL -> {
                stopCallAndSelf(showPostCallSummary = true)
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
            isScheduledCall = currentIsScheduledCall,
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

        CallSessionManager.setConnecting(
            assistantName = callerName,
            taskId = currentTaskId,
            taskTitle = currentTaskTitle,
            isScheduledCall = currentIsScheduledCall,
            audioRoute = audioFocusManager.currentRoute.value,
            availableRoutes = audioFocusManager.availableRoutes.value,
        )

        val notification = buildActiveCallNotification(callerName, currentTaskTitle)
        startCallForeground(notification, includeMicrophone = true)
        launchCallActivity()

        startDurationTimer()

        if (currentIsScheduledCall) {
            speakScheduledGreeting(callerName, currentTaskTitle)
        }

        connectGeminiLive(
            apiKey = settings.geminiApiKey,
            assistantName = callerName,
            language = settings.language,
            taskContext = app.taskRepository.buildTaskContextSummary(),
        )
    }

    private fun speakScheduledGreeting(callerName: String, taskTitle: String?) {
        val greetingText = if (!taskTitle.isNullOrBlank()) {
            "Hello Sir, ek important baat hai. $taskTitle ka reminder hai."
        } else {
            "Hello Sir, ek important baat hai."
        }
        CallSessionManager.appendTranscript(isUser = false, speaker = callerName, chunk = greetingText)

        runCatching {
            textToSpeech?.shutdown()
            textToSpeech = TextToSpeech(this) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val tts = textToSpeech ?: return@TextToSpeech
                    val hiResult = tts.setLanguage(Locale("hi", "IN"))
                    if (hiResult == TextToSpeech.LANG_MISSING_DATA || hiResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                        tts.setLanguage(Locale.getDefault())
                    }
                    tts.setSpeechRate(0.98f)
                    tts.speak(greetingText, TextToSpeech.QUEUE_FLUSH, null, "scheduled_greeting")
                }
            }
        }
    }

    private fun connectGeminiLive(
        apiKey: String,
        assistantName: String,
        language: AppLanguage,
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

                override fun onUserTranscript(chunk: String) {
                    CallSessionManager.appendTranscript(isUser = true, speaker = "You", chunk = chunk)
                }

                override fun onAssistantTranscript(chunk: String) {
                    CallSessionManager.appendTranscript(isUser = false, speaker = assistantName, chunk = chunk)
                }

                override fun onStatus(status: String) {
                    CallSessionManager.update { it.copy(statusLabel = status) }
                }

                override fun onToolAction(toolName: String, summary: String) {
                    CallSessionManager.update { it.copy(lastActionMessage = summary) }
                    CallSessionManager.appendTranscript(isUser = false, speaker = assistantName, chunk = "($summary)")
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
            isScheduledCall = currentIsScheduledCall,
        )
    }

    private fun handleToggleMute() {
        val next = !CallSessionManager.state.value.isMuted
        geminiLiveClient?.setMuted(next)
        CallSessionManager.update { it.copy(isMuted = next) }
    }

    private fun handleToggleSpeaker() {
        val current = audioFocusManager.currentRoute.value
        val nextRoute = when (current) {
            AudioOutputRoute.SPEAKER -> AudioOutputRoute.EARPIECE
            AudioOutputRoute.EARPIECE -> AudioOutputRoute.SPEAKER
            AudioOutputRoute.BLUETOOTH -> AudioOutputRoute.SPEAKER
        }
        audioFocusManager.setAudioRoute(nextRoute)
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
            "Hello Sir, ek important baat hai • $taskTitle"
        } else {
            "Hello Sir, ek important baat hai."
        }

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val canUseFsi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            notificationManager.canUseFullScreenIntent()
        } else {
            true
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID_CALLS)
            .setSmallIcon(R.drawable.ic_stat_harpal)
            .setContentTitle(callerName)
            .setContentText(bodyText)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Decline", declinePendingIntent)
            .addAction(android.R.drawable.ic_menu_call, "Answer", answerPendingIntent)

        if (canUseFsi) {
            builder.setFullScreenIntent(fullScreenPendingIntent, true)
        }
        return builder.build()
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
            setSound(null, null)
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

    private fun buildPostCallSummary(): String {
        val s = CallSessionManager.state.value
        val mins = s.durationSeconds / 60
        val secs = s.durationSeconds % 60
        val topic = s.taskTitle?.let { " regarding \"$it\"" } ?: ""
        val turns = s.transcript.size
        val actionPart = s.lastActionMessage?.let { " Last action: $it." } ?: ""
        return "Call with ${s.assistantName}$topic lasted ${mins}m ${secs}s ($turns transcript line(s)).$actionPart"
    }

    private fun stopCallAndSelf(showPostCallSummary: Boolean) {
        timerJob?.cancel()
        stopRingtoneAndVibration()
        runCatching {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        }
        textToSpeech = null
        geminiLiveClient?.stop()
        geminiLiveClient = null
        audioFocusManager.releaseCallAudioFocus()
        releaseWakeLock()
        if (showPostCallSummary) {
            val summary = buildPostCallSummary()
            CallSessionManager.update {
                it.copy(
                    phase = CallPhase.ENDED,
                    postCallSummary = summary,
                    statusLabel = "Call ended",
                )
            }
        } else {
            CallSessionManager.reset()
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        timerJob?.cancel()
        routeObserverJob?.cancel()
        stopRingtoneAndVibration()
        runCatching {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        }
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
        const val ACTION_SET_AUDIO_ROUTE = "com.jainaadi098.harpal.ACTION_SET_AUDIO_ROUTE"
        const val ACTION_MARK_CURRENT_DONE = "com.jainaadi098.harpal.ACTION_MARK_CURRENT_DONE"

        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_IS_SCHEDULED_CALL = "extra_is_scheduled_call"
        const val EXTRA_AUDIO_ROUTE = "extra_audio_route"

        fun startDirectCall(context: Context, taskId: String? = null, taskTitle: String? = null) {
            val intent = Intent(context, CallForegroundService::class.java).apply {
                action = ACTION_START_ACTIVE_CALL
                putExtra(EXTRA_TASK_ID, taskId)
                putExtra(EXTRA_TASK_TITLE, taskTitle)
                putExtra(EXTRA_IS_SCHEDULED_CALL, false)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun triggerIncomingCall(
            context: Context,
            taskId: String? = null,
            taskTitle: String? = null,
            isScheduledCall: Boolean = true,
        ) {
            val intent = Intent(context, CallForegroundService::class.java).apply {
                action = ACTION_INCOMING_CALL
                putExtra(EXTRA_TASK_ID, taskId)
                putExtra(EXTRA_TASK_TITLE, taskTitle)
                putExtra(EXTRA_IS_SCHEDULED_CALL, isScheduledCall)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun setAudioRoute(context: Context, route: AudioOutputRoute) {
            val intent = Intent(context, CallForegroundService::class.java).apply {
                action = ACTION_SET_AUDIO_ROUTE
                putExtra(EXTRA_AUDIO_ROUTE, route.name)
            }
            context.startService(intent)
        }

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, CallForegroundService::class.java).apply {
                this.action = action
            }
            context.startService(intent)
        }
    }
}
