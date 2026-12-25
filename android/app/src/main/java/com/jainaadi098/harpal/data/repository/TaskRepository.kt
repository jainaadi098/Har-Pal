package com.jainaadi098.harpal.data.repository

import com.jainaadi098.harpal.data.model.EmailIngestItem
import com.jainaadi098.harpal.data.model.EmailIngestResponse
import com.jainaadi098.harpal.data.model.TaskItem
import com.jainaadi098.harpal.data.preferences.SecurePreferences
import com.jainaadi098.harpal.data.remote.BackendApiClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Coordinates task data between the FastAPI/Supabase backend and an offline-safe local cache
 * so the Home dashboard and Gemini Live calls always work cleanly.
 */
class TaskRepository(
    private val preferences: SecurePreferences,
    private val apiClient: BackendApiClient = BackendApiClient(),
) {
    private val _tasks = MutableStateFlow<List<TaskItem>>(defaultSeedTasks())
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

    suspend fun markTaskDone(taskId: String): Boolean {
        val existing = _tasks.value
        val updatedLocal = existing.map {
            if (it.id == taskId) it.copy(isCompleted = true, completedAt = Instant.now().toString())
            else it
        }
        _tasks.value = updatedLocal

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
                _tasks.value = merged
            }
        }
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

    private fun defaultSeedTasks(): List<TaskItem> {
        val now = Instant.now()
        return listOf(
            TaskItem(
                id = "seed-aws",
                title = "AWS Academy Submission",
                category = "Course",
                dueAt = now.plus(2, ChronoUnit.HOURS).toString(),
                urgency = "critical",
                summary = "Submit final lab module.",
            ),
            TaskItem(
                id = "seed-report",
                title = "Project Report",
                category = "College",
                dueAt = now.plus(27, ChronoUnit.HOURS).toString(),
                urgency = "high",
                summary = "Upload formatted PDF report.",
            ),
            TaskItem(
                id = "seed-hackathon",
                title = "Register for Hackathon",
                category = "Hackathon",
                dueAt = now.plus(58, ChronoUnit.HOURS).toString(),
                urgency = "high",
                summary = "Complete team registration.",
            ),
            TaskItem(
                id = "seed-dsa",
                title = "Complete DSA Practice",
                category = "Course",
                dueAt = now.plus(78, ChronoUnit.HOURS).toString(),
                urgency = "medium",
                summary = "Solve 5 dynamic programming problems.",
            ),
            TaskItem(
                id = "seed-family",
                title = "Family Call",
                category = "Personal",
                dueAt = now.plus(100, ChronoUnit.HOURS).toString(),
                urgency = "low",
                summary = "Catch up with family.",
            ),
        )
    }
}
