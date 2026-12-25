package com.daddyssafety.kids.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.daddyssafety.core.designsystem.components.BannerTone
import com.daddyssafety.core.designsystem.components.SafetyBackground
import com.daddyssafety.core.designsystem.components.ShieldLogo
import com.daddyssafety.core.designsystem.components.StatusBadge
import com.daddyssafety.core.designsystem.components.StatusBanner
import com.daddyssafety.core.designsystem.components.rememberIsOnline
import com.daddyssafety.core.designsystem.theme.SafetyTheme
import com.daddyssafety.core.model.BrandInfo
import com.daddyssafety.kids.navigation.KidsDestination
import com.daddyssafety.kids.ui.screens.AppRestrictionsScreen
import com.daddyssafety.kids.ui.screens.EmergencySosScreen
import com.daddyssafety.kids.ui.screens.KidsHomeScreen
import com.daddyssafety.kids.ui.screens.MyScreenTimeScreen
import com.daddyssafety.kids.ui.screens.PrivacyPermissionsScreen
import com.daddyssafety.kids.ui.screens.QrPairingScannerOverlay
import com.daddyssafety.kids.ui.screens.RequestsScreen
import com.daddyssafety.kids.ui.screens.SafetyStatusScreen
import kotlinx.coroutines.launch

@Composable
fun KidsAppShell(
    viewModel: KidsShellViewModel = hiltViewModel()
) {
    val c = SafetyTheme.colors
    val isOnline = rememberIsOnline()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Re-read real Android permissions & Device Owner state whenever user returns from Settings.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: KidsDestination.HOME.route
    val currentDestination = KidsDestination.entries.firstOrNull { it.route == currentRoute }
        ?: KidsDestination.HOME

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    fun navigateTo(destination: KidsDestination) {
        navController.navigate(destination.route) {
            popUpTo(KidsDestination.HOME.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
        scope.launch { drawerState.close() }
    }

    if (uiState.isScannerOpen) {
        QrPairingScannerOverlay(
            onQrDecoded = viewModel::onQrCodeScanned,
            onCancel = viewModel::closeScanner
        )
        return
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = c.navBar,
                drawerContentColor = c.textPrimary,
                modifier = Modifier.width(304.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ShieldLogo(size = 44.dp)
                        Column {
                            Text(
                                text = BrandInfo.KIDS_APP_NAME,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.textPrimary
                            )
                            Text(
                                text = BrandInfo.TAGLINE,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.violet
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    HorizontalDivider(color = c.border.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "CHILD DASHBOARD (7 MODULES)",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    KidsDestination.entries.forEach { dest ->
                        val selected = dest == currentDestination
                        val shape = RoundedCornerShape(14.dp)
                        val iconTint = when {
                            dest == KidsDestination.EMERGENCY_SOS -> c.alert
                            selected -> c.cyan
                            else -> c.textSecondary
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(shape)
                                .background(
                                    if (selected) c.purple.copy(alpha = 0.20f)
                                    else Color.Transparent
                                )
                                .border(
                                    width = if (selected) 1.dp else 0.dp,
                                    color = if (selected) c.purple.copy(alpha = 0.5f)
                                    else Color.Transparent,
                                    shape = shape
                                )
                                .clickable { navigateTo(dest) }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.title,
                                tint = iconTint,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = dest.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) c.textPrimary else c.textSecondary
                                )
                                Text(
                                    text = dest.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = c.border.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = BrandInfo.CURRENT_MILESTONE,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }
        }
    ) {
        SafetyBackground {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(c.card.copy(alpha = 0.9f))
                                    .border(1.dp, c.border, RoundedCornerShape(12.dp))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Menu,
                                    contentDescription = "Open navigation menu",
                                    tint = c.textPrimary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentDestination.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = BrandInfo.KIDS_APP_NAME,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textMuted,
                                    maxLines = 1
                                )
                            }
                            StatusBadge(
                                text = when {
                                    uiState.isDeviceOwner -> "Device Owner"
                                    uiState.localEnrollment.isEnrolled -> "Enrolled"
                                    else -> "Unenrolled"
                                },
                                accentColor = when {
                                    uiState.isDeviceOwner || uiState.localEnrollment.isEnrolled -> c.safe
                                    else -> c.cyan
                                },
                                backgroundColor = when {
                                    uiState.isDeviceOwner || uiState.localEnrollment.isEnrolled -> c.safeSoft
                                    else -> c.infoSoft
                                },
                                pulse = isOnline && (uiState.isDeviceOwner || uiState.localEnrollment.isEnrolled)
                            )
                        }
                        if (!isOnline) {
                            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)) {
                                StatusBanner(
                                    icon = Icons.Rounded.WifiOff,
                                    message = "Offline — activity & requests will sync when reconnected.",
                                    tone = BannerTone.WARNING
                                )
                            }
                        }
                    }
                },
                bottomBar = {
                    KidsBottomBar(
                        currentDestination = currentDestination,
                        onNavigate = ::navigateTo,
                        onOpenMenu = { scope.launch { drawerState.open() } }
                    )
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = KidsDestination.HOME.route,
                    enterTransition = { fadeIn() },
                    exitTransition = { fadeOut() },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable(KidsDestination.HOME.route) {
                        KidsHomeScreen(
                            uiState = uiState,
                            onNavigate = ::navigateTo,
                            onCheckInSafe = viewModel::sendSafeCheckIn
                        )
                    }
                    composable(KidsDestination.MY_SCREEN_TIME.route) {
                        MyScreenTimeScreen(
                            uiState = uiState,
                            onSyncNow = viewModel::syncUsageNow,
                            onOpenPrivacy = { navigateTo(KidsDestination.PRIVACY_PERMISSIONS) },
                            onOpenRequests = { navigateTo(KidsDestination.REQUESTS) }
                        )
                    }
                    composable(KidsDestination.APP_RESTRICTIONS.route) {
                        AppRestrictionsScreen(
                            uiState = uiState,
                            onSyncNow = viewModel::syncUsageNow
                        )
                    }
                    composable(KidsDestination.SAFETY_STATUS.route) {
                        SafetyStatusScreen(
                            uiState = uiState,
                            onRefresh = viewModel::refresh,
                            onOpenScanner = viewModel::openScanner,
                            onClearDeviceOwner = viewModel::clearDeviceOwnerIfActive,
                            onClearLocalEnrollment = viewModel::clearLocalEnrollment,
                            onToggleLocationSharing = viewModel::setLocationSharing,
                            onRespondSession = viewModel::respondMonitoringSession,
                            onActivateSession = viewModel::activateApprovedSession,
                            onEndSession = viewModel::endMonitoringSession
                        )
                    }
                    composable(KidsDestination.REQUESTS.route) {
                        RequestsScreen(
                            uiState = uiState,
                            onSubmitRequest = viewModel::submitTimeRequest
                        )
                    }
                    composable(KidsDestination.EMERGENCY_SOS.route) {
                        EmergencySosScreen(
                            uiState = uiState,
                            onTriggerSos = viewModel::triggerEmergencySos,
                            onCancelSos = viewModel::cancelActiveSos
                        )
                    }
                    composable(KidsDestination.PRIVACY_PERMISSIONS.route) {
                        PrivacyPermissionsScreen(
                            uiState = uiState,
                            onRefresh = viewModel::refresh
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KidsBottomBar(
    currentDestination: KidsDestination,
    onNavigate: (KidsDestination) -> Unit,
    onOpenMenu: () -> Unit
) {
    val c = SafetyTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(c.navBar.copy(alpha = 0.94f))
            .border(1.dp, c.border.copy(alpha = 0.85f), RoundedCornerShape(22.dp))
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        KidsDestination.bottomBarItems.forEach { dest ->
            val selected = dest == currentDestination
            val tint = when {
                dest == KidsDestination.EMERGENCY_SOS -> c.alert
                selected -> c.cyan
                else -> c.textMuted
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        when {
                            selected && dest == KidsDestination.EMERGENCY_SOS -> c.alertSoft
                            selected -> c.purple.copy(alpha = 0.22f)
                            else -> Color.Transparent
                        }
                    )
                    .clickable { onNavigate(dest) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = dest.icon,
                    contentDescription = dest.title,
                    tint = tint,
                    modifier = Modifier.size(21.dp)
                )
                Text(
                    text = dest.shortTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected || dest == KidsDestination.EMERGENCY_SOS) c.textPrimary else c.textMuted,
                    maxLines = 1
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenMenu)
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Menu,
                contentDescription = "All 7 sections",
                tint = if (!currentDestination.showInBottomBar) c.violet else c.textMuted,
                modifier = Modifier.size(21.dp)
            )
            Text(
                text = "More",
                style = MaterialTheme.typography.labelSmall,
                color = if (!currentDestination.showInBottomBar) c.textPrimary else c.textMuted,
                maxLines = 1
            )
        }
    }
}
