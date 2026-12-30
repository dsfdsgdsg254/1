package io.chronopawn.focus.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import io.chronopawn.focus.ui.theme.AmberGold
import io.chronopawn.focus.ui.theme.JadeTeal
import io.chronopawn.focus.ui.theme.MistText
import io.chronopawn.focus.ui.theme.MutedSage
import io.chronopawn.focus.ui.theme.TerracottaAlert
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun AlembicVisualizer(
    progress: Float,
    timeLabel: String,
    statusLabel: String,
    isRunning: Boolean,
    isBreak: Boolean,
    isOverdue: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "alembic_wave")
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(if (isRunning) 2500 else 5200, easing = LinearEasing), RepeatMode.Restart),
        label = "wave_phase"
    )
    val bubbleOffset by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart),
        label = "bubble_offset"
    )

    val liquidStart = when {
        isBreak -> Color(0xFF4EA8DE)
        isOverdue -> TerracottaAlert
        else -> JadeTeal
    }
    val liquidEnd = when {
        isBreak -> Color(0xFF1D4E89)
        isOverdue -> Color(0xFF8B3626)
        else -> Color(0xFF15544E)
    }

    Box(modifier = modifier.size(228.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f - 10f
            val center = Offset(size.width / 2f, size.height / 2f)
            val circlePath = Path().apply {
                addOval(Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius))
            }
            drawCircle((if (isRunning) AmberGold else MutedSage).copy(alpha = 0.2f), radius + 6f, center, style = Stroke(3f))
            clipPath(circlePath) {
                val clamped = progress.coerceIn(0.06f, 1f)
                val waterTop = center.y + radius - (2f * radius * clamped)
                val amplitude = if (isRunning) 11f else 5f
                val wavePath = Path().apply {
                    moveTo(0f, size.height)
                    var x = 0f
                    while (x <= size.width) {
                        lineTo(x, waterTop + sin((x / size.width * 2.5f * PI + wavePhase).toDouble()).toFloat() * amplitude)
                        x += 8f
                    }
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(wavePath, Brush.verticalGradient(listOf(liquidStart.copy(alpha = 0.85f), liquidEnd.copy(alpha = 0.95f)), waterTop, center.y + radius))
                if (isRunning) {
                    listOf(0.26f, 0.46f, 0.66f, 0.82f).forEachIndexed { idx, xRatio ->
                        val shift = (bubbleOffset + idx * 0.25f) % 1f
                        drawCircle(AmberGold.copy(alpha = (1f - shift) * 0.45f), 4f + (idx % 2) * 3f, Offset(center.x - radius + 2f * radius * xRatio, center.y + radius - shift * 2f * radius * clamped))
                    }
                }
            }
            drawCircle(if (isRunning) AmberGold else MutedSage.copy(alpha = 0.5f), radius, center, style = Stroke(4f))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(timeLabel, style = MaterialTheme.typography.displayLarge, color = MistText)
            Text(statusLabel, style = MaterialTheme.typography.labelMedium, color = AmberGold)
        }
    }
}
