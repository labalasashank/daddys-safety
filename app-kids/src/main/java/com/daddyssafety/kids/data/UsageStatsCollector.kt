package com.daddyssafety.kids.data

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Process
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class LocalAppUsageItem(
    val packageName: String,
    val appLabel: String,
    val foregroundMillis: Long
)

data class LocalUsageSnapshot(
    val dateKey: String,
    val usageAccessGranted: Boolean,
    val installedLauncherAppCount: Int,
    val apps: List<LocalAppUsageItem>
) {
    val totalForegroundMillis: Long get() = apps.sumOf { it.foregroundMillis }
}

/**
 * Collects real installed launcher app inventory (PackageManager) and daily
 * foreground usage statistics (UsageStatsManager). Never fabricates activity.
 */
@Singleton
class UsageStatsCollector @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun collectToday(): LocalUsageSnapshot {
        val today = LocalDate.now()
        val dateKey = today.toString()
        val launcherApps = queryLauncherApps()
        val granted = hasUsageAccess()
        if (!granted) {
            return LocalUsageSnapshot(
                dateKey = dateKey,
                usageAccessGranted = false,
                installedLauncherAppCount = launcherApps.size,
                apps = launcherApps.entries
                    .sortedBy { it.value.lowercase() }
                    .map { LocalAppUsageItem(it.key, it.value, 0L) }
            )
        }

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        val startMs = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val endMs = System.currentTimeMillis()
        val statsMap = runCatching {
            usm?.queryAndAggregateUsageStats(startMs, endMs).orEmpty()
        }.getOrDefault(emptyMap())

        val combinedPackages = (launcherApps.keys + statsMap.keys)
            .filter { it != context.packageName && it.contains('.') }
            .distinct()

        val items = combinedPackages.map { pkg ->
            val label = launcherApps[pkg] ?: pkg.substringAfterLast('.')
            val fgMillis = statsMap[pkg]?.totalTimeInForeground?.coerceIn(0L, 86_400_000L) ?: 0L
            LocalAppUsageItem(
                packageName = pkg,
                appLabel = label,
                foregroundMillis = fgMillis
            )
        }.sortedWith(compareByDescending<LocalAppUsageItem> { it.foregroundMillis }.thenBy { it.appLabel.lowercase() })

        return LocalUsageSnapshot(
            dateKey = dateKey,
            usageAccessGranted = true,
            installedLauncherAppCount = launcherApps.size,
            apps = items
        )
    }

    fun currentBatteryPercent(): Int? {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return null
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return pct.takeIf { it in 0..100 }
    }

    private fun queryLauncherApps(): Map<String, String> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolved.associate { info ->
            val pkg = info.activityInfo.packageName
            val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
            pkg to label
        }
    }
}
