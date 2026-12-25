package com.jainaadi098.harpal.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Locale
import java.util.UUID

@Serializable
data class AutomationRoutine(
    val id: String,
    val title: String,
    val triggerType: String = "time", // "time" | "battery" | "location"
    val timeHHmm: String = "09:00",
    val daysOfWeek: List<Int> = listOf(1, 2, 3, 4, 5, 6), // Calendar.MONDAY..SATURDAY style (1=Mon..7=Sun)
    val batteryThreshold: Int = 20,
    val locationLabel: String = "",
    val action: String = "silent", // "silent" | "ring" | "vibrate" | "dnd_on" | "dnd_off" | "battery_alert"
    val isEnabled: Boolean = true,
    val lastRunStatus: String = "Scheduled",
)

@Serializable
data class TimetableEntry(
    val id: String,
    val subject: String,
    val dayOfWeek: String = "Mon",
    val startHHmm: String = "09:00",
    val endHHmm: String = "10:00",
    val kind: String = "Class", // "Class" | "Assignment" | "Practical" | "Viva" | "Exam"
    val room: String = "",
)

@Serializable
data class FinanceEntry(
    val id: String,
    val title: String,
    val amount: Double,
    val type: String = "expense", // "expense" | "income" | "bill"
    val category: String = "General",
    val dueDate: String = "",
    val isPaid: Boolean = false,
)

@Serializable
data class HealthReminder(
    val id: String,
    val kind: String = "Water", // "Water" | "Sleep" | "Exercise" | "Medicine" | "Meal" | "Break"
    val label: String,
    val timeHHmm: String = "08:00",
    val isEnabled: Boolean = true,
)

private val p3Json = Json { ignoreUnknownKeys = true }

private inline fun <reified T> loadList(file: File): List<T> {
    if (!file.exists()) return emptyList()
    return runCatching { p3Json.decodeFromString<List<T>>(file.readText(Charsets.UTF_8)) }
        .getOrDefault(emptyList())
}

private inline fun <reified T> saveList(file: File, list: List<T>) {
    runCatching { file.writeText(p3Json.encodeToString(list), Charsets.UTF_8) }
}

/**
 * Strict privacy App Blocklist combining immutable hardcoded sensitive apps
 * (banking/UPI/payments & note-taking apps) with user-customizable blocked packages.
 */
class BlocklistStore(context: Context) {
    private val file = File(context.filesDir, "custom_blocklist.json")
    private val _customBlocked = MutableStateFlow(loadList<String>(file))
    val customBlocked: StateFlow<List<String>> = _customBlocked.asStateFlow()

    fun addPackage(pkg: String) {
        val cleaned = pkg.trim().lowercase(Locale.ROOT)
        if (cleaned.isEmpty() || cleaned in HARDCODED_BLOCKED_PACKAGES) return
        val updated = (_customBlocked.value + cleaned).distinct().sorted()
        _customBlocked.value = updated
        saveList(file, updated)
    }

    fun removePackage(pkg: String) {
        val cleaned = pkg.trim().lowercase(Locale.ROOT)
        if (cleaned in HARDCODED_BLOCKED_PACKAGES) return // permanently protected
        val updated = _customBlocked.value.filterNot { it == cleaned }
        _customBlocked.value = updated
        saveList(file, updated)
    }

    fun isBlockedPackage(rawPackage: String?): Boolean {
        val pkg = rawPackage?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (pkg.isEmpty()) return false
        if (pkg in HARDCODED_BLOCKED_PACKAGES) return true
        if (pkg in _customBlocked.value) return true
        return SENSITIVE_PACKAGE_KEYWORDS.any { pkg.contains(it) }
    }

    companion object {
        val HARDCODED_BLOCKED_PACKAGES: Set<String> = setOf(
            // UPI & Payment apps
            "com.phonepe.app",
            "com.google.android.apps.nbu.paisa.user",
            "net.one97.paytm",
            "in.org.npci.upiapp",
            "in.amazon.mShop.android.shopping",
            "com.mobikwik_new",
            "com.freecharge.android",
            "com.dreamplug.androidapp",
            "com.slice",
            "com.jupiter.money",
            "com.fi.money",
            "com.naviapp",
            // Major Banks
            "com.sbi.lotusintouch",
            "com.sbi.SBIFreedomPlus",
            "com.snapwork.hdfc",
            "com.csam.icici.bank.imobile",
            "com.axis.mobile",
            "com.msf.kbank.mobile",
            "com.Version1",
            "com.bankofbaroda.mconnect",
            "com.infrasofttech.centralbank",
            "com.unionbank.ecommerce.mobile.android",
            // Note-taking apps (strictly blocked for privacy)
            "com.google.android.keep",
            "com.coloros.note",
            "com.heytap.note",
            "com.oplus.note",
            "com.oneplus.note",
            "com.samsung.android.app.notes",
            "com.miui.notes",
            "com.microsoft.office.onenote",
            "notion.id",
        )

        private val SENSITIVE_PACKAGE_KEYWORDS = listOf(
            ".bank",
            ".upi",
            "netbanking",
            "mobilebanking",
            "paytm",
            "phonepe",
            "gpay",
            "wallet",
            "keep.notes",
        )
    }
}

class RoutinesStore(context: Context) {
    private val file = File(context.filesDir, "routines_store.json")
    private val _routines = MutableStateFlow(loadList<AutomationRoutine>(file))
    val routines: StateFlow<List<AutomationRoutine>> = _routines.asStateFlow()

    fun add(routine: AutomationRoutine): AutomationRoutine {
        val updated = listOf(routine) + _routines.value
        _routines.value = updated
        saveList(file, updated)
        return routine
    }

    fun toggleEnabled(id: String) {
        val updated = _routines.value.map { if (it.id == id) it.copy(isEnabled = !it.isEnabled) else it }
        _routines.value = updated
        saveList(file, updated)
    }

    fun updateStatus(id: String, status: String) {
        val updated = _routines.value.map { if (it.id == id) it.copy(lastRunStatus = status) else it }
        _routines.value = updated
        saveList(file, updated)
    }

    fun delete(id: String) {
        val updated = _routines.value.filterNot { it.id == id }
        _routines.value = updated
        saveList(file, updated)
    }
}

class TimetableStore(context: Context) {
    private val file = File(context.filesDir, "timetable_store.json")
    private val _entries = MutableStateFlow(loadList<TimetableEntry>(file))
    val entries: StateFlow<List<TimetableEntry>> = _entries.asStateFlow()

    fun add(subject: String, dayOfWeek: String, startHHmm: String, endHHmm: String, kind: String, room: String) {
        val entry = TimetableEntry(
            id = UUID.randomUUID().toString(),
            subject = subject.trim(),
            dayOfWeek = dayOfWeek,
            startHHmm = startHHmm,
            endHHmm = endHHmm,
            kind = kind,
            room = room.trim(),
        )
        val updated = listOf(entry) + _entries.value
        _entries.value = updated
        saveList(file, updated)
    }

    fun delete(id: String) {
        val updated = _entries.value.filterNot { it.id == id }
        _entries.value = updated
        saveList(file, updated)
    }
}

/**
 * Strictly read-only local finance & bill tracker (zero automatic payments or transfers).
 */
class FinanceStore(context: Context) {
    private val entriesFile = File(context.filesDir, "finance_entries.json")
    private val budgetPrefs = context.getSharedPreferences("harpal_finance_meta", Context.MODE_PRIVATE)

    private val _entries = MutableStateFlow(loadList<FinanceEntry>(entriesFile))
    val entries: StateFlow<List<FinanceEntry>> = _entries.asStateFlow()

    private val _monthlyBudget = MutableStateFlow(budgetPrefs.getFloat("monthly_budget", 10000f).toDouble())
    val monthlyBudget: StateFlow<Double> = _monthlyBudget.asStateFlow()

    fun setMonthlyBudget(amount: Double) {
        val safe = amount.coerceAtLeast(0.0)
        budgetPrefs.edit().putFloat("monthly_budget", safe.toFloat()).apply()
        _monthlyBudget.value = safe
    }

    fun add(title: String, amount: Double, type: String, category: String, dueDate: String = "") {
        val entry = FinanceEntry(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            amount = amount.coerceAtLeast(0.0),
            type = type,
            category = category.trim().ifEmpty { "General" },
            dueDate = dueDate.trim(),
        )
        val updated = listOf(entry) + _entries.value
        _entries.value = updated
        saveList(entriesFile, updated)
    }

    fun toggleBillPaid(id: String) {
        val updated = _entries.value.map { if (it.id == id) it.copy(isPaid = !it.isPaid) else it }
        _entries.value = updated
        saveList(entriesFile, updated)
    }

    fun delete(id: String) {
        val updated = _entries.value.filterNot { it.id == id }
        _entries.value = updated
        saveList(entriesFile, updated)
    }
}

class HealthStore(context: Context) {
    private val file = File(context.filesDir, "health_reminders.json")
    private val _reminders = MutableStateFlow(loadList<HealthReminder>(file))
    val reminders: StateFlow<List<HealthReminder>> = _reminders.asStateFlow()

    fun add(kind: String, label: String, timeHHmm: String): HealthReminder {
        val reminder = HealthReminder(
            id = UUID.randomUUID().toString(),
            kind = kind,
            label = label.trim().ifEmpty { "$kind Reminder" },
            timeHHmm = timeHHmm,
            isEnabled = true,
        )
        val updated = listOf(reminder) + _reminders.value
        _reminders.value = updated
        saveList(file, updated)
        return reminder
    }

    fun toggle(id: String) {
        val updated = _reminders.value.map { if (it.id == id) it.copy(isEnabled = !it.isEnabled) else it }
        _reminders.value = updated
        saveList(file, updated)
    }

    fun delete(id: String) {
        val updated = _reminders.value.filterNot { it.id == id }
        _reminders.value = updated
        saveList(file, updated)
    }
}
