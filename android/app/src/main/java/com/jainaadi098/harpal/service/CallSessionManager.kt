package com.jainaadi098.harpal.service

import com.jainaadi098.harpal.data.model.AppSettings
import com.jainaadi098.harpal.data.model.AudioOutputRoute
import com.jainaadi098.harpal.data.model.CallPhase
import com.jainaadi098.harpal.data.model.LiveCallState
import com.jainaadi098.harpal.data.model.TranscriptEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

/**
 * Shared in-process state bus connecting CallForegroundService, GeminiLiveClient, and CallActivity.
 * Holds live call audio route, scrolling transcript, and post-call summary.
 */
object CallSessionManager {
    private val _state = MutableStateFlow(LiveCallState())
    val state: StateFlow<LiveCallState> = _state.asStateFlow()

    private val timeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.US)

    fun setIncoming(
        assistantName: String,
        taskId: String?,
        taskTitle: String?,
        isScheduledCall: Boolean,
    ) {
        _state.value = LiveCallState(
            phase = CallPhase.INCOMING,
            assistantName = AppSettings.resolveAssistantName(assistantName),
            taskId = taskId,
            taskTitle = taskTitle,
            isScheduledCall = isScheduledCall,
            statusLabel = "Incoming Call",
        )
    }

    fun setConnecting(
        assistantName: String,
        taskId: String?,
        taskTitle: String?,
        isScheduledCall: Boolean,
        audioRoute: AudioOutputRoute,
        availableRoutes: List<AudioOutputRoute>,
    ) {
        _state.value = LiveCallState(
            phase = CallPhase.CONNECTING,
            assistantName = AppSettings.resolveAssistantName(assistantName),
            taskId = taskId,
            taskTitle = taskTitle,
            isScheduledCall = isScheduledCall,
            isSpeakerOn = audioRoute == AudioOutputRoute.SPEAKER,
            audioRoute = audioRoute,
            availableRoutes = availableRoutes,
            statusLabel = "Connecting...",
        )
    }

    fun appendTranscript(isUser: Boolean, speaker: String, chunk: String) {
        val cleaned = chunk.trim()
        if (cleaned.isEmpty()) return

        _state.update { current ->
            val list = current.transcript.toMutableList()
            val last = list.lastOrNull()
            if (last != null && last.isUser == isUser && last.speaker == speaker && last.text.length < 280) {
                val separator = if (last.text.endsWith(" ") || cleaned.startsWith(".") || cleaned.startsWith(",")) "" else " "
                list[list.lastIndex] = last.copy(text = "${last.text}$separator$cleaned")
            } else {
                list.add(
                    TranscriptEntry(
                        id = UUID.randomUUID().toString(),
                        isUser = isUser,
                        speaker = speaker,
                        text = cleaned,
                        timestamp = LocalTime.now().format(timeFormatter),
                    )
                )
            }
            current.copy(
                transcript = list,
                liveCaption = if (!isUser) cleaned else current.liveCaption,
            )
        }
    }

    fun formatTranscriptForExport(): String {
        val s = _state.value
        val header = buildString {
            append("${s.assistantName} — Call Transcript")
            if (!s.taskTitle.isNullOrBlank()) append(" (${s.taskTitle})")
            append("\nDuration: ${s.durationSeconds / 60}m ${s.durationSeconds % 60}s\n")
            if (!s.postCallSummary.isNullOrBlank()) {
                append("Summary: ${s.postCallSummary}\n")
            }
            append("\n")
        }
        val body = if (s.transcript.isEmpty()) {
            "(No speech transcribed)"
        } else {
            s.transcript.joinToString("\n") { entry ->
                "[${entry.timestamp}] ${entry.speaker}: ${entry.text}"
            }
        }
        return header + body
    }

    fun update(transform: (LiveCallState) -> LiveCallState) {
        _state.update(transform)
    }

    fun reset() {
        _state.value = LiveCallState()
    }
}
