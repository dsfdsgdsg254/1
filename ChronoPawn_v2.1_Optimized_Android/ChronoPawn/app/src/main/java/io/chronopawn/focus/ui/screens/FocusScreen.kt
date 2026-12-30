package io.chronopawn.focus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.chronopawn.focus.data.ChronoUiState
import io.chronopawn.focus.data.FocusMode
import io.chronopawn.focus.data.TimerEngineState
import io.chronopawn.focus.ui.components.AlembicVisualizer
import io.chronopawn.focus.ui.theme.AmberGold
import io.chronopawn.focus.ui.theme.JadeTeal
import io.chronopawn.focus.ui.theme.MistText
import io.chronopawn.focus.ui.theme.MutedSage
import io.chronopawn.focus.ui.theme.SurfaceCard
import io.chronopawn.focus.ui.theme.TerracottaAlert
import io.chronopawn.focus.util.NoiseMode
import java.util.Locale

@Composable
fun FocusScreen(
    state: ChronoUiState,
    timer: TimerEngineState,
    noiseMode: NoiseMode,
    onSelectMode: (FocusMode) -> Unit,
    onSelectMinutes: (Int) -> Unit,
    onSelectTag: (String) -> Unit,
    onSelectNoise: (NoiseMode) -> Unit,
    onStartTimer: () -> Unit,
    onAbortTimer: () -> Unit,
    onFinishEarly: () -> Unit
) {
    val tags = listOf("深度阅读", "写代码/作业", "英语学习", "复盘思考", "运动/体能")
    var showGiveUpFriction by remember { mutableStateOf(false) }

    val progress = when {
        timer.mode == FocusMode.COUNT_UP && !timer.isBreakPhase -> ((timer.displaySeconds % 3600) / 3600f).coerceAtLeast(0.08f)
        else -> {
            val total = timer.targetDurationSec.coerceAtLeast(1)
            1f - (timer.displaySeconds.toFloat() / total.toFloat())
        }
    }
    val timeLabel = String.format(Locale.US, "%02d:%02d", timer.displaySeconds / 60, timer.displaySeconds % 60)
    val statusText = when {
        timer.isBreakPhase && timer.isRunning -> "休息恢复中 · 闭眼远眺"
        timer.isRunning && state.isOverdue -> "逾期清偿中 · 优先还债"
        timer.isRunning -> "${timer.mode.label} · ${timer.selectedTag}"
        state.isOverdue -> "债务逾期 (${state.debtMinutes}m)"
        else -> "切后台或切换页面计时不会丢失"
    }

    val passRemain = state.activePassRemainingMinutes()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (passRemain > 0) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = JadeTeal.copy(alpha = 0.22f))
            ) {
                Text(
                    text = "🎟 娱乐通行证生效中：剩余约 $passRemain 分钟（开始专注会立即锁定）",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmberGold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MiniStatCard("时光币", "${state.coinBalanceMinutes}m", JadeTeal, Modifier.weight(1f))
            MiniStatCard(if (state.isOverdue) "逾期债!" else "待还债", "${state.debtMinutes}m", if (state.isOverdue) TerracottaAlert else AmberGold, Modifier.weight(1f))
            MiniStatCard("今日专注", "${state.todayFocusMinutes}m", MistText, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (!timer.isRunning && !timer.isBreakPhase) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FocusMode.entries.forEach { m ->
                    FilterChip(selected = timer.mode == m, onClick = { onSelectMode(m) }, label = { Text(m.label) })
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        AlembicVisualizer(
            progress = if (timer.isRunning) progress else 0.36f,
            timeLabel = timeLabel,
            statusLabel = statusText,
            isRunning = timer.isRunning,
            isBreak = timer.isBreakPhase,
            isOverdue = state.isOverdue
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 纯离线算法白噪音切换
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NoiseMode.entries.forEach { nm ->
                FilterChip(selected = noiseMode == nm, onClick = { onSelectNoise(nm) }, label = { Text(nm.label) })
            }
        }

        if (!timer.isRunning && !timer.isBreakPhase) {
            Spacer(modifier = Modifier.height(8.dp))
            if (timer.mode != FocusMode.COUNT_UP) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 25, 45, 60).forEach { mins ->
                        FilterChip(selected = timer.selectedMinutes == mins, onClick = { onSelectMinutes(mins) }, label = { Text("${mins}m") })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tags.take(3).forEach { tag ->
                    FilterChip(selected = timer.selectedTag == tag, onClick = { onSelectTag(tag) }, label = { Text(tag) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tags.drop(3).forEach { tag ->
                    FilterChip(selected = timer.selectedTag == tag, onClick = { onSelectTag(tag) }, label = { Text(tag) })
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        if (!timer.isRunning) {
            Button(
                onClick = onStartTimer,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (timer.isBreakPhase) JadeTeal else AmberGold)
            ) {
                Text(
                    when {
                        timer.isBreakPhase -> "开始休息恢复"
                        state.debtMinutes > 0 -> "开始专注并清偿债务"
                        timer.mode == FocusMode.COUNT_UP -> "开启心流正计时"
                        else -> "开始蒸馏时光"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = {
                        if (state.strictMode && !timer.isBreakPhase) showGiveUpFriction = true else onAbortTimer()
                    },
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(16.dp)
                ) { Text("中止", color = TerracottaAlert) }

                Button(
                    onClick = onFinishEarly,
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = JadeTeal)
                ) { Text(if (timer.isBreakPhase) "结束休息" else "结算入账") }
            }
        }
    }

    if (showGiveUpFriction) {
        MindfulLaunchDialog(
            echo = state.echoes.randomOrNull(),
            actionTitle = "严格模式 · 确认要放弃吗？",
            confirmText = "确认中止",
            waitSeconds = 8,
            onDismiss = { showGiveUpFriction = false },
            onConfirmProceed = {
                showGiveUpFriction = false
                onAbortTimer()
            }
        )
    }
}

@Composable
private fun MiniStatCard(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = color)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MutedSage)
        }
    }
}
