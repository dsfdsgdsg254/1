package io.chronopawn.focus.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.chronopawn.focus.data.ChronoUiState
import io.chronopawn.focus.ui.theme.AmberGold
import io.chronopawn.focus.ui.theme.JadeTeal
import io.chronopawn.focus.ui.theme.MistText
import io.chronopawn.focus.ui.theme.MutedSage
import io.chronopawn.focus.ui.theme.SurfaceCard
import io.chronopawn.focus.util.UsageMonitor

@Composable
fun AppBlockerScreen(
    state: ChronoUiState,
    onToggleRule: (String) -> Unit,
    onAddRule: (appName: String, packageName: String, dailyLimit: Int) -> Unit,
    onDeleteRule: (String) -> Unit,
    onToggleRoutine: (String) -> Unit
) {
    val context = LocalContext.current
    var showAppPicker by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var limitInput by remember { mutableStateOf("30") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("本地无障碍拦截 · 三重守护", style = MaterialTheme.typography.headlineMedium, color = AmberGold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "支持「专注期间锁 + 日程时段锁 + 每日配额锁」。被拦截时可前往当铺兑换临时通行证放行。全程不读取屏幕文字、不联网。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSage
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } },
                            colors = ButtonDefaults.buttonColors(containerColor = JadeTeal)
                        ) { Text("开启无障碍") }
                        OutlinedButton(
                            onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } }
                        ) { Text("配额统计授权") }
                    }
                }
            }
        }

        item { Text("日程自动锁 (Routines)", style = MaterialTheme.typography.titleMedium, color = MistText) }
        items(state.routines, key = { it.id }) { routine ->
            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(routine.name, style = MaterialTheme.typography.bodyMedium, color = MistText)
                        Text(routine.timeRangeLabel(), style = MaterialTheme.typography.labelMedium, color = AmberGold)
                    }
                    Switch(checked = routine.enabled, onCheckedChange = { onToggleRoutine(routine.id) })
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("受限应用 (${state.blockRules.size})", style = MaterialTheme.typography.titleMedium, color = MistText)
                Button(onClick = { showAppPicker = true }, colors = ButtonDefaults.buttonColors(containerColor = AmberGold)) {
                    Text("从手机选 App")
                }
            }
        }

        items(state.blockRules, key = { it.id }) { rule ->
            val used = UsageMonitor.getTodayAppUsageMinutes(context, rule.packageName)
            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rule.appName, style = MaterialTheme.typography.bodyMedium, color = MistText)
                        Text("今日 ${used}m / 配额 ${rule.dailyLimitMinutes}m · ${rule.packageName}", style = MaterialTheme.typography.labelMedium, color = MutedSage)
                    }
                    Switch(checked = rule.enabled, onCheckedChange = { onToggleRule(rule.id) })
                    IconButton(onClick = { onDeleteRule(rule.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除", tint = MutedSage)
                    }
                }
            }
        }
    }

    if (showAppPicker) {
        val installedApps = remember { UsageMonitor.queryLauncherApps(context) }
        val filtered = installedApps.filter {
            searchQuery.isBlank() || it.appName.contains(searchQuery, ignoreCase = true) || it.packageName.contains(searchQuery, ignoreCase = true)
        }
        AlertDialog(
            onDismissRequest = { showAppPicker = false },
            containerColor = SurfaceCard,
            title = { Text("选择要限制的已安装应用", color = AmberGold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, label = { Text("搜索应用名") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = limitInput, onValueChange = { limitInput = it.filter { c -> c.isDigit() } }, label = { Text("每日配额 (分钟)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(filtered, key = { it.packageName }) { app ->
                            TextButton(
                                onClick = {
                                    onAddRule(app.appName, app.packageName, limitInput.toIntOrNull() ?: 30)
                                    showAppPicker = false
                                    searchQuery = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(app.appName, color = MistText)
                                    Text(app.packageName, style = MaterialTheme.typography.labelMedium, color = MutedSage)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAppPicker = false }) { Text("关闭") } }
        )
    }
}
