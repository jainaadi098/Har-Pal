package com.jainaadi098.harpal.data.preferences

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.jainaadi098.harpal.data.model.AppLanguage
import com.jainaadi098.harpal.data.model.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalTime
import java.util.UUID

/**
 * Local encrypted storage for API key, custom assistant name, and app preferences.
 * Guarantees assistantName defaults to "Har Pal" whenever left blank.
 */
class SecurePreferences(context: Context) {

    private val prefs: SharedPreferences = createEncryptedPrefs(context)
    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    val current: AppSettings
        get() = _settings.value

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        } catch (_: Throwable) {
            context.getSharedPreferences("${PREFS_NAME}_fallback", Context.MODE_PRIVATE)
        }
    }

    private fun readSettings(): AppSettings {
        val existingDeviceId = prefs.getString(KEY_DEVICE_ID, null)
        val deviceId = if (!existingDeviceId.isNullOrBlank()) {
            existingDeviceId
        } else {
            val generated = UUID.randomUUID().toString()
            prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
            generated
        }
        return AppSettings(
            isSetupComplete = prefs.getBoolean(KEY_SETUP_COMPLETE, false),
            geminiApiKey = prefs.getString(KEY_GEMINI_API_KEY, "") ?: "",
            assistantName = AppSettings.resolveAssistantName(prefs.getString(KEY_ASSISTANT_NAME, null)),
            backendUrl = (prefs.getString(KEY_BACKEND_URL, AppSettings.DEFAULT_BACKEND_URL)
                ?: AppSettings.DEFAULT_BACKEND_URL).trim().trimEnd('/'),
            callAlertsEnabled = prefs.getBoolean(KEY_CALL_ALERTS, true),
            language = AppLanguage.fromLabel(prefs.getString(KEY_LANGUAGE, AppLanguage.HINGLISH.label)),
            quietHoursStart = prefs.getString(KEY_QUIET_START, "23:00") ?: "23:00",
            quietHoursEnd = prefs.getString(KEY_QUIET_END, "07:30") ?: "07:30",
            deviceId = deviceId,
        )
    }

    fun getAssistantName(): String = AppSettings.resolveAssistantName(prefs.getString(KEY_ASSISTANT_NAME, null))

    fun saveAssistantName(name: String): String {
        val resolved = AppSettings.resolveAssistantName(name)
        prefs.edit().putString(KEY_ASSISTANT_NAME, resolved).apply()
        _settings.value = readSettings()
        return resolved
    }

    fun saveGeminiApiKey(apiKey: String) {
        prefs.edit().putString(KEY_GEMINI_API_KEY, apiKey.trim()).apply()
        _settings.value = readSettings()
    }

    fun saveBackendUrl(url: String) {
        val cleaned = url.trim().trimEnd('/').ifEmpty { AppSettings.DEFAULT_BACKEND_URL }
        prefs.edit().putString(KEY_BACKEND_URL, cleaned).apply()
        _settings.value = readSettings()
    }

    fun saveCallAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CALL_ALERTS, enabled).apply()
        _settings.value = readSettings()
    }

    fun saveLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.label).apply()
        _settings.value = readSettings()
    }

    fun saveQuietHours(startHHmm: String, endHHmm: String) {
        prefs.edit()
            .putString(KEY_QUIET_START, startHHmm)
            .putString(KEY_QUIET_END, endHHmm)
            .apply()
        _settings.value = readSettings()
    }

    fun completeSetup(apiKey: String, assistantName: String) {
        val resolvedName = AppSettings.resolveAssistantName(assistantName)
        prefs.edit()
            .putString(KEY_GEMINI_API_KEY, apiKey.trim())
            .putString(KEY_ASSISTANT_NAME, resolvedName)
            .putBoolean(KEY_SETUP_COMPLETE, true)
            .apply()
        _settings.value = readSettings()
    }

    fun isInsideQuietHours(now: LocalTime = LocalTime.now()): Boolean {
        val s = current
        return try {
            val start = LocalTime.parse(s.quietHoursStart)
            val end = LocalTime.parse(s.quietHoursEnd)
            if (start == end) {
                false
            } else if (start.isBefore(end)) {
                !now.isBefore(start) && now.isBefore(end)
            } else {
                // Spans midnight (e.g. 23:00 -> 07:30)
                !now.isBefore(start) || now.isBefore(end)
            }
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val PREFS_NAME = "har_pal_secure_prefs"
        private const val KEY_SETUP_COMPLETE = "setup_complete"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_ASSISTANT_NAME = "assistant_name"
        private const val KEY_BACKEND_URL = "backend_url"
        private const val KEY_CALL_ALERTS = "call_alerts_enabled"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_QUIET_START = "quiet_hours_start"
        private const val KEY_QUIET_END = "quiet_hours_end"
        private const val KEY_DEVICE_ID = "device_id"
    }
}
