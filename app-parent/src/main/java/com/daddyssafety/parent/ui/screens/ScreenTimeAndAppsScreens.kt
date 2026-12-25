package com.daddyssafety.parent.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.daddyssafety.core.designsystem.components.AppUsageDonutChart
import com.daddyssafety.core.designsystem.components.BannerTone
import com.daddyssafety.core.designsystem.components.CapabilityBadge
import com.daddyssafety.core.designsystem.components.CapabilityRow
import com.daddyssafety.core.designsystem.components.DonutSlice
import com.daddyssafety.core.designsystem.components.GlassCard
import com.daddyssafety.core.designsystem.components.HonestEmptyStateCard
import com.daddyssafety.core.designsystem.components.PrimaryActionButton
import com.daddyssafety.core.designsystem.components.SectionHeader
import com.daddyssafety.core.designsystem.components.SettingToggleRow
import com.daddyssafety.core.designsystem.components.StatusBanner
import com.daddyssafety.core.designsystem.components.WeeklyTrendChart
import com.daddyssafety.core.designsystem.theme.SafetyTheme
import com.daddyssafety.core.model.AppCategoryClassifier
import com.daddyssafety.core.model.CapabilityState
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.rounded.Share
import com.daddyssafety.core.model.CommunicationTimeAnalyzer
import com.daddyssafety.core.model.FamilyReportFormatter
import com.daddyssafety.core.model.SessionDurationFormatter
import com.daddyssafety.core.model.ScreenTimeCalculator
import java.time.LocalDate
import com.daddyssafety.parent.ui.ParentShellUiState

@Composable
private fun ChildSelectorRow(
    uiState: ParentShellUiState,
    onSelectChild: (String) -> Unit
) {
    if (uiState.activeChildren.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        uiState.activeChildren.forEach { child ->
            FilterChip(
                selected = child.id == uiState.selectedChild?.id,
                onClick = { onSelectChild(child.id) },
                label = { Text(child.displayName) }
            )
        }
    }
}

private fun formatHour(hour: Int): String = "%02d:00".format(hour.coerceIn(0, 23))

@Composable
fun ScreenTimeScreen(
    uiState: ParentShellUiState,
    onSelectChild: (String) -> Unit,
    onSavePolicy: (Int, Int, Int?, Int?, Int?, Int?, Int, Int, Boolean) -> Unit
) {
    val c = SafetyTheme.colors
    val child = uiState.selectedChild
    val policy = uiState.selectedPolicy
    val dailyTotals = remember(uiState.selectedUsage) {
        ScreenTimeCalculator.aggregateDailyTotals(uiState.selectedUsage).takeLast(7)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        uiState.errorMessage?.let { err ->
            item { StatusBanner(Icons.Rounded.Schedule, err, BannerTone.ERROR) }
        }
        uiState.statusMessage?.let { msg ->
            item { StatusBanner(Icons.Rounded.Schedule, msg, BannerTone.SUCCESS) }
        }

        if (child == null) {
            item {
                HonestEmptyStateCard(
                    icon = Icons.Rounded.Schedule,
                    title = "No Child Devices Enrolled",
                    description = "Pair a child device via QR code in Children to configure daily limits, study time, bedtime schedules, break reminders, and view real usage charts.",
                    badgeState = CapabilityState.NOT_CONFIGURED
                )
            }
            return@LazyColumn
        }

        item { ChildSelectorRow(uiState = uiState, onSelectChild = onSelectChild) }

        item {
            var dailyLimit by remember(policy?.childId, policy?.dailyLimitMinutes) {
                mutableFloatStateOf((policy?.dailyLimitMinutes ?: 120).toFloat())
            }
            var warningMin by remember(policy?.childId, policy?.warningThresholdMinutes) {
                mutableFloatStateOf((policy?.warningThresholdMinutes ?: 15).toFloat())
            }
            var studyEnabled by remember(policy?.childId, policy?.studyStartMinutesFromMidnight) {
                mutableStateOf(policy?.studyStartMinutesFromMidnight != null)
            }
            var studyStartHour by remember(policy?.childId, policy?.studyStartMinutesFromMidnight) {
                mutableIntStateOf((policy?.studyStartMinutesFromMidnight ?: (16 * 60)) / 60)
            }
            var studyEndHour by remember(policy?.childId, policy?.studyEndMinutesFromMidnight) {
                mutableIntStateOf((policy?.studyEndMinutesFromMidnight ?: (18 * 60)) / 60)
            }
            var bedtimeEnabled by remember(policy?.childId, policy?.bedtimeStartMinutesFromMidnight) {
                mutableStateOf(policy?.bedtimeStartMinutesFromMidnight != null)
            }
            var bedtimeStartHour by remember(policy?.childId, policy?.bedtimeStartMinutesFromMidnight) {
                mutableIntStateOf((policy?.bedtimeStartMinutesFromMidnight ?: (22 * 60)) / 60)
            }
            var bedtimeEndHour by remember(policy?.childId, policy?.bedtimeEndMinutesFromMidnight) {
                mutableIntStateOf((policy?.bedtimeEndMinutesFromMidnight ?: (7 * 60)) / 60)
            }
            var breakInterval by remember(policy?.childId, policy?.breakIntervalMinutes) {
                mutableFloatStateOf((policy?.breakIntervalMinutes ?: 0).toFloat())
            }
            var breakDuration by remember(policy?.childId, policy?.breakDurationMinutes) {
                mutableFloatStateOf((policy?.breakDurationMinutes ?: 5).toFloat())
            }
            var overrideActive by remember(policy?.childId, policy?.overrideActive) {
                mutableStateOf(policy?.overrideActive ?: false)
            }

            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Policy for ${child.displayName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    CapabilityBadge(state = CapabilityState.IMPLEMENTED)
                }
                Spacer(modifier = Modifier.height(10.dp))

                SettingToggleRow(
                    icon = Icons.Rounded.PauseCircle,
                    title = "Parent Override (Instant Pause)",
                    subtitle = "Signals child device to pause non-essential usage now.",
                    checked = overrideActive,
                    onCheckedChange = { overrideActive = it }
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Daily Limit: ${dailyLimit.toInt()} min (${ScreenTimeCalculator.formatDuration(dailyLimit.toLong() * 60_000L)})",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.cyan
                )
                Slider(
                    value = dailyLimit,
                    onValueChange = { dailyLimit = it },
                    valueRange = 15f..480f,
                    colors = SliderDefaults.colors(thumbColor = c.cyan, activeTrackColor = c.primaryBlue)
                )
                Text(
                    text = "Warning Notification: ${warningMin.toInt()} min remaining",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.textSecondary
                )
                Slider(
                    value = warningMin,
                    onValueChange = { warningMin = it },
                    valueRange = 5f..60f,
                    colors = SliderDefaults.colors(thumbColor = c.purple, activeTrackColor = c.purple)
                )

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Study Schedule", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                        Text("${formatHour(studyStartHour)} – ${formatHour(studyEndHour)}", style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                    }
                    Switch(checked = studyEnabled, onCheckedChange = { studyEnabled = it })
                }
                if (studyEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Start: ${formatHour(studyStartHour)}", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                            Slider(value = studyStartHour.toFloat(), onValueChange = { studyStartHour = it.toInt() }, valueRange = 6f..22f)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("End: ${formatHour(studyEndHour)}", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                            Slider(value = studyEndHour.toFloat(), onValueChange = { studyEndHour = it.toInt() }, valueRange = 7f..23f)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Bedtime Schedule", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                        Text("${formatHour(bedtimeStartHour)} – ${formatHour(bedtimeEndHour)}", style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                    }
                    Switch(checked = bedtimeEnabled, onCheckedChange = { bedtimeEnabled = it })
                }
                if (bedtimeEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Start: ${formatHour(bedtimeStartHour)}", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                            Slider(value = bedtimeStartHour.toFloat(), onValueChange = { bedtimeStartHour = it.toInt() }, valueRange = 18f..23f)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Wake: ${formatHour(bedtimeEndHour)}", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                            Slider(value = bedtimeEndHour.toFloat(), onValueChange = { bedtimeEndHour = it.toInt() }, valueRange = 4f..10f)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    androidx.compose.material3.Icon(Icons.Rounded.SelfImprovement, contentDescription = null, tint = c.cyan)
                    Text(
                        text = if (breakInterval.toInt() == 0) "Break Reminders: Off" else "Break: ${breakDuration.toInt()}m every ${breakInterval.toInt()}m",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textPrimary
                    )
                }
                Slider(value = breakInterval, onValueChange = { breakInterval = it }, valueRange = 0f..120f)
                if (breakInterval.toInt() > 0) {
                    Slider(value = breakDuration, onValueChange = { breakDuration = it }, valueRange = 5f..30f)
                }

                Spacer(modifier = Modifier.height(12.dp))
                PrimaryActionButton(
                    text = "Save Policy to Supabase",
                    onClick = {
                        onSavePolicy(
                            dailyLimit.toInt(),
                            warningMin.toInt(),
                            if (studyEnabled) studyStartHour * 60 else null,
                            if (studyEnabled) studyEndHour * 60 else null,
                            if (bedtimeEnabled) bedtimeStartHour * 60 else null,
                            if (bedtimeEnabled) bedtimeEndHour * 60 else null,
                            breakInterval.toInt(),
                            if (breakInterval.toInt() > 0) breakDuration.toInt() else 0,
                            overrideActive
                        )
                    },
                    enabled = !uiState.isBusy,
                    icon = Icons.Rounded.Save,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            SectionHeader(
                title = "Synced Daily Usage Chart",
                subtitle = "Rendered from real UsageStatsManager uploads (never simulated)"
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (dailyTotals.isEmpty()) {
                HonestEmptyStateCard(
                    icon = Icons.Rounded.Assessment,
                    title = "No Usage Data Synced Yet",
                    description = "Once the child device grants Usage Access and syncs activity, real daily totals appear here.",
                    badgeState = CapabilityState.PARTIAL
                )
            } else {
                GlassCard {
                    WeeklyTrendChart(
                        values = dailyTotals.map { (it.second / 60_000f) },
                        labels = dailyTotals.map { it.first.takeLast(5) }
                    )
                }
            }
        }
    }
}

@Composable
fun AppManagementScreen(
    uiState: ParentShellUiState,
    onSelectChild: (String) -> Unit,
    onToggleAppAllowed: (String, Boolean, Int?) -> Unit
) {
    val c = SafetyTheme.colors
    val child = uiState.selectedChild
    val restrictionMap = uiState.selectedRestrictions.associateBy { it.packageName }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var editingApp by remember { mutableStateOf<Triple<String, String, Int?>?>(null) }
    val categories = listOf("ALL", "MEDIA", "SOCIAL", "GAMES", "BROWSER", "EDUCATION", "OTHER")

    editingApp?.let { (pkg, label, currentLimit) ->
        var sliderMin by remember(pkg) { mutableFloatStateOf((currentLimit ?: 60).toFloat()) }
        var hasLimit by remember(pkg) { mutableStateOf(currentLimit != null) }
        AlertDialog(
            onDismissRequest = { editingApp = null },
            containerColor = c.card,
            titleContentColor = c.textPrimary,
            textContentColor = c.textSecondary,
            title = { Text("Limit for $label") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(pkg, style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Daily App Limit", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                        Switch(checked = hasLimit, onCheckedChange = { hasLimit = it })
                    }
                    if (hasLimit) {
                        Text("${sliderMin.toInt()} min / day", style = MaterialTheme.typography.labelLarge, color = c.cyan)
                        Slider(value = sliderMin, onValueChange = { sliderMin = it }, valueRange = 15f..240f)
                    } else {
                        Text("Unlimited (follows family daily cap)", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val allowed = restrictionMap[pkg]?.allowed ?: true
                    onToggleAppAllowed(pkg, allowed, if (hasLimit) sliderMin.toInt() else null)
                    editingApp = null
                }) {
                    Text("Save", color = c.cyan)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingApp = null }) {
                    Text("Cancel", color = c.textSecondary)
                }
            }
        )
    }

    val usageByPkg = uiState.selectedUsage
        .groupBy { it.packageName }
        .mapValues { (pkg, rows) ->
            val label = rows.first().appLabel.ifBlank { pkg }
            Triple(label, rows.sumOf { it.foregroundMillis }, AppCategoryClassifier.classify(pkg, label))
        }
        .entries
        .filter { selectedCategory == "ALL" || it.value.third == selectedCategory }
        .sortedByDescending { it.value.second }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (child != null) {
            item { ChildSelectorRow(uiState = uiState, onSelectChild = onSelectChild) }
        }
        item {
            CapabilityRow(
                icon = Icons.Rounded.Lock,
                title = "Enforcement Mode Reality Check",
                description = "Standard Supervision shows rules as reminders. System-level app suspension (DevicePolicyManager.setPackagesSuspended) works only on Device Owner devices.",
                state = CapabilityState.DEVICE_OWNER_REQUIRED
            )
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }
        }
        if (child == null || usageByPkg.isEmpty()) {
            item {
                HonestEmptyStateCard(
                    icon = Icons.Rounded.Apps,
                    title = "No Matching Apps Synced",
                    description = "Grant Usage Access on the child phone and tap Sync Usage Now to manage real apps here.",
                    badgeState = CapabilityState.PARTIAL
                )
            }
        } else {
            items(usageByPkg.take(40), key = { it.key }) { (pkg, triple) ->
                val (label, totalMs, cat) = triple
                val rule = restrictionMap[pkg]
                val allowed = rule?.allowed ?: true
                val limitNote = rule?.dailyLimitMinutes?.let { " • Limit ${it}m/d" } ?: ""
                GlassCard(onClick = { editingApp = Triple(pkg, label, rule?.dailyLimitMinutes) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                            Text(
                                text = "$cat • ${ScreenTimeCalculator.formatDuration(totalMs)}$limitNote",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.cyan
                            )
                            Text(
                                text = "$pkg • Tap for limit",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textMuted
                            )
                        }
                        Switch(
                            checked = allowed,
                            onCheckedChange = { onToggleAppAllowed(pkg, it, rule?.dailyLimitMinutes) },
                            enabled = !uiState.isBusy
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ReportsScreen(uiState: ParentShellUiState) {
    val c = SafetyTheme.colors
    val context = LocalContext.current
    val dailyTotals = remember(uiState.selectedUsage) {
        ScreenTimeCalculator.aggregateDailyTotals(uiState.selectedUsage).takeLast(7)
    }
    val categoryTotals = remember(uiState.selectedUsage) {
        uiState.selectedUsage
            .groupBy { AppCategoryClassifier.classify(it.packageName, it.appLabel) }
            .mapValues { (_, list) -> list.sumOf { it.foregroundMillis } / 60_000f }
            .entries
            .sortedByDescending { it.value }
    }
    val slicePalette = listOf(Color(0xFF2F80FF), Color(0xFF22D3EE), Color(0xFF8B5CF6), Color(0xFF10B981), Color(0xFFF59E0B), Color(0xFF64748B))
    val donutSlices = categoryTotals.mapIndexed { idx, (cat, mins) ->
        DonutSlice(label = cat, value = mins, color = slicePalette[idx % slicePalette.size])
    }
    val totalWeeklyMs = dailyTotals.sumOf { it.second }
    val todayKey = remember { LocalDate.now().toString() }
    val commReport = remember(uiState.selectedUsage, todayKey) {
        CommunicationTimeAnalyzer.analyze(uiState.selectedUsage, todayKey)
    }
    val topApps = remember(uiState.selectedUsage) {
        uiState.selectedUsage
            .groupBy { it.packageName }
            .map { (pkg, rows) -> rows.first().appLabel.ifBlank { pkg } to rows.sumOf { it.foregroundMillis } }
            .sortedByDescending { it.second }
            .take(5)
    }
    val childDevice = uiState.activeChildDevices.firstOrNull { it.childId == uiState.selectedChild?.id }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (dailyTotals.isEmpty()) {
            item {
                HonestEmptyStateCard(
                    icon = Icons.Rounded.Assessment,
                    title = "No Activity Reports Available",
                    description = "Reports never display fabricated charts. Daily and weekly summaries appear once real child devices sync data.",
                    badgeState = CapabilityState.PARTIAL
                )
            }
        } else {
            item {
                SectionHeader(
                    title = "Weekly Screen-Time Summary",
                    subtitle = "Total across synced days: ${ScreenTimeCalculator.formatDuration(totalWeeklyMs)}"
                )
                Spacer(modifier = Modifier.height(8.dp))
                GlassCard {
                    WeeklyTrendChart(
                        values = dailyTotals.map { it.second / 60_000f },
                        labels = dailyTotals.map { it.first.takeLast(5) }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    com.daddyssafety.core.designsystem.components.SecondaryActionButton(
                        text = "Share Weekly Report",
                        onClick = {
                            val summary = FamilyReportFormatter.buildTextSummary(
                                familyName = uiState.family?.name ?: "My Family",
                                childName = uiState.selectedChild?.displayName ?: "Child",
                                dailyTotals = dailyTotals,
                                commReport = commReport,
                                topApps = topApps,
                                batteryPercent = childDevice?.batteryPercent
                            )
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Daddy's Safety Weekly Report")
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }
                            runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share Weekly Report")) }
                        },
                        icon = Icons.Rounded.Share,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                SectionHeader(title = "Category Distribution")
                Spacer(modifier = Modifier.height(8.dp))
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        AppUsageDonutChart(
                            slices = donutSlices,
                            centerValue = "${(totalWeeklyMs / 60_000L)}m",
                            centerLabel = "total"
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            categoryTotals.forEachIndexed { idx, (cat, mins) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(cat, style = MaterialTheme.typography.labelLarge, color = slicePalette[idx % slicePalette.size])
                                    Text("${mins.toInt()}m", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Communication & Calling Apps Time",
                subtitle = "Play-compliant UsageStatsManager time only — no READ_CALL_LOG, no audio recording"
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (commReport.totalMillis <= 0L) {
                HonestEmptyStateCard(
                    icon = Icons.Rounded.Call,
                    title = "No Communication-App Usage Synced",
                    description = "Once the child phone syncs Usage Access stats, daily time in Phone, WhatsApp, Telegram, Meet, and similar apps appears here.",
                    badgeState = CapabilityState.PARTIAL
                )
            } else {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Today", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                            Text(
                                text = ScreenTimeCalculator.formatDuration(commReport.todayMillis),
                                style = MaterialTheme.typography.headlineSmall,
                                color = c.cyan
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Synced Total", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                            Text(
                                text = ScreenTimeCalculator.formatDuration(commReport.totalMillis),
                                style = MaterialTheme.typography.titleMedium,
                                color = c.textPrimary
                            )
                        }
                    }
                    if (commReport.dailyTotals.size > 1) {
                        Spacer(modifier = Modifier.height(12.dp))
                        WeeklyTrendChart(
                            values = commReport.dailyTotals.map { it.second / 60_000f },
                            labels = commReport.dailyTotals.map { it.first.takeLast(5) },
                            chartHeight = 96.dp
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    commReport.byApp.take(8).forEach { app ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.appLabel, style = MaterialTheme.typography.bodySmall, color = c.textPrimary)
                                Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                            }
                            Text(
                                text = ScreenTimeCalculator.formatDuration(app.foregroundMillis),
                                style = MaterialTheme.typography.labelLarge,
                                color = c.cyan
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
        }

        if (uiState.monitoringSessions.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "In-App Check-In & Session Log (${uiState.monitoringSessions.size})",
                    subtitle = "Visible, child-approved sessions only"
                )
            }
            items(uiState.monitoringSessions.take(8), key = { it.id }) { session ->
                val durationLabel = SessionDurationFormatter.formatSessionDuration(session)
                GlassCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(session.type.name.replace('_', ' '), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                            Text("State: ${session.state.name}", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                        }
                        Text(durationLabel, style = MaterialTheme.typography.labelLarge, color = c.cyan)
                    }
                }
            }
        }

        if (uiState.activeChildDevices.isNotEmpty()) {
            item { SectionHeader(title = "Device Health Summary") }
            items(uiState.activeChildDevices, key = { it.id }) { dev ->
                CapabilityRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    title = dev.deviceName,
                    description = "API ${dev.androidApiLevel} • ${dev.batteryPercent?.let { "Battery $it%" } ?: "Battery N/A"} • ${dev.enrollmentMode.displayName}",
                    state = if (dev.isDeviceOwner) CapabilityState.IMPLEMENTED else CapabilityState.PARTIAL
                )
            }
        }

        item {
            CapabilityRow(
                icon = Icons.Rounded.Call,
                title = "Call-Log & Recording Privacy Boundary",
                description = "Daddy's Safety shows calling-app screen time via UsageStatsManager only. Covert call recording, READ_CALL_LOG harvesting, and encrypted-chat interception are strictly excluded.",
                state = CapabilityState.UNAVAILABLE
            )
        }
    }
}
