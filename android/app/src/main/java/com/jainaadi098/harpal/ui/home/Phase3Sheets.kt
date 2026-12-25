package com.jainaadi098.harpal.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jainaadi098.harpal.data.local.AutomationRoutine
import com.jainaadi098.harpal.data.local.FinanceEntry
import com.jainaadi098.harpal.data.local.HealthReminder
import com.jainaadi098.harpal.data.local.TimetableEntry
import com.jainaadi098.harpal.data.model.DocumentDeadlineItem
import com.jainaadi098.harpal.data.model.DocumentSummarizeResponse
import com.jainaadi098.harpal.ui.theme.CardSurface
import com.jainaadi098.harpal.ui.theme.CardSurfaceElevated
import com.jainaadi098.harpal.ui.theme.DeepSlateBg
import com.jainaadi098.harpal.ui.theme.PrimaryText
import com.jainaadi098.harpal.ui.theme.SecondaryText
import com.jainaadi098.harpal.ui.theme.SoftTeal
import com.jainaadi098.harpal.ui.theme.SubtleBorder
import com.jainaadi098.harpal.ui.theme.WarmGold
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutinesAndTimetableSheet(
    routines: List<AutomationRoutine>,
    timetable: List<TimetableEntry>,
    onAddRoutine: (AutomationRoutine) -> Unit,
    onToggleRoutine: (String) -> Unit,
    onDeleteRoutine: (String) -> Unit,
    onAddTimetable: (subject: String, day: String, start: String, end: String, kind: String, room: String) -> Unit,
    onDeleteTimetable: (String) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onDismiss: () -> Unit,
) {
    var tab by remember { mutableStateOf("routines") }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = DeepSlateBg) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (tab == "routines") WarmGold.copy(alpha = 0.2f) else CardSurface,
                    border = BorderStroke(1.dp, if (tab == "routines") WarmGold else SubtleBorder),
                    modifier = Modifier.weight(1f).clickable { tab = "routines" },
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.AutoMode, null, tint = WarmGold, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Routines", color = PrimaryText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (tab == "timetable") SoftTeal.copy(alpha = 0.2f) else CardSurface,
                    border = BorderStroke(1.dp, if (tab == "timetable") SoftTeal else SubtleBorder),
                    modifier = Modifier.weight(1f).clickable { tab = "timetable" },
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.School, null, tint = SoftTeal, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Timetable", color = PrimaryText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (tab == "routines") {
                var title by remember { mutableStateOf("") }
                var time by remember { mutableStateOf("09:00") }
                var selectedAction by remember { mutableStateOf("silent") }
                var triggerType by remember { mutableStateOf("time") }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("e.g., College Silent Mode", color = SecondaryText, fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = p3FieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = time,
                        onValueChange = { time = it },
                        placeholder = { Text("HH:mm", color = SecondaryText, fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = p3FieldColors(),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                if (triggerType == "location") onRequestLocationPermission()
                                onAddRoutine(
                                    AutomationRoutine(
                                        id = UUID.randomUUID().toString(),
                                        title = title.trim(),
                                        triggerType = triggerType,
                                        timeHHmm = time.trim().ifEmpty { "09:00" },
                                        action = selectedAction,
                                    )
                                )
                                title = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WarmGold, contentColor = DeepSlateBg),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(52.dp),
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                        Text("Add", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("silent" to "Silent", "ring" to "Ring", "dnd_on" to "DND", "battery_alert" to "Battery").forEach { (key, label) ->
                        val active = selectedAction == key
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) SoftTeal.copy(alpha = 0.2f) else CardSurface,
                            border = BorderStroke(1.dp, if (active) SoftTeal else SubtleBorder),
                            modifier = Modifier.weight(1f).clickable { selectedAction = key },
                        ) {
                            Text(label, color = if (active) SoftTeal else SecondaryText, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 6.dp))
                        }
                    }
                }
                LazyColumn(modifier = Modifier.heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(routines, key = { it.id }) { r ->
                        Surface(shape = RoundedCornerShape(12.dp), color = CardSurface, border = BorderStroke(1.dp, SubtleBorder), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(r.title, color = PrimaryText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text("${r.timeHHmm} • ${r.action} • ${r.lastRunStatus}", color = SecondaryText, fontSize = 11.sp)
                                }
                                Switch(
                                    checked = r.isEnabled,
                                    onCheckedChange = { onToggleRoutine(r.id) },
                                    colors = SwitchDefaults.colors(checkedTrackColor = SoftTeal, checkedThumbColor = Color.White),
                                )
                                IconButton(onClick = { onDeleteRoutine(r.id) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, "Delete", tint = SecondaryText, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            } else {
                var subject by remember { mutableStateOf("") }
                var day by remember { mutableStateOf("Mon") }
                var kind by remember { mutableStateOf("Class") }
                var slot by remember { mutableStateOf("09:00") }

                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    placeholder = { Text("Subject / Assignment", color = SecondaryText, fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = p3FieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Class", "Assignment", "Practical", "Viva", "Exam").forEach { k ->
                        val active = kind == k
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) WarmGold.copy(alpha = 0.2f) else CardSurface,
                            border = BorderStroke(1.dp, if (active) WarmGold else SubtleBorder),
                            modifier = Modifier.weight(1f).clickable { kind = k },
                        ) {
                            Text(k.take(5), color = if (active) WarmGold else SecondaryText, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 6.dp))
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = day, onValueChange = { day = it }, placeholder = { Text("Day", fontSize = 12.sp) }, singleLine = true, shape = RoundedCornerShape(10.dp), colors = p3FieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = slot, onValueChange = { slot = it }, placeholder = { Text("HH:mm", fontSize = 12.sp) }, singleLine = true, shape = RoundedCornerShape(10.dp), colors = p3FieldColors(), modifier = Modifier.weight(1f))
                    Button(
                        onClick = {
                            if (subject.isNotBlank()) {
                                onAddTimetable(subject, day.ifBlank { "Mon" }, slot.ifBlank { "09:00" }, "", kind, "")
                                subject = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SoftTeal, contentColor = DeepSlateBg),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(52.dp),
                    ) {
                        Text("Add", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                LazyColumn(modifier = Modifier.heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(timetable, key = { it.id }) { e ->
                        Surface(shape = RoundedCornerShape(12.dp), color = CardSurface, border = BorderStroke(1.dp, SubtleBorder), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${e.subject} (${e.kind})", color = PrimaryText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text("${e.dayOfWeek} • ${e.startHHmm}", color = SecondaryText, fontSize = 11.sp)
                                }
                                IconButton(onClick = { onDeleteTimetable(e.id) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, "Delete", tint = SecondaryText, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentsSheet(
    result: DocumentSummarizeResponse?,
    isLoading: Boolean,
    onPickDocument: () -> Unit,
    onAddDeadlineTasks: (List<DocumentDeadlineItem>) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = DeepSlateBg) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Description, null, tint = SoftTeal, modifier = Modifier.size(20.dp))
                Text("Document & PDF Summary", color = PrimaryText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onPickDocument,
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = CardSurfaceElevated, contentColor = WarmGold),
                border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Rounded.UploadFile, null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Pick PDF, Image, or Text File", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }

            when {
                isLoading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = SoftTeal)
                    Text("Analyzing document with your Gemini key…", color = SecondaryText, fontSize = 13.sp)
                }
                result != null -> {
                    Surface(shape = RoundedCornerShape(14.dp), color = CardSurface, border = BorderStroke(1.dp, SubtleBorder), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(result.filename, color = WarmGold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(result.summary, color = PrimaryText, fontSize = 13.sp, lineHeight = 19.sp)
                            if (result.keyPoints.isNotEmpty()) {
                                result.keyPoints.forEach { pt ->
                                    Text("• $pt", color = SecondaryText, fontSize = 12.sp)
                                }
                            }
                            if (result.extractedDeadlines.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                OutlinedButton(
                                    onClick = { onAddDeadlineTasks(result.extractedDeadlines) },
                                    border = BorderStroke(1.dp, SoftTeal),
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Text("Add ${result.extractedDeadlines.size} Deadline(s) to Tasks", color = SoftTeal, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
                else -> Text(
                    "Or share any PDF, image, or text straight into Har Pal from Android Share Sheet.",
                    color = SecondaryText,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceSheet(
    entries: List<FinanceEntry>,
    monthlyBudget: Double,
    onAddEntry: (title: String, amount: Double, type: String, category: String, dueDate: String) -> Unit,
    onTogglePaid: (String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onUpdateBudget: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("expense") }

    val totalSpent = entries.filter { it.type == "expense" || (it.type == "bill" && it.isPaid) }.sumOf { it.amount }
    val progress = if (monthlyBudget > 0) (totalSpent / monthlyBudget).toFloat().coerceIn(0f, 1f) else 0f

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = DeepSlateBg) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AccountBalanceWallet, null, tint = WarmGold, modifier = Modifier.size(20.dp))
                Text("Finance Tracker (Read-Only)", color = PrimaryText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }

            Surface(shape = RoundedCornerShape(14.dp), color = CardSurface, border = BorderStroke(1.dp, SubtleBorder), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        String.format(Locale.US, "Spent: ₹%.0f / ₹%.0f", totalSpent, monthlyBudget),
                        color = PrimaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    LinearProgressIndicator(
                        progress = { progress },
                        color = if (progress > 0.85f) Color(0xFFEF4444) else SoftTeal,
                        trackColor = CardSurfaceElevated,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("expense" to "Expense", "income" to "Income", "bill" to "Bill").forEach { (k, label) ->
                    val active = type == k
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) WarmGold.copy(alpha = 0.2f) else CardSurface,
                        border = BorderStroke(1.dp, if (active) WarmGold else SubtleBorder),
                        modifier = Modifier.weight(1f).clickable { type = k },
                    ) {
                        Text(label, color = if (active) WarmGold else SecondaryText, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 7.dp))
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, placeholder = { Text("Label", fontSize = 12.sp) }, singleLine = true, shape = RoundedCornerShape(10.dp), colors = p3FieldColors(), modifier = Modifier.weight(1.4f))
                OutlinedTextField(value = amount, onValueChange = { amount = it }, placeholder = { Text("₹", fontSize = 12.sp) }, singleLine = true, shape = RoundedCornerShape(10.dp), colors = p3FieldColors(), modifier = Modifier.weight(0.8f))
                Button(
                    onClick = {
                        val amt = amount.toDoubleOrNull() ?: 0.0
                        if (title.isNotBlank() && amt > 0.0) {
                            onAddEntry(title, amt, type, type.replaceFirstChar { it.uppercase() }, "")
                            title = ""
                            amount = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmGold, contentColor = DeepSlateBg),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(52.dp),
                ) {
                    Text("Add", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            LazyColumn(modifier = Modifier.heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(entries, key = { it.id }) { e ->
                    Surface(shape = RoundedCornerShape(12.dp), color = CardSurface, border = BorderStroke(1.dp, SubtleBorder), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(e.title, color = PrimaryText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("${e.type} • ₹${e.amount.toInt()}" + if (e.type == "bill") (if (e.isPaid) " • Paid" else " • Unpaid") else "", color = SecondaryText, fontSize = 11.sp)
                            }
                            if (e.type == "bill") {
                                OutlinedButton(onClick = { onTogglePaid(e.id) }, shape = RoundedCornerShape(8.dp), modifier = Modifier.height(30.dp)) {
                                    Text(if (e.isPaid) "Paid" else "Mark Paid", fontSize = 10.sp, color = SoftTeal)
                                }
                            }
                            IconButton(onClick = { onDeleteEntry(e.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, "Delete", tint = SecondaryText, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthRemindersSheet(
    reminders: List<HealthReminder>,
    onAdd: (kind: String, label: String, timeHHmm: String) -> Unit,
    onToggle: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var kind by remember { mutableStateOf("Water") }
    var time by remember { mutableStateOf("08:00") }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = DeepSlateBg) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.FavoriteBorder, null, tint = SoftTeal, modifier = Modifier.size(20.dp))
                Text("Health & Habits", color = PrimaryText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Water", "Sleep", "Exercise", "Medicine", "Meal", "Break").forEach { k ->
                    val active = kind == k
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) SoftTeal.copy(alpha = 0.2f) else CardSurface,
                        border = BorderStroke(1.dp, if (active) SoftTeal else SubtleBorder),
                        modifier = Modifier.weight(1f).clickable { kind = k },
                    ) {
                        Text(k.take(5), color = if (active) SoftTeal else SecondaryText, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 6.dp))
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = time, onValueChange = { time = it }, placeholder = { Text("HH:mm", fontSize = 12.sp) }, singleLine = true, shape = RoundedCornerShape(10.dp), colors = p3FieldColors(), modifier = Modifier.weight(1f))
                Button(
                    onClick = { onAdd(kind, "$kind Reminder", time.trim().ifEmpty { "08:00" }) },
                    colors = ButtonDefaults.buttonColors(containerColor = SoftTeal, contentColor = DeepSlateBg),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(52.dp),
                ) {
                    Text("Add", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            LazyColumn(modifier = Modifier.heightIn(max = 240.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(reminders, key = { it.id }) { rem ->
                    Surface(shape = RoundedCornerShape(12.dp), color = CardSurface, border = BorderStroke(1.dp, SubtleBorder), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rem.label, color = PrimaryText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("${rem.kind} • ${rem.timeHHmm}", color = SecondaryText, fontSize = 11.sp)
                            }
                            Switch(checked = rem.isEnabled, onCheckedChange = { onToggle(rem.id) }, colors = SwitchDefaults.colors(checkedTrackColor = SoftTeal, checkedThumbColor = Color.White))
                            IconButton(onClick = { onDelete(rem.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, "Delete", tint = SecondaryText, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun p3FieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = WarmGold,
    unfocusedBorderColor = SubtleBorder,
    focusedContainerColor = CardSurfaceElevated,
    unfocusedContainerColor = CardSurfaceElevated,
    focusedTextColor = PrimaryText,
    unfocusedTextColor = PrimaryText,
)
