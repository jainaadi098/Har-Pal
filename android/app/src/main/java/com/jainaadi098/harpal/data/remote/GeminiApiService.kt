package com.jainaadi098.harpal.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

sealed class ConnectionResult {
    data object Success : ConnectionResult()
    data class Failure(val reason: String) : ConnectionResult()
}

/**
 * Lightweight Gemini API key validator. Calls the models listing endpoint
 * without consuming generation tokens.
 */
object GeminiApiService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun testApiKey(rawKey: String): ConnectionResult = withContext(Dispatchers.IO) {
        val key = rawKey.trim()
        if (key.isEmpty()) {
            return@withContext ConnectionResult.Failure("Enter a Gemini API key")
        }
        val url = "https://generativelanguage.googleapis.com/v1beta/models?key=$key"
        val request = Request.Builder().url(url).get().build()
        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    ConnectionResult.Success
                } else {
                    val code = response.code
                    val msg = when (code) {
                        400, 401, 403 -> "Invalid API key ($code)"
                        else -> "Connection failed ($code)"
                    }
                    ConnectionResult.Failure(msg)
                }
            }
        } catch (e: Exception) {
            ConnectionResult.Failure(e.localizedMessage ?: "Network error")
        }
    }
}
