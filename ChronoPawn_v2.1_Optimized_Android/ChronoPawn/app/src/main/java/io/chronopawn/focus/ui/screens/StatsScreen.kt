package io.chronopawn.focus.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.chronopawn.focus.data.ChronoUiState
import io.chronopawn.focus.ui.theme.AmberGold
import io.chronopawn.focus.ui.theme.JadeTeal
import io.chronopawn.focus.ui.theme.MistText
import io.chronopawn.focus.ui.theme.MutedSage
import io.chronopawn.focus.ui.theme.SurfaceCard
import io.chronopawn.focus.ui.theme.TerracottaAlert
import io.chronopawn.focus.util.UsageMonitor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun StatsScreen(state: ChronoUiState) {
    val context = LocalContext.current
    val screenMins = UsageMonitor.getTodayTotalScreenMinutes(context)
    val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val labelFmt = SimpleDateFormat("E", Locale.CHINA)

    val last7Days = (6 downTo 0).map { offset ->
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
        val key = dayFmt.format(cal.time)
        val mins = state.sessions.filter { it.dateKey == key }.sumOf { it.minutes }
        labelFmt.format(cal.time) to mins
    }
    val maxDayMins = (last7Days.maxOfOrNull { it.second } ?: 1).coerceAtLeast(30)
    val tagTotals = state.sessions.groupBy { it.tag }.mapValues { e -> e.value.sumOf { it.minutes } }.entries.sortedByDescending { it.value }
    val grandTotal = state.totalFocusMinutes.coerceAtLeast(1)

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricBox("累计专注", "${state.totalFocusMinutes}m", JadeTeal, Modifier.weight(1f))
            MetricBox("完成会话", "${state.completedSessions}次", MistText, Modifier.weight(1f))
            MetricBox("最高连胜", "${state.bestStreak}天", AmberGold, Modifier.weight(1f))
        }

        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("近 7 天专注时长 (分钟)", style = MaterialTheme.typography.titleMedium, color = MistText)
                Spacer(modifier = Modifier.height(12.dp))
                Canvas(modifier = Modifier.fillMaxWidth().height(136.dp)) {
                    val slotWidth = size.width / last7Days.size.coerceAtLeast(1)
                    val barWidth = slotWidth * 0.56f
                    last7Days.forEachIndexed { idx, (_, mins) ->
                        val h = (mins.toFloat() / maxDayMins.toFloat()) * (size.height - 16f)
                        val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                        drawRoundRect(
                            color = if (mins > 0) JadeTeal else MutedSage.copy(alpha = 0.25f),
                            topLeft = Offset(x, size.height - h.coerceAtLeast(6f)),
                            size = Size(barWidth, h.coerceAtLeast(6f)),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    last7Days.forEach { (label, mins) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$mins", style = MaterialTheme.typography.labelMedium, color = AmberGold)
                            Text(label.replace("周", ""), style = MaterialTheme.typography.labelMedium, color = MutedSage)
                        }
                    }
                }
            }
        }

        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("专注标签分布", style = MaterialTheme.typography.titleMedium, color = MistText)
                if (tagTotals.isEmpty()) {
                    Text("完成一次专注后这里会自动汇总标签占比。", style = MaterialTheme.typography.bodyMedium, color = MutedSage)
                } else {
                    tagTotals.forEach { (tag, mins) ->
                        Text("$tag · ${mins}m (${mins * 100 / grandTotal}%)", style = MaterialTheme.typography.labelMedium, color = MutedSage)
                        LinearProgressIndicator(progress = { (mins.toFloat() / grandTotal.toFloat()).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(), color = AmberGold)
                    }
                }
            }
        }

        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("净资产与本机亮屏", style = MaterialTheme.typography.titleMedium, color = MistText)
                Spacer(modifier = Modifier.height(6.dp))
                val net = state.coinBalanceMinutes - state.debtMinutes
                Text("时光净资产：${if (net >= 0) "+" else ""}${net} 分钟", style = MaterialTheme.typography.bodyMedium, color = if (net >= 0) JadeTeal else TerracottaAlert)
                Text(if (screenMins != null) "今日亮屏总时长：$screenMins 分钟（纯本地读取）" else "亮屏统计未授权（可在右上角设置中开启）", style = MaterialTheme.typography.bodyMedium, color = MutedSage)
            }
        }
    }
}

@Composable
private fun MetricBox(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
        Column(modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = color)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MutedSage)
        }
    }
}
