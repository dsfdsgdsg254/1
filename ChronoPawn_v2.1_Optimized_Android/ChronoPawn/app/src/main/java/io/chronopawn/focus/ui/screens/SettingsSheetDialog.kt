package io.chronopawn.focus.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.chronopawn.focus.data.ChronoUiState
import io.chronopawn.focus.ui.theme.AmberGold
import io.chronopawn.focus.ui.theme.JadeTeal
import io.chronopawn.focus.ui.theme.MistText
import io.chronopawn.focus.ui.theme.MutedSage
import io.chronopawn.focus.ui.theme.SurfaceCard
import io.chronopawn.focus.ui.theme.SurfaceElevated
import io.chronopawn.focus.ui.theme.TerracottaAlert

@Composable
fun SettingsSheetDialog(
    state: ChronoUiState,
    onDismiss: () -> Unit,
    onAddEcho: (text: String, tag: String) -> Unit,
    onUpdateSettings: (dailyGoal: Int, interestRate: Int, pomoWork: Int, pomoShort: Int, pomoLong: Int, strictMode: Boolean) -> Unit,
    onExportBackup: () -> String,
    onImportBackup: (String) -> Boolean,
    onResetAll: () -> Unit
) {
    val context = LocalContext.current
    var echoDraft by remember { mutableStateOf("") }
    var interest by remember(state.interestRatePercent) { mutableFloatStateOf(state.interestRatePercent.toFloat()) }
    var goal by remember(state.dailyGoalMinutes) { mutableFloatStateOf(state.dailyGoalMinutes.toFloat()) }
    var pomoWork by remember(state.pomodoroWorkMinutes) { mutableFloatStateOf(state.pomodoroWorkMinutes.toFloat()) }
    var strictMode by remember(state.strictMode) { mutableStateOf(state.strictMode) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
            modifier = Modifier.fillMaxWidth().heightIn(max = 620.dp)
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("设置 · 回声墙 · 开源致谢", style = MaterialTheme.typography.headlineMedium, color = AmberGold)
                    TextButton(onClick = onDismiss) { Text("完成") }
                }

                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("🛡 物理离线无毒", style = MaterialTheme.typography.titleMedium, color = JadeTeal)
                        Text("零 INTERNET 权限 · 无障碍禁读屏幕内容 · 零广告统计 SDK。", style = MaterialTheme.typography.labelMedium, color = MistText)
                    }
                }

                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("回声墙 (${state.echoes.size} 条纸条)", style = MaterialTheme.typography.titleMedium, color = AmberGold)
                        OutlinedTextField(value = echoDraft, onValueChange = { echoDraft = it }, placeholder = { Text("给未来冲动的自己留一句话") }, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = { if (echoDraft.isNotBlank()) { onAddEcho(echoDraft, "清醒锚点"); echoDraft = "" } },
                            colors = ButtonDefaults.buttonColors(containerColor = JadeTeal)
                        ) { Text("封存纸条") }
                    }
                }

                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("严格模式（中止需 8s 呼吸锁）", style = MaterialTheme.typography.bodyMedium, color = MistText)
                            Switch(checked = strictMode, onCheckedChange = { strictMode = it })
                        }
                        Text("拖延利息率：${interest.toInt()}%", color = AmberGold)
                        Slider(value = interest, onValueChange = { interest = it }, valueRange = 10f..100f)
                        Text("默认番茄时长：${pomoWork.toInt()}m", color = JadeTeal)
                        Slider(value = pomoWork, onValueChange = { pomoWork = it }, valueRange = 10f..90f)
                        Text("每日目标：${goal.toInt()}m", color = MistText)
                        Slider(value = goal, onValueChange = { goal = it }, valueRange = 30f..360f)
                        Button(onClick = {
                            onUpdateSettings(goal.toInt(), interest.toInt(), pomoWork.toInt(), 5, 15, strictMode)
                            Toast.makeText(context, "规则已保存", Toast.LENGTH_SHORT).show()
                        }) { Text("保存规则") }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("ChronoPawnBackup", onExportBackup()))
                            Toast.makeText(context, "JSON 备份已复制", Toast.LENGTH_SHORT).show()
                        }
                    ) { Text("复制备份") }
                    OutlinedButton(modifier = Modifier.weight(1f), onClick = { showImportDialog = true }) { Text("粘贴恢复") }
                }

                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("MIT 开源致谢 · Reef", style = MaterialTheme.typography.titleMedium, color = AmberGold)
                        Text("基于 GitHub 开源项目 Reef (MIT) 理念构建，独立包名 io.chronopawn.focus。", style = MaterialTheme.typography.labelMedium, color = MutedSage)
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/aload0/Reef"))) } }) {
                            Text("访问原仓库 Reef")
                        }
                    }
                }

                OutlinedButton(onClick = onResetAll, modifier = Modifier.fillMaxWidth()) {
                    Text("清空全部本地数据", color = TerracottaAlert)
                }
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = SurfaceCard,
            title = { Text("恢复 JSON 备份", color = AmberGold) },
            text = { OutlinedTextField(value = importText, onValueChange = { importText = it }, maxLines = 8, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                Button(onClick = {
                    val ok = onImportBackup(importText)
                    Toast.makeText(context, if (ok) "恢复成功" else "JSON 格式有误", Toast.LENGTH_SHORT).show()
                    if (ok) { showImportDialog = false; importText = "" }
                }) { Text("恢复") }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("取消") } }
        )
    }
}
