package com.jainaadi098.harpal.ui.call

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jainaadi098.harpal.R
import com.jainaadi098.harpal.data.model.CallPhase
import com.jainaadi098.harpal.data.model.LiveCallState
import com.jainaadi098.harpal.ui.theme.CallGreen
import com.jainaadi098.harpal.ui.theme.CallRed
import com.jainaadi098.harpal.ui.theme.CardSurfaceElevated
import com.jainaadi098.harpal.ui.theme.DeepSlateBg
import com.jainaadi098.harpal.ui.theme.MidnightBg
import com.jainaadi098.harpal.ui.theme.PrimaryText
import com.jainaadi098.harpal.ui.theme.SecondaryText
import com.jainaadi098.harpal.ui.theme.SoftTeal
import com.jainaadi098.harpal.ui.theme.WarmGold

@Composable
fun LiveCallScreen(
    callState: LiveCallState,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onMarkDone: () -> Unit,
    onEndCall: () -> Unit,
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
        if (callState.phase == CallPhase.INCOMING) {
            IncomingCallContent(
                callerName = callState.assistantName,
                taskTitle = callState.taskTitle,
                onAnswer = onAnswer,
                onDecline = onDecline,
            )
        } else {
            ActiveCallContent(
                callState = callState,
                onToggleMute = onToggleMute,
                onToggleSpeaker = onToggleSpeaker,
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

        // Pulsing circular neon infinity clock avatar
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
    onToggleSpeaker: () -> Unit,
    onMarkDone: () -> Unit,
    onEndCall: () -> Unit,
) {
    val activeAmplitude = maxOf(callState.userAmplitude, callState.assistantAmplitude)
    val isSpeaking = callState.isUserSpeaking || callState.isAssistantSpeaking

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 36.dp, bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top Header: Dynamic Saved Assistant Name + Timer + Status
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            Text(
                text = callState.assistantName,
                color = PrimaryText,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = formatCallDuration(callState.durationSeconds),
                color = SecondaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = callState.statusLabel,
                color = if (callState.isAssistantSpeaking) SoftTeal else SecondaryText,
                fontSize = 14.sp,
            )
        }

        // Center: Gemini Live-Style Reactive Waveform + Minimal Live Caption
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            ReactiveWaveform(
                amplitude = activeAmplitude,
                isSpeaking = isSpeaking,
            )

            Spacer(modifier = Modifier.height(14.dp))

            val caption = callState.lastActionMessage ?: callState.liveCaption
            AnimatedContent(
                targetState = caption,
                label = "minimalCaption",
            ) { text ->
                if (text.isNotBlank()) {
                    Text(
                        text = text,
                        color = if (callState.lastActionMessage != null) SoftTeal else SecondaryText.copy(alpha = 0.88f),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 32.dp),
                    )
                } else {
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }

        // Bottom Controls: Mute | Speaker | Mark Done | End Call (exact mockup layout)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CallRoundButton(
                icon = if (callState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                label = "Mute",
                containerColor = if (callState.isMuted) WarmGold.copy(alpha = 0.25f) else CardSurfaceElevated,
                iconTint = if (callState.isMuted) WarmGold else PrimaryText,
                sizeDp = 62,
                onClick = onToggleMute,
            )
            CallRoundButton(
                icon = if (callState.isSpeakerOn) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                label = "Speaker",
                containerColor = if (callState.isSpeakerOn) SoftTeal.copy(alpha = 0.22f) else CardSurfaceElevated,
                iconTint = if (callState.isSpeakerOn) SoftTeal else PrimaryText,
                sizeDp = 62,
                onClick = onToggleSpeaker,
            )
            CallRoundButton(
                icon = Icons.Rounded.Check,
                label = "Mark Done",
                containerColor = Color(0xFF1F4D3F),
                iconTint = SoftTeal,
                sizeDp = 62,
                onClick = onMarkDone,
            )
            CallRoundButton(
                icon = Icons.Rounded.CallEnd,
                label = "End Call",
                containerColor = CallRed,
                iconTint = Color.White,
                sizeDp = 62,
                onClick = onEndCall,
            )
        }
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
        verticalArrangement = Arrangement.spacedBy(8.dp),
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
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

private fun formatCallDuration(seconds: Long): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return String.format("%02d:%02d", mins, secs)
}
