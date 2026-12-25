package com.jainaadi098.harpal.data.remote

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Base64
import com.jainaadi098.harpal.data.model.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt

interface GeminiLiveListener {
    fun onConnected()
    fun onUserAmplitude(amplitude: Float)
    fun onAssistantAmplitude(amplitude: Float)
    fun onCaption(text: String)
    fun onUserTranscript(chunk: String)
    fun onAssistantTranscript(chunk: String)
    fun onStatus(status: String)
    fun onToolAction(toolName: String, summary: String)
    fun onDisconnected(reason: String?)
}

/**
 * Bidirectional real-time voice client for Gemini Live API (BidiGenerateContent WebSocket).
 * Injects the user's saved custom assistant name dynamically into the system instruction
 * and exposes 4 real device/app tool calls:
 *  - set_alarm(hour, minute, label)
 *  - set_timer(seconds, label)
 *  - mark_task_done(task_id)
 *  - snooze_call(task_id, minutes)
 */
class GeminiLiveClient(
    private val listener: GeminiLiveListener,
    private val onToolCall: suspend (name: String, args: JsonObject) -> String,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var recordJob: Job? = null

    @Volatile
    private var isMuted: Boolean = false

    @Volatile
    private var isRunning: Boolean = false

    fun setMuted(muted: Boolean) {
        isMuted = muted
        if (muted) listener.onUserAmplitude(0f)
    }

    fun start(
        apiKey: String,
        assistantName: String,
        language: AppLanguage,
        taskContext: String,
        activeTaskId: String?,
        activeTaskTitle: String?,
        isScheduledCall: Boolean = false,
    ) {
        stop()
        if (apiKey.isBlank()) {
            listener.onStatus("No API Key")
            listener.onCaption("Add your Gemini API Key in Settings")
            return
        }
        isRunning = true
        listener.onStatus("Connecting...")
        initAudioTrack()

        val wsUrl = "$GEMINI_LIVE_WS_ENDPOINT?key=${apiKey.trim()}"
        val request = Request.Builder().url(wsUrl).build()

        webSocket = client.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(ws: WebSocket, response: Response) {
                    val setupFrame = buildSetupFrame(
                        assistantName = assistantName,
                        language = language,
                        taskContext = taskContext,
                        activeTaskId = activeTaskId,
                        activeTaskTitle = activeTaskTitle,
                        isScheduledCall = isScheduledCall,
                    )
                    ws.send(setupFrame.toString())
                }

                override fun onMessage(ws: WebSocket, text: String) {
                    handleServerMessage(ws, text)
                }

                override fun onMessage(ws: WebSocket, bytes: ByteString) {
                    handleServerMessage(ws, bytes.utf8())
                }

                override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                    isRunning = false
                    listener.onDisconnected(t.localizedMessage ?: "Connection lost")
                }

                override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                    isRunning = false
                    listener.onDisconnected(reason.ifBlank { null })
                }
            },
        )
    }

    private fun buildSetupFrame(
        assistantName: String,
        language: AppLanguage,
        taskContext: String,
        activeTaskId: String?,
        activeTaskTitle: String?,
        isScheduledCall: Boolean,
    ): JsonObject {
        val focusNote = when {
            isScheduledCall && !activeTaskTitle.isNullOrBlank() ->
                "This is a proactive scheduled alert call. The device just greeted the user with 'Hello Sir, ek important baat hai.' Continue naturally about \"$activeTaskTitle\" (task_id=$activeTaskId)."
            isScheduledCall ->
                "This is a proactive scheduled alert call. The device just greeted the user with 'Hello Sir, ek important baat hai.' Briefly share the most urgent pending task or ask how you can help."
            !activeTaskTitle.isNullOrBlank() ->
                "You are calling specifically about this urgent task: \"$activeTaskTitle\" (task_id=$activeTaskId)."
            else ->
                "The user tapped Call to chat with you and check their upcoming deadlines."
        }

        val systemInstructionText = """
            You are $assistantName, a warm, personal, friend-like voice companion.
            Always introduce yourself as $assistantName and respond naturally when addressed as $assistantName.
            ${language.instruction}
            Keep replies crisp, conversational, and concise (1-2 short sentences unless asked for detail).
            For live questions (weather, news, scores, current facts), use Google Search grounding.
            $focusNote
            Current tasks and deadlines:
            $taskContext
            When the user asks to set an alarm, timer, mark a task done, or snooze this reminder call,
            invoke the matching function tool immediately and confirm warmly after receiving the result.
        """.trimIndent()

        return buildJsonObject {
            putJsonObject("setup") {
                put("model", GEMINI_LIVE_MODEL)
                putJsonObject("generationConfig") {
                    put("responseModalities", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("AUDIO")) })
                    putJsonObject("speechConfig") {
                        putJsonObject("voiceConfig") {
                            putJsonObject("prebuiltVoiceConfig") {
                                put("voiceName", "Aoede")
                            }
                        }
                    }
                }
                putJsonObject("inputAudioTranscription") {}
                putJsonObject("outputAudioTranscription") {}
                putJsonObject("systemInstruction") {
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", systemInstructionText) })
                    })
                }
                put("tools", buildToolsArray())
            }
        }
    }

    private fun buildToolsArray(): JsonArray = buildJsonArray {
        // Google Search grounding tool for live real-time queries
        add(
            buildJsonObject {
                putJsonObject("googleSearch") {}
            }
        )
        add(
            buildJsonObject {
                put("functionDeclarations", buildJsonArray {
                    add(
                        buildJsonObject {
                            put("name", "set_alarm")
                            put("description", "Set a device alarm using Android Clock.")
                            putJsonObject("parameters") {
                                put("type", "OBJECT")
                                putJsonObject("properties") {
                                    putJsonObject("hour") {
                                        put("type", "INTEGER")
                                        put("description", "Hour in 24-hour format (0-23)")
                                    }
                                    putJsonObject("minute") {
                                        put("type", "INTEGER")
                                        put("description", "Minute (0-59)")
                                    }
                                    putJsonObject("label") {
                                        put("type", "STRING")
                                        put("description", "Short alarm label")
                                    }
                                }
                                put("required", buildJsonArray {
                                    add(kotlinx.serialization.json.JsonPrimitive("hour"))
                                    add(kotlinx.serialization.json.JsonPrimitive("minute"))
                                    add(kotlinx.serialization.json.JsonPrimitive("label"))
                                })
                            }
                        }
                    )
                    add(
                        buildJsonObject {
                            put("name", "set_timer")
                            put("description", "Start a countdown timer on the device.")
                            putJsonObject("parameters") {
                                put("type", "OBJECT")
                                putJsonObject("properties") {
                                    putJsonObject("seconds") {
                                        put("type", "INTEGER")
                                        put("description", "Duration in seconds")
                                    }
                                    putJsonObject("label") {
                                        put("type", "STRING")
                                        put("description", "Short timer label")
                                    }
                                }
                                put("required", buildJsonArray {
                                    add(kotlinx.serialization.json.JsonPrimitive("seconds"))
                                    add(kotlinx.serialization.json.JsonPrimitive("label"))
                                })
                            }
                        }
                    )
                    add(
                        buildJsonObject {
                            put("name", "mark_task_done")
                            put("description", "Mark a task or deadline completed in Har Pal.")
                            putJsonObject("parameters") {
                                put("type", "OBJECT")
                                putJsonObject("properties") {
                                    putJsonObject("task_id") {
                                        put("type", "STRING")
                                        put("description", "Exact ID of the task to complete")
                                    }
                                }
                                put("required", buildJsonArray {
                                    add(kotlinx.serialization.json.JsonPrimitive("task_id"))
                                })
                            }
                        }
                    )
                    add(
                        buildJsonObject {
                            put("name", "snooze_call")
                            put("description", "Reschedule this reminder call for a few minutes later.")
                            putJsonObject("parameters") {
                                put("type", "OBJECT")
                                putJsonObject("properties") {
                                    putJsonObject("task_id") {
                                        put("type", "STRING")
                                        put("description", "ID of the task to snooze")
                                    }
                                    putJsonObject("minutes") {
                                        put("type", "INTEGER")
                                        put("description", "Minutes to snooze")
                                    }
                                }
                                put("required", buildJsonArray {
                                    add(kotlinx.serialization.json.JsonPrimitive("task_id"))
                                    add(kotlinx.serialization.json.JsonPrimitive("minutes"))
                                })
                            }
                        }
                    )
                    add(
                        buildJsonObject {
                            put("name", "create_note")
                            put("description", "Save a personal local note.")
                            putJsonObject("parameters") {
                                put("type", "OBJECT")
                                putJsonObject("properties") {
                                    putJsonObject("title") { put("type", "STRING") }
                                    putJsonObject("content") { put("type", "STRING") }
                                }
                                put("required", buildJsonArray {
                                    add(kotlinx.serialization.json.JsonPrimitive("title"))
                                    add(kotlinx.serialization.json.JsonPrimitive("content"))
                                })
                            }
                        }
                    )
                    add(
                        buildJsonObject {
                            put("name", "toggle_flashlight")
                            put("description", "Turn the phone flashlight on or off.")
                            putJsonObject("parameters") {
                                put("type", "OBJECT")
                                putJsonObject("properties") {
                                    putJsonObject("enabled") { put("type", "BOOLEAN") }
                                }
                                put("required", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("enabled")) })
                            }
                        }
                    )
                    add(
                        buildJsonObject {
                            put("name", "set_sound_mode")
                            put("description", "Switch phone sound mode between silent, ring, and vibrate.")
                            putJsonObject("parameters") {
                                put("type", "OBJECT")
                                putJsonObject("properties") {
                                    putJsonObject("mode") { put("type", "STRING") }
                                }
                                put("required", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("mode")) })
                            }
                        }
                    )
                    add(
                        buildJsonObject {
                            put("name", "set_volume")
                            put("description", "Adjust volume for ring, media, notification, or alarm stream.")
                            putJsonObject("parameters") {
                                put("type", "OBJECT")
                                putJsonObject("properties") {
                                    putJsonObject("stream") { put("type", "STRING") }
                                    putJsonObject("percent") { put("type", "INTEGER") }
                                }
                                put("required", buildJsonArray {
                                    add(kotlinx.serialization.json.JsonPrimitive("stream"))
                                    add(kotlinx.serialization.json.JsonPrimitive("percent"))
                                })
                            }
                        }
                    )
                    add(
                        buildJsonObject {
                            put("name", "set_dnd")
                            put("description", "Enable or disable Do Not Disturb.")
                            putJsonObject("parameters") {
                                put("type", "OBJECT")
                                putJsonObject("properties") {
                                    putJsonObject("enabled") { put("type", "BOOLEAN") }
                                }
                                put("required", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("enabled")) })
                            }
                        }
                    )
                    add(
                        buildJsonObject {
                            put("name", "open_camera")
                            put("description", "Open the device camera in photo, selfie, or capture mode.")
                            putJsonObject("parameters") {
                                put("type", "OBJECT")
                                putJsonObject("properties") {
                                    putJsonObject("mode") { put("type", "STRING") }
                                }
                            }
                        }
                    )
                    add(
                        buildJsonObject {
                            put("name", "dial_contact")
                            put("description", "Call or dial a contact name or phone number.")
                            putJsonObject("parameters") {
                                put("type", "OBJECT")
                                putJsonObject("properties") {
                                    putJsonObject("target") { put("type", "STRING") }
                                }
                                put("required", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("target")) })
                            }
                        }
                    )
                    add(
                        buildJsonObject {
                            put("name", "open_app")
                            put("description", "Launch an installed Android app by name.")
                            putJsonObject("parameters") {
                                put("type", "OBJECT")
                                putJsonObject("properties") {
                                    putJsonObject("app_name") { put("type", "STRING") }
                                }
                                put("required", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("app_name")) })
                            }
                        }
                    )
                    add(
                        buildJsonObject {
                            put("name", "open_system_setting")
                            put("description", "Open restricted settings panels like wifi, bluetooth, hotspot, data, battery, or location.")
                            putJsonObject("parameters") {
                                put("type", "OBJECT")
                                putJsonObject("properties") {
                                    putJsonObject("setting") { put("type", "STRING") }
                                }
                                put("required", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("setting")) })
                            }
                        }
                    )
                })
            }
        )
    }

    private fun handleServerMessage(ws: WebSocket, raw: String) {
        val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return

        if (root.containsKey("setupComplete")) {
            listener.onConnected()
            listener.onStatus("Listening")
            startMicCapture(ws)
            // Prompt the assistant to greet the user warmly using its custom name
            val greetingTurn = buildJsonObject {
                putJsonObject("clientContent") {
                    put("turns", buildJsonArray {
                        add(buildJsonObject {
                            put("role", "user")
                            put("parts", buildJsonArray {
                                add(buildJsonObject { put("text", "Hey, I just picked up the call. Greet me briefly.") })
                            })
                        })
                    })
                    put("turnComplete", true)
                }
            }
            ws.send(greetingTurn.toString())
            return
        }

        root["toolCall"]?.jsonObject?.let { toolCall ->
            val calls = toolCall["functionCalls"]?.jsonArray ?: return@let
            scope.launch {
                val responses = buildJsonArray {
                    for (callEl in calls) {
                        val obj = callEl.jsonObject
                        val id = obj["id"]?.jsonPrimitive?.content.orEmpty()
                        val name = obj["name"]?.jsonPrimitive?.content.orEmpty()
                        val args = obj["args"]?.jsonObject ?: buildJsonObject {}
                        listener.onStatus("Executing...")
                        val resultText = onToolCall(name, args)
                        listener.onToolAction(name, resultText)
                        add(buildJsonObject {
                            put("id", id)
                            put("name", name)
                            putJsonObject("response") {
                                put("result", resultText)
                            }
                        })
                    }
                }
                val reply = buildJsonObject {
                    putJsonObject("toolResponse") {
                        put("functionResponses", responses)
                    }
                }
                ws.send(reply.toString())
                listener.onStatus("Listening")
            }
            return
        }

        val serverContent = root["serverContent"]?.jsonObject ?: return
        val turn = serverContent["modelTurn"]?.jsonObject
        val parts = turn?.get("parts")?.jsonArray
        parts?.forEach { partEl ->
            val part = partEl.jsonObject
            part["text"]?.jsonPrimitive?.content?.let { caption ->
                if (caption.isNotBlank()) {
                    listener.onCaption(caption.trim())
                    listener.onAssistantTranscript(caption.trim())
                }
            }
            part["inlineData"]?.jsonObject?.get("data")?.jsonPrimitive?.content?.let { b64Audio ->
                val pcmBytes = Base64.decode(b64Audio, Base64.DEFAULT)
                playPcmChunk(pcmBytes)
            }
        }
        serverContent["inputTranscription"]?.jsonObject?.get("text")?.jsonPrimitive?.content?.let {
            if (it.isNotBlank()) listener.onUserTranscript(it.trim())
        }
        serverContent["outputTranscription"]?.jsonObject?.get("text")?.jsonPrimitive?.content?.let {
            if (it.isNotBlank()) {
                listener.onCaption(it.trim())
                listener.onAssistantTranscript(it.trim())
            }
        }
        if (serverContent["turnComplete"]?.jsonPrimitive?.content == "true") {
            listener.onAssistantAmplitude(0f)
            listener.onStatus("Listening")
        }
    }

    @SuppressLint("MissingPermission")
    private fun startMicCapture(ws: WebSocket) {
        recordJob?.cancel()
        recordJob = scope.launch {
            val minBuf = AudioRecord.getMinBufferSize(
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            val bufferSize = maxOf(minBuf, INPUT_CHUNK_BYTES * 2)
            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    INPUT_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize,
                )
            }.getOrNull() ?: return@launch

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                return@launch
            }
            audioRecord = recorder
            recorder.startRecording()

            val buffer = ByteArray(INPUT_CHUNK_BYTES)
            while (isActive && isRunning) {
                val read = recorder.read(buffer, 0, buffer.size)
                if (read > 0) {
                    if (isMuted) {
                        listener.onUserAmplitude(0f)
                        continue
                    }
                    val rms = computeNormalizedRms(buffer, read)
                    listener.onUserAmplitude(rms)

                    val encoded = Base64.encodeToString(buffer, 0, read, Base64.NO_WRAP)
                    val frame = buildJsonObject {
                        putJsonObject("realtimeInput") {
                            put("mediaChunks", buildJsonArray {
                                add(buildJsonObject {
                                    put("mimeType", "audio/pcm;rate=$INPUT_SAMPLE_RATE")
                                    put("data", encoded)
                                })
                            })
                        }
                    }
                    ws.send(frame.toString())
                }
            }
            runCatching {
                recorder.stop()
                recorder.release()
            }
        }
    }

    private fun initAudioTrack() {
        val minBuf = AudioTrack.getMinBufferSize(
            OUTPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(OUTPUT_SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuf, 8192))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        audioTrack = track
        track.play()
    }

    private fun playPcmChunk(pcm: ByteArray) {
        val track = audioTrack ?: return
        listener.onStatus("Speaking")
        listener.onAssistantAmplitude(computeNormalizedRms(pcm, pcm.size))
        runCatching { track.write(pcm, 0, pcm.size) }
    }

    private fun computeNormalizedRms(pcm: ByteArray, length: Int): Float {
        if (length < 2) return 0f
        var sum = 0.0
        var samples = 0
        var i = 0
        while (i + 1 < length) {
            val sample = (pcm[i].toInt() and 0xFF) or (pcm[i + 1].toInt() shl 8)
            val signed = sample.toShort().toDouble()
            sum += signed * signed
            samples++
            i += 2
        }
        if (samples == 0) return 0f
        val rms = sqrt(sum / samples)
        return (rms / 9000.0).toFloat().coerceIn(0f, 1f)
    }

    fun stop() {
        isRunning = false
        recordJob?.cancel()
        recordJob = null
        runCatching { webSocket?.close(1000, "Call ended") }
        webSocket = null
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null
        listener.onUserAmplitude(0f)
        listener.onAssistantAmplitude(0f)
    }

    companion object {
        private const val GEMINI_LIVE_WS_ENDPOINT =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"
        private const val GEMINI_LIVE_MODEL = "models/gemini-live-1"
        private const val INPUT_SAMPLE_RATE = 16_000
        private const val OUTPUT_SAMPLE_RATE = 24_000
        private const val INPUT_CHUNK_BYTES = 1600 // ~50ms PCM16 mono @ 16kHz
    }
}
