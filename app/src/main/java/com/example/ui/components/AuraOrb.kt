package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AuraPrimary
import com.example.ui.theme.AuraTertiary
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.PurpleGlow
import kotlin.math.sin

@Composable
fun AuraOrb(
    modifier: Modifier = Modifier,
    size: Dp = 100.dp,
    isListening: Boolean = false,
    isSpeaking: Boolean = false,
    isLoading: Boolean = false,
    isWakeWordStandby: Boolean = false,
    isGfMode: Boolean = false,
    rmsLevel: Float = 0f,
    onClick: () -> Unit = {}
) {
    val infiniteTransition = rememberInfiniteTransition(label = "AuraOrbAnim")

    val smoothRms by animateFloatAsState(
        targetValue = if (isListening) rmsLevel.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(stiffness = 380f, dampingRatio = 0.65f),
        label = "smoothRms"
    )

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = if (isListening) 0.90f else 0.96f,
        targetValue = if (isListening) 1.18f else if (isSpeaking || isLoading) 1.12f else if (isWakeWordStandby) 1.07f else 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    isListening -> 650
                    isSpeaking -> 780
                    isLoading -> 900
                    isWakeWordStandby -> 1600
                    else -> 2400
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = if (isListening || isSpeaking) 0.45f else 0.22f,
        targetValue = if (isListening || isSpeaking) 0.95f else if (isWakeWordStandby) 0.62f else 0.48f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    val orbDescription = when {
        isListening -> "শোনা হচ্ছে, থামাতে ট্যাপ করুন"
        isSpeaking -> "অরা কথা বলছে, থামাতে ট্যাপ করুন"
        isWakeWordStandby -> "হেই ওরা মোড চালু, কথা বলতে ট্যাপ করুন"
        else -> "কথা বলতে ট্যাপ করুন"
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .semantics { contentDescription = orbDescription }
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = (this.size.minDimension / 2f) * 0.68f
            val dynamicBoost = 1f + (smoothRms * 0.28f)
            val ringRadius = baseRadius * pulseScale * dynamicBoost

            val ringColor = when {
                isListening -> CyanAccent
                isSpeaking -> if (isGfMode) AuraTertiary else PurpleGlow
                isLoading -> AuraPrimary
                isWakeWordStandby -> EmeraldGreen
                else -> if (isGfMode) AuraTertiary.copy(alpha = 0.7f) else CyanAccent.copy(alpha = 0.5f)
            }

            drawCircle(
                color = ringColor.copy(alpha = glowAlpha * 0.42f),
                radius = ringRadius * 1.15f,
                center = center,
                style = Stroke(width = 3.5.dp.toPx())
            )

            drawCircle(
                color = ringColor.copy(alpha = glowAlpha * 0.24f),
                radius = ringRadius * 1.32f,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            val innerTopColor = when {
                isListening -> CyanAccent
                isSpeaking -> if (isGfMode) AuraTertiary else PurpleGlow
                isWakeWordStandby -> EmeraldGreen.copy(alpha = 0.85f)
                isGfMode -> AuraTertiary
                else -> PurpleGlow
            }
            val innerMidColor = if (isGfMode && !isListening) Color(0xFF9B4DCA) else AuraPrimary

            val orbBrush = Brush.radialGradient(
                colors = listOf(
                    innerTopColor,
                    innerMidColor,
                    Color(0xFF0F0C29)
                ),
                center = Offset(center.x - baseRadius * 0.15f, center.y - baseRadius * 0.18f),
                radius = baseRadius * 1.2f
            )

            drawCircle(
                brush = orbBrush,
                radius = baseRadius * (if (isListening) (0.94f + smoothRms * 0.16f) else 1f),
                center = center
            )

            // Live animated voice bars when listening or speaking
            if (isListening || isSpeaking) {
                val barCount = 5
                val barSpacing = baseRadius * 0.22f
                val startX = center.x - ((barCount - 1) * barSpacing) / 2f
                for (i in 0 until barCount) {
                    val phaseOffset = i * 0.85f
                    val wave = ((sin(wavePhase + phaseOffset) + 1f) / 2f)
                    val amplitude = if (isListening) {
                        (0.25f + smoothRms * 0.75f) * (0.4f + wave * 0.6f)
                    } else {
                        0.32f + wave * 0.68f
                    }
                    val halfHeight = baseRadius * 0.42f * amplitude
                    val x = startX + i * barSpacing
                    drawLine(
                        color = Color.White.copy(alpha = 0.92f),
                        start = Offset(x, center.y - halfHeight),
                        end = Offset(x, center.y + halfHeight),
                        strokeWidth = 3.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // Subtle icon indicator when idle or standby
        if (!isListening && !isSpeaking) {
            Icon(
                imageVector = when {
                    isWakeWordStandby -> Icons.Rounded.GraphicEq
                    isLoading -> Icons.Rounded.Stop
                    else -> Icons.Rounded.Mic
                },
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(size * 0.28f)
            )
        }
    }
}
