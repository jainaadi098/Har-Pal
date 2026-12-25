package com.jainaadi098.harpal.ui.call

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.jainaadi098.harpal.ui.theme.ElectricCyan
import com.jainaadi098.harpal.ui.theme.SoftTeal
import com.jainaadi098.harpal.ui.theme.WarmGold
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Gemini Live-style reactive glowing audio orb & equalizer waveform.
 * Transitions seamlessly from warm gold on the left to soft teal/cyan on the right,
 * matching the Har Pal mockup aesthetic.
 */
@Composable
fun ReactiveWaveform(
    amplitude: Float,
    isSpeaking: Boolean,
    modifier: Modifier = Modifier,
) {
    val smoothedAmp by animateFloatAsState(
        targetValue = amplitude.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120),
        label = "smoothedAmp",
    )

    val transition = rememberInfiniteTransition(label = "waveTransition")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(290.dp),
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseRadius = minOf(size.width, size.height) * 0.30f
        val activeEnergy = if (isSpeaking) maxOf(smoothedAmp, 0.32f) else maxOf(smoothedAmp, 0.14f)

        val horizontalGradient = Brush.horizontalGradient(
            colors = listOf(WarmGold, WarmGold.copy(alpha = 0.9f), SoftTeal, ElectricCyan),
            startX = 0f,
            endX = size.width,
        )

        // Subtle ambient halo behind the orb
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(WarmGold.copy(alpha = 0.18f * (0.6f + activeEnergy)), Color.Transparent),
                center = Offset(cx - baseRadius * 0.45f, cy),
                radius = baseRadius * 2.1f,
            ),
            center = Offset(cx - baseRadius * 0.45f, cy),
            radius = baseRadius * 2.1f,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ElectricCyan.copy(alpha = 0.18f * (0.6f + activeEnergy)), Color.Transparent),
                center = Offset(cx + baseRadius * 0.45f, cy),
                radius = baseRadius * 2.1f,
            ),
            center = Offset(cx + baseRadius * 0.45f, cy),
            radius = baseRadius * 2.1f,
        )

        // Horizontal glowing silk wave wings extending to screen edges
        val wingCount = 3
        for (w in 0 until wingCount) {
            val wingPath = Path()
            val freq = 2.6f + w * 0.7f
            val wingAmp = (10f + 26f * activeEnergy) * (1f - w * 0.22f)
            val steps = 80
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val x = t * size.width
                val distFromCenter = abs(x - cx) / (size.width / 2f)
                val envelope = (1f - distFromCenter.pow(1.4f)).coerceAtLeast(0.06f)
                val y = cy + sin(t * freq * 2f * PI.toFloat() + phase * (1f + w * 0.35f)) * wingAmp * envelope
                if (i == 0) wingPath.moveTo(x, y) else wingPath.lineTo(x, y)
            }
            drawPath(
                path = wingPath,
                brush = horizontalGradient,
                alpha = 0.28f - w * 0.06f,
                style = Stroke(width = 2.4f - w * 0.5f, cap = StrokeCap.Round),
            )
        }

        // Layered harmonic circular aura rings
        val ringLayers = 5
        val points = 120
        for (layer in 0 until ringLayers) {
            val path = Path()
            val layerFactor = 1f + layer * 0.06f
            val rBase = baseRadius * layerFactor
            val harm1 = 3f + (layer % 3)
            val harm2 = 5f
            val direction = if (layer % 2 == 0) 1f else -1f
            val rippleScale = (8f + 22f * activeEnergy) * (1f - layer * 0.12f)

            for (i in 0..points) {
                val angle = (i.toFloat() / points) * 2f * PI.toFloat()
                val mod1 = sin(angle * harm1 + phase * direction * 1.4f)
                val mod2 = cos(angle * harm2 - phase * 1.9f) * 0.45f
                val r = rBase + (mod1 + mod2) * rippleScale
                val px = cx + cos(angle) * r
                val py = cy + sin(angle) * r
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()

            drawPath(
                path = path,
                brush = horizontalGradient,
                alpha = (0.78f - layer * 0.12f).coerceAtLeast(0.18f),
                style = Stroke(width = if (layer == 0) 3.4f else 1.8f),
            )
        }

        // Center vertical equalizer waveform bars (gold -> teal -> cyan)
        val barCount = 19
        val barSpacing = 11.dp.toPx() * 0.85f
        val barWidth = 4.2.dp.toPx()
        val totalBarWidth = (barCount - 1) * barSpacing
        val startX = cx - totalBarWidth / 2f

        for (i in 0 until barCount) {
            val frac = i.toFloat() / (barCount - 1)
            val centerBell = sin(frac * PI.toFloat()).pow(1.25f)
            val wavePulse = (sin(phase * 2.4f + i * 0.65f) * 0.5f + 0.5f)
            val dynamicHeight = (10.dp.toPx() + (58.dp.toPx() * centerBell) * (0.28f + 0.85f * activeEnergy) * (0.45f + 0.55f * wavePulse))
            val bx = startX + i * barSpacing - barWidth / 2f
            val by = cy - dynamicHeight / 2f
            val barColor = if (frac < 0.5f) {
                lerp(WarmGold, SoftTeal, frac * 2f)
            } else {
                lerp(SoftTeal, ElectricCyan, (frac - 0.5f) * 2f)
            }

            drawRoundRect(
                color = barColor,
                topLeft = Offset(bx, by),
                size = Size(barWidth, dynamicHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}
