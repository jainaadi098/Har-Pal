package com.jainaadi098.harpal.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jainaadi098.harpal.data.local.ActionLogEntry
import com.jainaadi098.harpal.data.local.AutomationRoutine
import com.jainaadi098.harpal.data.local.CapturedNotification
import com.jainaadi098.harpal.data.local.FinanceEntry
import com.jainaadi098.harpal.data.local.HealthReminder
import com.jainaadi098.harpal.data.local.LocalNote
import com.jainaadi098.harpal.data.local.TimetableEntry
import com.jainaadi098.harpal.data.model.DocumentDeadlineItem
import com.jainaadi098.harpal.data.model.DocumentSummarizeResponse
import com.jainaadi098.harpal.data.model.TaskItem
import com.jainaadi098.harpal.ui.components.BottomNavTab
import com.jainaadi098.harpal.ui.components.HarPalBottomBar
import com.jainaadi098.harpal.ui.components.MicDictationButton
import com.jainaadi098.harpal.ui.theme.CallRed
import com.jainaadi098.harpal.ui.theme.CardSurface
import com.jainaadi098.harpal.ui.theme.CardSurfaceElevated
import com.jainaadi098.harpal.ui.theme.DeepSlateBg
import com.jainaadi098.harpal.ui.theme.MidnightBg
import com.jainaadi098.harpal.ui.theme.PrimaryText
import com.jainaadi098.harpal.ui.theme.SecondaryText
import com.jainaadi098.harpal.ui.theme.SoftTeal
import com.jainaadi098.harpal.ui.theme.SubtleBorder
import com.jainaadi098.harpal.ui.theme.TagCollegeBg
import com.jainaadi098.harpal.ui.theme.TagCourseBg
import com.jainaadi098.harpal.ui.theme.TagHackathonBg
import com.jainaadi098.harpal.ui.theme.TagPersonalBg
import com.jainaadi098.harpal.ui.theme.TagWorkBg
import com.jainaadi098.harpal.ui.theme.WarmGold
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    assistantName: String,
    tasks: List<TaskItem>,
    notes: List<LocalNote>,
    notifications: List<CapturedNotification>,
    actionLogs: List<ActionLogEntry>,
    routines: List<AutomationRoutine>,
    timetable: List<TimetableEntry>,
    financeEntries: List<FinanceEntry>,
    monthlyBudget: Double,
    healthReminders: List<HealthReminder>,
    documentResult: DocumentSummarizeResponse?,
    isDocumentLoading: Boolean,
    isNotificationListenerEnabled: Boolean,
    isOnline: Boolean,
    commandFeedback: String?,
    briefingText: String?,
    isBriefingLoading: Boolean,
    replyDraftPreview: String?,
    onToggleTaskDone: (String) -> Unit,
    onAddTask: (title: String, category: String, dueAtIso: String) -> Unit,
    onDeleteTask: (TaskItem) -> Unit,
    onRestoreTask: (TaskItem) -> Unit,
    onRunCommand: (String) -> Unit,
    onClearCommandFeedback: () -> Unit,
    onCreateNote: (title: String, content: String) -> Unit,
    onUpdateNote: (id: String, title: String, content: String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onSummarizeNotification: (CapturedNotification) -> Unit,
    onCreateTaskFromNotification: (CapturedNotification) -> Unit,
    onDraftReplyFromNotification: (CapturedNotification) -> Unit,
    onClearNotifications: () -> Unit,
    onDismissDraft: () -> Unit,
    onGenerateBriefing: (mode: String) -> Unit,
    onClearActionLogs: () -> Unit,
    onAddRoutine: (AutomationRoutine) -> Unit,
    onToggleRoutine: (String) -> Unit,
    onDeleteRoutine: (String) -> Unit,
    onAddTimetable: (subject: String, day: String, start: String, end: String, kind: String, room: String) -> Unit,
    onDeleteTimetable: (String) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onPickDocument: () -> Unit,
    onAddDocumentDeadlines: (List<DocumentDeadlineItem>) -> Unit,
    onAddFinanceEntry: (title: String, amount: Double, type: String, category: String, dueDate: String) -> Unit,
    onToggleBillPaid: (String) -> Unit,
    onDeleteFinanceEntry: (String) -> Unit,
    onUpdateBudget: (Double) -> Unit,
    onAddHealthReminder: (kind: String, label: String, timeHHmm: String) -> Unit,
    onToggleHealthReminder: (String) -> Unit,
    onDeleteHealthReminder: (String) -> Unit,
    onCallClick: () -> Unit,
    onNavigateSettings: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAllTasks by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var commandInput by remember { mutableStateOf("") }
    var activeSheet by remember { mutableStateOf<String?>(null) }

    val nextDeadline = remember(tasks) {
        val pending = tasks.filter { !it.isCompleted }
        val now = Instant.now()
        val sorted = pending.sortedBy { runCatching { Instant.parse(it.dueAt) }.getOrDefault(now) }
        sorted.firstOrNull {
            runCatching { !Instant.parse(it.dueAt).isBefore(now) }.getOrDefault(true)
        } ?: sorted.firstOrNull()
    }

    val listTasks = remember(tasks, nextDeadline, showAllTasks) {
        val base = if (nextDeadline != null && !showAllTasks) {
            tasks.filter { it.id != nextDeadline.id }
        } else {
            tasks
        }
        if (showAllTasks) base else base.take(4)
    }

    val greeting = remember {
        when (LocalTime.now().hour) {
            in 5..11 -> "Good Morning"
            in 12..16 -> "Good Afternoon"
            else -> "Good Evening"
        }
    }

    val handleDeleteWithUndo: (TaskItem) -> Unit = { task ->
        onDeleteTask(task)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "Deleted \"${task.title}\"",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                onRestoreTask(task)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MidnightBg, DeepSlateBg)))
            .statusBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header: Greeting + Online Dot + Settings Gear
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = greeting,
                    color = PrimaryText,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(end = 6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isOnline) SoftTeal else WarmGold),
                    )
                    Text(
                        text = if (isOnline) "Online" else "Ready",
                        color = if (isOnline) SoftTeal else WarmGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }

                IconButton(onClick = onNavigateSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = SecondaryText,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (nextDeadline != null) {
                    item(key = "next_deadline") {
                        NextDeadlineCard(task = nextDeadline)
                    }
                }

                // Compact Phase 2 Quick Actions Row (opens in-place sheets, keeps strictly 4 screens)
                item(key = "phase2_quick_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QuickChip(
                            icon = Icons.Rounded.NoteAlt,
                            label = "Notes",
                            badge = notes.size,
                            onClick = { activeSheet = "notes" },
                            modifier = Modifier.weight(1f),
                        )
                        QuickChip(
                            icon = Icons.Rounded.MarkEmailUnread,
                            label = "Inbox",
                            badge = notifications.size,
                            onClick = { activeSheet = "inbox" },
                            modifier = Modifier.weight(1f),
                        )
                        QuickChip(
                            icon = Icons.Rounded.AutoAwesome,
                            label = "Briefing",
                            badge = 0,
                            onClick = { activeSheet = "briefing" },
                            modifier = Modifier.weight(1f),
                        )
                        QuickChip(
                            icon = Icons.Rounded.History,
                            label = "Log",
                            badge = actionLogs.size,
                            onClick = { activeSheet = "log" },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QuickChip(
                            icon = Icons.Rounded.AutoMode,
                            label = "Routines",
                            badge = routines.size,
                            onClick = { activeSheet = "routines" },
                            modifier = Modifier.weight(1f),
                        )
                        QuickChip(
                            icon = Icons.Rounded.Description,
                            label = "Docs",
                            badge = 0,
                            onClick = { activeSheet = "docs" },
                            modifier = Modifier.weight(1f),
                        )
                        QuickChip(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            label = "Finance",
                            badge = financeEntries.size,
                            onClick = { activeSheet = "finance" },
                            modifier = Modifier.weight(1f),
                        )
                        QuickChip(
                            icon = Icons.Rounded.FavoriteBorder,
                            label = "Health",
                            badge = healthReminders.size,
                            onClick = { activeSheet = "health" },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Section Header: Your Tasks + '+' Add + See All ->
                item(key = "section_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Your Tasks",
                            color = PrimaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )

                        IconButton(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add task",
                                tint = WarmGold,
                                modifier = Modifier.size(22.dp),
                            )
                        }

                        if (tasks.size > 4) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (showAllTasks) "Show Less" else "See All →",
                                color = SecondaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clickable { showAllTasks = !showAllTasks }
                                    .padding(vertical = 4.dp),
                            )
                        }
                    }
                }

                if (tasks.isEmpty()) {
                    item(key = "empty_state") {
                        EmptyTasksCard(
                            assistantName = assistantName,
                            onAddClick = { showAddDialog = true },
                        )
                    }
                } else if (listTasks.isEmpty() && nextDeadline != null) {
                    // Single task shown in Next Deadline card; still allow deleting it directly
                    item(key = "single_task_manage") {
                        SwipeableTaskCard(
                            task = nextDeadline,
                            onToggleDone = { onToggleTaskDone(nextDeadline.id) },
                            onDelete = { handleDeleteWithUndo(nextDeadline) },
                        )
                    }
                } else {
                    items(listTasks, key = { it.id }) { task ->
                        SwipeableTaskCard(
                            task = task,
                            onToggleDone = { onToggleTaskDone(task.id) },
                            onDelete = { handleDeleteWithUndo(task) },
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(6.dp)) }
            }

            // Compact Command / Voice-Dictation Box
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (!commandFeedback.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, SoftTeal.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onClearCommandFeedback() },
                    ) {
                        Text(
                            text = commandFeedback,
                            color = SoftTeal,
                            fontSize = 12.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
                OutlinedTextField(
                    value = commandInput,
                    onValueChange = { commandInput = it },
                    placeholder = { Text("Ask $assistantName or give a command…", color = SecondaryText, fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MicDictationButton(
                                onResult = { spoken ->
                                    commandInput = spoken
                                    onRunCommand(spoken)
                                },
                            )
                            IconButton(
                                onClick = {
                                    if (commandInput.isNotBlank()) {
                                        onRunCommand(commandInput)
                                        commandInput = ""
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Send,
                                    contentDescription = "Run command",
                                    tint = WarmGold,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SoftTeal,
                        unfocusedBorderColor = SubtleBorder,
                        focusedContainerColor = CardSurface,
                        unfocusedContainerColor = CardSurface,
                        focusedTextColor = PrimaryText,
                        unfocusedTextColor = PrimaryText,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Main Call button — strictly labeled "Call" with phone icon
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Button(
                    onClick = onCallClick,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CardSurfaceElevated,
                        contentColor = PrimaryText,
                    ),
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = "Call",
                        tint = PrimaryText,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Call",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            HarPalBottomBar(
                selectedTab = BottomNavTab.HOME,
                onSelectHome = {},
                onSelectSettings = onNavigateSettings,
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 140.dp, start = 16.dp, end = 16.dp),
        )
    }

    if (showAddDialog) {
        AddTaskDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { title, category, dueAtIso ->
                showAddDialog = false
                onAddTask(title, category, dueAtIso)
            },
        )
    }

    when (activeSheet) {
        "notes" -> NotesSheet(
            notes = notes,
            onCreateNote = onCreateNote,
            onUpdateNote = onUpdateNote,
            onDeleteNote = onDeleteNote,
            onDismiss = { activeSheet = null },
        )
        "inbox" -> NotificationsInboxSheet(
            items = notifications,
            isListenerEnabled = isNotificationListenerEnabled,
            onOpenListenerSettings = onOpenNotificationSettings,
            onSummarizeItem = onSummarizeNotification,
            onCreateTaskFromItem = onCreateTaskFromNotification,
            onDraftReplyFromItem = onDraftReplyFromNotification,
            onClearAll = onClearNotifications,
            draftPreview = replyDraftPreview,
            onDismissDraft = onDismissDraft,
            onDismiss = { activeSheet = null },
        )
        "briefing" -> BriefingSheet(
            briefingText = briefingText,
            isLoading = isBriefingLoading,
            onGenerateMorning = { onGenerateBriefing("morning") },
            onGenerateEvening = { onGenerateBriefing("evening") },
            onDismiss = { activeSheet = null },
        )
        "log" -> ActionLogSheet(
            logs = actionLogs,
            onClear = onClearActionLogs,
            onDismiss = { activeSheet = null },
        )
        "routines" -> RoutinesAndTimetableSheet(
            routines = routines,
            timetable = timetable,
            onAddRoutine = onAddRoutine,
            onToggleRoutine = onToggleRoutine,
            onDeleteRoutine = onDeleteRoutine,
            onAddTimetable = onAddTimetable,
            onDeleteTimetable = onDeleteTimetable,
            onRequestLocationPermission = onRequestLocationPermission,
            onDismiss = { activeSheet = null },
        )
        "docs" -> DocumentsSheet(
            result = documentResult,
            isLoading = isDocumentLoading,
            onPickDocument = onPickDocument,
            onAddDeadlineTasks = onAddDocumentDeadlines,
            onDismiss = { activeSheet = null },
        )
        "finance" -> FinanceSheet(
            entries = financeEntries,
            monthlyBudget = monthlyBudget,
            onAddEntry = onAddFinanceEntry,
            onTogglePaid = onToggleBillPaid,
            onDeleteEntry = onDeleteFinanceEntry,
            onUpdateBudget = onUpdateBudget,
            onDismiss = { activeSheet = null },
        )
        "health" -> HealthRemindersSheet(
            reminders = healthReminders,
            onAdd = onAddHealthReminder,
            onToggle = onToggleHealthReminder,
            onDelete = onDeleteHealthReminder,
            onDismiss = { activeSheet = null },
        )
    }
}

@Composable
private fun QuickChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    badge: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, SubtleBorder.copy(alpha = 0.8f)),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = if (badge > 0) WarmGold else SoftTeal, modifier = Modifier.size(18.dp))
            Text(
                text = if (badge > 0) "$label ($badge)" else label,
                color = SecondaryText,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EmptyTasksCard(
    assistantName: String,
    onAddClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp),
        shape = RoundedCornerShape(20.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, SubtleBorder.copy(alpha = 0.8f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(SoftTeal.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.TaskAlt,
                    contentDescription = null,
                    tint = SoftTeal,
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = "No tasks yet — tap + or ask $assistantName to add one",
                color = SecondaryText,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onAddClick,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CardSurfaceElevated,
                    contentColor = WarmGold,
                ),
                border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.5f)),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Task", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableTaskCard(
    task: TaskItem,
    onToggleDone: () -> Unit,
    onDelete: () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        },
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CallRed.copy(alpha = 0.85f))
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        },
        content = {
            TaskRowCard(
                task = task,
                onToggleDone = onToggleDone,
                onDelete = onDelete,
            )
        },
    )
}

@Composable
private fun NextDeadlineCard(task: TaskItem) {
    val borderBrush = Brush.horizontalGradient(
        colors = listOf(WarmGold, SoftTeal),
    )
    val bgBrush = Brush.horizontalGradient(
        colors = listOf(
            WarmGold.copy(alpha = 0.22f),
            CardSurface,
            SoftTeal.copy(alpha = 0.16f),
        ),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(bgBrush)
            .border(width = 1.4.dp, brush = borderBrush, shape = RoundedCornerShape(20.dp))
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(WarmGold.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = null,
                tint = WarmGold,
                modifier = Modifier.size(30.dp),
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "Next Deadline",
                color = SecondaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = task.title,
                color = PrimaryText,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = WarmGold,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = formatCountdown(task.dueAt),
                    color = WarmGold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun TaskRowCard(
    task: TaskItem,
    onToggleDone: () -> Unit,
    onDelete: () -> Unit,
) {
    val tagColor = remember(task.category) { categoryColor(task.category) }
    val checkBg by animateColorAsState(
        targetValue = if (task.isCompleted) SoftTeal else Color.Transparent,
        label = "checkBg",
    )
    val checkBorder by animateColorAsState(
        targetValue = if (task.isCompleted) SoftTeal else SecondaryText.copy(alpha = 0.6f),
        label = "checkBorder",
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, SubtleBorder.copy(alpha = 0.8f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(tagColor.copy(alpha = 0.9f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = task.category,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = task.title,
                    color = if (task.isCompleted) SecondaryText else PrimaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = SecondaryText,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = formatDateTime(task.dueAt),
                        color = SecondaryText,
                        fontSize = 12.sp,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(checkBg)
                    .border(1.5.dp, checkBorder, CircleShape)
                    .clickable(onClick = onToggleDone),
                contentAlignment = Alignment.Center,
            ) {
                if (task.isCompleted) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Done",
                        tint = DeepSlateBg,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete task",
                    tint = SecondaryText.copy(alpha = 0.8f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun AddTaskDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, category: String, dueAtIso: String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    val categories = listOf("College", "Hackathon", "Course", "Personal", "Work")
    var selectedCategory by remember { mutableStateOf("Personal") }
    var selectedHours by remember { mutableStateOf(2L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        title = {
            Text("Add Task", color = PrimaryText, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("Task title", color = SecondaryText) },
                    singleLine = true,
                    trailingIcon = {
                        MicDictationButton(onResult = { spoken -> title = if (title.isBlank()) spoken else "$title $spoken" })
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = WarmGold,
                        unfocusedBorderColor = SubtleBorder,
                        focusedContainerColor = CardSurfaceElevated,
                        unfocusedContainerColor = CardSurfaceElevated,
                        focusedTextColor = PrimaryText,
                        unfocusedTextColor = PrimaryText,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    categories.take(3).forEach { cat ->
                        val active = selectedCategory == cat
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) SoftTeal.copy(alpha = 0.22f) else CardSurfaceElevated,
                            border = BorderStroke(1.dp, if (active) SoftTeal else SubtleBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedCategory = cat },
                        ) {
                            Text(
                                text = cat,
                                color = if (active) SoftTeal else SecondaryText,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    categories.drop(3).forEach { cat ->
                        val active = selectedCategory == cat
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) SoftTeal.copy(alpha = 0.22f) else CardSurfaceElevated,
                            border = BorderStroke(1.dp, if (active) SoftTeal else SubtleBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedCategory = cat },
                        ) {
                            Text(
                                text = cat,
                                color = if (active) SoftTeal else SecondaryText,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(2L to "In 2h", 24L to "Tomorrow", 72L to "In 3 days").forEach { (hours, label) ->
                        val active = selectedHours == hours
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) WarmGold.copy(alpha = 0.2f) else CardSurfaceElevated,
                            border = BorderStroke(1.dp, if (active) WarmGold else SubtleBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedHours = hours },
                        ) {
                            Text(
                                text = label,
                                color = if (active) WarmGold else SecondaryText,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SecondaryText)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val due = Instant.now().plus(selectedHours, ChronoUnit.HOURS).toString()
                    onConfirm(title.trim(), selectedCategory, due)
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WarmGold,
                    contentColor = DeepSlateBg,
                ),
            ) {
                Text("Save", fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

private fun categoryColor(category: String): Color = when (category.lowercase(Locale.ROOT)) {
    "college" -> TagCollegeBg
    "hackathon" -> TagHackathonBg
    "course" -> TagCourseBg
    "work" -> TagWorkBg
    else -> TagPersonalBg
}

private fun formatCountdown(iso: String): String {
    return runCatching {
        val due = Instant.parse(iso)
        val minutes = Duration.between(Instant.now(), due).toMinutes()
        when {
            minutes < 0 -> "Due now"
            minutes < 60 -> "In $minutes min"
            minutes < 1440 -> {
                val hours = minutes / 60
                if (hours == 1L) "In 1 hour" else "In $hours hours"
            }
            else -> {
                val days = minutes / 1440
                if (days == 1L) "Tomorrow" else "In $days days"
            }
        }
    }.getOrDefault("Upcoming")
}

private fun formatDateTime(iso: String): String {
    return runCatching {
        val instant = Instant.parse(iso)
        val zoned = instant.atZone(ZoneId.systemDefault())
        DateTimeFormatter.ofPattern("MMM d • hh:mm a", Locale.US).format(zoned)
    }.getOrDefault(iso)
}
