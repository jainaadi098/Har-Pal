package com.jainaadi098.harpal.data.repository

import com.jainaadi098.harpal.data.model.DailyBriefingRequest
import com.jainaadi098.harpal.data.model.DailyBriefingResponse
import com.jainaadi098.harpal.data.model.DocumentSummarizeRequest
import com.jainaadi098.harpal.data.model.DocumentSummarizeResponse
import com.jainaadi098.harpal.data.model.EmailIngestItem
import com.jainaadi098.harpal.data.model.EmailIngestResponse
import com.jainaadi098.harpal.data.model.EmailReplyDraftRequest
import com.jainaadi098.harpal.data.model.EmailReplyDraftResponse
import com.jainaadi098.harpal.data.model.EmailSummarizeResponse
import com.jainaadi098.harpal.data.model.LiveSearchResponse
import com.jainaadi098.harpal.data.model.NotificationPreviewPayload
import com.jainaadi098.harpal.data.model.StoredEmail
import com.jainaadi098.harpal.data.model.TaskCreatePayload
import com.jainaadi098.harpal.data.model.TaskItem
import com.jainaadi098.harpal.data.preferences.SecurePreferences
import com.jainaadi098.harpal.data.remote.BackendApiClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * Coordinates task, email, and live-search data between FastAPI/Supabase and an offline-safe
 * local cache. Fresh installs always start empty (no pre-seeded/demo tasks).
 */
class TaskRepository(
    private val preferences: SecurePreferences,
    private val apiClient: BackendApiClient = BackendApiClient(),
) {
    private val _tasks = MutableStateFlow<List<TaskItem>>(emptyList())
    val tasks: StateFlow<List<TaskItem>> = _tasks.asStateFlow()

    private val _isOnline = MutableStateFlow(false)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    suspend fun refreshTasks() {
        val url = preferences.current.backendUrl
        val result = apiClient.fetchTasks(url)
        result.onSuccess { remoteTasks ->
            _isOnline.value = true
            _tasks.value = remoteTasks
        }.onFailure {
            _isOnline.value = false
        }
    }

    suspend fun createTask(
        title: String,
        category: String = "Personal",
        dueAtIso: String = Instant.now().plus(2, ChronoUnit.HOURS).toString(),
        urgency: String = "medium",
        summary: String = "",
    ): TaskItem {
        val cleanTitle = title.trim()
        val localTemp = TaskItem(
            id = "local-${UUID.randomUUID()}",
            title = cleanTitle,
            category = category,
            dueAt = dueAtIso,
            urgency = urgency,
            summary = summary,
            createdAt = Instant.now().toString(),
            updatedAt = Instant.now().toString(),
        )
        _tasks.value = (_tasks.value + localTemp).sortedBy { it.dueAt }

        val res = apiClient.createTask(
            backendUrl = preferences.current.backendUrl,
            payload = TaskCreatePayload(
                title = cleanTitle,
                category = category,
                dueAt = dueAtIso,
                urgency = urgency,
                summary = summary,
            ),
        )
        return res.onSuccess { serverTask ->
            _isOnline.value = true
            _tasks.value = _tasks.value.map { if (it.id == localTemp.id) serverTask else it }
                .sortedBy { it.dueAt }
        }.getOrDefault(localTemp)
    }

    suspend fun deleteTask(taskId: String): TaskItem? {
        val removed = _tasks.value.firstOrNull { it.id == taskId } ?: return null
        _tasks.value = _tasks.value.filterNot { it.id == taskId }
        if (!taskId.startsWith("local-")) {
            apiClient.deleteTask(preferences.current.backendUrl, taskId)
                .onSuccess { _isOnline.value = true }
        }
        return removed
    }

    suspend fun restoreTask(task: TaskItem) {
        _tasks.value = (_tasks.value + task).distinctBy { it.id }.sortedBy { it.dueAt }
        if (!task.id.startsWith("local-")) {
            val res = apiClient.createTask(
                backendUrl = preferences.current.backendUrl,
                payload = TaskCreatePayload(
                    title = task.title,
                    category = task.category,
                    dueAt = task.dueAt,
                    urgency = task.urgency,
                    summary = task.summary,
                ),
            )
            res.onSuccess { serverTask ->
                _isOnline.value = true
                _tasks.value = _tasks.value.map { if (it.id == task.id) serverTask else it }
                    .sortedBy { it.dueAt }
            }
        }
    }

    suspend fun markTaskDone(taskId: String): Boolean {
        val existing = _tasks.value
        _tasks.value = existing.map {
            if (it.id == taskId) it.copy(isCompleted = true, completedAt = Instant.now().toString())
            else it
        }

        val res = apiClient.markTaskDone(preferences.current.backendUrl, taskId)
        res.onSuccess { serverTask ->
            _isOnline.value = true
            _tasks.value = _tasks.value.map { if (it.id == serverTask.id) serverTask else it }
        }
        return true
    }

    suspend fun toggleTaskCompleted(taskId: String) {
        val target = _tasks.value.firstOrNull { it.id == taskId } ?: return
        val newState = !target.isCompleted
        _tasks.value = _tasks.value.map {
            if (it.id == taskId) {
                it.copy(
                    isCompleted = newState,
                    completedAt = if (newState) Instant.now().toString() else null,
                )
            } else {
                it
            }
        }
        val res = apiClient.setTaskCompleted(preferences.current.backendUrl, taskId, newState)
        res.onSuccess { serverTask ->
            _isOnline.value = true
            _tasks.value = _tasks.value.map { if (it.id == serverTask.id) serverTask else it }
        }
    }

    suspend fun snoozeTask(taskId: String, minutes: Int) {
        val snoozedIso = Instant.now().plus(minutes.toLong(), ChronoUnit.MINUTES).toString()
        _tasks.value = _tasks.value.map {
            if (it.id == taskId) it.copy(snoozedUntil = snoozedIso) else it
        }
        apiClient.snoozeTask(preferences.current.backendUrl, taskId, minutes)
            .onSuccess { _isOnline.value = true }
    }

    suspend fun syncAssistantSettings() {
        apiClient.syncSettings(preferences.current)
            .onSuccess { _isOnline.value = true }
    }

    suspend fun listEmails(limit: Int = 50): Result<List<StoredEmail>> {
        return apiClient.listEmails(preferences.current.backendUrl, limit)
            .onSuccess { _isOnline.value = true }
    }

    suspend fun ingestEmails(emails: List<EmailIngestItem>): Result<EmailIngestResponse> {
        val currentSettings = preferences.current
        return apiClient.ingestEmails(
            backendUrl = currentSettings.backendUrl,
            geminiApiKey = currentSettings.geminiApiKey,
            emails = emails,
        ).onSuccess { response ->
            _isOnline.value = true
            if (response.extractedTasks.isNotEmpty()) {
                val merged = (_tasks.value + response.extractedTasks).distinctBy { it.id }
                _tasks.value = merged.sortedBy { it.dueAt }
            }
        }
    }

    suspend fun summarizeEmails(emails: List<EmailIngestItem>): Result<EmailSummarizeResponse> {
        val currentSettings = preferences.current
        return apiClient.summarizeEmails(
            backendUrl = currentSettings.backendUrl,
            geminiApiKey = currentSettings.geminiApiKey,
            emails = emails,
            language = currentSettings.language.label,
        ).onSuccess { _isOnline.value = true }
    }

    suspend fun draftEmailReply(
        sender: String,
        subject: String,
        body: String,
        instructions: String = "",
    ): Result<EmailReplyDraftResponse> {
        val currentSettings = preferences.current
        return apiClient.draftEmailReply(
            backendUrl = currentSettings.backendUrl,
            geminiApiKey = currentSettings.geminiApiKey,
            request = EmailReplyDraftRequest(
                sender = sender,
                subject = subject,
                body = body,
                instructions = instructions,
                language = currentSettings.language.label,
            ),
        ).onSuccess { _isOnline.value = true }
    }

    suspend fun liveSearch(query: String): Result<LiveSearchResponse> {
        val currentSettings = preferences.current
        return apiClient.liveSearch(
            backendUrl = currentSettings.backendUrl,
            geminiApiKey = currentSettings.geminiApiKey,
            query = query,
            language = currentSettings.language.label,
        ).onSuccess { _isOnline.value = true }
    }

    suspend fun generateDailyBriefing(
        mode: String,
        unreadNotifications: List<NotificationPreviewPayload>,
        missedCalls: List<String> = emptyList(),
    ): Result<DailyBriefingResponse> {
        val currentSettings = preferences.current
        return apiClient.generateBriefing(
            backendUrl = currentSettings.backendUrl,
            geminiApiKey = currentSettings.geminiApiKey,
            request = DailyBriefingRequest(
                mode = mode,
                language = currentSettings.language.label,
                assistantName = currentSettings.assistantName,
                unreadNotifications = unreadNotifications,
                missedCalls = missedCalls,
            ),
        ).onSuccess { _isOnline.value = true }
    }

    suspend fun summarizeDocument(
        filename: String,
        mimeType: String,
        textContent: String = "",
        base64Data: String? = null,
    ): Result<DocumentSummarizeResponse> {
        val currentSettings = preferences.current
        return apiClient.summarizeDocument(
            backendUrl = currentSettings.backendUrl,
            geminiApiKey = currentSettings.geminiApiKey,
            request = DocumentSummarizeRequest(
                filename = filename,
                mimeType = mimeType,
                textContent = textContent,
                base64Data = base64Data,
                language = currentSettings.language.label,
            ),
        ).onSuccess { _isOnline.value = true }
    }

    fun nextPendingDeadline(): TaskItem? {
        val pending = _tasks.value.filter { !it.isCompleted }
        if (pending.isEmpty()) return null
        val now = Instant.now()
        val sorted = pending.sortedBy { runCatching { Instant.parse(it.dueAt) }.getOrDefault(now) }
        return sorted.firstOrNull {
            runCatching { !Instant.parse(it.dueAt).isBefore(now) }.getOrDefault(true)
        } ?: sorted.first()
    }

    fun buildTaskContextSummary(): String {
        val pending = _tasks.value.filter { !it.isCompleted }.take(6)
        if (pending.isEmpty()) return "No pending deadlines right now."
        return pending.joinToString("\n") { task ->
            "- [id=${task.id}] ${task.title} (${task.category}, due=${task.dueAt}, urgency=${task.urgency})"
        }
    }
}
