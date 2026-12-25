package com.jainaadi098.harpal.data.remote

import com.jainaadi098.harpal.data.model.AppSettings
import com.jainaadi098.harpal.data.model.DailyBriefingRequest
import com.jainaadi098.harpal.data.model.DailyBriefingResponse
import com.jainaadi098.harpal.data.model.DeviceSettingsPayload
import com.jainaadi098.harpal.data.model.DocumentSummarizeRequest
import com.jainaadi098.harpal.data.model.DocumentSummarizeResponse
import com.jainaadi098.harpal.data.model.EmailIngestItem
import com.jainaadi098.harpal.data.model.EmailIngestRequest
import com.jainaadi098.harpal.data.model.EmailIngestResponse
import com.jainaadi098.harpal.data.model.EmailReplyDraftRequest
import com.jainaadi098.harpal.data.model.EmailReplyDraftResponse
import com.jainaadi098.harpal.data.model.EmailSummarizeRequest
import com.jainaadi098.harpal.data.model.EmailSummarizeResponse
import com.jainaadi098.harpal.data.model.LiveSearchRequest
import com.jainaadi098.harpal.data.model.LiveSearchResponse
import com.jainaadi098.harpal.data.model.SnoozePayload
import com.jainaadi098.harpal.data.model.StoredEmail
import com.jainaadi098.harpal.data.model.TaskCreatePayload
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

    suspend fun createTask(
        backendUrl: String,
        payload: TaskCreatePayload,
    ): Result<TaskItem> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = json.encodeToString(payload)
            val req = Request.Builder()
                .url("${baseUrl(backendUrl)}/api/tasks")
                .post(encoded.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString<TaskItem>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun deleteTask(
        backendUrl: String,
        taskId: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl(backendUrl)}/api/tasks/$taskId")
                .delete()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 404) error("HTTP ${resp.code}")
            }
        }
    }

    suspend fun listEmails(
        backendUrl: String,
        limit: Int = 50,
    ): Result<List<StoredEmail>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl(backendUrl)}/api/emails?limit=$limit")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString<List<StoredEmail>>(resp.body?.string().orEmpty())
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

    suspend fun summarizeEmails(
        backendUrl: String,
        geminiApiKey: String,
        emails: List<EmailIngestItem>,
        language: String,
    ): Result<EmailSummarizeResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.encodeToString(EmailSummarizeRequest(emails = emails, language = language))
            val req = Request.Builder()
                .url("${baseUrl(backendUrl)}/api/emails/summarize")
                .withGeminiApiKey(geminiApiKey)
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString<EmailSummarizeResponse>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun draftEmailReply(
        backendUrl: String,
        geminiApiKey: String,
        request: EmailReplyDraftRequest,
    ): Result<EmailReplyDraftResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.encodeToString(request)
            val req = Request.Builder()
                .url("${baseUrl(backendUrl)}/api/emails/reply-draft")
                .withGeminiApiKey(geminiApiKey)
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString<EmailReplyDraftResponse>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun liveSearch(
        backendUrl: String,
        geminiApiKey: String,
        query: String,
        language: String,
    ): Result<LiveSearchResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.encodeToString(LiveSearchRequest(query = query, language = language))
            val req = Request.Builder()
                .url("${baseUrl(backendUrl)}/api/assistant/search")
                .withGeminiApiKey(geminiApiKey)
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString<LiveSearchResponse>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun generateBriefing(
        backendUrl: String,
        geminiApiKey: String,
        request: DailyBriefingRequest,
    ): Result<DailyBriefingResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.encodeToString(request)
            val req = Request.Builder()
                .url("${baseUrl(backendUrl)}/api/assistant/briefing")
                .withGeminiApiKey(geminiApiKey)
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString<DailyBriefingResponse>(resp.body?.string().orEmpty())
            }
        }
    }

    suspend fun summarizeDocument(
        backendUrl: String,
        geminiApiKey: String,
        request: DocumentSummarizeRequest,
    ): Result<DocumentSummarizeResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.encodeToString(request)
            val req = Request.Builder()
                .url("${baseUrl(backendUrl)}/api/documents/summarize")
                .withGeminiApiKey(geminiApiKey)
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                json.decodeFromString<DocumentSummarizeResponse>(resp.body?.string().orEmpty())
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
