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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.chronopawn.focus.data.ChronoUiState
import io.chronopawn.focus.data.LedgerType
import io.chronopawn.focus.data.PawnRecord
import io.chronopawn.focus.ui.theme.AmberGold
import io.chronopawn.focus.ui.theme.JadeTeal
import io.chronopawn.focus.ui.theme.MistText
import io.chronopawn.focus.ui.theme.MutedSage
import io.chronopawn.focus.ui.theme.SurfaceCard
import io.chronopawn.focus.ui.theme.TerracottaAlert
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

@Composable
fun PawnshopScreen(
    state: ChronoUiState,
    onPawnConfirmed: (minutes: Int, reason: String) -> Unit,
    onRevokePass: () -> Unit
) {
    var borrowMinutes by remember { mutableIntStateOf(15) }
    var reasonInput by remember { mutableStateOf("刷短视频 / 放松") }
    var showFrictionDialog by remember { mutableStateOf(false) }

    val fromCoins = minOf(state.coinBalanceMinutes, borrowMinutes)
    val borrowedBase = borrowMinutes - fromCoins
    val estimatedInterest = if (borrowedBase > 0) ceil(borrowedBase * (state.interestRatePercent / 100.0)).toInt() else 0
    val passRemain = state.activePassRemainingMinutes()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (passRemain > 0) {
            item {
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = JadeTeal.copy(alpha = 0.25f))) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("🎟 娱乐通行证生效中", style = MaterialTheme.typography.titleMedium, color = AmberGold)
                            Text("剩余约 $passRemain 分钟，期间无障碍拦截将自动放行", style = MaterialTheme.typography.labelMedium, color = MistText)
                        }
                        OutlinedButton(onClick = onRevokePass) { Text("提前收回") }
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("多巴胺典当柜台", style = MaterialTheme.typography.headlineMedium, color = AmberGold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "兑换后立刻签发对应时长的「临时娱乐通行证」并放行受限 App。现有时光币优先抵扣，超额按 ${state.interestRatePercent}% 拖延利息记债。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSage
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(10, 15, 30, 45).forEach { mins ->
                            FilterChip(selected = borrowMinutes == mins, onClick = { borrowMinutes = mins }, label = { Text("${mins}m") })
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = reasonInput, onValueChange = { reasonInput = it }, label = { Text("用途") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("预览：扣币 ${fromCoins}m · 透支 ${borrowedBase}m · 利息 ${estimatedInterest}m", style = MaterialTheme.typography.labelMedium, color = if (borrowedBase > 0) TerracottaAlert else JadeTeal)
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { showFrictionDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = if (borrowedBase > 0) TerracottaAlert else JadeTeal)
                    ) {
                        Text(if (borrowedBase > 0) "典当并领取 ${borrowMinutes}m 通行证 (+${borrowedBase + estimatedInterest}m 债)" else "现结领取 ${borrowMinutes}m 通行证")
                    }
                }
            }
        }

        item { Text("最近时间账本", style = MaterialTheme.typography.titleMedium, color = MistText) }
        items(state.records, key = { it.id }) { record -> LedgerRowCard(record) }
    }

    if (showFrictionDialog) {
        MindfulLaunchDialog(
            echo = state.echoes.randomOrNull(),
            actionTitle = "领取 ${borrowMinutes} 分钟通行证前先深呼吸",
            confirmText = "确认领取",
            waitSeconds = if (borrowedBase > 0) 8 else 3,
            onDismiss = { showFrictionDialog = false },
            onConfirmProceed = {
                showFrictionDialog = false
                onPawnConfirmed(borrowMinutes, reasonInput.ifBlank { "自由放松" })
            }
        )
    }
}

@Composable
private fun LedgerRowCard(record: PawnRecord) {
    val formatter = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    val color = when (record.type) {
        LedgerType.FOCUS_EARN, LedgerType.DEBT_REPAY, LedgerType.HABIT_REWARD, LedgerType.TASK_REWARD -> JadeTeal
        LedgerType.PAWN_BORROW -> TerracottaAlert
        LedgerType.REDEEM_DIRECT -> AmberGold
    }
    val delta = when (record.type) {
        LedgerType.PAWN_BORROW -> "+${record.debtDelta}m 债"
        LedgerType.DEBT_REPAY -> "${record.debtDelta}m 债"
        else -> "${if (record.minutesDelta > 0) "+" else ""}${record.minutesDelta}m 币"
    }
    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = SurfaceCard)) {
        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(record.title, style = MaterialTheme.typography.bodyMedium, color = MistText)
                Text(formatter.format(Date(record.timestampMillis)), style = MaterialTheme.typography.labelMedium, color = MutedSage)
            }
            Text(delta, style = MaterialTheme.typography.titleMedium, color = color)
        }
    }
}
