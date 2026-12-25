package com.jainaadi098.harpal.ui.call

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jainaadi098.harpal.R
import com.jainaadi098.harpal.data.model.AudioOutputRoute
import com.jainaadi098.harpal.data.model.CallPhase
import com.jainaadi098.harpal.data.model.LiveCallState
import com.jainaadi098.harpal.data.model.TranscriptEntry
import com.jainaadi098.harpal.ui.theme.CallGreen
import com.jainaadi098.harpal.ui.theme.CallRed
import com.jainaadi098.harpal.ui.theme.CardSurface
import com.jainaadi098.harpal.ui.theme.CardSurfaceElevated
import com.jainaadi098.harpal.ui.theme.DeepSlateBg
import com.jainaadi098.harpal.ui.theme.MidnightBg
import com.jainaadi098.harpal.ui.theme.PrimaryText
import com.jainaadi098.harpal.ui.theme.SecondaryText
import com.jainaadi098.harpal.ui.theme.SoftTeal
import com.jainaadi098.harpal.ui.theme.SubtleBorder
import com.jainaadi098.harpal.ui.theme.WarmGold

@Composable
fun LiveCallScreen(
    callState: LiveCallState,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onToggleMute: () -> Unit,
    onSelectAudioRoute: (AudioOutputRoute) -> Unit,
    onMarkDone: () -> Unit,
    onEndCall: () -> Unit,
    onCopyTranscript: () -> Unit,
    onSaveTranscript: () -> Unit,
    onDismissEnded: () -> Unit,
) {
    val bgBrush = Brush.verticalGradient(
        colors = listOf(MidnightBg, DeepSlateBg, MidnightBg)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        when (callState.phase) {
            CallPhase.INCOMING -> IncomingCallContent(
                callerName = callState.assistantName,
                taskTitle = callState.taskTitle,
                onAnswer = onAnswer,
                onDecline = onDecline,
            )

            CallPhase.ENDED -> CallEndedContent(
                callState = callState,
                onCopyTranscript = onCopyTranscript,
                onSaveTranscript = onSaveTranscript,
                onDone = onDismissEnded,
            )

            else -> ActiveCallContent(
                callState = callState,
                onToggleMute = onToggleMute,
                onSelectAudioRoute = onSelectAudioRoute,
                onMarkDone = onMarkDone,
                onEndCall = onEndCall,
            )
        }
    }
}

@Composable
private fun IncomingCallContent(
    callerName: String,
    taskTitle: String?,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
) {
    val pulseTransition = rememberInfiniteTransition(label = "incomingPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseScale",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = callerName,
                color = PrimaryText,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Incoming Call",
                color = SoftTeal,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
            if (!taskTitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = WarmGold.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = taskTitle,
                        color = WarmGold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(260.dp)) {
            Box(
                modifier = Modifier
                    .size(210.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(WarmGold.copy(alpha = 0.25f), SoftTeal.copy(alpha = 0.08f), Color.Transparent)
                        )
                    ),
            )
            Image(
                painter = painterResource(id = R.drawable.har_pal_logo),
                contentDescription = callerName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(168.dp)
                    .clip(CircleShape),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CallRoundButton(
                icon = Icons.Rounded.CallEnd,
                label = "Decline",
                containerColor = CallRed,
                iconTint = Color.White,
                sizeDp = 72,
                onClick = onDecline,
            )
            CallRoundButton(
                icon = Icons.Rounded.Call,
                label = "Answer",
                containerColor = CallGreen,
                iconTint = Color.White,
                sizeDp = 72,
                onClick = onAnswer,
            )
        }
    }
}

@Composable
private fun ActiveCallContent(
    callState: LiveCallState,
    onToggleMute: () -> Unit,
    onSelectAudioRoute: (AudioOutputRoute) -> Unit,
    onMarkDone: () -> Unit,
    onEndCall: () -> Unit,
) {
    val activeAmplitude = maxOf(callState.userAmplitude, callState.assistantAmplitude)
    val isSpeaking = callState.isUserSpeaking || callState.isAssistantSpeaking
    val listState = rememberLazyListState()
    var showRouteMenu by remember { mutableStateOf(false) }

    LaunchedEffect(callState.transcript.size, callState.transcript.lastOrNull()?.text) {
        if (callState.transcript.isNotEmpty()) {
            listState.animateScrollToItem(callState.transcript.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 28.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top Header: Dynamic Saved Assistant Name + Timer + Status
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            Text(
                text = callState.assistantName,
                color = PrimaryText,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = formatCallDuration(callState.durationSeconds),
                color = SecondaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = callState.lastActionMessage ?: callState.statusLabel,
                color = if (callState.isAssistantSpeaking || callState.lastActionMessage != null) SoftTeal else SecondaryText,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Center: Gemini Live-Style Reactive Waveform
        ReactiveWaveform(
            amplitude = activeAmplitude,
            isSpeaking = isSpeaking,
            modifier = Modifier.height(230.dp),
        )

        // Real-Time Scrolling Call Transcript
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .heightIn(min = 96.dp, max = 164.dp),
            shape = RoundedCornerShape(16.dp),
            color = CardSurface.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, SubtleBorder.copy(alpha = 0.6f)),
        ) {
            if (callState.transcript.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Live transcript will appear here…",
                        color = SecondaryText.copy(alpha = 0.75f),
                        fontSize = 13.sp,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(callState.transcript, key = { it.id }) { entry ->
                        TranscriptRow(entry = entry)
                    }
                }
            }
        }

        // Bottom Controls: Mute | Audio Route (Bluetooth / Speaker / Earpiece) | Mark Done | End Call
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CallRoundButton(
                icon = if (callState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                label = "Mute",
                containerColor = if (callState.isMuted) WarmGold.copy(alpha = 0.25f) else CardSurfaceElevated,
                iconTint = if (callState.isMuted) WarmGold else PrimaryText,
                sizeDp = 60,
                onClick = onToggleMute,
            )

            Box {
                val routeIcon = when (callState.audioRoute) {
                    AudioOutputRoute.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                    AudioOutputRoute.SPEAKER -> Icons.Rounded.VolumeUp
                    AudioOutputRoute.EARPIECE -> Icons.Rounded.PhoneInTalk
                }
                val isHighlighted = callState.audioRoute != AudioOutputRoute.EARPIECE
                CallRoundButton(
                    icon = routeIcon,
                    label = callState.audioRoute.label,
                    containerColor = if (isHighlighted) SoftTeal.copy(alpha = 0.22f) else CardSurfaceElevated,
                    iconTint = if (isHighlighted) SoftTeal else PrimaryText,
                    sizeDp = 60,
                    onClick = { showRouteMenu = true },
                )

                DropdownMenu(
                    expanded = showRouteMenu,
                    onDismissRequest = { showRouteMenu = false },
                    modifier = Modifier.background(CardSurfaceElevated),
                ) {
                    callState.availableRoutes.forEach { route ->
                        val selected = route == callState.audioRoute
                        val itemIcon = when (route) {
                            AudioOutputRoute.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                            AudioOutputRoute.SPEAKER -> Icons.Rounded.VolumeUp
                            AudioOutputRoute.EARPIECE -> Icons.Rounded.PhoneInTalk
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = route.label,
                                    color = if (selected) SoftTeal else PrimaryText,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = itemIcon,
                                    contentDescription = null,
                                    tint = if (selected) SoftTeal else SecondaryText,
                                )
                            },
                            trailingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = SoftTeal,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else null,
                            onClick = {
                                showRouteMenu = false
                                onSelectAudioRoute(route)
                            },
                        )
                    }
                }
            }

            CallRoundButton(
                icon = Icons.Rounded.Check,
                label = "Mark Done",
                containerColor = Color(0xFF1F4D3F),
                iconTint = SoftTeal,
                sizeDp = 60,
                onClick = onMarkDone,
            )

            CallRoundButton(
                icon = Icons.Rounded.CallEnd,
                label = "End Call",
                containerColor = CallRed,
                iconTint = Color.White,
                sizeDp = 60,
                onClick = onEndCall,
            )
        }
    }
}

@Composable
private fun CallEndedContent(
    callState: LiveCallState,
    onCopyTranscript: () -> Unit,
    onSaveTranscript: () -> Unit,
    onDone: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Call Ended",
            color = PrimaryText,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
        )

        if (!callState.postCallSummary.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.5f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Summary",
                        color = WarmGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = callState.postCallSummary,
                        color = PrimaryText,
                        fontSize = 14.sp,
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(16.dp),
            color = CardSurface,
            border = BorderStroke(1.dp, SubtleBorder),
        ) {
            if (callState.transcript.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No transcript captured", color = SecondaryText, fontSize = 14.sp)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(callState.transcript, key = { it.id }) { entry ->
                        TranscriptRow(entry = entry)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onCopyTranscript,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SubtleBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = CardSurfaceElevated,
                    contentColor = PrimaryText,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onSaveTranscript,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SoftTeal),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = CardSurfaceElevated,
                    contentColor = SoftTeal,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Button(
            onClick = onDone,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = WarmGold,
                contentColor = DeepSlateBg,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
        ) {
            Text("Done", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TranscriptRow(entry: TranscriptEntry) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = entry.speaker,
                color = if (entry.isUser) WarmGold else SoftTeal,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = entry.timestamp,
                color = SecondaryText.copy(alpha = 0.7f),
                fontSize = 11.sp,
            )
        }
        Text(
            text = entry.text,
            color = PrimaryText.copy(alpha = 0.92f),
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
    }
}

@Composable
private fun CallRoundButton(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    iconTint: Color,
    sizeDp: Int,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(containerColor)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size((sizeDp * 0.44f).dp),
            )
        }
        Text(
            text = label,
            color = SecondaryText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

private fun formatCallDuration(seconds: Long): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return String.format("%02d:%02d", mins, secs)
}
