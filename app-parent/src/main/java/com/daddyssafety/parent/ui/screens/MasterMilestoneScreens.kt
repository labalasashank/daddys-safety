package com.daddyssafety.parent.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.daddyssafety.core.designsystem.components.BannerTone
import com.daddyssafety.core.designsystem.components.CapabilityBadge
import com.daddyssafety.core.designsystem.components.CapabilityRow
import com.daddyssafety.core.designsystem.components.ChildAvatar
import com.daddyssafety.core.designsystem.components.GlassCard
import com.daddyssafety.core.designsystem.components.GradientHeroCard
import com.daddyssafety.core.designsystem.components.HonestEmptyStateCard
import com.daddyssafety.core.designsystem.components.MetricTile
import com.daddyssafety.core.designsystem.components.PrimaryActionButton
import com.daddyssafety.core.designsystem.components.ScreenTimeRingChart
import com.daddyssafety.core.designsystem.components.SecondaryActionButton
import com.daddyssafety.core.designsystem.components.SectionHeader
import com.daddyssafety.core.designsystem.components.SettingToggleRow
import com.daddyssafety.core.designsystem.components.StatusBanner
import com.daddyssafety.core.designsystem.theme.SafetyTheme
import com.daddyssafety.core.model.CapabilityState
import com.daddyssafety.core.model.MonitoringSessionState
import com.daddyssafety.core.model.ScreenTimeCalculator
import com.daddyssafety.core.model.SessionDurationFormatter
import com.daddyssafety.core.model.WebDomainValidator
import com.daddyssafety.parent.navigation.ParentDestination
import com.daddyssafety.parent.ui.ParentShellUiState

private data class DigitalPlatformItem(
    val key: String,
    val name: String,
    val note: String,
    val encryptedChatLimit: Boolean = false
)

private val SocialPlatforms = listOf(
    DigitalPlatformItem("youtube", "YouTube", "Usage duration & Restricted Mode guidance."),
    DigitalPlatformItem("instagram", "Instagram", "Time limit & schedule reminders. DMs stay private."),
    DigitalPlatformItem("facebook", "Facebook", "App restriction & schedule guidance."),
    DigitalPlatformItem("tiktok", "TikTok", "Usage limits & break reminders."),
    DigitalPlatformItem("browsers", "Browsers & Safe Web", "Applies website allow/block rules listed below."),
    DigitalPlatformItem("whatsapp", "WhatsApp", "Usage time only — end-to-end encrypted chats are never read.", true),
    DigitalPlatformItem("snapchat", "Snapchat", "Usage time only — private snaps are never intercepted.", true),
    DigitalPlatformItem("telegram", "Telegram", "Usage time only — encrypted chats are never read.", true)
)

@Composable
fun LiveMonitoringScreen(
    uiState: ParentShellUiState,
    onRequestScreenShare: (String, String) -> Unit,
    onRequestVideoCall: (String, String) -> Unit = { _, _ -> },
    onEndSession: (String) -> Unit,
    onNavigate: (ParentDestination) -> Unit
) {
    val c = SafetyTheme.colors

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        uiState.errorMessage?.let { err ->
            item { StatusBanner(Icons.Rounded.CastConnected, err, BannerTone.ERROR) }
        }
        uiState.statusMessage?.let { msg ->
            item { StatusBanner(Icons.Rounded.CastConnected, msg, BannerTone.SUCCESS) }
        }

        item {
            GradientHeroCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.CastConnected, contentDescription = null, tint = Color(0xFF22D3EE))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Consent-Based Live Monitoring", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text("Always visible • Child approval required", style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Screen sharing uses Android MediaProjection with system consent and a persistent Stop notification. Silent camera, microphone, or call recording is never implemented.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFE2E8F0)
                )
            }
        }

        if (uiState.activeChildDevices.isEmpty()) {
            item {
                HonestEmptyStateCard(
                    icon = Icons.Rounded.Devices,
                    title = "No Child Devices Enrolled",
                    description = "Pair a child device via QR code in Children to send visible screen-sharing requests.",
                    badgeState = CapabilityState.NOT_CONFIGURED
                )
                Spacer(modifier = Modifier.height(10.dp))
                PrimaryActionButton(
                    text = "Open Children & QR Pairing",
                    onClick = { onNavigate(ParentDestination.CHILDREN) },
                    icon = Icons.Rounded.ChildCare,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            item { SectionHeader("Connected Devices", "Send a visible, child-approved session request") }
            items(uiState.activeChildDevices, key = { it.id }) { device ->
                val childName = uiState.children.firstOrNull { it.id == device.childId }?.displayName ?: device.deviceName
                val isRecent = device.lastSeenEpochMs > 0L &&
                    (System.currentTimeMillis() - device.lastSeenEpochMs) < 30 * 60_000L
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ChildAvatar(name = childName, isOnline = isRecent, batteryPercent = device.batteryPercent)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(childName, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                            Text("${device.deviceName} • ${device.enrollmentMode.displayName}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        }
                        CapabilityBadge(state = CapabilityState.PARTIAL)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryActionButton(
                            text = "Screen Share",
                            onClick = { device.childId?.let { onRequestScreenShare(it, device.id) } },
                            enabled = !uiState.isBusy && device.childId != null,
                            icon = Icons.Rounded.CastConnected,
                            modifier = Modifier.weight(1f)
                        )
                        SecondaryActionButton(
                            text = "Video Call",
                            onClick = { device.childId?.let { onRequestVideoCall(it, device.id) } },
                            enabled = !uiState.isBusy && device.childId != null,
                            icon = Icons.Rounded.Videocam,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (uiState.monitoringSessions.isNotEmpty()) {
            item { SectionHeader("Session History (${uiState.monitoringSessions.size})") }
            items(uiState.monitoringSessions, key = { it.id }) { session ->
                val childName = uiState.children.firstOrNull { it.id == session.childId }?.displayName ?: "Child"
                val active = session.state == MonitoringSessionState.REQUESTED ||
                    session.state == MonitoringSessionState.ACCEPTED ||
                    session.state == MonitoringSessionState.ACTIVE
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${session.type.name.replace('_', ' ')} • $childName", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                            Text(
                                text = "${session.state.name} • ${SessionDurationFormatter.formatSessionDuration(session)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.cyan
                            )
                        }
                        if (active) {
                            SecondaryActionButton(
                                text = "End",
                                onClick = { onEndSession(session.id) },
                                icon = Icons.Rounded.StopCircle
                            )
                        } else {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = c.textMuted)
                        }
                    }
                }
            }
        }

        item {
            CapabilityRow(
                icon = Icons.Rounded.Videocam,
                title = "WebRTC Relay Note ($0 Free Tier)",
                description = "Signaling table (session_signals) is ready in Supabase. Free STUN works on Wi-Fi/many networks; strict carrier NATs require a paid TURN relay (excluded from free tier).",
                state = CapabilityState.PARTIAL
            )
        }
        item {
            CapabilityRow(
                icon = Icons.Rounded.Mic,
                title = "Covert Mic / Call Recording",
                description = "Intentionally excluded to protect child privacy and comply with Android & Google Play policies.",
                state = CapabilityState.UNAVAILABLE
            )
        }
    }
}

@Composable
fun DigitalSafetyScreen(
    uiState: ParentShellUiState,
    onSavePlatformPolicy: (String, Boolean, String) -> Unit,
    onAddWebRule: (String, String) -> Unit,
    onDeleteWebRule: (String) -> Unit,
    onNavigate: (ParentDestination) -> Unit
) {
    val c = SafetyTheme.colors
    val child = uiState.selectedChild
    val policyMap = uiState.digitalSafetyPolicies.associateBy { it.platformKey }
    var domainInput by remember { mutableStateOf("") }
    var ruleAction by remember { mutableStateOf("BLOCK") }
    var domainError by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.primaryBlue,
        unfocusedBorderColor = c.border,
        focusedTextColor = c.textPrimary,
        unfocusedTextColor = c.textPrimary,
        focusedLabelColor = c.cyan,
        unfocusedLabelColor = c.textSecondary,
        cursorColor = c.cyan
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        uiState.errorMessage?.let { err -> item { StatusBanner(Icons.Rounded.Shield, err, BannerTone.ERROR) } }
        uiState.statusMessage?.let { msg -> item { StatusBanner(Icons.Rounded.Shield, msg, BannerTone.SUCCESS) } }

        if (child == null) {
            item {
                HonestEmptyStateCard(
                    icon = Icons.Rounded.Shield,
                    title = "Pair a Child First",
                    description = "Enroll a child device to configure platform safety policies and website allow/block lists.",
                    badgeState = CapabilityState.NOT_CONFIGURED
                )
                Spacer(modifier = Modifier.height(10.dp))
                PrimaryActionButton(
                    text = "Open Children & QR Pairing",
                    onClick = { onNavigate(ParentDestination.CHILDREN) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            return@LazyColumn
        }

        item {
            StatusBanner(
                icon = Icons.Rounded.Shield,
                message = "Policies for ${child.displayName} are synced transparently to the Kids app. Encrypted chats (WhatsApp, Snapchat, Telegram) are never read or intercepted.",
                tone = BannerTone.INFO
            )
        }

        item { SectionHeader("Website Allowlist & Blocklist") }
        item {
            GlassCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("BLOCK", "ALLOW").forEach { act ->
                        FilterChip(selected = ruleAction == act, onClick = { ruleAction = act }, label = { Text(act) })
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = domainInput,
                    onValueChange = { domainInput = it },
                    label = { Text("Domain (e.g., example.com)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                domainError?.let {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = c.alert)
                }
                Spacer(modifier = Modifier.height(10.dp))
                PrimaryActionButton(
                    text = "Save Web Rule",
                    onClick = {
                        if (!WebDomainValidator.isValidDomain(domainInput)) {
                            domainError = "Enter a valid domain like youtube.com"
                        } else {
                            domainError = null
                            onAddWebRule(WebDomainValidator.normalize(domainInput), ruleAction)
                            domainInput = ""
                        }
                    },
                    enabled = !uiState.isBusy,
                    icon = Icons.Rounded.Language,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        items(uiState.webFilterRules, key = { it.id }) { rule ->
            GlassCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rule.domain, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                        Text(rule.action, style = MaterialTheme.typography.labelSmall, color = if (rule.action == "BLOCK") c.alert else c.safe)
                    }
                    IconButton(onClick = { onDeleteWebRule(rule.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete rule", tint = c.alert)
                    }
                }
            }
        }

        item { SectionHeader("Social Media & Platform Controls") }
        items(SocialPlatforms, key = { it.key }) { item ->
            val current = policyMap[item.key]
            val enabled = current?.enabled ?: true
            SettingToggleRow(
                icon = if (item.key == "browsers") Icons.Rounded.Language else Icons.Rounded.Shield,
                title = item.name,
                subtitle = item.note,
                checked = enabled,
                onCheckedChange = { onSavePlatformPolicy(item.key, it, current?.safeBrowsingMode ?: "STANDARD") },
                enabled = !uiState.isBusy
            )
        }
    }
}

@Composable
fun ChildProfileScreen(
    childId: String,
    uiState: ParentShellUiState,
    onSelectChild: (String) -> Unit,
    onLockDevice: (String) -> Unit,
    onNavigate: (ParentDestination) -> Unit,
    onBack: () -> Unit
) {
    val c = SafetyTheme.colors
    val child = uiState.activeChildren.firstOrNull { it.id == childId }
    val device = uiState.activeChildDevices.firstOrNull { it.childId == childId }

    val usedMillis = remember(uiState.selectedUsage, uiState.selectedChild?.id, childId) {
        if (uiState.selectedChild?.id == childId) {
            uiState.selectedUsage.sumOf { it.foregroundMillis }
        } else 0L
    }
    val usedMin = ScreenTimeCalculator.usedMinutes(usedMillis)
    val limitMin = if (uiState.selectedChild?.id == childId) {
        uiState.selectedPolicy?.dailyLimitMinutes ?: 120
    } else 120
    val isRecent = device != null && device.lastSeenEpochMs > 0L &&
        (System.currentTimeMillis() - device.lastSeenEpochMs) < 30 * 60_000L

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (child == null) {
            item {
                HonestEmptyStateCard(
                    icon = Icons.Rounded.ChildCare,
                    title = "Child Profile Not Found",
                    description = "This child profile may have been removed or revoked. Return to Children to view enrolled devices.",
                    badgeState = CapabilityState.NOT_CONFIGURED
                )
                Spacer(modifier = Modifier.height(10.dp))
                SecondaryActionButton(text = "Back to Children", onClick = onBack, modifier = Modifier.fillMaxWidth())
            }
            return@LazyColumn
        }

        if (uiState.selectedChild?.id != childId) {
            onSelectChild(childId)
        }

        item {
            GradientHeroCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ChildAvatar(name = child.displayName, isOnline = isRecent, batteryPercent = device?.batteryPercent, size = 58.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(child.displayName, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                        Text(
                            text = device?.let { "${it.deviceName} • API ${it.androidApiLevel}" } ?: "No active device linked",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        CapabilityBadge(state = if (device?.isDeviceOwner == true) CapabilityState.IMPLEMENTED else CapabilityState.PARTIAL)
                    }
                }
            }
        }

        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ScreenTimeRingChart(
                        usedMinutes = usedMin,
                        limitMinutes = limitMin,
                        centerTitle = ScreenTimeCalculator.formatDuration(usedMillis),
                        centerSubtitle = "of ${limitMin}m limit",
                        size = 132.dp
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Screen Time Today", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                        val remaining = (limitMin - usedMin).coerceAtLeast(0)
                        Text(
                            text = if (usedMillis > 0L) "$remaining min remaining today" else "Waiting for usage sync",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                        Text(
                            text = "Mode: ${device?.enrollmentMode?.displayName ?: "Not paired"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.cyan
                        )
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    icon = Icons.Rounded.BatteryChargingFull,
                    label = "Battery",
                    value = device?.batteryPercent?.let { "$it%" } ?: "—",
                    sublabel = if (isRecent) "Recently active" else "Waiting heartbeat",
                    accentColor = c.safe,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    icon = Icons.Rounded.Apps,
                    label = "Restricted",
                    value = if (uiState.selectedChild?.id == childId) "${uiState.selectedRestrictions.count { !it.allowed }}" else "0",
                    sublabel = "Blocked app rules",
                    accentColor = c.purple,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            SectionHeader(title = "Quick Controls")
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryActionButton(text = "Screen Time", onClick = { onNavigate(ParentDestination.SCREEN_TIME) }, icon = Icons.Rounded.Schedule, modifier = Modifier.weight(1f))
                SecondaryActionButton(text = "Apps", onClick = { onNavigate(ParentDestination.APP_MANAGEMENT) }, icon = Icons.Rounded.Apps, modifier = Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryActionButton(text = "Location", onClick = { onNavigate(ParentDestination.LOCATION) }, icon = Icons.Rounded.LocationOn, modifier = Modifier.weight(1f))
                SecondaryActionButton(text = "Lock", onClick = { device?.id?.let(onLockDevice) }, enabled = !uiState.isBusy && device != null, icon = Icons.Rounded.Lock, modifier = Modifier.weight(1f))
            }
        }

        if (device != null && uiState.selectedChild?.id == childId && uiState.selectedUsage.isNotEmpty()) {
            item { SectionHeader(title = "Top Synced Apps") }
            val topApps = uiState.selectedUsage
                .groupBy { it.packageName }
                .map { (pkg, rows) -> Triple(pkg, rows.first().appLabel.ifBlank { pkg }, rows.sumOf { it.foregroundMillis }) }
                .sortedByDescending { it.third }
                .take(5)
            items(topApps, key = { it.first }) { (pkg, label, ms) ->
                GlassCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                            Text(pkg, style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(ScreenTimeCalculator.formatDuration(ms), style = MaterialTheme.typography.labelLarge, color = c.cyan)
                    }
                }
            }
        }
    }
}
