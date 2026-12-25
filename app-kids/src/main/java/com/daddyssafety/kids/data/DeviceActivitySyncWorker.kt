package com.daddyssafety.kids.data

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.daddyssafety.core.data.local.EnrollmentPreferences
import com.daddyssafety.core.data.repository.ActivityEntryInput
import com.daddyssafety.core.data.repository.FamilyRepository
import com.daddyssafety.core.firebase.DeviceEnrollmentInspector
import com.daddyssafety.kids.BuildConfig
import com.daddyssafety.kids.admin.DaddySafetyDeviceAdminReceiver
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
interface KidsSyncEntryPoint {
    fun usageStatsCollector(): UsageStatsCollector
    fun enrollmentPreferences(): EnrollmentPreferences
    fun deviceEnrollmentInspector(): DeviceEnrollmentInspector
    fun familyRepository(): FamilyRepository
}

/**
 * Background WorkManager worker syncing real usage statistics, heartbeat, and
 * Device Owner app suspension (ONLY when actually provisioned as Device Owner).
 */
class DeviceActivitySyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, KidsSyncEntryPoint::class.java)
        val local = deps.enrollmentPreferences().state.first()
        if (!local.isEnrolled || local.childId.isNullOrBlank()) {
            return Result.success()
        }

        val collector = deps.usageStatsCollector()
        val inspector = deps.deviceEnrollmentInspector()
        val repo = deps.familyRepository()
        val isDeviceOwner = inspector.isDeviceOwner()

        repo.recordDeviceHeartbeat(
            batteryPercent = collector.currentBatteryPercent(),
            appVersion = BuildConfig.VERSION_NAME,
            isDeviceOwner = isDeviceOwner
        )

        val snapshot = collector.collectToday()
        if (snapshot.usageAccessGranted) {
            val entries = snapshot.apps
                .filter { it.foregroundMillis > 0L }
                .take(150)
                .map { ActivityEntryInput(it.packageName, it.appLabel, it.foregroundMillis) }
            if (entries.isNotEmpty()) {
                repo.submitDeviceActivity(snapshot.dateKey, entries)
            }
        }

        // Fetch authoritative family state once for restrictions, reminders, and authorized device commands.
        val bundle = repo.fetchFamilyState().getOrNull()

        // Flush any queued offline "I'm Safe!" check-ins or SOS alerts.
        flushOfflineQueue(applicationContext, repo)

        // Evaluate transparent local reminders (daily limit, warning, Study/Bedtime, break intervals).
        val policy = bundle?.policies?.firstOrNull { it.childId == local.childId }
        if (policy != null && snapshot.usageAccessGranted) {
            KidsReminderHelper.evaluateAndNotify(applicationContext, policy, snapshot.totalForegroundMillis)
            val remaining = com.daddyssafety.core.model.ScreenTimeCalculator.remainingMinutes(
                policy.dailyLimitMinutes,
                snapshot.totalForegroundMillis
            )
            com.daddyssafety.kids.widget.KidsStatusWidgetProvider.saveAndRefresh(
                applicationContext,
                "${remaining}m left today",
                "Limit ${policy.dailyLimitMinutes}m • Tap for Check-In / SOS"
            )
        }

        // Detect newly installed / removed launcher apps compared to previous baseline snapshot.
        checkInstalledAppDelta(repo, snapshot)

        // Apply supported app suspension AND un-suspension ONLY in Advanced Supervision (Device Owner).
        if (isDeviceOwner && bundle != null) {
            val restrictions = bundle.restrictions.filter {
                it.childId == local.childId && it.packageName != applicationContext.packageName
            }
            val blockedPackages = restrictions.filter { !it.allowed }.map { it.packageName }.toTypedArray()
            val allowedPackages = restrictions.filter { it.allowed }.map { it.packageName }.toTypedArray()
            val dpm = applicationContext.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val admin = ComponentName(applicationContext, DaddySafetyDeviceAdminReceiver::class.java)
            if (blockedPackages.isNotEmpty()) {
                runCatching { dpm.setPackagesSuspended(admin, blockedPackages, true) }
            }
            if (allowedPackages.isNotEmpty()) {
                runCatching { dpm.setPackagesSuspended(admin, allowedPackages, false) }
            }
        }

        // Execute authorized LOCK_NOW commands only when provisioned as Device Owner.
        val pendingLocks = bundle?.deviceCommands
            ?.filter { it.deviceId == local.deviceId && it.commandType == "LOCK_NOW" && it.status == "PENDING" }
            .orEmpty()
        if (pendingLocks.isNotEmpty()) {
            val dpm = applicationContext.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            pendingLocks.forEach { cmd ->
                if (isDeviceOwner) {
                    val locked = runCatching { dpm.lockNow(); true }.getOrDefault(false)
                    repo.ackDeviceCommand(cmd.id, if (locked) "EXECUTED" else "FAILED")
                } else {
                    repo.ackDeviceCommand(cmd.id, "UNSUPPORTED")
                }
            }
        }

        return Result.success()
    }

    private suspend fun checkInstalledAppDelta(
        repo: FamilyRepository,
        snapshot: LocalUsageSnapshot
    ) {
        val currentPkgs = snapshot.apps.map { it.packageName }.toSet()
        if (currentPkgs.isEmpty()) return

        val prefs = applicationContext.getSharedPreferences(PKG_PREFS_NAME, Context.MODE_PRIVATE)
        val previous = prefs.getStringSet(KEY_KNOWN_PACKAGES, null)
        if (previous == null) {
            prefs.edit().putStringSet(KEY_KNOWN_PACKAGES, currentPkgs).apply()
            return
        }

        val added = (currentPkgs - previous).take(3)
        val removed = (previous - currentPkgs).take(3)
        val labelMap = snapshot.apps.associate { it.packageName to it.appLabel }

        added.forEach { pkg ->
            val label = labelMap[pkg] ?: pkg
            runCatching {
                repo.sendParentNotification(
                    category = "APP_INSTALLED",
                    title = "New App Installed",
                    body = "$label ($pkg) was added on the child device."
                )
            }
        }
        removed.forEach { pkg ->
            runCatching {
                repo.sendParentNotification(
                    category = "APP_REMOVED",
                    title = "App Removed",
                    body = "$pkg was uninstalled from the child device."
                )
            }
        }

        if (added.isNotEmpty() || removed.isNotEmpty()) {
            prefs.edit().putStringSet(KEY_KNOWN_PACKAGES, currentPkgs).apply()
        }
    }

    companion object {
        private const val PKG_PREFS_NAME = "daddys_safety_pkg_snapshot"
        private const val KEY_KNOWN_PACKAGES = "known_packages"
        private const val UNIQUE_WORK_NAME = "daddys_safety_activity_sync"
        private const val IMMEDIATE_WORK_NAME = "daddys_safety_immediate_sync"

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<DeviceActivitySyncWorker>(1, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        /** Triggers an immediate one-shot sync (e.g., from an FCM push wake nudge). */
        fun runImmediateSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<DeviceActivitySyncWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        suspend fun flushOfflineQueue(context: Context, repo: FamilyRepository): Int {
            val pending = OfflineActionQueue.getAll(context)
            if (pending.isEmpty()) return 0
            val succeeded = mutableSetOf<String>()
            pending.forEach { item ->
                val ok = if (item.type == "SOS") {
                    repo.triggerSos(item.latitude, item.longitude).isSuccess
                } else {
                    repo.sendParentNotification("SAFE_CHECK_IN", item.title, item.body).isSuccess
                }
                if (ok) succeeded.add(item.id)
            }
            OfflineActionQueue.removeByIds(context, succeeded)
            return succeeded.size
        }
    }
}
