package com.jainaadi098.harpal

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.jainaadi098.harpal.data.model.DocumentSummarizeResponse
import com.jainaadi098.harpal.data.model.EmailIngestItem
import com.jainaadi098.harpal.data.model.NotificationPreviewPayload
import com.jainaadi098.harpal.service.AlwaysAvailableService
import com.jainaadi098.harpal.service.CallAlarmScheduler
import com.jainaadi098.harpal.service.CallForegroundService
import com.jainaadi098.harpal.service.CommandOutcome
import com.jainaadi098.harpal.service.DeviceActionExecutor
import com.jainaadi098.harpal.service.HarPalNotificationListenerService
import com.jainaadi098.harpal.service.RoutineScheduler
import com.jainaadi098.harpal.service.VoiceCommandRouter
import com.jainaadi098.harpal.ui.home.HomeScreen
import com.jainaadi098.harpal.ui.settings.SettingsScreen
import com.jainaadi098.harpal.ui.setup.SetupScreen
import com.jainaadi098.harpal.ui.theme.HarPalTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.temporal.ChronoUnit

class MainActivity : ComponentActivity() {

    private val documentResultFlow = MutableStateFlow<DocumentSummarizeResponse?>(null)
    private val isDocumentLoadingFlow = MutableStateFlow(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* handled gracefully without crashing if denied */ }

    private val documentPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            processSharedOrPickedDocument(uri, null)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestEssentialPermissions()
        handleShareIntent(intent)

        val app = application as HarPalApp
        val prefs = app.preferences
        val repo = app.taskRepository
        val notesStore = app.notesStore
        val actionLogStore = app.actionLogStore
        val inboxStore = app.notificationInboxStore
        val priorityStore = app.priorityContactsStore
        val blocklistStore = app.blocklistStore
        val routinesStore = app.routinesStore
        val timetableStore = app.timetableStore
        val financeStore = app.financeStore
        val healthStore = app.healthStore
        val executor = DeviceActionExecutor(this, repo, notesStore, actionLogStore)

        setContent {
            HarPalTheme {
                val navController = rememberNavController()
                val settings by prefs.settings.collectAsState()
                val tasks by repo.tasks.collectAsState()
                val notes by notesStore.notes.collectAsState()
                val notifications by inboxStore.items.collectAsState()
                val actionLogs by actionLogStore.logs.collectAsState()
                val priorityContacts by priorityStore.contacts.collectAsState()
                val customBlockedApps by blocklistStore.customBlocked.collectAsState()
                val routines by routinesStore.routines.collectAsState()
                val timetable by timetableStore.entries.collectAsState()
                val financeEntries by financeStore.entries.collectAsState()
                val monthlyBudget by financeStore.monthlyBudget.collectAsState()
                val healthReminders by healthStore.reminders.collectAsState()
                val documentResult by documentResultFlow.collectAsState()
                val isDocumentLoading by isDocumentLoadingFlow.collectAsState()
                val isOnline by repo.isOnline.collectAsState()
                val scope = rememberCoroutineScope()

                var commandFeedback by remember { mutableStateOf<String?>(null) }
                var briefingText by remember { mutableStateOf<String?>(null) }
                var isBriefingLoading by remember { mutableStateOf(false) }
                var replyDraftPreview by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(settings.isSetupComplete) {
                    if (settings.isSetupComplete) {
                        repo.refreshTasks()
                        if (settings.callAlertsEnabled) {
                            CallAlarmScheduler.scheduleUpcomingDeadlines(this@MainActivity, repo.tasks.value)
                        }
                        RoutineScheduler.restoreAll(this@MainActivity, routines, healthReminders)
                    }
                }

                val triggerBriefing: (String) -> Unit = { mode ->
                    scope.launch {
                        isBriefingLoading = true
                        val previews = notifications.take(10).map {
                            NotificationPreviewPayload(
                                source = it.source,
                                sender = it.sender,
                                preview = it.preview,
                                isUrgent = it.isUrgent,
                            )
                        }
                        repo.generateDailyBriefing(mode = mode, unreadNotifications = previews)
                            .onSuccess { res ->
                                briefingText = res.briefing
                                actionLogStore.record("daily_briefing", "Generated $mode briefing", "success")
                            }
                            .onFailure {
                                briefingText = "Could not reach backend. Pending tasks: ${tasks.count { !it.isCompleted }}."
                                actionLogStore.record("daily_briefing", "Offline briefing fallback", "fallback")
                            }
                        isBriefingLoading = false
                    }
                }

                val startRoute = if (settings.isSetupComplete) ROUTE_HOME else ROUTE_SETUP

                NavHost(
                    navController = navController,
                    startDestination = startRoute,
                ) {
                    composable(ROUTE_SETUP) {
                        SetupScreen(
                            initialAssistantName = settings.assistantName,
                            initialApiKey = settings.geminiApiKey,
                            onSaveAssistantName = { rawName ->
                                val saved = prefs.saveAssistantName(rawName)
                                scope.launch { repo.syncAssistantSettings() }
                                saved
                            },
                            onCompleteSetup = { apiKey, assistantName ->
                                prefs.completeSetup(apiKey, assistantName)
                                scope.launch {
                                    repo.syncAssistantSettings()
                                    repo.refreshTasks()
                                }
                                navController.navigate(ROUTE_HOME) {
                                    popUpTo(ROUTE_SETUP) { inclusive = true }
                                }
                            },
                        )
                    }

                    composable(ROUTE_HOME) {
                        HomeScreen(
                            assistantName = settings.assistantName,
                            tasks = tasks,
                            notes = notes,
                            notifications = notifications,
                            actionLogs = actionLogs,
                            routines = routines,
                            timetable = timetable,
                            financeEntries = financeEntries,
                            monthlyBudget = monthlyBudget,
                            healthReminders = healthReminders,
                            documentResult = documentResult,
                            isDocumentLoading = isDocumentLoading,
                            isNotificationListenerEnabled = HarPalNotificationListenerService.isEnabled(this@MainActivity),
                            isOnline = isOnline,
                            commandFeedback = commandFeedback,
                            briefingText = briefingText,
                            isBriefingLoading = isBriefingLoading,
                            replyDraftPreview = replyDraftPreview,
                            onToggleTaskDone = { taskId ->
                                scope.launch {
                                    repo.toggleTaskCompleted(taskId)
                                    actionLogStore.record("toggle_task", "Updated task status", "success")
                                }
                            },
                            onAddTask = { title, category, dueAtIso ->
                                scope.launch {
                                    val created = repo.createTask(
                                        title = title,
                                        category = category,
                                        dueAtIso = dueAtIso,
                                    )
                                    actionLogStore.record("create_task", "Added task \"${created.title}\"", "success")
                                    if (settings.callAlertsEnabled) {
                                        CallAlarmScheduler.scheduleUpcomingDeadlines(
                                            this@MainActivity,
                                            listOf(created),
                                        )
                                    }
                                }
                            },
                            onDeleteTask = { task ->
                                scope.launch {
                                    repo.deleteTask(task.id)
                                    actionLogStore.record("delete_task", "Deleted task \"${task.title}\"", "success")
                                }
                            },
                            onRestoreTask = { task ->
                                scope.launch {
                                    repo.restoreTask(task)
                                    actionLogStore.record("restore_task", "Restored task \"${task.title}\"", "success")
                                }
                            },
                            onRunCommand = { raw ->
                                scope.launch {
                                    when (val outcome = VoiceCommandRouter.routeAndExecute(raw, executor)) {
                                        is CommandOutcome.LocalAction -> commandFeedback = outcome.message
                                        is CommandOutcome.MorningEveningBriefing -> {
                                            commandFeedback = "Preparing ${outcome.mode} briefing…"
                                            triggerBriefing(outcome.mode)
                                        }
                                        is CommandOutcome.LiveSearchQuery -> {
                                            commandFeedback = "Searching…"
                                            repo.liveSearch(outcome.query)
                                                .onSuccess { res ->
                                                    commandFeedback = res.answer
                                                    actionLogStore.record("live_search", "Searched \"${outcome.query}\"", if (res.grounded) "success" else "fallback")
                                                }
                                                .onFailure {
                                                    commandFeedback = "Live search unavailable right now."
                                                    actionLogStore.record("live_search", "Search failed: ${outcome.query}", "failed")
                                                }
                                        }
                                    }
                                }
                            },
                            onClearCommandFeedback = { commandFeedback = null },
                            onCreateNote = { title, content ->
                                notesStore.createNote(title, content)
                                actionLogStore.record("create_note", "Created note \"$title\"", "success")
                            },
                            onUpdateNote = { id, title, content ->
                                notesStore.updateNote(id, title, content)
                                actionLogStore.record("update_note", "Updated note \"$title\"", "success")
                            },
                            onDeleteNote = { id ->
                                notesStore.deleteNote(id)
                                actionLogStore.record("delete_note", "Deleted note", "success")
                            },
                            onOpenNotificationSettings = {
                                HarPalNotificationListenerService.openSettings(this@MainActivity)
                            },
                            onSummarizeNotification = { item ->
                                scope.launch {
                                    repo.summarizeEmails(
                                        listOf(EmailIngestItem(sender = item.sender, subject = item.title, body = item.preview))
                                    ).onSuccess { res ->
                                        val summary = res.summaries.firstOrNull()?.summary ?: res.digest
                                        inboxStore.attachSummary(item.id, summary)
                                        actionLogStore.record("summarize_notification", "Summarized ${item.source} from ${item.sender}", if (res.parserUsed == "gemini") "success" else "fallback")
                                    }.onFailure {
                                        Toast.makeText(this@MainActivity, "Summary failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            onCreateTaskFromNotification = { item ->
                                scope.launch {
                                    val title = "${item.source}: ${item.sender}".take(60)
                                    repo.createTask(
                                        title = title,
                                        category = "Personal",
                                        dueAtIso = Instant.now().plus(3, ChronoUnit.HOURS).toString(),
                                        urgency = if (item.isUrgent) "high" else "medium",
                                        summary = item.preview,
                                    )
                                    actionLogStore.record("create_task", "Created task from ${item.source} alert", "success")
                                    Toast.makeText(this@MainActivity, "Task created", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onDraftReplyFromNotification = { item ->
                                scope.launch {
                                    repo.draftEmailReply(
                                        sender = item.sender,
                                        subject = item.title.ifBlank { item.source },
                                        body = item.preview,
                                    ).onSuccess { draft ->
                                        replyDraftPreview = "${draft.subject}\n\n${draft.body}"
                                        actionLogStore.record("draft_reply", "Drafted reply for ${item.sender}", if (draft.parserUsed == "gemini") "success" else "fallback")
                                    }.onFailure {
                                        Toast.makeText(this@MainActivity, "Draft failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            onClearNotifications = { inboxStore.clear() },
                            onDismissDraft = { replyDraftPreview = null },
                            onGenerateBriefing = triggerBriefing,
                            onClearActionLogs = { actionLogStore.clear() },
                            onAddRoutine = { routine ->
                                routinesStore.add(routine)
                                RoutineScheduler.scheduleRoutine(this@MainActivity, routine)
                                actionLogStore.record("add_routine", "Scheduled routine \"${routine.title}\"", "success")
                            },
                            onToggleRoutine = { id ->
                                routinesStore.toggleEnabled(id)
                                routinesStore.routines.value.firstOrNull { it.id == id }?.let {
                                    if (it.isEnabled) RoutineScheduler.scheduleRoutine(this@MainActivity, it)
                                }
                            },
                            onDeleteRoutine = { id -> routinesStore.delete(id) },
                            onAddTimetable = { subject, day, start, end, kind, room ->
                                timetableStore.add(subject, day, start, end, kind, room)
                                actionLogStore.record("timetable", "Added $subject ($kind)", "success")
                            },
                            onDeleteTimetable = { id -> timetableStore.delete(id) },
                            onRequestLocationPermission = {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    )
                                )
                            },
                            onPickDocument = {
                                documentPickerLauncher.launch(
                                    arrayOf("application/pdf", "text/*", "image/*")
                                )
                            },
                            onAddDocumentDeadlines = { deadlines ->
                                scope.launch {
                                    deadlines.forEach { d ->
                                        repo.createTask(
                                            title = d.title,
                                            category = d.category,
                                            dueAtIso = Instant.now().plus(24, ChronoUnit.HOURS).toString(),
                                            summary = d.dueHint,
                                        )
                                    }
                                    actionLogStore.record("doc_deadlines", "Added ${deadlines.size} task(s) from document", "success")
                                    Toast.makeText(this@MainActivity, "Added ${deadlines.size} task(s)", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onAddFinanceEntry = { title, amount, type, category, dueDate ->
                                financeStore.add(title, amount, type, category, dueDate)
                                actionLogStore.record("finance_entry", "Logged $type: $title (₹${amount.toInt()})", "success")
                            },
                            onToggleBillPaid = { id -> financeStore.toggleBillPaid(id) },
                            onDeleteFinanceEntry = { id -> financeStore.delete(id) },
                            onUpdateBudget = { budget -> financeStore.setMonthlyBudget(budget) },
                            onAddHealthReminder = { kind, label, timeHHmm ->
                                val rem = healthStore.add(kind, label, timeHHmm)
                                RoutineScheduler.scheduleHealthReminder(this@MainActivity, rem)
                                actionLogStore.record("health_reminder", "Scheduled $label at $timeHHmm", "success")
                            },
                            onToggleHealthReminder = { id ->
                                healthStore.toggle(id)
                                healthStore.reminders.value.firstOrNull { it.id == id }?.let {
                                    if (it.isEnabled) RoutineScheduler.scheduleHealthReminder(this@MainActivity, it)
                                }
                            },
                            onDeleteHealthReminder = { id -> healthStore.delete(id) },
                            onCallClick = {
                                val next = repo.nextPendingDeadline()
                                ensureAudioPermissionAndCall(next?.id, next?.title)
                            },
                            onNavigateSettings = {
                                navController.navigate(ROUTE_SETTINGS) {
                                    launchSingleTop = true
                                }
                            },
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            priorityContacts = priorityContacts,
                            customBlockedApps = customBlockedApps,
                            onAddBlockedApp = { pkg ->
                                blocklistStore.addPackage(pkg)
                                actionLogStore.record("blocklist_add", "Blocked $pkg", "success")
                            },
                            onRemoveBlockedApp = { pkg ->
                                blocklistStore.removePackage(pkg)
                            },
                            onToggleAlwaysAvailable = { enable ->
                                if (enable) AlwaysAvailableService.start(this@MainActivity)
                                else AlwaysAvailableService.stop(this@MainActivity)
                                actionLogStore.record(
                                    "always_available",
                                    if (enable) "Started Always-Available service" else "Stopped Always-Available service",
                                    "success",
                                )
                            },
                            onAddPriorityContact = { name, phone ->
                                priorityStore.add(name, phone)
                                actionLogStore.record("priority_contact", "Added priority contact $name", "success")
                            },
                            onRemovePriorityContact = { id ->
                                priorityStore.remove(id)
                            },
                            onRequestPermissions = { perms ->
                                permissionLauncher.launch(perms)
                            },
                            onSaveAssistantName = { rawName ->
                                val saved = prefs.saveAssistantName(rawName)
                                scope.launch { repo.syncAssistantSettings() }
                                saved
                            },
                            onUpdateApiKey = { newKey ->
                                prefs.saveGeminiApiKey(newKey)
                            },
                            onUpdateBackendUrl = { newUrl ->
                                prefs.saveBackendUrl(newUrl)
                                scope.launch { repo.refreshTasks() }
                            },
                            onToggleCallAlerts = { enabled ->
                                prefs.saveCallAlertsEnabled(enabled)
                                if (enabled) {
                                    if (!CallAlarmScheduler.canScheduleExactAlarms(this@MainActivity)) {
                                        CallAlarmScheduler.openExactAlarmSettings(this@MainActivity)
                                    }
                                    CallAlarmScheduler.scheduleUpcomingDeadlines(
                                        this@MainActivity,
                                        repo.tasks.value,
                                    )
                                }
                                scope.launch { repo.syncAssistantSettings() }
                            },
                            onScheduleSimulatedCall = {
                                scheduleSimulatedAlertCall(repo.nextPendingDeadline()?.id, repo.nextPendingDeadline()?.title)
                            },
                            onSelectLanguage = { language ->
                                prefs.saveLanguage(language)
                                scope.launch { repo.syncAssistantSettings() }
                            },
                            onUpdateQuietHours = { start, end ->
                                prefs.saveQuietHours(start, end)
                                scope.launch { repo.syncAssistantSettings() }
                            },
                            onNavigateHome = {
                                navController.popBackStack(ROUTE_HOME, inclusive = false)
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val mime = intent.type ?: "text/plain"
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
        @Suppress("DEPRECATION")
        val streamUri: Uri? = intent.getParcelableExtra(Intent.EXTRA_STREAM)
        if (streamUri != null || !sharedText.isNullOrBlank()) {
            processSharedOrPickedDocument(streamUri, sharedText, mime)
        }
    }

    private fun processSharedOrPickedDocument(uri: Uri?, sharedText: String?, fallbackMime: String = "text/plain") {
        val app = application as HarPalApp
        lifecycleScope.launch {
            isDocumentLoadingFlow.value = true
            try {
                val (name, mime, text, b64) = withContext(Dispatchers.IO) {
                    if (uri == null) {
                        Quad("shared_text.txt", fallbackMime, sharedText.orEmpty(), null)
                    } else {
                        val resolvedMime = contentResolver.getType(uri) ?: fallbackMime
                        val displayName = resolveDisplayName(uri) ?: "document"
                        val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                        if (resolvedMime.startsWith("text/")) {
                            Quad(displayName, resolvedMime, bytes.toString(Charsets.UTF_8), null)
                        } else {
                            // Cap inline base64 payload at 4 MB
                            val safeBytes = if (bytes.size <= 4 * 1024 * 1024) bytes else bytes.copyOf(4 * 1024 * 1024)
                            Quad(displayName, resolvedMime, "", Base64.encodeToString(safeBytes, Base64.NO_WRAP))
                        }
                    }
                }
                app.taskRepository.summarizeDocument(
                    filename = name,
                    mimeType = mime,
                    textContent = text,
                    base64Data = b64,
                ).onSuccess { res ->
                    documentResultFlow.value = res
                    app.actionLogStore.record("summarize_document", "Summarized $name", if (res.parserUsed == "gemini") "success" else "fallback")
                    Toast.makeText(this@MainActivity, "Summary ready — open Docs", Toast.LENGTH_LONG).show()
                }.onFailure {
                    app.actionLogStore.record("summarize_document", "Failed summarizing $name", "failed")
                    Toast.makeText(this@MainActivity, "Document summary failed", Toast.LENGTH_SHORT).show()
                }
            } finally {
                isDocumentLoadingFlow.value = false
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? =
        runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()

    private data class Quad(val name: String, val mime: String, val text: String, val b64: String?)

    private fun scheduleSimulatedAlertCall(taskId: String?, taskTitle: String?) {
        if (!CallAlarmScheduler.canScheduleExactAlarms(this)) {
            Toast.makeText(
                this,
                "Allow Alarms & Reminders for exact call alerts",
                Toast.LENGTH_LONG,
            ).show()
            CallAlarmScheduler.openExactAlarmSettings(this)
            return
        }
        val exact = CallAlarmScheduler.scheduleSimulatedCallInSeconds(
            context = this,
            delaySeconds = 10,
            taskId = taskId,
            taskTitle = taskTitle,
        )
        val msg = if (exact) {
            "Scheduled alert call in 10s (lock phone to verify)"
        } else {
            "Scheduled approximate alert call in 10s"
        }
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    }

    private fun ensureAudioPermissionAndCall(taskId: String?, taskTitle: String?) {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
        CallForegroundService.startDirectCall(this, taskId, taskTitle)
    }

    private fun requestEssentialPermissions() {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    companion object {
        const val ROUTE_SETUP = "setup"
        const val ROUTE_HOME = "home"
        const val ROUTE_SETTINGS = "settings"
    }
}
