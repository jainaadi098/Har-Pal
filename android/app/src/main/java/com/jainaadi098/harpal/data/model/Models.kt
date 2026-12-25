package com.jainaadi098.harpal.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TaskItem(
    val id: String,
    @SerialName("email_id") val emailId: String? = null,
    val title: String,
    val category: String = "Personal",
    @SerialName("due_at") val dueAt: String,
    val urgency: String = "medium",
    val summary: String = "",
    @SerialName("is_completed") val isCompleted: Boolean = false,
    @SerialName("completed_at") val completedAt: String? = null,
    @SerialName("snoozed_until") val snoozedUntil: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class SnoozePayload(
    val minutes: Int,
)

@Serializable
data class TaskPatchPayload(
    @SerialName("is_completed") val isCompleted: Boolean,
)

@Serializable
data class EmailIngestItem(
    val sender: String = "",
    val subject: String = "",
    val body: String,
    @SerialName("received_at") val receivedAt: String? = null,
)

@Serializable
data class EmailIngestRequest(
    val emails: List<EmailIngestItem>,
)

@Serializable
data class EmailIngestResponse(
    @SerialName("ingested_count") val ingestedCount: Int,
    @SerialName("extracted_tasks") val extractedTasks: List<TaskItem> = emptyList(),
    @SerialName("parser_used") val parserUsed: String = "heuristic",
    val warning: String? = null,
)

@Serializable
data class DeviceSettingsPayload(
    @SerialName("device_id") val deviceId: String,
    @SerialName("assistant_name") val assistantName: String,
    val language: String,
    @SerialName("call_alerts_enabled") val callAlertsEnabled: Boolean,
    @SerialName("quiet_hours_start") val quietHoursStart: String,
    @SerialName("quiet_hours_end") val quietHoursEnd: String,
)

enum class AppLanguage(val label: String, val instruction: String) {
    HINGLISH(
        label = "Hinglish",
        instruction = "Speak naturally in warm, casual Hinglish (a friendly blend of Hindi and English in Latin script)."
    ),
    HINDI(
        label = "Hindi",
        instruction = "Speak naturally in warm, conversational Hindi."
    ),
    ENGLISH(
        label = "English",
        instruction = "Speak naturally in warm, concise, friendly English."
    );

    companion object {
        fun fromLabel(raw: String?): AppLanguage =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: HINGLISH
    }
}

data class AppSettings(
    val isSetupComplete: Boolean = false,
    val geminiApiKey: String = "",
    val assistantName: String = DEFAULT_ASSISTANT_NAME,
    val backendUrl: String = DEFAULT_BACKEND_URL,
    val callAlertsEnabled: Boolean = true,
    val language: AppLanguage = AppLanguage.HINGLISH,
    val quietHoursStart: String = "23:00",
    val quietHoursEnd: String = "07:30",
    val deviceId: String = "",
) {
    companion object {
        const val DEFAULT_ASSISTANT_NAME = "Har Pal"
        const val DEFAULT_BACKEND_URL = "http://10.0.2.2:8000"

        fun resolveAssistantName(raw: String?): String {
            val trimmed = raw?.trim().orEmpty()
            return trimmed.ifEmpty { DEFAULT_ASSISTANT_NAME }
        }
    }
}

enum class CallPhase {
    IDLE,
    INCOMING,
    CONNECTING,
    ACTIVE,
    ENDED,
}

data class LiveCallState(
    val phase: CallPhase = CallPhase.IDLE,
    val assistantName: String = AppSettings.DEFAULT_ASSISTANT_NAME,
    val taskId: String? = null,
    val taskTitle: String? = null,
    val durationSeconds: Long = 0L,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = true,
    val isUserSpeaking: Boolean = false,
    val isAssistantSpeaking: Boolean = false,
    val userAmplitude: Float = 0f,
    val assistantAmplitude: Float = 0f,
    val statusLabel: String = "Listening",
    val liveCaption: String = "",
    val lastActionMessage: String? = null,
)
