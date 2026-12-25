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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jainaadi098.harpal.data.model.TaskItem
import com.jainaadi098.harpal.ui.components.BottomNavTab
import com.jainaadi098.harpal.ui.components.HarPalBottomBar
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
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    tasks: List<TaskItem>,
    isOnline: Boolean,
    onToggleTaskDone: (String) -> Unit,
    onCallClick: () -> Unit,
    onNavigateSettings: () -> Unit,
) {
    var showAllTasks by remember { mutableStateOf(false) }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MidnightBg, DeepSlateBg)))
            .statusBarsPadding(),
    ) {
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
            // Next Deadline Highlight Card (gold-to-teal gradient border matching mockup)
            if (nextDeadline != null) {
                item(key = "next_deadline") {
                    NextDeadlineCard(task = nextDeadline)
                }
            }

            // Section Header: Your Tasks + See All ->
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

            items(listTasks, key = { it.id }) { task ->
                TaskRowCard(
                    task = task,
                    onToggleDone = { onToggleTaskDone(task.id) },
                )
            }

            item { Spacer(modifier = Modifier.height(6.dp)) }
        }

        // Main Call button — strictly labeled "Call" with phone icon
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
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
                .padding(horizontal = 14.dp, vertical = 14.dp),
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

            Spacer(modifier = Modifier.width(10.dp))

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
        }
    }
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
