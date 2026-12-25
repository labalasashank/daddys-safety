package com.daddyssafety.parent.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.daddyssafety.core.designsystem.components.CapabilityBadge
import com.daddyssafety.core.designsystem.components.CapabilityRow
import com.daddyssafety.core.designsystem.components.ChildAvatar
import com.daddyssafety.core.designsystem.components.GlassCard
import com.daddyssafety.core.designsystem.components.GradientHeroCard
import com.daddyssafety.core.designsystem.components.MetricTile
import com.daddyssafety.core.designsystem.components.ScreenTimeRingChart
import com.daddyssafety.core.designsystem.components.SecondaryActionButton
import com.daddyssafety.core.designsystem.components.SectionHeader
import com.daddyssafety.core.designsystem.components.ShieldLogo
import com.daddyssafety.core.designsystem.theme.SafetyTheme
import com.daddyssafety.core.model.BrandInfo
import com.daddyssafety.core.model.CapabilityState
import com.daddyssafety.core.model.FocusStatus
import com.daddyssafety.core.model.FocusStatusCalculator
import com.daddyssafety.core.model.HealthyHabitsCalculator
import com.daddyssafety.core.model.ScreenTimeCalculator
import com.daddyssafety.parent.widget.ParentSummaryWidgetProvider
import java.time.LocalTime
import com.daddyssafety.parent.navigation.ParentDestination
import com.daddyssafety.parent.ui.ParentShellUiState

@Composable
fun DashboardScreen(
    uiState: ParentShellUiState,
    onRefreshStatus: () -> Unit,
    onNavigate: (ParentDestination) -> Unit,
    onOpenChildProfile: (String) -> Unit,
    onTogglePauseChild: () -> Unit = {}
) {
    val c = SafetyTheme.colors
    val fb = uiState.firebaseStatus
    val selectedChild = uiState.selectedChild
    val todayUsedMillis = uiState.selectedUsage.sumOf { it.foregroundMillis }
    val todayUsedMin = ScreenTimeCalculator.usedMinutes(todayUsedMillis)
    val dailyLimitMin = uiState.selectedPolicy?.dailyLimitMinutes ?: 120
    val nowMinute = LocalTime.now().let { it.hour * 60 + it.minute }
    val focusStatus = FocusStatusCalculator.evaluate(uiState.selectedPolicy, todayUsedMillis, nowMinute)
    val isPaused = uiState.selectedPolicy?.overrideActive == true
    val pendingRequests = uiState.timeRequests.count { it.status == "PENDING" }
    val activeSosCount = uiState.emergencyEvents.count { it.cancelledAtEpochMs == null }
    val context = LocalContext.current
    val dailyTotals = remember(uiState.selectedUsage) {
        ScreenTimeCalculator.aggregateDailyTotals(uiState.selectedUsage)
    }
    val habitStreak = remember(dailyTotals, dailyLimitMin) {
        HealthyHabitsCalculator.evaluateStreak(dailyTotals, dailyLimitMin)
    }

    LaunchedEffect(uiState.activeChildDevices.size, selectedChild?.displayName, focusStatus.label) {
        ParentSummaryWidgetProvider.saveAndRefresh(
            context,
            "${uiState.activeChildDevices.size}/3 Children",
            selectedChild?.let { "${it.displayName} • ${focusStatus.label}" } ?: "Open to manage family"
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GradientHeroCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ShieldLogo(size = 52.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.family?.name ?: BrandInfo.PLATFORM_NAME,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            text = BrandInfo.TAGLINE,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF7DD3FC)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (uiState.family != null) {
                        "Connected to Supabase PostgreSQL + Firebase Auth/FCM. Showing live family data only — never simulated activity."
                    } else {
                        "Create your family account in Children to pair up to 3 child devices via single-use QR codes."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFE2E8F0)
                )
            }
        }

        if (uiState.activeChildDevices.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Connected Children (${uiState.activeChildDevices.size}/3)",
                    subtitle = "Tap any child to open their profile"
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    uiState.activeChildDevices.forEach { device ->
                        val child = uiState.children.firstOrNull { it.id == device.childId }
                        val label = child?.displayName ?: device.deviceName
                        val isRecent = device.lastSeenEpochMs > 0L &&
                            (System.currentTimeMillis() - device.lastSeenEpochMs) < 30 * 60_000L
                        GlassCard(
                            modifier = Modifier
                                .width(136.dp)
                                .clickable(enabled = child != null) {
                                    child?.id?.let(onOpenChildProfile)
                                },
                            cornerRadius = 18.dp,
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                ChildAvatar(
                                    name = label,
                                    isOnline = isRecent,
                                    batteryPercent = device.batteryPercent,
                                    size = 46.dp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.textPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (isRecent) "Active recently" else "Standby",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isRecent) c.safe else c.textMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        if (selectedChild != null) {
            item {
                GlassCard(onClick = { onNavigate(ParentDestination.SCREEN_TIME) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ScreenTimeRingChart(
                            usedMinutes = todayUsedMin,
                            limitMinutes = dailyLimitMin,
                            centerTitle = ScreenTimeCalculator.formatDuration(todayUsedMillis),
                            centerSubtitle = "of ${dailyLimitMin}m",
                            size = 126.dp
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = selectedChild.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.textPrimary
                            )
                            Text(
                                text = if (todayUsedMillis > 0L) {
                                    "${(dailyLimitMin - todayUsedMin).coerceAtLeast(0)} min remaining today"
                                } else {
                                    "No usage uploaded yet today"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Status: ${focusStatus.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (focusStatus == FocusStatus.PAUSE_OVERRIDE || focusStatus == FocusStatus.LIMIT_REACHED) c.alert else c.cyan
                            )
                            if (habitStreak.totalDaysTracked > 0) {
                                Text(
                                    text = "Streak: ${habitStreak.currentStreakDays}d • ${habitStreak.badgeTitle}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.safe
                                )
                            }
                            Text(
                                text = "Pending requests: $pendingRequests • Active SOS: $activeSosCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (activeSosCount > 0) c.alert else c.textMuted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SecondaryActionButton(
                        text = if (isPaused) "Resume Child Device" else "Pause Child Device Now",
                        onClick = onTogglePauseChild,
                        enabled = !uiState.isBusy,
                        icon = if (isPaused) Icons.Rounded.PlayCircle else Icons.Rounded.PauseCircle,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            SectionHeader(
                title = "Family Overview",
                subtitle = "Enforced server-side in Supabase PostgreSQL"
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    icon = Icons.Rounded.AdminPanelSettings,
                    label = "Parents",
                    value = "${if (uiState.family != null) if (uiState.family.coParentUid != null) 2 else 1 else 0} / 2",
                    sublabel = if (uiState.family?.coParentUid != null) "Primary + co-parent" else "1 primary + 1 co-parent",
                    accentColor = c.primaryBlue,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(ParentDestination.SETTINGS) }
                )
                MetricTile(
                    icon = Icons.Rounded.ChildCare,
                    label = "Child Devices",
                    value = "${uiState.activeChildDevices.size} / 3",
                    sublabel = if (uiState.family != null) "Tap to pair or manage" else "Create family first",
                    accentColor = c.purple,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(ParentDestination.CHILDREN) }
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    icon = Icons.Rounded.NotificationsActive,
                    label = "Alerts & SOS",
                    value = "${uiState.notifications.size + activeSosCount}",
                    sublabel = "$pendingRequests pending request(s)",
                    accentColor = if (activeSosCount > 0) c.alert else c.warn,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(ParentDestination.ALERTS) }
                )
                MetricTile(
                    icon = Icons.Rounded.LocationOn,
                    label = "Geofences",
                    value = "${uiState.geofences.size}",
                    sublabel = "${uiState.locationStates.count { it.enabled }} sharing live",
                    accentColor = c.safe,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(ParentDestination.LOCATION) }
                )
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Hybrid Backend Health",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    CapabilityBadge(
                        state = if (fb.isConfigured) CapabilityState.IMPLEMENTED else CapabilityState.NOT_CONFIGURED
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (fb.isConfigured && fb.projectId != null) {
                        "Firebase Auth/FCM (${fb.projectId}) + Supabase Free PostgreSQL (RLS + Edge Functions)."
                    } else fb.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                SecondaryActionButton(
                    text = if (uiState.isRefreshing) "Refreshing…" else "Refresh Family Data",
                    onClick = onRefreshStatus,
                    enabled = !uiState.isRefreshing,
                    icon = Icons.Rounded.Refresh,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            SectionHeader(
                title = "Protection Modules",
                subtitle = "Current status across the Daddy's Safety platform"
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CapabilityRow(
                    icon = Icons.Rounded.QrCode2,
                    title = "Children & QR Pairing",
                    description = "Single-use expiring QR tokens, Standard vs Advanced Device Owner enrollment.",
                    state = if (uiState.family != null) CapabilityState.IMPLEMENTED else CapabilityState.PARTIAL,
                    onClick = { onNavigate(ParentDestination.CHILDREN) }
                )
                CapabilityRow(
                    icon = Icons.Rounded.CastConnected,
                    title = "Live Monitoring",
                    description = "Child-approved MediaProjection screen share requests (WebRTC viewer in Milestone 7).",
                    state = CapabilityState.PARTIAL,
                    onClick = { onNavigate(ParentDestination.LIVE_MONITORING) }
                )
                CapabilityRow(
                    icon = Icons.Rounded.Schedule,
                    title = "Screen Time & Schedules",
                    description = "Daily limits, Study & Bedtime windows, and synced usage charts.",
                    state = CapabilityState.IMPLEMENTED,
                    onClick = { onNavigate(ParentDestination.SCREEN_TIME) }
                )
                CapabilityRow(
                    icon = Icons.Rounded.Apps,
                    title = "App Management",
                    description = "Allow/restrict synced apps; system suspension requires Device Owner mode.",
                    state = CapabilityState.IMPLEMENTED,
                    onClick = { onNavigate(ParentDestination.APP_MANAGEMENT) }
                )
                CapabilityRow(
                    icon = Icons.Rounded.Shield,
                    title = "Digital Safety & Web Filters",
                    description = "Social platform boundaries & safe-browsing rules (Milestone 5).",
                    state = CapabilityState.PLANNED,
                    onClick = { onNavigate(ParentDestination.DIGITAL_SAFETY) }
                )
                CapabilityRow(
                    icon = Icons.Rounded.Analytics,
                    title = "Reports & Analytics",
                    description = "Real daily/weekly summaries from synced child activity.",
                    state = CapabilityState.PARTIAL,
                    onClick = { onNavigate(ParentDestination.REPORTS) }
                )
                CapabilityRow(
                    icon = if (fb.isConfigured) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                    title = "Security & Settings",
                    description = "Primary/co-parent roles, audit logs, and account deletion.",
                    state = if (fb.isConfigured) CapabilityState.IMPLEMENTED else CapabilityState.NOT_CONFIGURED,
                    onClick = { onNavigate(ParentDestination.SETTINGS) }
                )
            }
        }
    }
}
