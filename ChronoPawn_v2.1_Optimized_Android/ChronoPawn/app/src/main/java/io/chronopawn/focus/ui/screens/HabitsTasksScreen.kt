package io.chronopawn.focus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import io.chronopawn.focus.data.ChronoUiState
import io.chronopawn.focus.data.TaskPriority
import io.chronopawn.focus.ui.theme.AmberGold
import io.chronopawn.focus.ui.theme.JadeTeal
import io.chronopawn.focus.ui.theme.MistText
import io.chronopawn.focus.ui.theme.MutedSage
import io.chronopawn.focus.ui.theme.ObsidianBg
import io.chronopawn.focus.ui.theme.SurfaceCard
import io.chronopawn.focus.ui.theme.TerracottaAlert

@Composable
fun HabitsTasksScreen(
    state: ChronoUiState,
    onIncrementHabit: (String) -> Unit,
    onAddHabit: (title: String, target: Int, unit: String, reward: Int) -> Unit,
    onDeleteHabit: (String) -> Unit,
    onToggleTask: (String) -> Unit,
    onAddTask: (title: String, priority: TaskPriority, estMins: Int) -> Unit,
    onDeleteTask: (String) -> Unit,
    onStartTaskFocus: (minutes: Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var subTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ObsidianBg,
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }, containerColor = AmberGold, contentColor = ObsidianBg) {
                Icon(Icons.Outlined.Add, contentDescription = "新增")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp, vertical = 10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(selected = subTab == 0, onClick = { subTab = 0 }, label = { Text("习惯打卡 (${state.habits.size})") })
                FilterChip(selected = subTab == 1, onClick = { subTab = 1 }, label = { Text("待办任务 (${state.tasks.count { !it.isDone }})") })
            }
            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (subTab == 0) {
                    items(state.habits, key = { it.id }) { habit ->
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(habit.title, style = MaterialTheme.typography.titleMedium, color = MistText)
                                        Text("连胜 ${habit.streakDays} 天 · 奖励 +${habit.rewardCoins}m 时光币", style = MaterialTheme.typography.labelMedium, color = if (habit.isDoneToday) JadeTeal else AmberGold)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Button(
                                            enabled = !habit.isDoneToday,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onIncrementHabit(habit.id)
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = JadeTeal)
                                        ) { Text(if (habit.isDoneToday) "已达成" else "+1 ${habit.unit}") }
                                        IconButton(onClick = { onDeleteHabit(habit.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除", tint = MutedSage)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { (habit.currentCount.toFloat() / habit.targetCount.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = JadeTeal
                                )
                                Text("${habit.currentCount} / ${habit.targetCount} ${habit.unit}", style = MaterialTheme.typography.labelMedium, color = MutedSage)
                            }
                        }
                    }
                } else {
                    items(state.tasks, key = { it.id }) { task ->
                        val pColor = when (task.priority) {
                            TaskPriority.HIGH -> TerracottaAlert
                            TaskPriority.MEDIUM -> AmberGold
                            TaskPriority.LOW -> JadeTeal
                        }
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = task.isDone, onCheckedChange = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleTask(task.id)
                                })
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(task.title, style = MaterialTheme.typography.bodyMedium, color = if (task.isDone) MutedSage else MistText)
                                    Text("优先级 ${task.priority.label} · 预估 ${task.estimatedMinutes}m", style = MaterialTheme.typography.labelMedium, color = pColor)
                                }
                                if (!task.isDone) {
                                    IconButton(onClick = { onStartTaskFocus(task.estimatedMinutes) }) {
                                        Icon(Icons.Outlined.PlayArrow, contentDescription = "开始专注", tint = AmberGold)
                                    }
                                }
                                IconButton(onClick = { onDeleteTask(task.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除", tint = MutedSage)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("1") }
        var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
        var estMins by remember { mutableStateOf("25") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = SurfaceCard,
            title = { Text(if (subTab == 0) "新增习惯" else "新增待办任务", color = AmberGold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("名称") }, singleLine = true)
                    if (subTab == 0) {
                        OutlinedTextField(value = target, onValueChange = { target = it.filter { c -> c.isDigit() } }, label = { Text("每日目标次数") }, singleLine = true)
                    } else {
                        OutlinedTextField(value = estMins, onValueChange = { estMins = it.filter { c -> c.isDigit() } }, label = { Text("预估分钟数") }, singleLine = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TaskPriority.entries.forEach { p -> FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) }) }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (subTab == 0) onAddHabit(title, target.toIntOrNull() ?: 1, "次", 8)
                    else onAddTask(title, priority, estMins.toIntOrNull() ?: 25)
                    showAddDialog = false
                }) { Text("添加") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("取消") } }
        )
    }
}
