package io.chronopawn.focus.data

import android.content.Context
import io.chronopawn.focus.util.UsageMonitor
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.ceil

class PawnRepository(private val appContext: Context) {

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadState(): ChronoUiState {
        val todayKey = currentDayKey()
        val yesterdayKey = offsetDayKey(-1)
        val storedDay = prefs.getString(KEY_TODAY_DATE, todayKey)
        var todayFocus = prefs.getInt(KEY_TODAY_FOCUS, 0)
        var habits = loadHabits().ifEmpty { defaultHabits() }

        if (storedDay != todayKey) {
            todayFocus = 0
            habits = habits.map { h ->
                // 严格跨日校验：如果上次完成既不是今天也不是昨天，则连胜归零
                val keepStreak = h.lastCompletedDate == yesterdayKey || h.lastCompletedDate == todayKey
                h.copy(currentCount = 0, streakDays = if (keepStreak) h.streakDays else 0)
            }
            prefs.edit()
                .putString(KEY_TODAY_DATE, todayKey)
                .putInt(KEY_TODAY_FOCUS, 0)
                .putString(KEY_HABITS, serializeHabits(habits))
                .apply()
        }

        return ChronoUiState(
            coinBalanceMinutes = prefs.getInt(KEY_COINS, 25),
            debtMinutes = prefs.getInt(KEY_DEBT, 0),
            totalFocusMinutes = prefs.getInt(KEY_TOTAL_FOCUS, 0),
            completedSessions = prefs.getInt(KEY_SESSIONS_COUNT, 0),
            dailyGoalMinutes = prefs.getInt(KEY_DAILY_GOAL, 120),
            todayFocusMinutes = todayFocus,
            interestRatePercent = prefs.getInt(KEY_INTEREST_RATE, 33),
            pomodoroWorkMinutes = prefs.getInt(KEY_POMO_WORK, 25),
            pomodoroShortBreakMinutes = prefs.getInt(KEY_POMO_SHORT, 5),
            pomodoroLongBreakMinutes = prefs.getInt(KEY_POMO_LONG, 15),
            strictMode = prefs.getBoolean(KEY_STRICT_MODE, true),
            isFocusSessionActive = prefs.getBoolean(KEY_FOCUS_ACTIVE, false),
            activePassUntilMillis = prefs.getLong(KEY_PASS_UNTIL, 0L),
            records = loadRecords(),
            sessions = loadSessionLogs(),
            echoes = loadEchoes().ifEmpty { defaultEchoes() },
            habits = habits,
            tasks = loadTasks().ifEmpty { defaultTasks() },
            blockRules = loadBlockRules().ifEmpty { defaultBlockRules() },
            routines = loadRoutines().ifEmpty { defaultRoutines() }
        )
    }

    fun setFocusActive(active: Boolean) {
        prefs.edit().putBoolean(KEY_FOCUS_ACTIVE, active).apply()
    }

    /**
     * 完整拦截判定：
     * 1) 若持有当铺签发的有效「娱乐通行证」，则放行（非专注期间）
     * 2) 专注进行中且该 App 开启专注拦截 -> 拦截
     * 3) 命中任一开启中的定时日程 (Routine) -> 拦截
     * 4) 已授使用时长权限且今日用量 >= 每日配额 -> 拦截
     */
    fun getBlockReasonIfBlocked(packageName: String): String? {
        if (packageName.isBlank() || packageName == appContext.packageName) return null
        val state = loadState()
        val rule = state.blockRules.firstOrNull { it.enabled && it.packageName == packageName }
            ?: return null

        if (state.isFocusSessionActive && rule.blockDuringFocus) {
            return "正在专注蒸馏中，${rule.appName} 已锁定"
        }

        val nowMs = System.currentTimeMillis()
        if (state.activePassUntilMillis > nowMs) {
            return null // 持有有效娱乐通行证，放行
        }

        val cal = Calendar.getInstance()
        val nowMins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val matchedRoutine = state.routines.firstOrNull { r ->
            if (!r.enabled) return@firstOrNull false
            val start = r.startHour * 60 + r.startMinute
            val end = r.endHour * 60 + r.endMinute
            if (start <= end) nowMins in start..end else (nowMins >= start || nowMins <= end)
        }
        if (matchedRoutine != null) {
            return "处于日程「${matchedRoutine.name}」守护时段"
        }

        val usedToday = UsageMonitor.getTodayAppUsageMinutes(appContext, packageName)
        if (usedToday >= rule.dailyLimitMinutes) {
            return "${rule.appName} 今日已用 ${usedToday}m，达到 ${rule.dailyLimitMinutes}m 配额"
        }
        return null
    }

    fun recordIntercepted(packageName: String, reason: String) {
        prefs.edit()
            .putString(KEY_LAST_INTERCEPTED_PKG, packageName)
            .putString(KEY_LAST_INTERCEPTED_REASON, reason)
            .apply()
    }

    fun consumeIntercepted(): Pair<String, String> {
        val pkg = prefs.getString(KEY_LAST_INTERCEPTED_PKG, "") ?: ""
        val reason = prefs.getString(KEY_LAST_INTERCEPTED_REASON, "") ?: ""
        if (pkg.isNotEmpty()) {
            prefs.edit()
                .putString(KEY_LAST_INTERCEPTED_PKG, "")
                .putString(KEY_LAST_INTERCEPTED_REASON, "")
                .apply()
        }
        return pkg to reason
    }

    fun completeFocusSession(
        minutes: Int,
        tag: String,
        mode: FocusMode,
        echoText: String
    ): ChronoUiState {
        val safeMins = minutes.coerceAtLeast(1)
        val current = loadState()
        val repayAmount = minOf(current.debtMinutes, safeMins)
        val leftoverCoins = safeMins - repayAmount
        val newDebt = current.debtMinutes - repayAmount
        val newCoins = current.coinBalanceMinutes + leftoverCoins

        val updatedRecords = current.records.toMutableList()
        if (repayAmount > 0) {
            updatedRecords.add(0, PawnRecord(UUID.randomUUID().toString(), LedgerType.DEBT_REPAY, "专注清偿债务 · $tag", repayAmount, -repayAmount, System.currentTimeMillis()))
        }
        if (leftoverCoins > 0) {
            updatedRecords.add(0, PawnRecord(UUID.randomUUID().toString(), LedgerType.FOCUS_EARN, "${mode.label} · $tag", leftoverCoins, 0, System.currentTimeMillis()))
        }

        val updatedLogs = listOf(
            FocusSessionLog(UUID.randomUUID().toString(), currentDayKey(), tag, safeMins, mode, System.currentTimeMillis())
        ) + current.sessions

        val updatedEchoes = current.echoes.toMutableList()
        if (echoText.isNotBlank()) {
            updatedEchoes.add(0, EchoNote(UUID.randomUUID().toString(), echoText.trim(), tag, safeMins, System.currentTimeMillis()))
        }

        val newState = current.copy(
            coinBalanceMinutes = newCoins,
            debtMinutes = newDebt,
            totalFocusMinutes = current.totalFocusMinutes + safeMins,
            completedSessions = current.completedSessions + 1,
            todayFocusMinutes = current.todayFocusMinutes + safeMins,
            isFocusSessionActive = false,
            records = updatedRecords.take(150),
            sessions = updatedLogs.take(250),
            echoes = updatedEchoes.take(80)
        )
        saveState(newState)
        return newState
    }

    /**
     * 当铺兑换/典当：同时签发一张 N 分钟的「限时娱乐通行证」，让无障碍拦截放行。
     */
    fun pawnEntertainmentTime(minutes: Int, reason: String): ChronoUiState {
        val current = loadState()
        val usedCoins = minOf(current.coinBalanceMinutes, minutes)
        val borrowedBase = minutes - usedCoins
        val interest = if (borrowedBase > 0) ceil(borrowedBase * (current.interestRatePercent / 100.0)).toInt() else 0
        val debtAdded = borrowedBase + interest

        val updatedRecords = current.records.toMutableList()
        if (usedCoins > 0) {
            updatedRecords.add(0, PawnRecord(UUID.randomUUID().toString(), LedgerType.REDEEM_DIRECT, "现结通行证 · $reason", -usedCoins, 0, System.currentTimeMillis()))
        }
        if (debtAdded > 0) {
            updatedRecords.add(0, PawnRecord(UUID.randomUUID().toString(), LedgerType.PAWN_BORROW, "典当未来 · $reason (含息 ${interest}m)", -borrowedBase, debtAdded, System.currentTimeMillis()))
        }

        val baseMs = maxOf(System.currentTimeMillis(), current.activePassUntilMillis)
        val newPassUntil = baseMs + minutes * 60_000L

        val newState = current.copy(
            coinBalanceMinutes = current.coinBalanceMinutes - usedCoins,
            debtMinutes = current.debtMinutes + debtAdded,
            activePassUntilMillis = newPassUntil,
            records = updatedRecords.take(150)
        )
        saveState(newState)
        return newState
    }

    fun revokeActivePass(): ChronoUiState {
        val current = loadState().copy(activePassUntilMillis = 0L)
        saveState(current)
        return current
    }

    fun incrementHabit(habitId: String): ChronoUiState {
        val current = loadState()
        val todayKey = currentDayKey()
        val yesterdayKey = offsetDayKey(-1)
        var bonusCoins = 0
        val updatedRecords = current.records.toMutableList()

        val updatedHabits = current.habits.map { habit ->
            if (habit.id != habitId || habit.isDoneToday) return@map habit
            val newCount = habit.currentCount + 1
            val justFinished = newCount >= habit.targetCount
            val newStreak = if (justFinished) {
                when (habit.lastCompletedDate) {
                    todayKey -> habit.streakDays
                    yesterdayKey -> habit.streakDays + 1
                    else -> 1
                }
            } else habit.streakDays
            if (justFinished) {
                bonusCoins += habit.rewardCoins
                updatedRecords.add(0, PawnRecord(UUID.randomUUID().toString(), LedgerType.HABIT_REWARD, "习惯达成 · ${habit.title}", habit.rewardCoins, 0, System.currentTimeMillis()))
            }
            habit.copy(
                currentCount = newCount,
                streakDays = newStreak,
                lastCompletedDate = if (justFinished) todayKey else habit.lastCompletedDate
            )
        }

        val newState = current.copy(
            coinBalanceMinutes = current.coinBalanceMinutes + bonusCoins,
            habits = updatedHabits,
            records = updatedRecords.take(150)
        )
        saveState(newState)
        return newState
    }

    fun addHabit(title: String, targetCount: Int, unit: String, rewardCoins: Int): ChronoUiState {
        val current = loadState()
        val clean = title.trim()
        if (clean.isEmpty()) return current
        val updated = current.habits + HabitItem(UUID.randomUUID().toString(), clean, targetCount.coerceIn(1, 100), 0, unit.ifBlank { "次" }, 0, "", rewardCoins.coerceIn(1, 30))
        val newState = current.copy(habits = updated)
        saveState(newState)
        return newState
    }

    fun deleteHabit(habitId: String): ChronoUiState {
        val newState = loadState().let { it.copy(habits = it.habits.filterNot { h -> h.id == habitId }) }
        saveState(newState)
        return newState
    }

    fun toggleTask(taskId: String): ChronoUiState {
        val current = loadState()
        var coinDelta = 0
        val updatedRecords = current.records.toMutableList()
        val updatedTasks = current.tasks.map { task ->
            if (task.id != taskId) return@map task
            val nextDone = !task.isDone
            if (nextDone) {
                coinDelta += 5
                updatedRecords.add(0, PawnRecord(UUID.randomUUID().toString(), LedgerType.TASK_REWARD, "完成待办 · ${task.title}", 5, 0, System.currentTimeMillis()))
            }
            task.copy(isDone = nextDone)
        }
        val newState = current.copy(coinBalanceMinutes = current.coinBalanceMinutes + coinDelta, tasks = updatedTasks, records = updatedRecords.take(150))
        saveState(newState)
        return newState
    }

    fun addTask(title: String, priority: TaskPriority, estMinutes: Int): ChronoUiState {
        val current = loadState()
        val clean = title.trim()
        if (clean.isEmpty()) return current
        val newState = current.copy(tasks = listOf(TaskItem(UUID.randomUUID().toString(), clean, priority, estMinutes.coerceIn(5, 180))) + current.tasks)
        saveState(newState)
        return newState
    }

    fun deleteTask(taskId: String): ChronoUiState {
        val newState = loadState().let { it.copy(tasks = it.tasks.filterNot { t -> t.id == taskId }) }
        saveState(newState)
        return newState
    }

    fun toggleBlockRule(ruleId: String): ChronoUiState {
        val current = loadState()
        val newState = current.copy(blockRules = current.blockRules.map { if (it.id == ruleId) it.copy(enabled = !it.enabled) else it })
        saveState(newState)
        return newState
    }

    fun addBlockRule(appName: String, packageName: String, dailyLimit: Int): ChronoUiState {
        val current = loadState()
        val pkg = packageName.trim()
        if (appName.isBlank() || pkg.isBlank()) return current
        if (current.blockRules.any { it.packageName == pkg }) return current
        val updated = current.blockRules + BlockRule(UUID.randomUUID().toString(), appName.trim(), pkg, dailyLimit.coerceIn(5, 240), true, true)
        val newState = current.copy(blockRules = updated)
        saveState(newState)
        return newState
    }

    fun deleteBlockRule(ruleId: String): ChronoUiState {
        val newState = loadState().let { it.copy(blockRules = it.blockRules.filterNot { r -> r.id == ruleId }) }
        saveState(newState)
        return newState
    }

    fun toggleRoutine(routineId: String): ChronoUiState {
        val current = loadState()
        val newState = current.copy(routines = current.routines.map { if (it.id == routineId) it.copy(enabled = !it.enabled) else it })
        saveState(newState)
        return newState
    }

    fun addEcho(text: String, tag: String): ChronoUiState {
        val current = loadState()
        val clean = text.trim()
        if (clean.isEmpty()) return current
        val newState = current.copy(echoes = (listOf(EchoNote(UUID.randomUUID().toString(), clean, tag, 0, System.currentTimeMillis())) + current.echoes).take(80))
        saveState(newState)
        return newState
    }

    fun updateSettings(dailyGoal: Int, interestRate: Int, pomoWork: Int, pomoShort: Int, pomoLong: Int, strictMode: Boolean): ChronoUiState {
        val newState = loadState().copy(
            dailyGoalMinutes = dailyGoal.coerceIn(30, 600),
            interestRatePercent = interestRate.coerceIn(10, 100),
            pomodoroWorkMinutes = pomoWork.coerceIn(10, 90),
            pomodoroShortBreakMinutes = pomoShort.coerceIn(1, 30),
            pomodoroLongBreakMinutes = pomoLong.coerceIn(5, 60),
            strictMode = strictMode
        )
        saveState(newState)
        return newState
    }

    fun exportJsonBackup(): String {
        val state = loadState()
        return JSONObject().apply {
            put("version", 3)
            put("coins", state.coinBalanceMinutes)
            put("debt", state.debtMinutes)
            put("totalFocus", state.totalFocusMinutes)
            put("sessionsCount", state.completedSessions)
            put("dailyGoal", state.dailyGoalMinutes)
            put("interestRate", state.interestRatePercent)
            put("strictMode", state.strictMode)
            put("records", JSONArray(serializeRecords(state.records)))
            put("sessions", JSONArray(serializeSessionLogs(state.sessions)))
            put("echoes", JSONArray(serializeEchoes(state.echoes)))
            put("habits", JSONArray(serializeHabits(state.habits)))
            put("tasks", JSONArray(serializeTasks(state.tasks)))
            put("blockRules", JSONArray(serializeBlockRules(state.blockRules)))
            put("routines", JSONArray(serializeRoutines(state.routines)))
        }.toString(2)
    }

    fun importJsonBackup(rawJson: String): Result<ChronoUiState> = runCatching {
        val obj = JSONObject(rawJson)
        val current = loadState()
        val restored = current.copy(
            coinBalanceMinutes = obj.optInt("coins", current.coinBalanceMinutes),
            debtMinutes = obj.optInt("debt", current.debtMinutes),
            totalFocusMinutes = obj.optInt("totalFocus", current.totalFocusMinutes),
            completedSessions = obj.optInt("sessionsCount", current.completedSessions),
            dailyGoalMinutes = obj.optInt("dailyGoal", current.dailyGoalMinutes),
            interestRatePercent = obj.optInt("interestRate", current.interestRatePercent),
            strictMode = obj.optBoolean("strictMode", current.strictMode),
            records = obj.optJSONArray("records")?.let { parseRecords(it) } ?: current.records,
            sessions = obj.optJSONArray("sessions")?.let { parseSessionLogs(it) } ?: current.sessions,
            echoes = obj.optJSONArray("echoes")?.let { parseEchoes(it) } ?: current.echoes,
            habits = obj.optJSONArray("habits")?.let { parseHabits(it) } ?: current.habits,
            tasks = obj.optJSONArray("tasks")?.let { parseTasks(it) } ?: current.tasks,
            blockRules = obj.optJSONArray("blockRules")?.let { parseBlockRules(it) } ?: current.blockRules,
            routines = obj.optJSONArray("routines")?.let { parseRoutines(it) } ?: current.routines
        )
        saveState(restored)
        restored
    }

    fun clearAllData(): ChronoUiState {
        prefs.edit().clear().apply()
        return loadState()
    }

    private fun saveState(state: ChronoUiState) {
        prefs.edit()
            .putInt(KEY_COINS, state.coinBalanceMinutes)
            .putInt(KEY_DEBT, state.debtMinutes)
            .putInt(KEY_TOTAL_FOCUS, state.totalFocusMinutes)
            .putInt(KEY_SESSIONS_COUNT, state.completedSessions)
            .putInt(KEY_DAILY_GOAL, state.dailyGoalMinutes)
            .putInt(KEY_TODAY_FOCUS, state.todayFocusMinutes)
            .putString(KEY_TODAY_DATE, currentDayKey())
            .putInt(KEY_INTEREST_RATE, state.interestRatePercent)
            .putInt(KEY_POMO_WORK, state.pomodoroWorkMinutes)
            .putInt(KEY_POMO_SHORT, state.pomodoroShortBreakMinutes)
            .putInt(KEY_POMO_LONG, state.pomodoroLongBreakMinutes)
            .putBoolean(KEY_STRICT_MODE, state.strictMode)
            .putBoolean(KEY_FOCUS_ACTIVE, state.isFocusSessionActive)
            .putLong(KEY_PASS_UNTIL, state.activePassUntilMillis)
            .putString(KEY_RECORDS, serializeRecords(state.records))
            .putString(KEY_SESSION_LOGS, serializeSessionLogs(state.sessions))
            .putString(KEY_ECHOES, serializeEchoes(state.echoes))
            .putString(KEY_HABITS, serializeHabits(state.habits))
            .putString(KEY_TASKS, serializeTasks(state.tasks))
            .putString(KEY_BLOCK_RULES, serializeBlockRules(state.blockRules))
            .putString(KEY_ROUTINES, serializeRoutines(state.routines))
            .apply()
    }

    private fun serializeRecords(list: List<PawnRecord>): String = JSONArray().apply {
        list.forEach { put(JSONObject().apply { put("id", it.id); put("type", it.type.name); put("title", it.title); put("minutesDelta", it.minutesDelta); put("debtDelta", it.debtDelta); put("timestampMillis", it.timestampMillis) }) }
    }.toString()
    private fun loadRecords() = prefs.getString(KEY_RECORDS, null)?.let { runCatching { parseRecords(JSONArray(it)) }.getOrNull() } ?: emptyList()
    private fun parseRecords(arr: JSONArray) = buildList { for (i in 0 until arr.length()) { val o = arr.getJSONObject(i); add(PawnRecord(o.getString("id"), LedgerType.valueOf(o.getString("type")), o.getString("title"), o.getInt("minutesDelta"), o.getInt("debtDelta"), o.getLong("timestampMillis"))) } }

    private fun serializeSessionLogs(list: List<FocusSessionLog>): String = JSONArray().apply {
        list.forEach { put(JSONObject().apply { put("id", it.id); put("dateKey", it.dateKey); put("tag", it.tag); put("minutes", it.minutes); put("mode", it.mode.name); put("timestampMillis", it.timestampMillis) }) }
    }.toString()
    private fun loadSessionLogs() = prefs.getString(KEY_SESSION_LOGS, null)?.let { runCatching { parseSessionLogs(JSONArray(it)) }.getOrNull() } ?: emptyList()
    private fun parseSessionLogs(arr: JSONArray) = buildList { for (i in 0 until arr.length()) { val o = arr.getJSONObject(i); add(FocusSessionLog(o.getString("id"), o.getString("dateKey"), o.getString("tag"), o.getInt("minutes"), FocusMode.valueOf(o.getString("mode")), o.getLong("timestampMillis"))) } }

    private fun serializeEchoes(list: List<EchoNote>): String = JSONArray().apply {
        list.forEach { put(JSONObject().apply { put("id", it.id); put("text", it.text); put("tag", it.tag); put("focusMinutes", it.focusMinutes); put("timestampMillis", it.timestampMillis) }) }
    }.toString()
    private fun loadEchoes() = prefs.getString(KEY_ECHOES, null)?.let { runCatching { parseEchoes(JSONArray(it)) }.getOrNull() } ?: emptyList()
    private fun parseEchoes(arr: JSONArray) = buildList { for (i in 0 until arr.length()) { val o = arr.getJSONObject(i); add(EchoNote(o.getString("id"), o.getString("text"), o.getString("tag"), o.getInt("focusMinutes"), o.getLong("timestampMillis"))) } }

    private fun serializeHabits(list: List<HabitItem>): String = JSONArray().apply {
        list.forEach { put(JSONObject().apply { put("id", it.id); put("title", it.title); put("targetCount", it.targetCount); put("currentCount", it.currentCount); put("unit", it.unit); put("streakDays", it.streakDays); put("lastCompletedDate", it.lastCompletedDate); put("rewardCoins", it.rewardCoins) }) }
    }.toString()
    private fun loadHabits() = prefs.getString(KEY_HABITS, null)?.let { runCatching { parseHabits(JSONArray(it)) }.getOrNull() } ?: emptyList()
    private fun parseHabits(arr: JSONArray) = buildList { for (i in 0 until arr.length()) { val o = arr.getJSONObject(i); add(HabitItem(o.getString("id"), o.getString("title"), o.getInt("targetCount"), o.getInt("currentCount"), o.getString("unit"), o.getInt("streakDays"), o.optString("lastCompletedDate", ""), o.optInt("rewardCoins", 5))) } }

    private fun serializeTasks(list: List<TaskItem>): String = JSONArray().apply {
        list.forEach { put(JSONObject().apply { put("id", it.id); put("title", it.title); put("priority", it.priority.name); put("estimatedMinutes", it.estimatedMinutes); put("isDone", it.isDone); put("createdAtMillis", it.createdAtMillis) }) }
    }.toString()
    private fun loadTasks() = prefs.getString(KEY_TASKS, null)?.let { runCatching { parseTasks(JSONArray(it)) }.getOrNull() } ?: emptyList()
    private fun parseTasks(arr: JSONArray) = buildList { for (i in 0 until arr.length()) { val o = arr.getJSONObject(i); add(TaskItem(o.getString("id"), o.getString("title"), TaskPriority.valueOf(o.getString("priority")), o.getInt("estimatedMinutes"), o.getBoolean("isDone"), o.getLong("createdAtMillis"))) } }

    private fun serializeBlockRules(list: List<BlockRule>): String = JSONArray().apply {
        list.forEach { put(JSONObject().apply { put("id", it.id); put("appName", it.appName); put("packageName", it.packageName); put("dailyLimitMinutes", it.dailyLimitMinutes); put("blockDuringFocus", it.blockDuringFocus); put("enabled", it.enabled) }) }
    }.toString()
    private fun loadBlockRules() = prefs.getString(KEY_BLOCK_RULES, null)?.let { runCatching { parseBlockRules(JSONArray(it)) }.getOrNull() } ?: emptyList()
    private fun parseBlockRules(arr: JSONArray) = buildList { for (i in 0 until arr.length()) { val o = arr.getJSONObject(i); add(BlockRule(o.getString("id"), o.getString("appName"), o.getString("packageName"), o.getInt("dailyLimitMinutes"), o.getBoolean("blockDuringFocus"), o.getBoolean("enabled"))) } }

    private fun serializeRoutines(list: List<RoutineSchedule>): String = JSONArray().apply {
        list.forEach { put(JSONObject().apply { put("id", it.id); put("name", it.name); put("startHour", it.startHour); put("startMinute", it.startMinute); put("endHour", it.endHour); put("endMinute", it.endMinute); put("enabled", it.enabled) }) }
    }.toString()
    private fun loadRoutines() = prefs.getString(KEY_ROUTINES, null)?.let { runCatching { parseRoutines(JSONArray(it)) }.getOrNull() } ?: emptyList()
    private fun parseRoutines(arr: JSONArray) = buildList { for (i in 0 until arr.length()) { val o = arr.getJSONObject(i); add(RoutineSchedule(o.getString("id"), o.getString("name"), o.getInt("startHour"), o.getInt("startMinute"), o.getInt("endHour"), o.getInt("endMinute"), o.getBoolean("enabled"))) } }

    private fun defaultEchoes() = listOf(
        EchoNote("seed-1", "当你觉得“刷五分钟就停”时，其实只是想逃避前两分钟的阻力。", "清醒锚点", 25, System.currentTimeMillis()),
        EchoNote("seed-2", "做完再玩带来的轻松，比偷玩时的内疚爽十倍。", "未来留言", 40, System.currentTimeMillis())
    )
    private fun defaultHabits() = listOf(
        HabitItem("h-water", "喝水补给", 6, 0, "杯", 0, "", 5),
        HabitItem("h-read", "静心阅读 20 分钟", 1, 0, "次", 0, "", 10),
        HabitItem("h-sleep", "睡前远离手机", 1, 0, "次", 0, "", 8)
    )
    private fun defaultTasks() = listOf(
        TaskItem("t-1", "完成今天最难的一件事", TaskPriority.HIGH, 45),
        TaskItem("t-2", "整理桌面与学习清单", TaskPriority.MEDIUM, 15)
    )
    private fun defaultBlockRules() = listOf(
        BlockRule("b-douyin", "抖音", "com.ss.android.ugc.aweme", 30, true, true),
        BlockRule("b-bili", "哔哩哔哩", "tv.danmaku.bili", 45, true, false),
        BlockRule("b-xhs", "小红书", "com.xingin.xhs", 30, true, false),
        BlockRule("b-weibo", "微博", "com.sina.weibo", 20, true, false)
    )
    private fun defaultRoutines() = listOf(
        RoutineSchedule("r-morning", "上午深度专注", 9, 0, 12, 0, false),
        RoutineSchedule("r-sleep", "夜间睡眠守护", 23, 0, 7, 0, false)
    )

    private fun currentDayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private fun offsetDayKey(days: Int): String = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, days) }.let {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(it.time)
    }

    companion object {
        private const val PREFS_NAME = "chronopawn_v2_ledger"
        private const val KEY_COINS = "coins"
        private const val KEY_DEBT = "debt"
        private const val KEY_TOTAL_FOCUS = "total_focus"
        private const val KEY_SESSIONS_COUNT = "sessions_count"
        private const val KEY_DAILY_GOAL = "daily_goal"
        private const val KEY_TODAY_FOCUS = "today_focus"
        private const val KEY_TODAY_DATE = "today_date"
        private const val KEY_INTEREST_RATE = "interest_rate"
        private const val KEY_POMO_WORK = "pomo_work"
        private const val KEY_POMO_SHORT = "pomo_short"
        private const val KEY_POMO_LONG = "pomo_long"
        private const val KEY_STRICT_MODE = "strict_mode"
        private const val KEY_FOCUS_ACTIVE = "focus_active"
        private const val KEY_PASS_UNTIL = "pass_until"
        private const val KEY_LAST_INTERCEPTED_PKG = "last_intercepted_pkg"
        private const val KEY_LAST_INTERCEPTED_REASON = "last_intercepted_reason"
        private const val KEY_RECORDS = "records_json"
        private const val KEY_SESSION_LOGS = "session_logs_json"
        private const val KEY_ECHOES = "echoes_json"
        private const val KEY_HABITS = "habits_json"
        private const val KEY_TASKS = "tasks_json"
        private const val KEY_BLOCK_RULES = "block_rules_json"
        private const val KEY_ROUTINES = "routines_json"
    }
}
