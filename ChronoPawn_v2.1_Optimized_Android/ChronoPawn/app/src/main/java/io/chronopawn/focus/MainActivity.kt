package io.chronopawn.focus

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.chronopawn.focus.data.FocusMode
import io.chronopawn.focus.data.PawnRepository
import io.chronopawn.focus.data.TimerEngineState
import io.chronopawn.focus.service.ChronoAccessibilityService
import io.chronopawn.focus.service.FocusTimerService
import io.chronopawn.focus.ui.screens.AppBlockerScreen
import io.chronopawn.focus.ui.screens.FocusScreen
import io.chronopawn.focus.ui.screens.HabitsTasksScreen
import io.chronopawn.focus.ui.screens.MindfulLaunchDialog
import io.chronopawn.focus.ui.screens.PawnshopScreen
import io.chronopawn.focus.ui.screens.SettingsSheetDialog
import io.chronopawn.focus.ui.screens.StatsScreen
import io.chronopawn.focus.ui.theme.AmberGold
import io.chronopawn.focus.ui.theme.ChronoPawnTheme
import io.chronopawn.focus.ui.theme.JadeTeal
import io.chronopawn.focus.ui.theme.MistText
import io.chronopawn.focus.ui.theme.MutedSage
import io.chronopawn.focus.ui.theme.ObsidianBg
import io.chronopawn.focus.ui.theme.SurfaceCard
import io.chronopawn.focus.util.AmbientNoiseEngine
import io.chronopawn.focus.util.NoiseMode
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private lateinit var repository: PawnRepository
    private val noiseEngine = AmbientNoiseEngine()
    private var interceptedInfo = mutableStateOf<Pair<String, String>?>(null)

    private val notificationPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        repository = PawnRepository(this)
        requestNotificationIfNeeded()
        captureInterception(intent)

        setContent {
            ChronoPawnTheme {
                ChronoPawnRoot(
                    repository = repository,
                    noiseEngine = noiseEngine,
                    intercepted = interceptedInfo.value,
                    onClearInterception = { interceptedInfo.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        captureInterception(intent)
    }

    override fun onDestroy() {
        noiseEngine.stop()
        super.onDestroy()
    }

    private fun captureInterception(intent: Intent?) {
        val pkg = intent?.getStringExtra(ChronoAccessibilityService.EXTRA_INTERCEPTED_PKG)
        val reason = intent?.getStringExtra(ChronoAccessibilityService.EXTRA_INTERCEPTED_REASON)
        if (!pkg.isNullOrBlank()) {
            interceptedInfo.value = pkg to (reason ?: "已触发专注拦截")
        } else {
            val (storedPkg, storedReason) = repository.consumeIntercepted()
            if (storedPkg.isNotBlank()) {
                interceptedInfo.value = storedPkg to storedReason
            }
        }
    }

    private fun requestNotificationIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChronoPawnRoot(
    repository: PawnRepository,
    noiseEngine: AmbientNoiseEngine,
    intercepted: Pair<String, String>?,
    onClearInterception: () -> Unit
) {
    val context = LocalContext.current
    var uiState by remember { mutableStateOf(repository.loadState()) }
    var currentTab by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }
    var noiseMode by remember { mutableStateOf(NoiseMode.OFF) }

    var timer by remember {
        mutableStateOf(
            TimerEngineState(
                selectedMinutes = uiState.pomodoroWorkMinutes,
                targetDurationSec = uiState.pomodoroWorkMinutes * 60,
                displaySeconds = uiState.pomodoroWorkMinutes * 60
            )
        )
    }
    var pendingSealMinutes by remember { mutableStateOf<Int?>(null) }
    var echoInput by remember { mutableStateOf("") }

    // 全局单调时钟心跳：切换 Tab 或锁屏绝不漂移/丢失
    LaunchedEffect(timer.isRunning, timer.startedAtElapsedMs, timer.mode, timer.isBreakPhase) {
        if (!timer.isRunning) return@LaunchedEffect
        while (timer.isRunning) {
            val elapsedSec = ((SystemClock.elapsedRealtime() - timer.startedAtElapsedMs) / 1000L).toInt().coerceAtLeast(0)
            if (timer.mode == FocusMode.COUNT_UP && !timer.isBreakPhase) {
                timer = timer.copy(displaySeconds = elapsedSec)
                FocusTimerService.update(context, elapsedSec, timer.selectedTag)
            } else {
                val remain = (timer.targetDurationSec - elapsedSec).coerceAtLeast(0)
                timer = timer.copy(displaySeconds = remain)
                FocusTimerService.update(context, remain, if (timer.isBreakPhase) "呼吸休息" else timer.selectedTag)
                if (remain == 0) {
                    FocusTimerService.stop(context)
                    repository.setFocusActive(false)
                    uiState = uiState.copy(isFocusSessionActive = false)
                    if (timer.isBreakPhase) {
                        timer = timer.copy(isRunning = false, isBreakPhase = false, targetDurationSec = timer.selectedMinutes * 60, displaySeconds = timer.selectedMinutes * 60)
                    } else {
                        val completed = (timer.targetDurationSec / 60).coerceAtLeast(1)
                        timer = timer.copy(isRunning = false)
                        pendingSealMinutes = completed
                    }
                    break
                }
            }
            delay(500L)
        }
    }

    val navItems = listOf(
        "专注" to Icons.Outlined.HourglassTop,
        "清单" to Icons.Outlined.CheckCircle,
        "当铺" to Icons.Outlined.Storefront,
        "拦截" to Icons.Outlined.Shield,
        "统计" to Icons.Outlined.BarChart
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("时光当铺 · ${navItems[currentTab].first}", color = MistText) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBg),
                actions = {
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Outlined.Settings, contentDescription = "设置", tint = AmberGold)
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                navItems.forEachIndexed { index, (label, icon) ->
                    NavigationBarItem(
                        selected = currentTab == index,
                        onClick = { currentTab = index },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (currentTab) {
                0 -> FocusScreen(
                    state = uiState,
                    timer = timer,
                    noiseMode = noiseMode,
                    onSelectMode = { m ->
                        timer = timer.copy(mode = m, displaySeconds = if (m == FocusMode.COUNT_UP) 0 else timer.selectedMinutes * 60, targetDurationSec = timer.selectedMinutes * 60)
                    },
                    onSelectMinutes = { mins ->
                        timer = timer.copy(selectedMinutes = mins, targetDurationSec = mins * 60, displaySeconds = mins * 60)
                    },
                    onSelectTag = { tag -> timer = timer.copy(selectedTag = tag) },
                    onSelectNoise = { nm ->
                        noiseMode = nm
                        noiseEngine.setMode(nm)
                    },
                    onStartTimer = {
                        val dur = if (timer.isBreakPhase) timer.targetDurationSec else timer.selectedMinutes * 60
                        repository.setFocusActive(!timer.isBreakPhase)
                        uiState = uiState.copy(isFocusSessionActive = !timer.isBreakPhase)
                        timer = timer.copy(isRunning = true, startedAtElapsedMs = SystemClock.elapsedRealtime(), targetDurationSec = dur)
                    },
                    onAbortTimer = {
                        FocusTimerService.stop(context)
                        repository.setFocusActive(false)
                        uiState = uiState.copy(isFocusSessionActive = false)
                        timer = timer.copy(
                            isRunning = false,
                            isBreakPhase = false,
                            targetDurationSec = timer.selectedMinutes * 60,
                            displaySeconds = if (timer.mode == FocusMode.COUNT_UP) 0 else timer.selectedMinutes * 60
                        )
                    },
                    onFinishEarly = {
                        FocusTimerService.stop(context)
                        repository.setFocusActive(false)
                        uiState = uiState.copy(isFocusSessionActive = false)
                        if (timer.isBreakPhase) {
                            timer = timer.copy(isRunning = false, isBreakPhase = false, targetDurationSec = timer.selectedMinutes * 60, displaySeconds = timer.selectedMinutes * 60)
                        } else {
                            val elapsedSec = ((SystemClock.elapsedRealtime() - timer.startedAtElapsedMs) / 1000L).toInt().coerceAtLeast(60)
                            timer = timer.copy(isRunning = false)
                            pendingSealMinutes = (elapsedSec / 60).coerceAtLeast(1)
                        }
                    }
                )
                1 -> HabitsTasksScreen(
                    state = uiState,
                    onIncrementHabit = { uiState = repository.incrementHabit(it) },
                    onAddHabit = { t, target, u, r -> uiState = repository.addHabit(t, target, u, r) },
                    onDeleteHabit = { uiState = repository.deleteHabit(it) },
                    onToggleTask = { uiState = repository.toggleTask(it) },
                    onAddTask = { t, p, m -> uiState = repository.addTask(t, p, m) },
                    onDeleteTask = { uiState = repository.deleteTask(it) },
                    onStartTaskFocus = { mins ->
                        if (!timer.isRunning) {
                            timer = timer.copy(mode = FocusMode.POMODORO, selectedMinutes = mins, targetDurationSec = mins * 60, displaySeconds = mins * 60)
                        }
                        currentTab = 0
                    }
                )
                2 -> PawnshopScreen(
                    state = uiState,
                    onPawnConfirmed = { mins, reason -> uiState = repository.pawnEntertainmentTime(mins, reason) },
                    onRevokePass = { uiState = repository.revokeActivePass() }
                )
                3 -> AppBlockerScreen(
                    state = uiState,
                    onToggleRule = { uiState = repository.toggleBlockRule(it) },
                    onAddRule = { n, p, l -> uiState = repository.addBlockRule(n, p, l) },
                    onDeleteRule = { uiState = repository.deleteBlockRule(it) },
                    onToggleRoutine = { uiState = repository.toggleRoutine(it) }
                )
                4 -> StatsScreen(state = uiState)
            }
        }
    }

    if (showSettings) {
        SettingsSheetDialog(
            state = uiState,
            onDismiss = { showSettings = false },
            onAddEcho = { t, tag -> uiState = repository.addEcho(t, tag) },
            onUpdateSettings = { goal, rate, work, short, long, strict ->
                uiState = repository.updateSettings(goal, rate, work, short, long, strict)
                if (!timer.isRunning) {
                    timer = timer.copy(selectedMinutes = work, targetDurationSec = work * 60, displaySeconds = work * 60)
                }
            },
            onExportBackup = { repository.exportJsonBackup() },
            onImportBackup = { raw -> repository.importJsonBackup(raw).onSuccess { uiState = it }.isSuccess },
            onResetAll = { uiState = repository.clearAllData() }
        )
    }

    if (pendingSealMinutes != null) {
        val mins = pendingSealMinutes!!
        AlertDialog(
            onDismissRequest = {},
            containerColor = SurfaceCard,
            title = { Text("✨ 完成蒸馏 ($mins 分钟)", color = AmberGold) },
            text = {
                Column {
                    Text("写下一句话留给未来的自己（可选）：", style = MaterialTheme.typography.bodyMedium, color = MutedSage)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = echoInput, onValueChange = { echoInput = it }, placeholder = { Text("例如：专注前 3 分钟最难，过去就顺了") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        uiState = repository.completeFocusSession(mins, timer.selectedTag, timer.mode, echoInput)
                        echoInput = ""
                        pendingSealMinutes = null
                        if (timer.mode == FocusMode.POMODORO) {
                            val nextRound = timer.completedRounds + 1
                            val breakMins = if (nextRound % 4 == 0) uiState.pomodoroLongBreakMinutes else uiState.pomodoroShortBreakMinutes
                            timer = timer.copy(completedRounds = nextRound, isBreakPhase = true, targetDurationSec = breakMins * 60, displaySeconds = breakMins * 60)
                        } else {
                            timer = timer.copy(targetDurationSec = timer.selectedMinutes * 60, displaySeconds = if (timer.mode == FocusMode.COUNT_UP) 0 else timer.selectedMinutes * 60)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = JadeTeal)
                ) { Text("封存入账") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        uiState = repository.completeFocusSession(mins, timer.selectedTag, timer.mode, "")
                        echoInput = ""
                        pendingSealMinutes = null
                        timer = timer.copy(targetDurationSec = timer.selectedMinutes * 60, displaySeconds = if (timer.mode == FocusMode.COUNT_UP) 0 else timer.selectedMinutes * 60)
                    }
                ) { Text("直接入账", color = MutedSage) }
            }
        )
    }

    if (intercepted != null) {
        MindfulLaunchDialog(
            echo = uiState.echoes.randomOrNull(),
            actionTitle = "已拦截分心应用",
            subtitle = intercepted.second,
            confirmText = "去当铺领通行证",
            waitSeconds = 8,
            onDismiss = {
                onClearInterception()
                currentTab = 0
            },
            onConfirmProceed = {
                onClearInterception()
                currentTab = 2
            }
        )
    }
}
