package com.jainaadi098.harpal.data.remote

import com.jainaadi098.harpal.data.model.AppSettings
import com.jainaadi098.harpal.data.model.DeviceSettingsPayload
import com.jainaadi098.harpal.data.model.EmailIngestItem
import com.jainaadi098.harpal.data.model.EmailIngestRequest
import com.jainaadi098.harpal.data.model.EmailIngestResponse
import com.jainaadi098.harpal.data.model.SnoozePayload
import com.jainaadi098.harpal.data.model.TaskItem
import com.jainaadi098.harpal.data.model.TaskPatchPayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class BackendApiClient(
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun baseUrl(url: String): String = url.trim().trimEnd('/')

    private fun Request.Builder.withGeminiApiKey(apiKey: String): Request.Builder {
        val cleaned = apiKey.trim()
        if (cleaned.isNotEmpty()) {
            header(HEADER_GEMINI_API_KEY, cleaned)
        }
        return this
    }

    suspend fun checkHealth(backendUrl: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("${baseUrl(backendUrl)}/health").get().build()
            client.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun fetchTasks(backendUrl: String): Result<List<TaskItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl(backendUrl)}/api/tasks?include_completed=true")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                json.decodeFromString<List<TaskItem>>(body)
            }
        }
    }

    suspend fun markTaskDone(backendUrl: String, taskId: String): Result<TaskItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val emptyBody = "{}".toRequestBody(jsonMediaType)
                val req = Request.Builder()
                    .url("${baseUrl(backendUrl)}/api/tasks/$taskId/complete")
                    .post(emptyBody)
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    json.decodeFromString<TaskItem>(resp.body?.string().orEmpty())
                }
            }
        }

    suspend fun setTaskCompleted(
        backendUrl: String,
        taskId: String,
        completed: Boolean,
    ): Result<TaskItem> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.encodeToString(TaskPatchPayload(isCompleted = completed))
            val req = Request.Builder()
                .url("${baseUrl(backendUrl)}/api/tasks/$taskId")
                .patch(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString<TaskItem>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun snoozeTask(
        backendUrl: String,
        taskId: String,
        minutes: Int,
    ): Result<TaskItem> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.encodeToString(SnoozePayload(minutes = minutes))
            val req = Request.Builder()
                .url("${baseUrl(backendUrl)}/api/tasks/$taskId/snooze")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString<TaskItem>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun ingestEmails(
        backendUrl: String,
        geminiApiKey: String,
        emails: List<EmailIngestItem>,
    ): Result<EmailIngestResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.encodeToString(EmailIngestRequest(emails = emails))
            val req = Request.Builder()
                .url("${baseUrl(backendUrl)}/api/emails/ingest")
                .withGeminiApiKey(geminiApiKey)
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString<EmailIngestResponse>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun syncSettings(settings: AppSettings): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.encodeToString(
                DeviceSettingsPayload(
                    deviceId = settings.deviceId,
                    assistantName = settings.assistantName,
                    language = settings.language.label,
                    callAlertsEnabled = settings.callAlertsEnabled,
                    quietHoursStart = settings.quietHoursStart,
                    quietHoursEnd = settings.quietHoursEnd,
                )
            )
            val req = Request.Builder()
                .url("${baseUrl(settings.backendUrl)}/api/assistant/settings")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
            }
        }
    }

    companion object {
        const val HEADER_GEMINI_API_KEY = "X-Gemini-Api-Key"
    }
}
