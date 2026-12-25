package com.daddyssafety.parent.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.ContactPhone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.daddyssafety.core.designsystem.components.AlertPriority
import com.daddyssafety.core.designsystem.components.BannerTone
import com.daddyssafety.core.designsystem.components.CapabilityBadge
import com.daddyssafety.core.designsystem.components.CapabilityRow
import com.daddyssafety.core.designsystem.components.GlassCard
import com.daddyssafety.core.designsystem.components.HonestEmptyStateCard
import com.daddyssafety.core.designsystem.components.PrimaryActionButton
import com.daddyssafety.core.designsystem.components.PriorityBadge
import com.daddyssafety.core.designsystem.components.SecondaryActionButton
import com.daddyssafety.core.designsystem.components.SectionHeader
import com.daddyssafety.core.designsystem.components.SettingToggleRow
import com.daddyssafety.core.designsystem.components.StatusBanner
import com.daddyssafety.core.designsystem.theme.SafetyTheme
import com.daddyssafety.core.model.CapabilityState
import com.daddyssafety.core.model.NotificationPreferences
import com.daddyssafety.parent.ui.ParentShellUiState
import com.daddyssafety.parent.ui.components.OsmdroidMapView
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM dd, HH:mm")
    .withZone(ZoneId.systemDefault())

@Composable
fun LocationScreen(
    uiState: ParentShellUiState,
    onSaveGeofence: (String, Double, Double, Float, String) -> Unit,
    onDeleteGeofence: (String) -> Unit,
    onRefresh: () -> Unit
) {
    val c = SafetyTheme.colors
    val context = LocalContext.current
    var zoneName by remember { mutableStateOf("") }
    var latInput by remember { mutableStateOf("") }
    var lonInput by remember { mutableStateOf("") }
    var radiusInput by remember { mutableStateOf("200") }
    var placeType by remember { mutableStateOf("HOME") }
    var validationError by remember { mutableStateOf<String?>(null) }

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
        uiState.errorMessage?.let { err ->
            item { StatusBanner(Icons.Rounded.LocationOn, err, BannerTone.ERROR) }
        }
        uiState.statusMessage?.let { msg ->
            item { StatusBanner(Icons.Rounded.LocationOn, msg, BannerTone.SUCCESS) }
        }

        item {
            SectionHeader(
                title = "Live Family Map (OpenStreetMap • \$0)",
                subtitle = "Embedded interactive map via osmdroid — no Google Maps API billing required"
            )
            Spacer(modifier = Modifier.height(8.dp))
            GlassCard(contentPadding = PaddingValues(8.dp)) {
                OsmdroidMapView(
                    locations = uiState.locationStates,
                    geofences = uiState.geofences
                )
            }
        }

        if (uiState.locationStates.isEmpty()) {
            item {
                HonestEmptyStateCard(
                    icon = Icons.Rounded.LocationOn,
                    title = "No Child Sharing Location",
                    description = "Children control location sharing transparently from Daddy's Safety Kids → Safety Status.",
                    badgeState = CapabilityState.PARTIAL
                )
            }
        } else {
            items(uiState.locationStates, key = { it.deviceId }) { loc ->
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (loc.enabled) "Sharing Active" else "Sharing Off",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary
                        )
                        CapabilityBadge(state = if (loc.enabled) CapabilityState.IMPLEMENTED else CapabilityState.PARTIAL)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (loc.enabled && loc.latitude != null && loc.longitude != null) {
                        Text(
                            text = "${"%.5f".format(loc.latitude)}, ${"%.5f".format(loc.longitude)} (±${loc.accuracyMeters?.toInt() ?: 0}m)",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.cyan
                        )
                        Text(
                            text = "Updated: ${if (loc.updatedAtEpochMs > 0) timeFmt.format(Instant.ofEpochMilli(loc.updatedAtEpochMs)) else "Unknown"} • Retention: ${loc.retentionDays}d",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        SecondaryActionButton(
                            text = "Open in External Map App",
                            onClick = {
                                val uri = Uri.parse("geo:${loc.latitude},${loc.longitude}?q=${loc.latitude},${loc.longitude}(Child)")
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                            },
                            icon = Icons.Rounded.Map,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = "Location sharing is currently turned off by the child.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                    }
                }
            }
        }

        if (uiState.selectedChild != null) {
            item {
                GlassCard {
                    Text(
                        text = "Add Saved Zone / Geofence for ${uiState.selectedChild!!.displayName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("HOME", "SCHOOL", "CUSTOM").forEach { type ->
                            FilterChip(
                                selected = placeType == type,
                                onClick = { placeType = type },
                                label = { Text(type) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = zoneName,
                        onValueChange = { zoneName = it },
                        label = { Text("Zone Name (e.g., School, Home)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = latInput,
                            onValueChange = { latInput = it },
                            label = { Text("Latitude") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = lonInput,
                            onValueChange = { lonInput = it },
                            label = { Text("Longitude") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = radiusInput,
                        onValueChange = { radiusInput = it },
                        label = { Text("Radius (meters, 50–5000)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    validationError?.let { msg ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = c.alert)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    PrimaryActionButton(
                        text = "Save Geofence",
                        onClick = {
                            val lat = latInput.toDoubleOrNull()
                            val lon = lonInput.toDoubleOrNull()
                            val rad = radiusInput.toFloatOrNull()
                            when {
                                zoneName.isBlank() -> validationError = "Enter a zone name."
                                lat == null || lat !in -90.0..90.0 -> validationError = "Enter a valid latitude (-90 to 90)."
                                lon == null || lon !in -180.0..180.0 -> validationError = "Enter a valid longitude (-180 to 180)."
                                rad == null || rad !in 50f..5000f -> validationError = "Radius must be 50–5000 meters."
                                else -> {
                                    validationError = null
                                    onSaveGeofence(zoneName.trim(), lat, lon, rad, placeType)
                                    zoneName = ""
                                }
                            }
                        },
                        enabled = !uiState.isBusy,
                        icon = Icons.Rounded.AddLocationAlt,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (uiState.geofences.isNotEmpty()) {
            item { SectionHeader(title = "Configured Safe Zones (${uiState.geofences.size})") }
            items(uiState.geofences, key = { it.id }) { zone ->
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${zone.name} (${zone.placeType})", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                            Text(
                                text = "${"%.4f".format(zone.latitude)}, ${"%.4f".format(zone.longitude)} • ${zone.radiusMeters.toInt()}m",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textMuted
                            )
                        }
                        IconButton(onClick = { onDeleteGeofence(zone.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete geofence", tint = c.alert)
                        }
                    }
                }
            }
        }

        if (uiState.locationHistory.isNotEmpty()) {
            item { SectionHeader(title = "Recent Location History (${uiState.locationHistory.size})") }
            items(uiState.locationHistory.take(15), key = { it.id }) { pt ->
                GlassCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = c.cyan)
                            Text(
                                text = "${"%.5f".format(pt.latitude)}, ${"%.5f".format(pt.longitude)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textPrimary
                            )
                        }
                        Text(
                            text = if (pt.recordedAtEpochMs > 0) timeFmt.format(Instant.ofEpochMilli(pt.recordedAtEpochMs)) else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted
                        )
                    }
                }
            }
        }

        item {
            SecondaryActionButton(
                text = "Refresh Location & Geofences",
                onClick = onRefresh,
                icon = Icons.Rounded.Refresh,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun AlertsScreen(
    uiState: ParentShellUiState,
    onRefresh: () -> Unit,
    onRespondTimeRequest: (String, Boolean) -> Unit,
    onMarkNotificationRead: (String?, Boolean) -> Unit,
    onAddEmergencyContact: (String, String, String) -> Unit,
    onDeleteEmergencyContact: (String) -> Unit,
    onSaveNotificationPreferences: (NotificationPreferences) -> Unit
) {
    val c = SafetyTheme.colors
    var filter by remember { mutableStateOf("ALL") }
    var contactName by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }
    var contactRelation by remember { mutableStateOf("") }
    val prefs = uiState.notificationPreferences

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.primaryBlue,
        unfocusedBorderColor = c.border,
        focusedTextColor = c.textPrimary,
        unfocusedTextColor = c.textPrimary,
        focusedLabelColor = c.cyan,
        unfocusedLabelColor = c.textSecondary,
        cursorColor = c.cyan
    )

    val filteredNotifs = uiState.notifications.filter { n ->
        when (filter) {
            "UNREAD" -> !n.read
            "SOS" -> n.category.contains("SOS", ignoreCase = true) || n.priority == "CRITICAL"
            else -> true
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        uiState.errorMessage?.let { err ->
            item { StatusBanner(Icons.Rounded.NotificationsActive, err, BannerTone.ERROR) }
        }
        uiState.statusMessage?.let { msg ->
            item { StatusBanner(Icons.Rounded.NotificationsActive, msg, BannerTone.SUCCESS) }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryActionButton(
                    text = "Refresh",
                    onClick = onRefresh,
                    icon = Icons.Rounded.Refresh,
                    modifier = Modifier.weight(1f)
                )
                SecondaryActionButton(
                    text = "Mark All Read",
                    onClick = { onMarkNotificationRead(null, true) },
                    icon = Icons.Rounded.DoneAll,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("ALL", "UNREAD", "SOS", "REQUESTS").forEach { tab ->
                    FilterChip(
                        selected = filter == tab,
                        onClick = { filter = tab },
                        label = { Text(tab) }
                    )
                }
            }
        }

        if ((filter == "ALL" || filter == "REQUESTS") && uiState.timeRequests.isNotEmpty()) {
            item { SectionHeader(title = "Time-Extension Requests (${uiState.timeRequests.size})") }
            items(uiState.timeRequests, key = { it.id }) { req ->
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("+${req.requestedMinutes}m Request", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                        CapabilityBadge(
                            state = when (req.status) {
                                "APPROVED" -> CapabilityState.IMPLEMENTED
                                "DENIED" -> CapabilityState.UNAVAILABLE
                                else -> CapabilityState.PARTIAL
                            }
                        )
                    }
                    if (req.reason.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(req.reason, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                    if (req.status == "PENDING") {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryActionButton(
                                text = "Approve",
                                onClick = { onRespondTimeRequest(req.id, true) },
                                enabled = !uiState.isBusy,
                                modifier = Modifier.weight(1f)
                            )
                            SecondaryActionButton(
                                text = "Deny",
                                onClick = { onRespondTimeRequest(req.id, false) },
                                enabled = !uiState.isBusy,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        if ((filter == "ALL" || filter == "SOS") && uiState.emergencyEvents.isNotEmpty()) {
            item { SectionHeader(title = "Emergency SOS Events (${uiState.emergencyEvents.size})") }
            items(uiState.emergencyEvents, key = { it.id }) { sos ->
                CapabilityRow(
                    icon = Icons.Rounded.Emergency,
                    title = if (sos.cancelledAtEpochMs != null) "SOS Cancelled (Accidental)" else "Emergency SOS Activated",
                    description = "At ${if (sos.triggeredAtEpochMs > 0) timeFmt.format(Instant.ofEpochMilli(sos.triggeredAtEpochMs)) else "Unknown"} • Status: ${sos.deliveryStatus}" +
                        if (sos.latitude != null && sos.longitude != null) " • ${"%.5f".format(sos.latitude)}, ${"%.5f".format(sos.longitude)}" else "",
                    state = if (sos.cancelledAtEpochMs != null) CapabilityState.PARTIAL else CapabilityState.UNAVAILABLE
                )
            }
        }

        if (filter != "REQUESTS") {
            if (filteredNotifs.isEmpty()) {
                item {
                    HonestEmptyStateCard(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "No Matching Alerts",
                        description = "SOS alerts, geofence events, screen-time warnings, and policy changes sync here from Supabase.",
                        badgeState = CapabilityState.PARTIAL
                    )
                }
            } else {
                item { SectionHeader(title = "Notifications (${filteredNotifs.size})") }
                items(filteredNotifs, key = { it.id }) { item ->
                    val prio = runCatching { AlertPriority.valueOf(item.priority) }.getOrDefault(AlertPriority.NORMAL)
                    GlassCard(onClick = { if (!item.read) onMarkNotificationRead(item.id, false) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.title + if (!item.read) " •" else "",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (!item.read) c.textPrimary else c.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            PriorityBadge(priority = prio)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(item.body, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        Text(
                            text = if (item.createdAtEpochMs > 0) timeFmt.format(Instant.ofEpochMilli(item.createdAtEpochMs)) else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Emergency Contacts (Shared with Kids SOS)",
                subtitle = "Shown directly on the child's Emergency SOS screen for quick dialing"
            )
            Spacer(modifier = Modifier.height(6.dp))
            GlassCard {
                OutlinedTextField(
                    value = contactName,
                    onValueChange = { contactName = it },
                    label = { Text("Name (e.g., Mom, Dad, School)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it },
                        label = { Text("Phone Number") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = contactRelation,
                        onValueChange = { contactRelation = it },
                        label = { Text("Relation") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                PrimaryActionButton(
                    text = "Add Emergency Contact",
                    onClick = {
                        if (contactName.isNotBlank() && contactPhone.isNotBlank()) {
                            onAddEmergencyContact(contactName, contactPhone, contactRelation)
                            contactName = ""
                            contactPhone = ""
                            contactRelation = ""
                        }
                    },
                    enabled = !uiState.isBusy && uiState.family != null,
                    icon = Icons.Rounded.ContactPhone,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        items(uiState.emergencyContacts, key = { it.id }) { contact ->
            GlassCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${contact.name} (${contact.relationship.ifBlank { "Emergency" }})", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                        Text(contact.phone, style = MaterialTheme.typography.bodySmall, color = c.cyan)
                    }
                    IconButton(onClick = { onDeleteEmergencyContact(contact.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete contact", tint = c.alert)
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Notification Preferences")
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingToggleRow(Icons.Rounded.Emergency, "Emergency SOS Alerts", "Immediate high-priority push delivery", prefs.sosEnabled, {
                    onSaveNotificationPreferences(prefs.copy(sosEnabled = it))
                })
                SettingToggleRow(Icons.Rounded.LocationOn, "Geofence Arrival & Exit", "Notify on safe-zone transitions", prefs.geofenceEnabled, {
                    onSaveNotificationPreferences(prefs.copy(geofenceEnabled = it))
                })
                SettingToggleRow(Icons.Rounded.Schedule, "Screen-Time Warnings", "Limit reached & schedule changes", prefs.screenTimeEnabled, {
                    onSaveNotificationPreferences(prefs.copy(screenTimeEnabled = it))
                })
                SettingToggleRow(Icons.Rounded.Settings, "Time & Unlock Requests", "When a child requests extra time", prefs.requestsEnabled, {
                    onSaveNotificationPreferences(prefs.copy(requestsEnabled = it))
                })
            }
        }
    }
}
