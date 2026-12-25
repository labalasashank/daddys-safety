package com.daddyssafety.parent.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.daddyssafety.core.designsystem.components.CapabilityBadge
import com.daddyssafety.core.designsystem.components.CapabilityRow
import com.daddyssafety.core.designsystem.components.GlassCard
import com.daddyssafety.core.designsystem.components.HonestEmptyStateCard
import com.daddyssafety.core.designsystem.components.PrimaryActionButton
import com.daddyssafety.core.designsystem.components.SecondaryActionButton
import com.daddyssafety.core.designsystem.components.SectionHeader
import com.daddyssafety.core.designsystem.theme.SafetyTheme
import com.daddyssafety.core.designsystem.theme.SafetyThemeMode
import com.daddyssafety.core.model.BrandInfo
import com.daddyssafety.core.model.CapabilityState
import com.daddyssafety.core.model.EnrollmentMode
import com.daddyssafety.core.model.FamilyRole
import com.daddyssafety.parent.ui.ParentShellUiState
import com.daddyssafety.parent.ui.QrCodeBitmapGenerator
import kotlinx.coroutines.delay

@Composable
fun ChildrenScreen(
    uiState: ParentShellUiState,
    onCreateFamily: (String) -> Unit,
    onGenerateQr: (String) -> Unit,
    onDismissQr: () -> Unit,
    onRevokeDevice: (String) -> Unit,
    onLockDevice: (String) -> Unit,
    onRequestScreenShare: (String, String) -> Unit,
    onRefresh: () -> Unit,
    onOpenChildProfile: (String) -> Unit = {}
) {
    val c = SafetyTheme.colors
    var familyNameInput by remember { mutableStateOf("") }
    var childNameInput by remember { mutableStateOf("") }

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

        if (uiState.family == null) {
            item {
                GlassCard {
                    Text(
                        text = "Create Your Family Account",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Assigns your signed-in account (${uiState.authUser?.email.orEmpty()}) as Primary Parent via Supabase Edge Functions. Supports max 1 co-parent and 3 child devices.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = familyNameInput,
                        onValueChange = { familyNameInput = it },
                        label = { Text("Family Name (e.g., Sashank Family)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    PrimaryActionButton(
                        text = "Create Family",
                        onClick = { onCreateFamily(familyNameInput) },
                        enabled = !uiState.isBusy,
                        icon = Icons.Rounded.AdminPanelSettings,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            item {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pair a Child Device (${uiState.activeChildDevices.size}/3)",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary
                        )
                        CapabilityBadge(state = CapabilityState.IMPLEMENTED)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Generates a single-use, SHA-256 hashed pairing token valid for 10 minutes. Scan it from Daddy's Safety Kids.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = childNameInput,
                        onValueChange = { childNameInput = it },
                        label = { Text("Child Name / Label") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    PrimaryActionButton(
                        text = "Generate Pairing QR Code",
                        onClick = { onGenerateQr(childNameInput) },
                        enabled = !uiState.isBusy && uiState.activeChildDevices.size < 3,
                        icon = Icons.Rounded.QrCode2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            uiState.activeQr?.let { qrSession ->
                item {
                    val bitmap = remember(qrSession.encodedText) {
                        QrCodeBitmapGenerator.generate(qrSession.encodedText, 720)
                    }
                    val context = LocalContext.current
                    var copied by remember(qrSession.encodedText) { mutableStateOf(false) }
                    var remainingSeconds by remember(qrSession.payload.expiresAtEpochMs) {
                        mutableLongStateOf(
                            ((qrSession.payload.expiresAtEpochMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                        )
                    }
                    LaunchedEffect(qrSession.payload.expiresAtEpochMs) {
                        var tick = 0
                        while (remainingSeconds > 0L) {
                            delay(1000L)
                            tick++
                            remainingSeconds = ((qrSession.payload.expiresAtEpochMs - System.currentTimeMillis()) / 1000L)
                                .coerceAtLeast(0L)
                            // Auto-refresh every 5 seconds while QR is displayed so newly paired child appears automatically.
                            if (tick % 5 == 0) {
                                onRefresh()
                            }
                        }
                    }

                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "QR for ${qrSession.payload.childName.ifBlank { "Child Device" }}",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.textPrimary
                            )
                            Text(
                                text = if (remainingSeconds > 0) "${remainingSeconds / 60}m ${remainingSeconds % 60}s" else "EXPIRED",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (remainingSeconds > 60) c.safe else c.alert
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White)
                                .padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "Single-use child pairing QR code",
                                modifier = Modifier.size(220.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Single-use • Session ${qrSession.payload.sessionId.take(10)}…",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        SecondaryActionButton(
                            text = if (copied) "Copied Pairing Code!" else "Copy Pairing Code",
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Pairing Code", qrSession.encodedText))
                                copied = true
                            },
                            icon = Icons.Rounded.QrCode2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        SecondaryActionButton(
                            text = "Dismiss QR Code",
                            onClick = onDismissQr,
                            icon = Icons.Rounded.Close,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (uiState.activeChildDevices.isEmpty()) {
                item {
                    HonestEmptyStateCard(
                        icon = Icons.Rounded.ChildCare,
                        title = "No Child Devices Enrolled",
                        description = "Generate a pairing QR code above and scan it in Daddy's Safety Kids, or tap Refresh if you just paired.",
                        badgeState = CapabilityState.PARTIAL
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SecondaryActionButton(
                        text = "Refresh Paired Devices",
                        onClick = onRefresh,
                        icon = Icons.Rounded.Refresh,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeader(title = "Enrolled Child Devices (${uiState.activeChildDevices.size}/3)")
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    SecondaryActionButton(
                        text = "Refresh Devices",
                        onClick = onRefresh,
                        icon = Icons.Rounded.Refresh,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                items(uiState.activeChildDevices, key = { it.id }) { device ->
                    val childName = uiState.children.firstOrNull { it.id == device.childId }?.displayName
                    GlassCard(
                        onClick = device.childId?.let { id -> { onOpenChildProfile(id) } }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = childName?.ifBlank { null } ?: device.deviceName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.textPrimary
                                )
                                Text(
                                    text = device.deviceName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.cyan
                                )
                            }
                            CapabilityBadge(
                                state = if (device.isDeviceOwner) CapabilityState.IMPLEMENTED else CapabilityState.PARTIAL
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${device.model} • API ${device.androidApiLevel}" +
                                (device.batteryPercent?.let { " • Battery $it%" } ?: "") +
                                " • ${device.enrollmentMode.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SecondaryActionButton(
                                text = "Lock",
                                onClick = { onLockDevice(device.id) },
                                enabled = !uiState.isBusy,
                                icon = Icons.Rounded.Lock,
                                modifier = Modifier.weight(1f)
                            )
                            SecondaryActionButton(
                                text = "Share Req",
                                onClick = { device.childId?.let { onRequestScreenShare(it, device.id) } },
                                enabled = !uiState.isBusy && device.childId != null,
                                icon = Icons.Rounded.QrCode2,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        SecondaryActionButton(
                            text = "Revoke Device",
                            onClick = { onRevokeDevice(device.id) },
                            icon = Icons.Rounded.Devices,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Supported Enrollment Modes",
                subtitle = "Exact Android capability boundaries — no false claims"
            )
        }
        item {
            CapabilityRow(
                icon = Icons.Rounded.PhonelinkSetup,
                title = EnrollmentMode.STANDARD_SUPERVISION.displayName,
                description = EnrollmentMode.STANDARD_SUPERVISION.summary,
                state = CapabilityState.IMPLEMENTED
            )
        }
        item {
            CapabilityRow(
                icon = Icons.Rounded.Lock,
                title = EnrollmentMode.ADVANCED_SUPERVISION.displayName,
                description = EnrollmentMode.ADVANCED_SUPERVISION.summary,
                state = CapabilityState.DEVICE_OWNER_REQUIRED
            )
        }
    }
}

@Composable
fun SettingsScreen(
    uiState: ParentShellUiState,
    onRefreshStatus: () -> Unit,
    onInviteCoParent: (String) -> Unit,
    onAcceptCoParentInvite: (String) -> Unit,
    onAuthorizeCoParent: (String) -> Unit,
    onRevokeCoParentInvite: (String) -> Unit,
    onRemoveCoParent: () -> Unit,
    onSetThemeMode: (String) -> Unit,
    onSetAppLockEnabled: (Boolean) -> Unit = {},
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    val c = SafetyTheme.colors
    var coParentEmail by remember { mutableStateOf("") }
    var inviteCodeInput by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = c.card,
            titleContentColor = c.alert,
            textContentColor = c.textSecondary,
            title = { Text("Delete Account & Data?") },
            text = {
                Text(
                    "As Primary Parent, this permanently deletes your family record, paired child devices, usage history, locations, SOS events, and audit logs from Supabase, then removes your login."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount()
                    }
                ) {
                    Text("Delete Permanently", color = c.alert)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = c.textPrimary)
                }
            }
        )
    }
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
        item {
            GlassCard {
                Text(
                    text = "Signed-In Account",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${uiState.authUser?.displayName.orEmpty().ifBlank { "Parent" }} • ${uiState.authUser?.email.orEmpty()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.cyan
                )
                Text(
                    text = "Role: ${uiState.userAccount?.role?.name ?: "Unassigned (create family)"} • Verified: ${uiState.authUser?.emailVerified == true}",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = uiState.deviceSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                SecondaryActionButton(
                    text = "Sign Out",
                    onClick = onSignOut,
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (uiState.family == null) {
            item {
                GlassCard {
                    Text("Accept Co-Parent Invitation", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (uiState.authUser?.emailVerified == true) {
                            "Paste the invitation ID shared by the primary parent. They will then authorize your access."
                        } else {
                            "Verify your email address first — accepting a co-parent invitation requires email_verified = true."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.authUser?.emailVerified == true) c.textSecondary else c.warn
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = inviteCodeInput,
                        onValueChange = { inviteCodeInput = it },
                        label = { Text("Invitation ID") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PrimaryActionButton(
                        text = "Accept Invitation",
                        onClick = { onAcceptCoParentInvite(inviteCodeInput) },
                        enabled = !uiState.isBusy && uiState.authUser?.emailVerified == true && inviteCodeInput.isNotBlank(),
                        icon = Icons.Rounded.GroupAdd,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (uiState.family != null) {
            item {
                val isPrimary = uiState.userAccount?.role == FamilyRole.PRIMARY_PARENT
                GlassCard {
                    Text(
                        text = "Authorize Co-Parent (Max 1)",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (uiState.family.coParentUid != null) {
                            "An authorized co-parent is linked. Only the primary parent can remove them."
                        } else {
                            "No paid email service is configured — share the generated Invitation ID manually with your co-parent."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                    if (uiState.family.coParentUid != null && isPrimary) {
                        Spacer(modifier = Modifier.height(10.dp))
                        SecondaryActionButton(
                            text = "Remove Authorized Co-Parent",
                            onClick = onRemoveCoParent,
                            enabled = !uiState.isBusy,
                            icon = Icons.Rounded.DeleteForever,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (isPrimary) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = coParentEmail,
                            onValueChange = { coParentEmail = it },
                            label = { Text("Co-Parent Email") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        PrimaryActionButton(
                            text = "Create Co-Parent Invitation",
                            onClick = { onInviteCoParent(coParentEmail) },
                            enabled = !uiState.isBusy && uiState.family.coParentUid == null,
                            icon = Icons.Rounded.GroupAdd,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        if (uiState.coParentInvitations.isNotEmpty()) {
            item { SectionHeader(title = "Co-Parent Invitations (${uiState.coParentInvitations.size})") }
            items(uiState.coParentInvitations, key = { it.id }) { inv ->
                val isPrimary = uiState.userAccount?.role == FamilyRole.PRIMARY_PARENT
                GlassCard {
                    Text("${inv.email} • ${inv.status}", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                    Text("ID: ${inv.id}", style = MaterialTheme.typography.labelSmall, color = c.cyan)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isPrimary && inv.status == "AWAITING_AUTHORIZATION") {
                            PrimaryActionButton(
                                text = "Authorize",
                                onClick = { onAuthorizeCoParent(inv.id) },
                                enabled = !uiState.isBusy,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (isPrimary && (inv.status == "PENDING" || inv.status == "AWAITING_AUTHORIZATION")) {
                            SecondaryActionButton(
                                text = "Cancel",
                                onClick = { onRevokeCoParentInvite(inv.id) },
                                enabled = !uiState.isBusy,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (!isPrimary && inv.status == "PENDING" && uiState.family == null) {
                            PrimaryActionButton(
                                text = "Accept",
                                onClick = { onAcceptCoParentInvite(inv.id) },
                                enabled = !uiState.isBusy && uiState.authUser?.emailVerified == true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    androidx.compose.material3.Icon(Icons.Rounded.Palette, contentDescription = null, tint = c.cyan)
                    Text("Appearance Theme", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SafetyThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = uiState.themeModeKey.equals(mode.storageKey, ignoreCase = true),
                            onClick = { onSetThemeMode(mode.storageKey) },
                            label = { Text(mode.storageKey.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
            }
        }

        item {
            com.daddyssafety.core.designsystem.components.SettingToggleRow(
                icon = Icons.Rounded.Lock,
                title = "App Lock (Biometric / PIN)",
                subtitle = "Require fingerprint, face, or device PIN whenever Daddy's Safety Parent opens.",
                checked = uiState.appLockEnabled,
                onCheckedChange = onSetAppLockEnabled
            )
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

        if (uiState.auditLogs.isNotEmpty()) {
            item {
                SectionHeader(title = "Recent Audit Logs (${uiState.auditLogs.size})")
            }
            items(uiState.auditLogs.take(10), key = { it.id }) { log ->
                CapabilityRow(
                    icon = Icons.Rounded.History,
                    title = log.action,
                    description = "${log.details} (${log.actorRole})",
                    state = CapabilityState.IMPLEMENTED
                )
            }
        }

        item {
            CapabilityRow(
                icon = Icons.Rounded.Storage,
                title = "Supabase PostgreSQL (Single Source of Truth)",
                description = "Authoritative family, policy, restriction, and usage data lives in Supabase PostgreSQL with restrictive RLS. Cloud Firestore is locked default-deny.",
                state = CapabilityState.IMPLEMENTED,
                onClick = onRefreshStatus
            )
        }
        item {
            CapabilityRow(
                icon = Icons.Rounded.Security,
                title = "Hybrid Auth & Edge Functions",
                description = "Firebase Auth ID tokens verified via Google JWKS on every Supabase RLS query and Edge Function call.",
                state = CapabilityState.IMPLEMENTED
            )
        }
        item {
            CapabilityRow(
                icon = Icons.AutoMirrored.Rounded.HelpOutline,
                title = "About ${BrandInfo.PLATFORM_NAME}",
                description = "${BrandInfo.TAGLINE} • Transparent parental control built on Firebase Spark + Supabase Free ($0).",
                state = CapabilityState.IMPLEMENTED
            )
        }
        item {
            CapabilityRow(
                icon = Icons.Rounded.DeleteForever,
                title = "Account Deletion & Data Retention",
                description = "Permanently delete your account and Supabase family data (tap to confirm).",
                state = CapabilityState.IMPLEMENTED,
                onClick = { showDeleteConfirm = true }
            )
        }
    }
}
