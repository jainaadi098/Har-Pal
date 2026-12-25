package com.jainaadi098.harpal.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

@Serializable
data class LocalNote(
    val id: String,
    val title: String,
    val content: String,
    val updatedAt: String,
)

@Serializable
data class ActionLogEntry(
    val id: String,
    val action: String,
    val detail: String,
    val status: String, // "success" | "fallback" | "denied" | "failed"
    val timestamp: String,
)

@Serializable
data class CapturedNotification(
    val id: String,
    val source: String, // "WhatsApp" | "Email"
    val sender: String,
    val title: String,
    val preview: String,
    val timestamp: String,
    val isUrgent: Boolean = false,
    val isPriorityContact: Boolean = false,
    val summary: String? = null,
)

@Serializable
data class PriorityContact(
    val id: String,
    val name: String,
    val phone: String = "",
)

private val localJson = Json {
    ignoreUnknownKeys = true
    prettyPrint = false
}

private inline fun <reified T> readJsonList(file: File): List<T> {
    if (!file.exists()) return emptyList()
    return runCatching {
        localJson.decodeFromString<List<T>>(file.readText(Charsets.UTF_8))
    }.getOrDefault(emptyList())
}

private inline fun <reified T> writeJsonList(file: File, items: List<T>) {
    runCatching {
        file.writeText(localJson.encodeToString(items), Charsets.UTF_8)
    }
}

private fun nowDisplayTime(): String =
    LocalTime.now().format(DateTimeFormatter.ofPattern("hh:mm a", Locale.US))

/**
 * Local JSON-backed store for user-created notes (starts clean and empty).
 */
class NotesStore(context: Context) {
    private val file = File(context.filesDir, "notes_store.json")
    private val _notes = MutableStateFlow(readJsonList<LocalNote>(file))
    val notes: StateFlow<List<LocalNote>> = _notes.asStateFlow()

    fun createNote(title: String, content: String): LocalNote {
        val note = LocalNote(
            id = UUID.randomUUID().toString(),
            title = title.trim().ifEmpty { "Untitled Note" },
            content = content.trim(),
            updatedAt = Instant.now().toString(),
        )
        val updated = listOf(note) + _notes.value
        _notes.value = updated
        writeJsonList(file, updated)
        return note
    }

    fun updateNote(id: String, title: String, content: String): LocalNote? {
        val target = _notes.value.firstOrNull { it.id == id } ?: return null
        val updatedNote = target.copy(
            title = title.trim().ifEmpty { target.title },
            content = content.trim(),
            updatedAt = Instant.now().toString(),
        )
        val updated = _notes.value.map { if (it.id == id) updatedNote else it }
        _notes.value = updated
        writeJsonList(file, updated)
        return updatedNote
    }

    fun deleteNote(id: String): Boolean {
        val before = _notes.value.size
        val updated = _notes.value.filterNot { it.id == id }
        _notes.value = updated
        writeJsonList(file, updated)
        return updated.size < before
    }
}

/**
 * Persistent local Action History Log recording every command Har Pal executes.
 */
class ActionLogStore(context: Context) {
    private val file = File(context.filesDir, "action_log.json")
    private val _logs = MutableStateFlow(readJsonList<ActionLogEntry>(file))
    val logs: StateFlow<List<ActionLogEntry>> = _logs.asStateFlow()

    fun record(action: String, detail: String, status: String = "success") {
        val entry = ActionLogEntry(
            id = UUID.randomUUID().toString(),
            action = action,
            detail = detail,
            status = status,
            timestamp = nowDisplayTime(),
        )
        val updated = (listOf(entry) + _logs.value).take(150)
        _logs.value = updated
        writeJsonList(file, updated)
    }

    fun clear() {
        _logs.value = emptyList()
        writeJsonList(file, emptyList<ActionLogEntry>())
    }
}

/**
 * Stores incoming Gmail/Email and WhatsApp notification previews captured by NotificationListenerService.
 */
class NotificationInboxStore(context: Context) {
    private val file = File(context.filesDir, "notification_inbox.json")
    private val _items = MutableStateFlow(readJsonList<CapturedNotification>(file))
    val items: StateFlow<List<CapturedNotification>> = _items.asStateFlow()

    fun add(notification: CapturedNotification) {
        val updated = (listOf(notification) + _items.value)
            .distinctBy { "${it.source}:${it.sender}:${it.preview}" }
            .take(80)
        _items.value = updated
        writeJsonList(file, updated)
    }

    fun attachSummary(id: String, summary: String) {
        val updated = _items.value.map { if (it.id == id) it.copy(summary = summary) else it }
        _items.value = updated
        writeJsonList(file, updated)
    }

    fun remove(id: String) {
        val updated = _items.value.filterNot { it.id == id }
        _items.value = updated
        writeJsonList(file, updated)
    }

    fun clear() {
        _items.value = emptyList()
        writeJsonList(file, emptyList<CapturedNotification>())
    }
}

/**
 * Emergency & priority contacts flagged by the user for urgent notification/call escalation.
 */
class PriorityContactsStore(context: Context) {
    private val file = File(context.filesDir, "priority_contacts.json")
    private val _contacts = MutableStateFlow(readJsonList<PriorityContact>(file))
    val contacts: StateFlow<List<PriorityContact>> = _contacts.asStateFlow()

    fun add(name: String, phone: String): PriorityContact {
        val entry = PriorityContact(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            phone = phone.trim(),
        )
        val updated = listOf(entry) + _contacts.value
        _contacts.value = updated
        writeJsonList(file, updated)
        return entry
    }

    fun remove(id: String) {
        val updated = _contacts.value.filterNot { it.id == id }
        _contacts.value = updated
        writeJsonList(file, updated)
    }

    fun isPrioritySender(sender: String): Boolean {
        val lowered = sender.lowercase(Locale.ROOT)
        return _contacts.value.any { c ->
            (c.name.isNotBlank() && lowered.contains(c.name.lowercase(Locale.ROOT))) ||
                (c.phone.isNotBlank() && lowered.contains(c.phone.replace(" ", "")))
        }
    }
}
