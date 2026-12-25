package com.daddyssafety.kids.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.net.VpnService
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import com.daddyssafety.kids.data.SafetyDnsVpnService
import com.daddyssafety.kids.data.ScreenShareConsentService
import com.daddyssafety.core.model.MonitoringSessionType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreTime
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.Color
import com.daddyssafety.core.designsystem.components.BannerTone
import com.daddyssafety.core.designsystem.components.CapabilityBadge
import com.daddyssafety.core.designsystem.components.StatusBanner
import com.daddyssafety.core.model.FocusStatus
import com.daddyssafety.core.model.FocusStatusCalculator
import com.daddyssafety.core.designsystem.components.CapabilityRow
import com.daddyssafety.core.designsystem.components.GlassCard
import com.daddyssafety.core.designsystem.components.GradientHeroCard
import com.daddyssafety.core.designsystem.components.HonestEmptyStateCard
import com.daddyssafety.core.designsystem.components.MetricTile
import com.daddyssafety.core.designsystem.components.PrimaryActionButton
import com.daddyssafety.core.designsystem.components.ScreenTimeRingChart
import com.daddyssafety.core.designsystem.components.SecondaryActionButton
import com.daddyssafety.core.designsystem.components.SectionHeader
import com.daddyssafety.core.designsystem.components.ShieldLogo
import com.daddyssafety.core.designsystem.theme.SafetyTheme
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.daddyssafety.core.model.HealthyHabitsCalculator
import java.time.LocalDate
import com.daddyssafety.core.model.BrandInfo
import com.daddyssafety.core.model.CapabilityState
import com.daddyssafety.core.model.MonitoringSessionState
import com.daddyssafety.core.model.ScreenTimeCalculator
import com.daddyssafety.kids.navigation.KidsDestination
import com.daddyssafety.kids.ui.KidsShellUiState
import java.time.LocalTime

@Composable
fun KidsHomeScreen(
    uiState: KidsShellUiState,
    onNavigate: (KidsDestination) -> Unit,
    onCheckInSafe: () -> Unit = {}
) {
    val c = SafetyTheme.colors
    val usedMillis = uiState.usageSnapshot?.totalForegroundMillis ?: 0L
    val usedMin = ScreenTimeCalculator.usedMinutes(usedMillis)
    val limitMin = uiState.screenTimePolicy?.dailyLimitMinutes ?: 120
    val nowMinute = LocalTime.now().let { it.hour * 60 + it.minute }
    val focusStatus = FocusStatusCalculator.evaluate(uiState.screenTimePolicy, usedMillis, nowMinute)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        uiState.errorMessage?.let { err -> item { StatusBanner(Icons.Rounded.WarningAmber, err, BannerTone.ERROR) } }
        uiState.statusMessage?.let { msg -> item { StatusBanner(Icons.Rounded.CheckCircle, msg, BannerTone.SUCCESS) } }
        if (uiState.pendingOfflineCount > 0) {
            item {
                StatusBanner(
                    icon = Icons.Rounded.Sync,
                    message = "${uiState.pendingOfflineCount} offline alert(s) queued — will auto-send when reconnected.",
                    tone = BannerTone.WARNING
                )
            }
        }

        item {
            GradientHeroCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ShieldLogo(size = 52.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = BrandInfo.KIDS_APP_NAME,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            text = BrandInfo.TAGLINE,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFDDD6FE)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Transparent supervision only — no hidden tracking, no silent camera, mic, or screen capture. You can always see every permission and safety rule here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFE2E8F0)
                )
                Spacer(modifier = Modifier.height(12.dp))
                PrimaryActionButton(
                    text = "I'm Safe — Check In",
                    onClick = onCheckInSafe,
                    enabled = !uiState.isBusy && uiState.localEnrollment.isEnrolled,
                    icon = Icons.Rounded.CheckCircle,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (uiState.screenTimePolicy != null) {
            item {
                val tone = when (focusStatus) {
                    FocusStatus.PAUSE_OVERRIDE, FocusStatus.LIMIT_REACHED -> BannerTone.ERROR
                    FocusStatus.BEDTIME, FocusStatus.STUDY_TIME, FocusStatus.WARNING -> BannerTone.WARNING
                    FocusStatus.NORMAL -> BannerTone.SUCCESS
                }
                StatusBanner(
                    icon = Icons.Rounded.Schedule,
                    message = "${focusStatus.label} — ${focusStatus.summary}",
                    tone = tone
                )
            }
        }

        if (uiState.usageSnapshot?.usageAccessGranted == true) {
            item {
                val habitSummary = HealthyHabitsCalculator.evaluateStreak(
                    dailyTotals = listOf(LocalDate.now().toString() to usedMillis),
                    dailyLimitMinutes = limitMin
                )
                GlassCard(onClick = { onNavigate(KidsDestination.MY_SCREEN_TIME) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ScreenTimeRingChart(
                            usedMinutes = usedMin,
                            limitMinutes = limitMin,
                            centerTitle = ScreenTimeCalculator.formatDuration(usedMillis),
                            centerSubtitle = "of ${limitMin}m",
                            size = 118.dp
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("My Screen Time Today", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                            Text(
                                text = "${ScreenTimeCalculator.remainingMinutes(limitMin, usedMillis)} min remaining",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary
                            )
                            Text(
                                text = "Habit: ${habitSummary.badgeTitle}",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.safe
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    icon = Icons.Rounded.VerifiedUser,
                    label = "Management",
                    value = if (uiState.isDeviceOwner) "Owner" else "Standard",
                    sublabel = uiState.enrollmentMode.displayName,
                    accentColor = c.primaryBlue,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    icon = Icons.Rounded.PrivacyTip,
                    label = "Permissions",
                    value = "${uiState.grantedCount} / ${uiState.permissions.size}",
                    sublabel = "Live OS status",
                    accentColor = c.safe,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            SectionHeader(
                title = "Quick Navigation",
                subtitle = "Check your live status and transparency controls"
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CapabilityRow(
                    icon = Icons.Rounded.PrivacyTip,
                    title = "Privacy & Permissions",
                    description = "Inspect all ${uiState.permissions.size} real Android permission states and open OS settings.",
                    state = CapabilityState.IMPLEMENTED,
                    onClick = { onNavigate(KidsDestination.PRIVACY_PERMISSIONS) }
                )
                CapabilityRow(
                    icon = Icons.Rounded.Shield,
                    title = "Safety Status",
                    description = "Live DevicePolicyManager and Firebase backend detection.",
                    state = CapabilityState.IMPLEMENTED,
                    onClick = { onNavigate(KidsDestination.SAFETY_STATUS) }
                )
                CapabilityRow(
                    icon = Icons.Rounded.Schedule,
                    title = "My Screen Time",
                    description = "View your real daily screen time, study schedule, and bedtime window.",
                    state = if (uiState.usageSnapshot?.usageAccessGranted == true) CapabilityState.IMPLEMENTED else CapabilityState.PERMISSION_REQUIRED,
                    onClick = { onNavigate(KidsDestination.MY_SCREEN_TIME) }
                )
                CapabilityRow(
                    icon = Icons.Rounded.Emergency,
                    title = "Emergency SOS",
                    description = "Alert your parents immediately with a 5-second accidental-tap cancel timer.",
                    state = if (uiState.localEnrollment.isEnrolled) CapabilityState.IMPLEMENTED else CapabilityState.NOT_CONFIGURED,
                    onClick = { onNavigate(KidsDestination.EMERGENCY_SOS) }
                )
            }
        }
    }
}

@Composable
fun MyScreenTimeScreen(
    uiState: KidsShellUiState,
    onSyncNow: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenRequests: () -> Unit = {}
) {
    val c = SafetyTheme.colors
    val snapshot = uiState.usageSnapshot
    val policy = uiState.screenTimePolicy
    val nowMinute = LocalTime.now().let { it.hour * 60 + it.minute }
    val studyActive = ScreenTimeCalculator.isMinuteInWindow(
        nowMinute,
        policy?.studyStartMinutesFromMidnight,
        policy?.studyEndMinutesFromMidnight
    )
    val bedtimeActive = ScreenTimeCalculator.isMinuteInWindow(
        nowMinute,
        policy?.bedtimeStartMinutesFromMidnight,
        policy?.bedtimeEndMinutesFromMidnight
    )
    val usedMillis = snapshot?.totalForegroundMillis ?: 0L
    val limitMinutes = policy?.dailyLimitMinutes ?: 120
    val remaining = ScreenTimeCalculator.remainingMinutes(limitMinutes, usedMillis)
    val progress = if (limitMinutes > 0) (ScreenTimeCalculator.usedMinutes(usedMillis).toFloat() / limitMinutes).coerceIn(0f, 1f) else 0f

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        uiState.errorMessage?.let { err ->
            item { GlassCard { Text(err, style = MaterialTheme.typography.bodySmall, color = c.alert) } }
        }
        uiState.statusMessage?.let { msg ->
            item { GlassCard { Text(msg, style = MaterialTheme.typography.bodySmall, color = c.safe) } }
        }

        if (snapshot?.usageAccessGranted != true) {
            item {
                HonestEmptyStateCard(
                    icon = Icons.Rounded.WarningAmber,
                    title = "Usage Access Permission Needed",
                    description = "Grant Usage Access in Privacy & Permissions so Daddy's Safety Kids can measure your real daily screen time using UsageStatsManager.",
                    badgeState = CapabilityState.PERMISSION_REQUIRED
                )
                Spacer(modifier = Modifier.height(10.dp))
                PrimaryActionButton(
                    text = "Open Privacy & Permissions",
                    onClick = onOpenPrivacy,
                    icon = Icons.Rounded.PrivacyTip,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            item {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Today's Screen Time", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                        CapabilityBadge(state = CapabilityState.IMPLEMENTED)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = ScreenTimeCalculator.formatDuration(usedMillis),
                        style = MaterialTheme.typography.displaySmall,
                        color = c.cyan
                    )
                    Text(
                        text = if (policy != null) {
                            "Remaining: ${remaining}m of ${policy.dailyLimitMinutes}m daily limit"
                        } else {
                            "No parent policy synced yet (default display only)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                    if (policy != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            color = if (remaining <= policy.warningThresholdMinutes) c.alert else c.primaryBlue,
                            trackColor = c.cardElevated,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryActionButton(
                            text = "Sync Now",
                            onClick = onSyncNow,
                            enabled = !uiState.isBusy,
                            icon = Icons.Rounded.Sync,
                            modifier = Modifier.weight(1f)
                        )
                        PrimaryActionButton(
                            text = "Ask +Time",
                            onClick = onOpenRequests,
                            enabled = !uiState.isBusy,
                            icon = Icons.Rounded.MoreTime,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (policy != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        icon = Icons.Rounded.Schedule,
                        label = "Study Mode",
                        value = if (studyActive) "Active" else "Off",
                        sublabel = if (policy.studyStartMinutesFromMidnight != null && policy.studyEndMinutesFromMidnight != null) {
                            "${ScreenTimeCalculator.formatMinuteOfDay(policy.studyStartMinutesFromMidnight!!)} – ${ScreenTimeCalculator.formatMinuteOfDay(policy.studyEndMinutesFromMidnight!!)}"
                        } else "Not scheduled",
                        accentColor = if (studyActive) c.warn else c.primaryBlue,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        icon = Icons.Rounded.Shield,
                        label = "Bedtime",
                        value = if (bedtimeActive) "Active" else "Off",
                        sublabel = if (policy.bedtimeStartMinutesFromMidnight != null && policy.bedtimeEndMinutesFromMidnight != null) {
                            "${ScreenTimeCalculator.formatMinuteOfDay(policy.bedtimeStartMinutesFromMidnight!!)} – ${ScreenTimeCalculator.formatMinuteOfDay(policy.bedtimeEndMinutesFromMidnight!!)}"
                        } else "Not scheduled",
                        accentColor = if (bedtimeActive) c.purple else c.cyan,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun AppRestrictionsScreen(
    uiState: KidsShellUiState,
    onSyncNow: () -> Unit
) {
    val c = SafetyTheme.colors
    val context = LocalContext.current
    val snapshot = uiState.usageSnapshot
    val restrictionMap = uiState.appRestrictions.associateBy { it.packageName }
    val vpnRunning by SafetyDnsVpnService.isRunning.collectAsState()
    val blockedCount by SafetyDnsVpnService.blockedCount.collectAsState()

    val startVpn: () -> Unit = {
        val allows = ArrayList(uiState.webFilterRules.filter { it.action == "ALLOW" }.map { it.domain })
        val blocks = ArrayList(uiState.webFilterRules.filter { it.action == "BLOCK" }.map { it.domain })
        val intent = Intent(context, SafetyDnsVpnService::class.java).apply {
            action = SafetyDnsVpnService.ACTION_START
            putStringArrayListExtra(SafetyDnsVpnService.EXTRA_ALLOW_DOMAINS, allows)
            putStringArrayListExtra(SafetyDnsVpnService.EXTRA_BLOCK_DOMAINS, blocks)
        }
        runCatching { androidx.core.content.ContextCompat.startForegroundService(context, intent) }
    }

    val vpnPrepareLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            startVpn()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            GlassCard {
                Text("Installed Apps & Rules", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (uiState.isDeviceOwner) {
                        "Advanced Supervision active: restricted apps can be suspended via DevicePolicyManager."
                    } else {
                        "Standard Supervision: rules are displayed transparently as reminders. OS-level app suspension requires Device Owner provisioning."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                SecondaryActionButton(
                    text = "Refresh & Sync Apps",
                    onClick = onSyncNow,
                    enabled = !uiState.isBusy,
                    icon = Icons.Rounded.Sync,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (snapshot == null || snapshot.apps.isEmpty()) {
            item {
                HonestEmptyStateCard(
                    icon = Icons.Rounded.Apps,
                    title = "No Launcher Apps Listed",
                    description = "Unable to enumerate launcher apps or Usage Access is not yet granted.",
                    badgeState = CapabilityState.PERMISSION_REQUIRED
                )
            }
        } else {
            item {
                SectionHeader(
                    title = "Apps on This Device (${snapshot.apps.size})",
                    subtitle = if (snapshot.usageAccessGranted) "Sorted by today's real UsageStatsManager time" else "Usage Access off — showing installed inventory only"
                )
            }
            items(snapshot.apps.take(40), key = { it.packageName }) { app ->
                val rule = restrictionMap[app.packageName]
                val blocked = rule?.allowed == false
                val iconBitmap = remember(app.packageName) {
                    runCatching {
                        context.packageManager.getApplicationIcon(app.packageName).toBitmap(96, 96).asImageBitmap()
                    }.getOrNull()
                }
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (iconBitmap != null) {
                            Image(
                                bitmap = iconBitmap,
                                contentDescription = app.appLabel,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        } else {
                            androidx.compose.material3.Icon(
                                imageVector = Icons.Rounded.Apps,
                                contentDescription = app.appLabel,
                                tint = c.cyan,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.appLabel, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                            Text(
                                text = "${app.packageName} • Today: ${ScreenTimeCalculator.formatDuration(app.foregroundMillis)}" +
                                    (rule?.dailyLimitMinutes?.let { " • Limit: ${it}m" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary
                            )
                        }
                        CapabilityBadge(
                            state = when {
                                blocked && uiState.isDeviceOwner -> CapabilityState.UNAVAILABLE
                                blocked -> CapabilityState.DEVICE_OWNER_REQUIRED
                                else -> CapabilityState.IMPLEMENTED
                            }
                        )
                    }
                }
            }
        }
        if (uiState.webFilterRules.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Website Rules (${uiState.webFilterRules.size})",
                    subtitle = "Configured transparently by your parents"
                )
            }
            items(uiState.webFilterRules, key = { it.id }) { rule ->
                CapabilityRow(
                    icon = Icons.Rounded.Shield,
                    title = rule.domain,
                    description = "Rule: ${rule.action}",
                    state = if (rule.action == "BLOCK") CapabilityState.UNAVAILABLE else CapabilityState.IMPLEMENTED
                )
            }
        }
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Transparent Web Filter (Local DNS)",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    CapabilityBadge(
                        state = if (vpnRunning) CapabilityState.IMPLEMENTED else CapabilityState.PARTIAL
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (vpnRunning) {
                        "Active • Android VPN key icon is visible • Blocked $blockedCount domain query(s). Only DNS lookups are filtered; zero TLS inspection."
                    } else {
                        "Opt-in local DNS filter enforcing family domain rules with \$0 paid servers. Requires Android VPN system consent."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (vpnRunning) {
                    SecondaryActionButton(
                        text = "Turn Off Web Filter",
                        onClick = {
                            val stopIntent = Intent(context, SafetyDnsVpnService::class.java).apply {
                                action = SafetyDnsVpnService.ACTION_STOP
                            }
                            runCatching { context.startService(stopIntent) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    PrimaryActionButton(
                        text = "Enable Transparent Web Filter",
                        onClick = {
                            val prep = VpnService.prepare(context)
                            if (prep != null) vpnPrepareLauncher.launch(prep)
                            else startVpn()
                        },
                        icon = Icons.Rounded.Shield,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun SafetyStatusScreen(
    uiState: KidsShellUiState,
    onRefresh: () -> Unit,
    onOpenScanner: () -> Unit,
    onClearDeviceOwner: () -> Unit,
    onClearLocalEnrollment: () -> Unit,
    onToggleLocationSharing: (Boolean) -> Unit,
    onRespondSession: (String, Boolean) -> Unit = { _, _ -> },
    onActivateSession: (String, String) -> Unit = { _, _ -> },
    onEndSession: (String) -> Unit = {}
) {
    val c = SafetyTheme.colors
    val context = LocalContext.current
    var pendingSessionId by remember { mutableStateOf<String?>(null) }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val sid = pendingSessionId
        pendingSessionId = null
        if (sid != null && result.resultCode == Activity.RESULT_OK) {
            onActivateSession(sid, ScreenShareConsentService.TYPE_SCREEN_SHARE)
        }
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val sid = pendingSessionId
        pendingSessionId = null
        if (sid != null && grants[Manifest.permission.CAMERA] == true && grants[Manifest.permission.RECORD_AUDIO] == true) {
            onActivateSession(sid, ScreenShareConsentService.TYPE_VIDEO_AUDIO_CALL)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (uiState.monitoringSessions.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Monitoring Session Requests",
                    subtitle = "You always approve or stop screen-sharing & call requests"
                )
            }
            items(uiState.monitoringSessions.take(5), key = { it.id }) { session ->
                GlassCard {
                    Text(
                        text = "${session.type.name.replace('_', ' ')} • ${session.state.name}",
                        style = MaterialTheme.typography.titleSmall,
                        color = c.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    if (session.state == MonitoringSessionState.REQUESTED) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryActionButton(
                                text = "Approve",
                                onClick = {
                                    pendingSessionId = session.id
                                    if (session.type == MonitoringSessionType.VIDEO_AUDIO_CALL) {
                                        callPermissionLauncher.launch(
                                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                        )
                                    } else {
                                        val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                        screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
                                    }
                                },
                                enabled = !uiState.isBusy,
                                modifier = Modifier.weight(1f)
                            )
                            SecondaryActionButton(
                                text = "Decline",
                                onClick = { onRespondSession(session.id, false) },
                                enabled = !uiState.isBusy,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else if (session.state == MonitoringSessionState.ACCEPTED || session.state == MonitoringSessionState.ACTIVE) {
                        SecondaryActionButton(
                            text = "Stop Session Immediately",
                            onClick = { onEndSession(session.id) },
                            enabled = !uiState.isBusy,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
        uiState.errorMessage?.let { err ->
            item {
                GlassCard {
                    Text(text = err, style = MaterialTheme.typography.bodySmall, color = c.alert)
                }
            }
        }
        uiState.statusMessage?.let { msg ->
            item {
                GlassCard {
                    Text(text = msg, style = MaterialTheme.typography.bodySmall, color = c.safe)
                }
            }
        }

        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (uiState.localEnrollment.isEnrolled) "Paired with Family" else "Device Pairing (QR)",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    CapabilityBadge(
                        state = if (uiState.localEnrollment.isEnrolled) CapabilityState.IMPLEMENTED
                        else CapabilityState.PARTIAL
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (uiState.localEnrollment.isEnrolled) {
                    Text(
                        text = "Child: ${uiState.localEnrollment.childName.orEmpty().ifBlank { "Child Device" }}",
                        style = MaterialTheme.typography.titleSmall,
                        color = c.cyan
                    )
                    Text(
                        text = "Family ID: ${uiState.localEnrollment.familyId?.take(10)}… • Device ID: ${uiState.localEnrollment.deviceId?.take(10)}…",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Supervised by your family. Only the Primary Parent can revoke or unenroll this device from Daddy's Safety Parent.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                } else {
                    Text(
                        text = "Scan the single-use expiring QR code from Daddy's Safety Parent → Children to link this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    PrimaryActionButton(
                        text = "Scan Parent Pairing QR",
                        onClick = onOpenScanner,
                        enabled = !uiState.isBusy && uiState.firebaseStatus.isConfigured,
                        icon = Icons.Rounded.QrCodeScanner,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Live Management Status",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    CapabilityBadge(
                        state = if (uiState.isDeviceOwner) CapabilityState.IMPLEMENTED else CapabilityState.PARTIAL
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = uiState.deviceSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.cyan
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Detected Mode: ${uiState.enrollmentMode.displayName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary
                )
                Text(
                    text = uiState.enrollmentMode.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Device Owner: ${uiState.isDeviceOwner} • Profile Owner: ${uiState.isProfileOwner}",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Firebase: ${uiState.firebaseStatus.detail}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (uiState.firebaseStatus.isConfigured) c.safe else c.warn
                )
                Spacer(modifier = Modifier.height(12.dp))
                SecondaryActionButton(
                    text = "Re-scan Device Status",
                    onClick = onRefresh,
                    icon = Icons.Rounded.Refresh,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        androidx.compose.material3.Icon(
                            Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = c.cyan
                        )
                        Text("Consent-Based Location", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    }
                    Switch(
                        checked = uiState.locationSharingEnabled,
                        onCheckedChange = onToggleLocationSharing,
                        enabled = !uiState.isBusy && uiState.localEnrollment.isEnrolled
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = uiState.lastSharedCoords
                        ?: if (uiState.localEnrollment.isEnrolled) "Off — parents cannot see your location until you enable this."
                        else "Pair this device first to enable optional location sharing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
            }
        }

        item {
            GlassCard {
                Text(
                    text = "Advanced Supervision (Device Owner)",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Ordinary app permissions do NOT grant Device Owner mode. Android enterprise provisioning (usually requiring factory reset on an existing phone) or ADB setup on a clean device is required:",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "adb shell dpm set-device-owner ${uiState.packageName}/com.daddyssafety.kids.admin.DaddySafetyDeviceAdminReceiver",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.cyan
                )
                if (uiState.isDeviceOwner) {
                    Spacer(modifier = Modifier.height(12.dp))
                    SecondaryActionButton(
                        text = "Remove Device Owner Safely",
                        onClick = onClearDeviceOwner,
                        icon = Icons.Rounded.Lock,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun RequestsScreen(
    uiState: KidsShellUiState,
    onSubmitRequest: (Int, String) -> Unit
) {
    val c = SafetyTheme.colors
    var selectedMinutes by remember { mutableIntStateOf(15) }
    var reason by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        uiState.errorMessage?.let { err ->
            item { GlassCard { Text(err, style = MaterialTheme.typography.bodySmall, color = c.alert) } }
        }
        uiState.statusMessage?.let { msg ->
            item { GlassCard { Text(msg, style = MaterialTheme.typography.bodySmall, color = c.safe) } }
        }

        item {
            GlassCard {
                Text("Ask for Extra Screen Time", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Parents receive your request in Alerts and can approve or decline. If approved, your daily limit updates automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60).forEach { mins ->
                        FilterChip(
                            selected = selectedMinutes == mins,
                            onClick = { selectedMinutes = mins },
                            label = { Text("+${mins}m") }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason (optional, e.g., homework)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.primaryBlue,
                        unfocusedBorderColor = c.border,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                PrimaryActionButton(
                    text = "Send Request (+${selectedMinutes}m)",
                    onClick = {
                        onSubmitRequest(selectedMinutes, reason)
                        reason = ""
                    },
                    enabled = !uiState.isBusy && uiState.localEnrollment.isEnrolled,
                    icon = Icons.Rounded.MoreTime,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            CapabilityRow(
                icon = Icons.Rounded.Shield,
                title = "Visible Screen Sharing & Calls",
                description = "MediaProjection foreground consent service is prepared. Real-time cross-network video relay requires a WebRTC signaling/TURN server (outside free tier).",
                state = CapabilityState.PARTIAL
            )
        }
    }
}

@Composable
fun EmergencySosScreen(
    uiState: KidsShellUiState,
    onTriggerSos: () -> Unit,
    onCancelSos: () -> Unit
) {
    val c = SafetyTheme.colors
    val context = LocalContext.current
    var countdown by remember { mutableIntStateOf(0) }
    var counting by remember { mutableStateOf(false) }

    LaunchedEffect(counting) {
        if (counting) {
            countdown = 5
            while (countdown > 0 && counting) {
                delay(1000L)
                countdown -= 1
            }
            if (counting && countdown == 0) {
                counting = false
                onTriggerSos()
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        uiState.errorMessage?.let { err ->
            item { GlassCard { Text(err, style = MaterialTheme.typography.bodySmall, color = c.alert) } }
        }
        uiState.statusMessage?.let { msg ->
            item { GlassCard { Text(msg, style = MaterialTheme.typography.bodySmall, color = c.safe) } }
        }

        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Emergency SOS", style = MaterialTheme.typography.headlineSmall, color = c.alert)
                    CapabilityBadge(
                        state = if (uiState.localEnrollment.isEnrolled) CapabilityState.IMPLEMENTED
                        else CapabilityState.NOT_CONFIGURED
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Pressing SOS starts a 5-second countdown so you can cancel accidental taps. Shares your location only if location sharing is enabled.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (counting) {
                    Text(
                        text = "Sending SOS in ${countdown}s…",
                        style = MaterialTheme.typography.displaySmall,
                        color = c.alert
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SecondaryActionButton(
                        text = "Cancel Accidental SOS",
                        onClick = { counting = false },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (uiState.activeSosEventId != null) {
                    Text(
                        text = "Active SOS • Status: ${uiState.activeSosStatus ?: "SENT"}",
                        style = MaterialTheme.typography.titleSmall,
                        color = c.safe
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SecondaryActionButton(
                        text = "Mark SOS as Accidental / Cancel",
                        onClick = onCancelSos,
                        enabled = !uiState.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    PrimaryActionButton(
                        text = "Activate Emergency SOS",
                        onClick = { counting = true },
                        enabled = !uiState.isBusy && uiState.localEnrollment.isEnrolled,
                        icon = Icons.Rounded.Emergency,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (uiState.emergencyContacts.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Emergency Contacts (${uiState.emergencyContacts.size})",
                    subtitle = "Tap to open dialer immediately"
                )
            }
            items(uiState.emergencyContacts, key = { it.id }) { contact ->
                SecondaryActionButton(
                    text = "${contact.name} (${contact.phone})",
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phone}")))
                        }
                    },
                    icon = Icons.Rounded.Phone,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            SecondaryActionButton(
                text = "Open Phone Dialer (Emergency Call)",
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_DIAL))
                    }
                },
                icon = Icons.Rounded.Phone,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun PrivacyPermissionsScreen(
    uiState: KidsShellUiState,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Live Permission Status (${uiState.grantedCount}/${uiState.permissions.size} Granted)",
                subtitle = "Read directly from Android OS — tap below to adjust in system settings"
            )
        }

        items(uiState.permissions, key = { it.key }) { item ->
            CapabilityRow(
                icon = if (item.granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                title = item.title,
                description = "${item.purpose}\n${item.enrollmentNote}",
                state = if (item.granted) CapabilityState.IMPLEMENTED else CapabilityState.PERMISSION_REQUIRED
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryActionButton(
                    text = "Open Usage Access Settings",
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        }
                    },
                    icon = Icons.Rounded.Settings,
                    modifier = Modifier.fillMaxWidth()
                )
                SecondaryActionButton(
                    text = "Open App Permission Settings",
                    onClick = {
                        runCatching {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            context.startActivity(intent)
                        }
                    },
                    icon = Icons.Rounded.PrivacyTip,
                    modifier = Modifier.fillMaxWidth()
                )
                SecondaryActionButton(
                    text = "Refresh Live Status",
                    onClick = onRefresh,
                    icon = Icons.Rounded.Refresh,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
