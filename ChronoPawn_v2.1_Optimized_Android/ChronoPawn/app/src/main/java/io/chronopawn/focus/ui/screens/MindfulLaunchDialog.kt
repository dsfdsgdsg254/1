package io.chronopawn.focus.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.chronopawn.focus.data.EchoNote
import io.chronopawn.focus.ui.theme.AmberGold
import io.chronopawn.focus.ui.theme.JadeTeal
import io.chronopawn.focus.ui.theme.MistText
import io.chronopawn.focus.ui.theme.MutedSage
import io.chronopawn.focus.ui.theme.SurfaceCard
import kotlinx.coroutines.delay

@Composable
fun MindfulLaunchDialog(
    echo: EchoNote?,
    actionTitle: String,
    subtitle: String? = null,
    confirmText: String,
    waitSeconds: Int = 8,
    onDismiss: () -> Unit,
    onConfirmProceed: () -> Unit
) {
    var countdown by remember { mutableIntStateOf(waitSeconds) }

    LaunchedEffect(Unit) {
        while (countdown > 0) {
            delay(1000L)
            countdown--
        }
    }

    val pulse = rememberInfiniteTransition(label = "breath")
    val scale by pulse.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath_scale"
    )

    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
            Column(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(actionTitle, style = MaterialTheme.typography.headlineMedium, color = AmberGold, textAlign = TextAlign.Center)
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MutedSage, textAlign = TextAlign.Center)
                }
                Spacer(modifier = Modifier.height(14.dp))
                Box(modifier = Modifier.size(90.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(90.dp)) {
                        drawCircle(JadeTeal.copy(alpha = 0.25f), (size.minDimension / 2f) * scale)
                        drawCircle(AmberGold.copy(alpha = 0.45f), (size.minDimension / 2.9f) * scale)
                    }
                    Text(if (countdown > 0) "${countdown}s" else "✓", style = MaterialTheme.typography.headlineMedium, color = MistText)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("过去的你留下的纸条：", style = MaterialTheme.typography.labelMedium, color = MutedSage)
                Spacer(modifier = Modifier.height(6.dp))
                Text("“${echo?.text ?: "深呼吸，想想你真正想要的是什么。"}”", style = MaterialTheme.typography.bodyMedium, color = MistText, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(18.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onDismiss) { Text("回去专注", color = JadeTeal) }
                    Button(
                        enabled = countdown == 0,
                        onClick = onConfirmProceed,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold)
                    ) { Text(if (countdown > 0) "呼吸缓冲" else confirmText) }
                }
            }
        }
    }
}
