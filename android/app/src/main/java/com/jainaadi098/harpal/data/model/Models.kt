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
data class TaskCreatePayload(
    val title: String,
    val category: String = "Personal",
    @SerialName("due_at") val dueAt: String,
    val urgency: String = "medium",
    val summary: String = "",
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
data class StoredEmail(
    val id: String,
    val sender: String = "",
    val subject: String = "",
    val body: String,
    @SerialName("received_at") val receivedAt: String,
    val parsed: Boolean = false,
)

@Serializable
data class EmailSummarizeRequest(
    val emails: List<EmailIngestItem>,
    val language: String = "Hinglish",
)

@Serializable
data class EmailSummaryItem(
    val subject: String,
    val sender: String = "",
    val summary: String,
    val urgency: String = "medium",
    @SerialName("key_points") val keyPoints: List<String> = emptyList(),
)

@Serializable
data class EmailSummarizeResponse(
    val summaries: List<EmailSummaryItem> = emptyList(),
    val digest: String = "",
    @SerialName("parser_used") val parserUsed: String = "heuristic",
    val warning: String? = null,
)

@Serializable
data class EmailReplyDraftRequest(
    val sender: String = "",
    val subject: String = "",
    val body: String,
    val instructions: String = "",
    val language: String = "Hinglish",
)

@Serializable
data class EmailReplyDraftResponse(
    val subject: String,
    val body: String,
    @SerialName("requires_approval") val requiresApproval: Boolean = true,
    @SerialName("parser_used") val parserUsed: String = "heuristic",
    val warning: String? = null,
)

@Serializable
data class GroundedSource(
    val title: String,
    val url: String,
)

@Serializable
data class LiveSearchRequest(
    val query: String,
    val language: String = "Hinglish",
)

@Serializable
data class LiveSearchResponse(
    val query: String,
    val answer: String,
    val sources: List<GroundedSource> = emptyList(),
    val grounded: Boolean = false,
    val warning: String? = null,
)

@Serializable
data class NotificationPreviewPayload(
    val source: String = "Email",
    val sender: String = "",
    val preview: String,
    @SerialName("is_urgent") val isUrgent: Boolean = false,
)

@Serializable
data class DailyBriefingRequest(
    val mode: String = "morning",
    val language: String = "Hinglish",
    @SerialName("assistant_name") val assistantName: String = "Har Pal",
    @SerialName("unread_notifications") val unreadNotifications: List<NotificationPreviewPayload> = emptyList(),
    @SerialName("missed_calls") val missedCalls: List<String> = emptyList(),
)

@Serializable
data class DailyBriefingResponse(
    val mode: String,
    val briefing: String,
    @SerialName("pending_tasks_count") val pendingTasksCount: Int = 0,
    @SerialName("urgent_notifications_count") val urgentNotificationsCount: Int = 0,
    @SerialName("missed_calls_count") val missedCallsCount: Int = 0,
    @SerialName("parser_used") val parserUsed: String = "heuristic",
    val warning: String? = null,
)

@Serializable
data class DocumentSummarizeRequest(
    val filename: String = "document",
    @SerialName("mime_type") val mimeType: String = "text/plain",
    @SerialName("text_content") val textContent: String = "",
    @SerialName("base64_data") val base64Data: String? = null,
    val language: String = "Hinglish",
)

@Serializable
data class DocumentDeadlineItem(
    val title: String,
    @SerialName("due_hint") val dueHint: String = "",
    val category: String = "Personal",
)

@Serializable
data class DocumentSummarizeResponse(
    val filename: String,
    val summary: String,
    @SerialName("key_points") val keyPoints: List<String> = emptyList(),
    @SerialName("extracted_deadlines") val extractedDeadlines: List<DocumentDeadlineItem> = emptyList(),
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

enum class AudioOutputRoute(val label: String) {
    BLUETOOTH("Bluetooth"),
    SPEAKER("Speaker"),
    EARPIECE("Earpiece"),
}

data class TranscriptEntry(
    val id: String,
    val isUser: Boolean,
    val speaker: String,
    val text: String,
    val timestamp: String,
)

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
    val isScheduledCall: Boolean = false,
    val durationSeconds: Long = 0L,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = true,
    val audioRoute: AudioOutputRoute = AudioOutputRoute.SPEAKER,
    val availableRoutes: List<AudioOutputRoute> = listOf(AudioOutputRoute.SPEAKER, AudioOutputRoute.EARPIECE),
    val isUserSpeaking: Boolean = false,
    val isAssistantSpeaking: Boolean = false,
    val userAmplitude: Float = 0f,
    val assistantAmplitude: Float = 0f,
    val statusLabel: String = "Listening",
    val liveCaption: String = "",
    val lastActionMessage: String? = null,
    val transcript: List<TranscriptEntry> = emptyList(),
    val postCallSummary: String? = null,
)
