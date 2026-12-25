package com.jainaadi098.harpal.service

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.jainaadi098.harpal.data.local.ActionLogStore
import com.jainaadi098.harpal.data.local.NotesStore
import com.jainaadi098.harpal.data.repository.TaskRepository
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale

/**
 * Executes real Android & backend actions invoked by Gemini Live function calling
 * or the in-app text/voice command bar, recording every result in ActionLogStore.
 */
class DeviceActionExecutor(
    private val context: Context,
    private val taskRepository: TaskRepository,
    private val notesStore: NotesStore,
    private val actionLogStore: ActionLogStore,
) {
    suspend fun execute(name: String, args: JsonObject): String {
        val result = when (name) {
            // Alarms & Timers
            "set_alarm" -> setAlarm(
                hour = args["hour"]?.jsonPrimitive?.intOrNull ?: 8,
                minute = args["minute"]?.jsonPrimitive?.intOrNull ?: 0,
                label = args["label"]?.jsonPrimitive?.content ?: "Reminder",
            )
            "show_alarms" -> launchSimpleAction(AlarmClock.ACTION_SHOW_ALARMS, "Opened alarms")
            "dismiss_alarm" -> dismissAlarmOrTimer(isAlarm = true, label = args["label"]?.jsonPrimitive?.content)
            "set_timer" -> setTimer(
                seconds = args["seconds"]?.jsonPrimitive?.intOrNull ?: 60,
                label = args["label"]?.jsonPrimitive?.content ?: "Timer",
            )
            "show_timers" -> launchSimpleAction(AlarmClock.ACTION_SHOW_TIMERS, "Opened timers")
            "dismiss_timer" -> dismissAlarmOrTimer(isAlarm = false, label = args["label"]?.jsonPrimitive?.content)

            // Tasks
            "mark_task_done" -> {
                val taskId = args["task_id"]?.jsonPrimitive?.content.orEmpty()
                if (taskId.isBlank()) {
                    recordAndReturn(name, "Missing task_id", "failed")
                } else {
                    taskRepository.markTaskDone(taskId)
                    recordAndReturn(name, "Marked task $taskId done", "success")
                }
            }
            "snooze_call" -> {
                val taskId = args["task_id"]?.jsonPrimitive?.content
                val minutes = (args["minutes"]?.jsonPrimitive?.intOrNull ?: 15).coerceIn(1, 1440)
                val taskTitle = taskRepository.tasks.value.firstOrNull { it.id == taskId }?.title
                if (!taskId.isNullOrBlank()) {
                    taskRepository.snoozeTask(taskId, minutes)
                }
                CallAlarmScheduler.scheduleSnooze(context, taskId, taskTitle, minutes)
                recordAndReturn(name, "Snoozed call for $minutes min", "success")
            }

            // Local Notes CRUD
            "create_note" -> {
                val title = args["title"]?.jsonPrimitive?.content ?: "Quick Note"
                val content = args["content"]?.jsonPrimitive?.content ?: title
                val note = notesStore.createNote(title, content)
                recordAndReturn(name, "Saved note \"${note.title}\"", "success")
            }
            "list_notes" -> {
                val list = notesStore.notes.value
                val summary = if (list.isEmpty()) "No notes saved yet."
                else list.take(5).joinToString("; ") { "${it.title}: ${it.content.take(40)}" }
                recordAndReturn(name, summary, "success")
            }
            "update_note" -> {
                val id = args["note_id"]?.jsonPrimitive?.content.orEmpty()
                val title = args["title"]?.jsonPrimitive?.content.orEmpty()
                val content = args["content"]?.jsonPrimitive?.content.orEmpty()
                val updated = notesStore.updateNote(id, title, content)
                if (updated != null) recordAndReturn(name, "Updated note \"${updated.title}\"", "success")
                else recordAndReturn(name, "Note not found", "failed")
            }
            "delete_note" -> {
                val id = args["note_id"]?.jsonPrimitive?.content.orEmpty()
                if (notesStore.deleteNote(id)) recordAndReturn(name, "Deleted note", "success")
                else recordAndReturn(name, "Note not found", "failed")
            }

            // Volume & Sound Modes
            "set_volume" -> setVolume(
                stream = args["stream"]?.jsonPrimitive?.content ?: "media",
                percent = args["percent"]?.jsonPrimitive?.intOrNull ?: 50,
            )
            "set_sound_mode" -> setSoundMode(args["mode"]?.jsonPrimitive?.content ?: "ring")

            // System Controls
            "toggle_flashlight" -> toggleFlashlight(args["enabled"]?.jsonPrimitive?.booleanOrNull ?: true)
            "set_brightness" -> setBrightness(args["percent"]?.jsonPrimitive?.intOrNull ?: 60)
            "set_dnd" -> setDoNotDisturb(args["enabled"]?.jsonPrimitive?.booleanOrNull ?: true)
            "open_app" -> openInstalledApp(args["app_name"]?.jsonPrimitive?.content.orEmpty())
            "open_system_setting" -> openSystemSetting(args["setting"]?.jsonPrimitive?.content ?: "wifi")

            // Camera
            "open_camera" -> openCamera(args["mode"]?.jsonPrimitive?.content ?: "photo")

            // Dialing & Contacts
            "dial_contact" -> dialContactOrNumber(args["target"]?.jsonPrimitive?.content.orEmpty())

            else -> recordAndReturn(name, "Unknown tool: $name", "failed")
        }
        return result
    }

    private fun recordAndReturn(action: String, message: String, status: String): String {
        actionLogStore.record(action = action, detail = message, status = status)
        return message
    }

    private fun setAlarm(hour: Int, minute: Int, label: String): String {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra(AlarmClock.EXTRA_HOUR, safeHour)
            putExtra(AlarmClock.EXTRA_MINUTES, safeMinute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        }
        return runCatching {
            context.startActivity(intent)
            recordAndReturn("set_alarm", String.format(Locale.US, "Set %02d:%02d alarm (%s)", safeHour, safeMinute, label), "success")
        }.getOrElse {
            recordAndReturn("set_alarm", "Could not open clock app: ${it.localizedMessage}", "failed")
        }
    }

    private fun dismissAlarmOrTimer(isAlarm: Boolean, label: String?): String {
        val action = if (isAlarm) AlarmClock.ACTION_DISMISS_ALARM else AlarmClock.ACTION_DISMISS_TIMER
        val fallback = if (isAlarm) AlarmClock.ACTION_SHOW_ALARMS else AlarmClock.ACTION_SHOW_TIMERS
        val intent = Intent(action).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            if (!label.isNullOrBlank()) {
                putExtra(AlarmClock.EXTRA_ALARM_SEARCH_MODE, AlarmClock.ALARM_SEARCH_MODE_LABEL)
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
            }
        }
        return runCatching {
            context.startActivity(intent)
            recordAndReturn(if (isAlarm) "dismiss_alarm" else "dismiss_timer", "Requested dismiss in Clock app", "success")
        }.getOrElse {
            launchSimpleAction(fallback, if (isAlarm) "Opened alarms to manage/delete" else "Opened timers to manage/delete")
        }
    }

    private fun setTimer(seconds: Int, label: String): String {
        val safeSeconds = seconds.coerceAtLeast(1)
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra(AlarmClock.EXTRA_LENGTH, safeSeconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        }
        return runCatching {
            context.startActivity(intent)
            recordAndReturn("set_timer", "Set ${safeSeconds}s timer ($label)", "success")
        }.getOrElse {
            recordAndReturn("set_timer", "Could not set timer: ${it.localizedMessage}", "failed")
        }
    }

    private fun launchSimpleAction(action: String, successMessage: String): String {
        val intent = Intent(action).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
        return runCatching {
            context.startActivity(intent)
            recordAndReturn(action, successMessage, "success")
        }.getOrElse {
            recordAndReturn(action, "Action unavailable on this device", "failed")
        }
    }

    private fun setVolume(stream: String, percent: Int): String {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val clamped = percent.coerceIn(0, 100)
        val streamType = when (stream.lowercase(Locale.ROOT)) {
            "ring", "ringer" -> AudioManager.STREAM_RING
            "notification", "notif" -> AudioManager.STREAM_NOTIFICATION
            "alarm" -> AudioManager.STREAM_ALARM
            else -> AudioManager.STREAM_MUSIC
        }
        return runCatching {
            val max = audioManager.getStreamMaxVolume(streamType)
            val target = ((max * clamped) / 100f).toInt().coerceIn(0, max)
            audioManager.setStreamVolume(streamType, target, AudioManager.FLAG_SHOW_UI)
            recordAndReturn("set_volume", "Set $stream volume to $clamped%", "success")
        }.getOrElse {
            recordAndReturn("set_volume", "Volume control blocked (check DND permission)", "denied")
        }
    }

    private fun setSoundMode(mode: String): String {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val notifManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val lower = mode.lowercase(Locale.ROOT)
        val ringerMode = when (lower) {
            "silent", "mute" -> AudioManager.RINGER_MODE_SILENT
            "vibrate" -> AudioManager.RINGER_MODE_VIBRATE
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        if (ringerMode == AudioManager.RINGER_MODE_SILENT && !notifManager.isNotificationPolicyAccessGranted) {
            openNotificationPolicySettings()
            return recordAndReturn("set_sound_mode", "Grant Do Not Disturb access to enable Silent mode", "denied")
        }
        return runCatching {
            audioManager.ringerMode = ringerMode
            recordAndReturn("set_sound_mode", "Switched sound mode to $lower", "success")
        }.getOrElse {
            recordAndReturn("set_sound_mode", "Sound mode change blocked: ${it.localizedMessage}", "failed")
        }
    }

    private fun toggleFlashlight(enabled: Boolean): String {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        return runCatching {
            val torchCameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: cameraManager.cameraIdList.firstOrNull()
            if (torchCameraId == null) {
                recordAndReturn("toggle_flashlight", "No flashlight available", "failed")
            } else {
                cameraManager.setTorchMode(torchCameraId, enabled)
                recordAndReturn("toggle_flashlight", if (enabled) "Flashlight turned ON" else "Flashlight turned OFF", "success")
            }
        }.getOrElse {
            recordAndReturn("toggle_flashlight", "Could not toggle flashlight: ${it.localizedMessage}", "failed")
        }
    }

    private fun setBrightness(percent: Int): String {
        val clamped = percent.coerceIn(5, 100)
        if (!Settings.System.canWrite(context)) {
            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { context.startActivity(intent) }
            return recordAndReturn("set_brightness", "Grant Modify System Settings to adjust brightness", "denied")
        }
        val value = (clamped * 255) / 100
        return runCatching {
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
            recordAndReturn("set_brightness", "Set brightness to $clamped%", "success")
        }.getOrElse {
            recordAndReturn("set_brightness", "Could not change brightness", "failed")
        }
    }

    private fun setDoNotDisturb(enabled: Boolean): String {
        val notifManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!notifManager.isNotificationPolicyAccessGranted) {
            openNotificationPolicySettings()
            return recordAndReturn("set_dnd", "Grant Do Not Disturb access in Settings", "denied")
        }
        return runCatching {
            notifManager.setInterruptionFilter(
                if (enabled) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                else NotificationManager.INTERRUPTION_FILTER_ALL
            )
            recordAndReturn("set_dnd", if (enabled) "Do Not Disturb enabled" else "Do Not Disturb disabled", "success")
        }.getOrElse {
            recordAndReturn("set_dnd", "DND toggle failed: ${it.localizedMessage}", "failed")
        }
    }

    private fun openNotificationPolicySettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { context.startActivity(intent) }
    }

    private fun openSystemSetting(setting: String): String {
        val (action, label) = when (setting.lowercase(Locale.ROOT)) {
            "wifi" -> {
                val panel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS
                panel to "Opened Wi-Fi settings panel"
            }
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS to "Opened Bluetooth settings"
            "hotspot" -> Settings.ACTION_WIRELESS_SETTINGS to "Opened Hotspot / Wireless settings"
            "data", "internet" -> {
                val panel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_INTERNET_CONNECTIVITY else Settings.ACTION_DATA_ROAMING_SETTINGS
                panel to "Opened Internet settings panel"
            }
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS to "Opened Battery Saver settings"
            "location" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS to "Opened Location settings"
            else -> Settings.ACTION_SETTINGS to "Opened System Settings"
        }
        val intent = Intent(action).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
        return runCatching {
            context.startActivity(intent)
            recordAndReturn("open_system_setting", label, "fallback")
        }.getOrElse {
            recordAndReturn("open_system_setting", "Could not open $setting settings", "failed")
        }
    }

    private fun openInstalledApp(appName: String): String {
        val query = appName.trim().lowercase(Locale.ROOT)
        if (query.isEmpty()) return recordAndReturn("open_app", "No app name specified", "failed")
        val pm = context.packageManager
        return runCatching {
            val match = pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .firstOrNull { app ->
                    val label = pm.getApplicationLabel(app).toString().lowercase(Locale.ROOT)
                    label == query || label.contains(query)
                }
            val launchIntent = match?.let { pm.getLaunchIntentForPackage(it.packageName) }
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val label = pm.getApplicationLabel(match).toString()
                context.startActivity(launchIntent)
                recordAndReturn("open_app", "Opened $label", "success")
            } else {
                recordAndReturn("open_app", "App \"$appName\" not found", "failed")
            }
        }.getOrElse {
            recordAndReturn("open_app", "Could not launch \"$appName\"", "failed")
        }
    }

    private fun openCamera(mode: String): String {
        val hasCamera = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasCamera) {
            return recordAndReturn("open_camera", "Camera permission needed — allow it in Settings", "denied")
        }
        val lower = mode.lowercase(Locale.ROOT)
        val intent = when (lower) {
            "selfie" -> Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra("android.intent.extras.CAMERA_FACING", 1)
                putExtra("android.intent.extras.LENS_FACING_FRONT", 1)
                putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
            }
            "capture", "click" -> Intent(MediaStore.ACTION_IMAGE_CAPTURE)
            else -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        }.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return runCatching {
            context.startActivity(intent)
            recordAndReturn("open_camera", "Opened Camera ($lower)", "success")
        }.getOrElse {
            recordAndReturn("open_camera", "No camera app available", "failed")
        }
    }

    private fun dialContactOrNumber(target: String): String {
        val trimmed = target.trim()
        if (trimmed.isEmpty()) return recordAndReturn("dial_contact", "No contact or number provided", "failed")

        val digitsOnly = trimmed.replace(Regex("[\\s\\-()]"), "")
        val resolvedNumber = if (digitsOnly.matches(Regex("^\\+?\\d{3,15}$"))) {
            digitsOnly
        } else {
            lookupContactNumber(trimmed)
        }

        if (resolvedNumber.isNullOrBlank()) {
            val fallbackDial = Intent(Intent.ACTION_DIAL).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
            runCatching { context.startActivity(fallbackDial) }
            return recordAndReturn("dial_contact", "Could not find \"$trimmed\" — opened dialer", "fallback")
        }

        val hasCallPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED
        val action = if (hasCallPermission) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:$resolvedNumber")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return runCatching {
            context.startActivity(intent)
            val status = if (hasCallPermission) "success" else "fallback"
            val verb = if (hasCallPermission) "Calling" else "Opened dialer for"
            recordAndReturn("dial_contact", "$verb $trimmed ($resolvedNumber)", status)
        }.getOrElse {
            recordAndReturn("dial_contact", "Could not place call: ${it.localizedMessage}", "failed")
        }
    }

    private fun lookupContactNumber(nameQuery: String): String? {
        val hasContacts = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasContacts) return null
        return runCatching {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
            )
            val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
            val args = arrayOf("%$nameQuery%")
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                args,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(1) else null
            }
        }.getOrNull()
    }
}
