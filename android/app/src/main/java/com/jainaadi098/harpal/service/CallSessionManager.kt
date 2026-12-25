package com.jainaadi098.harpal.service

import com.jainaadi098.harpal.data.model.AppSettings
import com.jainaadi098.harpal.data.model.CallPhase
import com.jainaadi098.harpal.data.model.LiveCallState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Shared in-process state bus connecting CallForegroundService, GeminiLiveClient, and CallActivity.
 */
object CallSessionManager {
    private val _state = MutableStateFlow(LiveCallState())
    val state: StateFlow<LiveCallState> = _state.asStateFlow()

    fun setIncoming(assistantName: String, taskId: String?, taskTitle: String?) {
        _state.value = LiveCallState(
            phase = CallPhase.INCOMING,
            assistantName = AppSettings.resolveAssistantName(assistantName),
            taskId = taskId,
            taskTitle = taskTitle,
            statusLabel = "Incoming Call",
        )
    }

    fun setConnecting(assistantName: String, taskId: String?, taskTitle: String?) {
        _state.value = LiveCallState(
            phase = CallPhase.CONNECTING,
            assistantName = AppSettings.resolveAssistantName(assistantName),
            taskId = taskId,
            taskTitle = taskTitle,
            isSpeakerOn = true,
            statusLabel = "Connecting...",
        )
    }

    fun update(transform: (LiveCallState) -> LiveCallState) {
        _state.update(transform)
    }

    fun reset() {
        _state.value = LiveCallState()
    }
}
