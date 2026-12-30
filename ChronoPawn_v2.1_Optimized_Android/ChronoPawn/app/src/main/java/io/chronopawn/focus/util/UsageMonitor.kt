package io.chronopawn.focus.util

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import java.util.Calendar

data class InstalledAppEntry(
    val appName: String,
    val packageName: String
)

object UsageMonitor {

    fun hasUsagePermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getTodayTotalScreenMinutes(context: Context): Int? {
        if (!hasUsagePermission(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return null
        val stats = usm.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            startOfTodayMillis(),
            System.currentTimeMillis()
        ) ?: return 0
        return (stats.sumOf { it.totalTimeInForeground } / 60_000L).toInt()
    }

    fun getTodayAppUsageMinutes(context: Context, packageName: String): Int {
        if (!hasUsagePermission(context)) return 0
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return 0
        val stats = usm.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            startOfTodayMillis(),
            System.currentTimeMillis()
        ) ?: return 0
        val totalMs = stats.filter { it.packageName == packageName }.sumOf { it.totalTimeInForeground }
        return (totalMs / 60_000L).toInt()
    }

    fun queryLauncherApps(context: Context): List<InstalledAppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return runCatching {
            pm.queryIntentActivities(intent, 0)
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == context.packageName) return@mapNotNull null
                    val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                    InstalledAppEntry(label, pkg)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.appName.lowercase() }
        }.getOrDefault(emptyList())
    }

    private fun startOfTodayMillis(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
