package io.chronopawn.focus.data

enum class FocusMode(val label: String) {
    POMODORO("番茄钟"),
    SIMPLE("自由倒计时"),
    COUNT_UP("正计时心流")
}

enum class LedgerType {
    FOCUS_EARN,
    PAWN_BORROW,
    DEBT_REPAY,
    REDEEM_DIRECT,
    HABIT_REWARD,
    TASK_REWARD
}

enum class TaskPriority(val label: String) {
    HIGH("高"),
    MEDIUM("中"),
    LOW("低")
}

data class PawnRecord(
    val id: String,
    val type: LedgerType,
    val title: String,
    val minutesDelta: Int,
    val debtDelta: Int,
    val timestampMillis: Long
)

data class FocusSessionLog(
    val id: String,
    val dateKey: String,
    val tag: String,
    val minutes: Int,
    val mode: FocusMode,
    val timestampMillis: Long
)

data class EchoNote(
    val id: String,
    val text: String,
    val tag: String,
    val focusMinutes: Int,
    val timestampMillis: Long
)

data class HabitItem(
    val id: String,
    val title: String,
    val targetCount: Int = 1,
    val currentCount: Int = 0,
    val unit: String = "次",
    val streakDays: Int = 0,
    val lastCompletedDate: String = "",
    val rewardCoins: Int = 5
) {
    val isDoneToday: Boolean get() = currentCount >= targetCount
}

data class TaskItem(
    val id: String,
    val title: String,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val estimatedMinutes: Int = 25,
    val isDone: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class BlockRule(
    val id: String,
    val appName: String,
    val packageName: String,
    val dailyLimitMinutes: Int = 30,
    val blockDuringFocus: Boolean = true,
    val enabled: Boolean = true
)

data class RoutineSchedule(
    val id: String,
    val name: String,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val enabled: Boolean = true
) {
    fun timeRangeLabel(): String =
        String.format(java.util.Locale.US, "%02d:%02d - %02d:%02d", startHour, startMinute, endHour, endMinute)
}

/**
 * 全局专注计时器状态（提升至 Root，切换 Tab / 锁屏绝不丢失）
 */
data class TimerEngineState(
    val mode: FocusMode = FocusMode.POMODORO,
    val selectedMinutes: Int = 25,
    val selectedTag: String = "深度阅读",
    val isRunning: Boolean = false,
    val isBreakPhase: Boolean = false,
    val completedRounds: Int = 0,
    val startedAtElapsedMs: Long = 0L,
    val targetDurationSec: Int = 25 * 60,
    val displaySeconds: Int = 25 * 60
)

data class ChronoUiState(
    val coinBalanceMinutes: Int = 25,
    val debtMinutes: Int = 0,
    val totalFocusMinutes: Int = 0,
    val completedSessions: Int = 0,
    val dailyGoalMinutes: Int = 120,
    val todayFocusMinutes: Int = 0,
    val interestRatePercent: Int = 33,
    val pomodoroWorkMinutes: Int = 25,
    val pomodoroShortBreakMinutes: Int = 5,
    val pomodoroLongBreakMinutes: Int = 15,
    val strictMode: Boolean = true,
    val isFocusSessionActive: Boolean = false,
    val activePassUntilMillis: Long = 0L,
    val records: List<PawnRecord> = emptyList(),
    val sessions: List<FocusSessionLog> = emptyList(),
    val echoes: List<EchoNote> = emptyList(),
    val habits: List<HabitItem> = emptyList(),
    val tasks: List<TaskItem> = emptyList(),
    val blockRules: List<BlockRule> = emptyList(),
    val routines: List<RoutineSchedule> = emptyList()
) {
    val isOverdue: Boolean get() = debtMinutes >= 60
    val bestStreak: Int get() = habits.maxOfOrNull { it.streakDays } ?: 0
    fun activePassRemainingMinutes(nowMillis: Long = System.currentTimeMillis()): Int {
        val diff = activePassUntilMillis - nowMillis
        return if (diff > 0L) ((diff + 59_999L) / 60_000L).toInt() else 0
    }
}
