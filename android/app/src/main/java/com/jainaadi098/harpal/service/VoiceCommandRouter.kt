package com.jainaadi098.harpal.service

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.Locale

sealed class CommandOutcome {
    data class LocalAction(val message: String) : CommandOutcome()
    data class LiveSearchQuery(val query: String) : CommandOutcome()
    data class MorningEveningBriefing(val mode: String) : CommandOutcome()
}

/**
 * Parses natural Hindi / Hinglish / English text or dictated commands into immediate
 * local Android actions (flashlight, volume, sound modes, camera, dialing, notes, alarms,
 * settings panels) or routes live queries to Google Search grounding / daily briefing.
 */
object VoiceCommandRouter {

    suspend fun routeAndExecute(
        rawCommand: String,
        executor: DeviceActionExecutor,
    ): CommandOutcome {
        val text = rawCommand.trim()
        val lower = text.lowercase(Locale.ROOT)

        // Daily briefing
        if (lower.contains("briefing") || lower.contains("summary of my day")) {
            val mode = if (lower.contains("evening") || lower.contains("night") || lower.contains("shaam")) "evening" else "morning"
            return CommandOutcome.MorningEveningBriefing(mode)
        }

        // Flashlight
        if (lower.contains("flashlight") || lower.contains("torch")) {
            val off = lower.contains("off") || lower.contains("band") || lower.contains("disable")
            return CommandOutcome.LocalAction(
                executor.execute("toggle_flashlight", buildJsonObject { put("enabled", !off) })
            )
        }

        // Sound modes
        if (lower.contains("silent mode") || lower == "silent" || lower.contains("mute phone")) {
            return CommandOutcome.LocalAction(
                executor.execute("set_sound_mode", buildJsonObject { put("mode", "silent") })
            )
        }
        if (lower.contains("vibrate mode") || lower == "vibrate") {
            return CommandOutcome.LocalAction(
                executor.execute("set_sound_mode", buildJsonObject { put("mode", "vibrate") })
            )
        }
        if (lower.contains("ring mode") || lower.contains("normal mode")) {
            return CommandOutcome.LocalAction(
                executor.execute("set_sound_mode", buildJsonObject { put("mode", "ring") })
            )
        }

        // Do Not Disturb
        if (lower.contains("do not disturb") || lower.contains("dnd")) {
            val off = lower.contains("off") || lower.contains("disable") || lower.contains("band")
            return CommandOutcome.LocalAction(
                executor.execute("set_dnd", buildJsonObject { put("enabled", !off) })
            )
        }

        // Volume
        if (lower.contains("volume")) {
            val stream = when {
                lower.contains("ring") -> "ring"
                lower.contains("alarm") -> "alarm"
                lower.contains("notif") -> "notification"
                else -> "media"
            }
            val pct = Regex("(\\d{1,3})").find(lower)?.groupValues?.get(1)?.toIntOrNull()
                ?: if (lower.contains("max") || lower.contains("full")) 100
                else if (lower.contains("mute") || lower.contains("zero")) 0
                else 60
            return CommandOutcome.LocalAction(
                executor.execute("set_volume", buildJsonObject {
                    put("stream", stream)
                    put("percent", pct)
                })
            )
        }

        // Brightness
        if (lower.contains("brightness")) {
            val pct = Regex("(\\d{1,3})").find(lower)?.groupValues?.get(1)?.toIntOrNull()
                ?: if (lower.contains("max") || lower.contains("full")) 100
                else if (lower.contains("low") || lower.contains("dim")) 20
                else 60
            return CommandOutcome.LocalAction(
                executor.execute("set_brightness", buildJsonObject { put("percent", pct) })
            )
        }

        // Camera
        if (lower.contains("selfie")) {
            return CommandOutcome.LocalAction(
                executor.execute("open_camera", buildJsonObject { put("mode", "selfie") })
            )
        }
        if (lower.contains("click a photo") || lower.contains("take a photo") || lower.contains("capture photo")) {
            return CommandOutcome.LocalAction(
                executor.execute("open_camera", buildJsonObject { put("mode", "capture") })
            )
        }
        if (lower.contains("open camera") || lower == "camera") {
            return CommandOutcome.LocalAction(
                executor.execute("open_camera", buildJsonObject { put("mode", "photo") })
            )
        }

        // Voice dialing
        val callMatch = Regex("^(?:call|dial)\\s+(.+)$", RegexOption.IGNORE_CASE).find(text)
        if (callMatch != null) {
            val target = callMatch.groupValues[1].trim()
            return CommandOutcome.LocalAction(
                executor.execute("dial_contact", buildJsonObject { put("target", target) })
            )
        }

        // Create Note
        val noteMatch = Regex("^(?:create note|add note|note)\\s*:?\\s+(.+)$", RegexOption.IGNORE_CASE).find(text)
        if (noteMatch != null) {
            val content = noteMatch.groupValues[1].trim()
            return CommandOutcome.LocalAction(
                executor.execute("create_note", buildJsonObject {
                    put("title", content.take(36))
                    put("content", content)
                })
            )
        }

        // Set Alarm (e.g. "set alarm 7:30" or "alarm 7 am")
        if (lower.contains("alarm")) {
            val timeMatch = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?", RegexOption.IGNORE_CASE).find(lower)
            if (timeMatch != null) {
                var hour = timeMatch.groupValues[1].toIntOrNull() ?: 8
                val minute = timeMatch.groupValues[2].toIntOrNull() ?: 0
                val ampm = timeMatch.groupValues[3].lowercase(Locale.ROOT)
                if (ampm == "pm" && hour < 12) hour += 12
                if (ampm == "am" && hour == 12) hour = 0
                return CommandOutcome.LocalAction(
                    executor.execute("set_alarm", buildJsonObject {
                        put("hour", hour)
                        put("minute", minute)
                        put("label", "Har Pal Alarm")
                    })
                )
            }
            return CommandOutcome.LocalAction(executor.execute("show_alarms", buildJsonObject {}))
        }

        // Restricted system panels
        for ((keyword, settingKey) in listOf(
            "wi-fi" to "wifi",
            "wifi" to "wifi",
            "bluetooth" to "bluetooth",
            "hotspot" to "hotspot",
            "mobile data" to "data",
            "battery saver" to "battery",
            "location" to "location",
        )) {
            if (lower.contains(keyword)) {
                return CommandOutcome.LocalAction(
                    executor.execute("open_system_setting", buildJsonObject { put("setting", settingKey) })
                )
            }
        }

        // Open installed app
        val openMatch = Regex("^open\\s+(.+)$", RegexOption.IGNORE_CASE).find(text)
        if (openMatch != null) {
            val appName = openMatch.groupValues[1].trim()
            return CommandOutcome.LocalAction(
                executor.execute("open_app", buildJsonObject { put("app_name", appName) })
            )
        }

        // Default: live Google Search grounding via backend using user's X-Gemini-Api-Key
        return CommandOutcome.LiveSearchQuery(text)
    }
}
