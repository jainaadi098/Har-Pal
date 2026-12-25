package com.jainaadi098.harpal.ui.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jainaadi098.harpal.data.local.ActionLogEntry
import com.jainaadi098.harpal.data.local.CapturedNotification
import com.jainaadi098.harpal.data.local.LocalNote
import com.jainaadi098.harpal.ui.components.MicDictationButton
import com.jainaadi098.harpal.ui.theme.CallRed
import com.jainaadi098.harpal.ui.theme.CardSurface
import com.jainaadi098.harpal.ui.theme.CardSurfaceElevated
import com.jainaadi098.harpal.ui.theme.DeepSlateBg
import com.jainaadi098.harpal.ui.theme.PrimaryText
import com.jainaadi098.harpal.ui.theme.SecondaryText
import com.jainaadi098.harpal.ui.theme.SoftTeal
import com.jainaadi098.harpal.ui.theme.SubtleBorder
import com.jainaadi098.harpal.ui.theme.WarmGold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesSheet(
    notes: List<LocalNote>,
    onCreateNote: (title: String, content: String) -> Unit,
    onUpdateNote: (id: String, title: String, content: String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var editingNote by remember { mutableStateOf<LocalNote?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = DeepSlateBg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.NoteAlt, null, tint = WarmGold, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Notes", color = PrimaryText, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Button(
                    onClick = {
                        editingNote = null
                        showEditor = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmGold, contentColor = DeepSlateBg),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (notes.isEmpty()) {
                Text(
                    text = "No notes yet — tap New or dictate one.",
                    color = SecondaryText,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 22.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(notes, key = { it.id }) { note ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = CardSurface,
                            border = BorderStroke(1.dp, SubtleBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(note.title, color = PrimaryText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        note.content,
                                        color = SecondaryText,
                                        fontSize = 13.sp,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        editingNote = note
                                        showEditor = true
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Rounded.Edit, "Edit", tint = SoftTeal, modifier = Modifier.size(17.dp))
                                }
                                IconButton(
                                    onClick = { onDeleteNote(note.id) },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, "Delete", tint = SecondaryText, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        NoteEditorDialog(
            existing = editingNote,
            onDismiss = { showEditor = false },
            onSave = { title, content ->
                showEditor = false
                val current = editingNote
                if (current == null) onCreateNote(title, content)
                else onUpdateNote(current.id, title, content)
            },
        )
    }
}

@Composable
private fun NoteEditorDialog(
    existing: LocalNote?,
    onDismiss: () -> Unit,
    onSave: (title: String, content: String) -> Unit,
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var content by remember(existing) { mutableStateOf(existing?.content.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        title = {
            Text(if (existing == null) "New Note" else "Edit Note", color = PrimaryText, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("Title", color = SecondaryText) },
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
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    placeholder = { Text("Write or dictate note…", color = SecondaryText) },
                    minLines = 3,
                    maxLines = 6,
                    trailingIcon = {
                        MicDictationButton(onResult = { spoken -> content = if (content.isBlank()) spoken else "$content $spoken" })
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SoftTeal,
                        unfocusedBorderColor = SubtleBorder,
                        focusedContainerColor = CardSurfaceElevated,
                        unfocusedContainerColor = CardSurfaceElevated,
                        focusedTextColor = PrimaryText,
                        unfocusedTextColor = PrimaryText,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = SecondaryText) }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title.trim().ifEmpty { "Quick Note" }, content.trim()) },
                enabled = title.isNotBlank() || content.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = WarmGold, contentColor = DeepSlateBg),
            ) {
                Text("Save", fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsInboxSheet(
    items: List<CapturedNotification>,
    isListenerEnabled: Boolean,
    onOpenListenerSettings: () -> Unit,
    onSummarizeItem: (CapturedNotification) -> Unit,
    onCreateTaskFromItem: (CapturedNotification) -> Unit,
    onDraftReplyFromItem: (CapturedNotification) -> Unit,
    onClearAll: () -> Unit,
    draftPreview: String?,
    onDismissDraft: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = DeepSlateBg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.MarkEmailUnread, null, tint = SoftTeal, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("WhatsApp & Email", color = PrimaryText, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (items.isNotEmpty()) {
                    TextButton(onClick = onClearAll) { Text("Clear", color = SecondaryText, fontSize = 12.sp) }
                }
            }

            if (!isListenerEnabled) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = WarmGold.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Enable Notification Access to capture incoming Gmail & WhatsApp alerts.",
                            color = WarmGold,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onOpenListenerSettings,
                            colors = ButtonDefaults.buttonColors(containerColor = WarmGold, contentColor = DeepSlateBg),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Enable", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (items.isEmpty()) {
                Text(
                    "No captured messages yet.",
                    color = SecondaryText,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 18.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(items, key = { it.id }) { item ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = CardSurface,
                            border = BorderStroke(1.dp, if (item.isUrgent) WarmGold.copy(alpha = 0.65f) else SubtleBorder),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (item.source == "WhatsApp") Color(0xFF10B981) else Color(0xFF2563EB))
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    ) {
                                        Text(item.source, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    if (item.isUrgent) {
                                        Icon(Icons.Rounded.PriorityHigh, "Urgent", tint = WarmGold, modifier = Modifier.size(14.dp))
                                    }
                                    Text(
                                        item.sender,
                                        color = PrimaryText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(item.timestamp, color = SecondaryText, fontSize = 11.sp)
                                }
                                Text(item.preview, color = SecondaryText, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                if (!item.summary.isNullOrBlank()) {
                                    Text(item.summary, color = SoftTeal, fontSize = 12.sp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { onSummarizeItem(item) },
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, SubtleBorder),
                                        modifier = Modifier.height(34.dp),
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, null, tint = SoftTeal, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Summary", fontSize = 11.sp, color = PrimaryText)
                                    }
                                    OutlinedButton(
                                        onClick = { onCreateTaskFromItem(item) },
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, SubtleBorder),
                                        modifier = Modifier.height(34.dp),
                                    ) {
                                        Icon(Icons.Rounded.Add, null, tint = WarmGold, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Task", fontSize = 11.sp, color = PrimaryText)
                                    }
                                    OutlinedButton(
                                        onClick = { onDraftReplyFromItem(item) },
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, SubtleBorder),
                                        modifier = Modifier.height(34.dp),
                                    ) {
                                        Icon(Icons.Rounded.Reply, null, tint = SoftTeal, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Reply", fontSize = 11.sp, color = PrimaryText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (!draftPreview.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = onDismissDraft,
            containerColor = CardSurface,
            title = { Text("Draft Reply (Approval Required)", color = PrimaryText, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = { Text(draftPreview, color = PrimaryText, fontSize = 13.sp) },
            dismissButton = {
                TextButton(onClick = {
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("Har Pal Reply Draft", draftPreview))
                    Toast.makeText(context, "Draft copied", Toast.LENGTH_SHORT).show()
                }) {
                    Icon(Icons.Rounded.ContentCopy, null, tint = SoftTeal, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy", color = SoftTeal)
                }
            },
            confirmButton = {
                Button(
                    onClick = onDismissDraft,
                    colors = ButtonDefaults.buttonColors(containerColor = WarmGold, contentColor = DeepSlateBg),
                ) {
                    Text("Close")
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BriefingSheet(
    briefingText: String?,
    isLoading: Boolean,
    onGenerateMorning: () -> Unit,
    onGenerateEvening: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = DeepSlateBg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = WarmGold, modifier = Modifier.size(20.dp))
                Text("Daily Briefing", color = PrimaryText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onGenerateMorning,
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = CardSurfaceElevated, contentColor = WarmGold),
                    border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Morning", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onGenerateEvening,
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = CardSurfaceElevated, contentColor = SoftTeal),
                    border = BorderStroke(1.dp, SoftTeal.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Evening", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 90.dp),
                shape = RoundedCornerShape(16.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, SubtleBorder),
            ) {
                Box(modifier = Modifier.padding(16.dp), contentAlignment = Alignment.CenterStart) {
                    when {
                        isLoading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = SoftTeal)
                            Text("Preparing briefing…", color = SecondaryText, fontSize = 13.sp)
                        }
                        !briefingText.isNullOrBlank() -> Text(briefingText, color = PrimaryText, fontSize = 14.sp, lineHeight = 20.sp)
                        else -> Text("Choose Morning or Evening briefing to summarize tasks, messages, and reminders.", color = SecondaryText, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionLogSheet(
    logs: List<ActionLogEntry>,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = DeepSlateBg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.History, null, tint = SoftTeal, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Action Log", color = PrimaryText, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (logs.isNotEmpty()) {
                    TextButton(onClick = onClear) { Text("Clear", color = SecondaryText, fontSize = 12.sp) }
                }
            }

            if (logs.isEmpty()) {
                Text("No actions logged yet.", color = SecondaryText, fontSize = 13.sp, modifier = Modifier.padding(vertical = 18.dp))
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(logs, key = { it.id }) { entry ->
                        val statusColor = when (entry.status) {
                            "success" -> SoftTeal
                            "fallback" -> WarmGold
                            else -> CallRed
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = CardSurface,
                            border = BorderStroke(1.dp, SubtleBorder.copy(alpha = 0.7f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (entry.status == "success") Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = entry.status,
                                    tint = statusColor,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.detail, color = PrimaryText, fontSize = 13.sp)
                                    Text("${entry.action} • ${entry.timestamp}", color = SecondaryText, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
