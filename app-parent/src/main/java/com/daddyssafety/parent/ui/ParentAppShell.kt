package com.daddyssafety.parent.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.daddyssafety.core.designsystem.components.BannerTone
import com.daddyssafety.core.designsystem.components.SafetyBackground
import com.daddyssafety.core.designsystem.components.ShieldLogo
import com.daddyssafety.core.designsystem.components.StatusBadge
import com.daddyssafety.core.designsystem.components.StatusBanner
import com.daddyssafety.core.designsystem.components.rememberIsOnline
import com.daddyssafety.core.designsystem.theme.SafetyTheme
import com.daddyssafety.core.model.BrandInfo
import com.daddyssafety.parent.navigation.ParentDestination
import com.daddyssafety.parent.ui.screens.AlertsScreen
import com.daddyssafety.parent.ui.screens.AppManagementScreen
import com.daddyssafety.parent.ui.screens.ChildProfileScreen
import com.daddyssafety.parent.ui.screens.ChildrenScreen
import com.daddyssafety.parent.ui.screens.DashboardScreen
import com.daddyssafety.parent.ui.screens.DigitalSafetyScreen
import com.daddyssafety.parent.ui.screens.LiveMonitoringScreen
import com.daddyssafety.parent.ui.screens.LocationScreen
import com.daddyssafety.parent.ui.screens.ParentAuthScreen
import com.daddyssafety.parent.ui.screens.ReportsScreen
import com.daddyssafety.parent.ui.screens.ScreenTimeScreen
import com.daddyssafety.parent.ui.screens.SettingsScreen
import kotlinx.coroutines.launch

@Composable
fun ParentAppShell(
    viewModel: ParentShellViewModel = hiltViewModel()
) {
    val c = SafetyTheme.colors
    val isOnline = rememberIsOnline()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ParentDestination.DASHBOARD.route
    val isChildProfileRoute = currentRoute == ParentDestination.CHILD_PROFILE_ROUTE
    val currentDestination = ParentDestination.entries.firstOrNull { it.route == currentRoute }
        ?: ParentDestination.DASHBOARD

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    fun navigateTo(destination: ParentDestination) {
        viewModel.clearMessages()
        navController.navigate(destination.route) {
            popUpTo(ParentDestination.DASHBOARD.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
        scope.launch { drawerState.close() }
    }

    fun openChildProfile(childId: String) {
        viewModel.clearMessages()
        navController.navigate(ParentDestination.childProfileRoute(childId)) {
            launchSingleTop = true
        }
    }

    if (uiState.authUser == null) {
        SafetyBackground {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                if (!isOnline) {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        StatusBanner(
                            icon = Icons.Rounded.WifiOff,
                            message = "Offline — sign in requires an internet connection.",
                            tone = BannerTone.WARNING
                        )
                    }
                }
                ParentAuthScreen(
                    uiState = uiState,
                    onSignIn = viewModel::signIn,
                    onRegister = viewModel::register,
                    onResetPassword = viewModel::sendPasswordReset
                )
            }
        }
        return
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = c.surface,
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
                                text = BrandInfo.PARENT_APP_NAME,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.textPrimary
                            )
                            Text(
                                text = BrandInfo.TAGLINE,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.cyan
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    HorizontalDivider(color = c.border.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "PARENT CONSOLE (${ParentDestination.entries.size} MODULES)",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    ParentDestination.entries.forEach { dest ->
                        val selected = !isChildProfileRoute && dest == currentDestination
                        val shape = RoundedCornerShape(14.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(shape)
                                .background(
                                    if (selected) c.primaryBlue.copy(alpha = 0.16f)
                                    else Color.Transparent
                                )
                                .border(
                                    width = if (selected) 1.dp else 0.dp,
                                    color = if (selected) c.primaryBlue.copy(alpha = 0.5f)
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
                                tint = if (selected) c.cyan else c.textSecondary,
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
                                onClick = {
                                    if (isChildProfileRoute) navController.popBackStack()
                                    else scope.launch { drawerState.open() }
                                },
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(c.card.copy(alpha = 0.9f))
                                    .border(1.dp, c.border, RoundedCornerShape(12.dp))
                            ) {
                                Icon(
                                    imageVector = if (isChildProfileRoute) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Menu,
                                    contentDescription = if (isChildProfileRoute) "Back" else "Open navigation menu",
                                    tint = c.textPrimary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isChildProfileRoute) "Child Profile" else currentDestination.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = BrandInfo.PARENT_APP_NAME,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textMuted,
                                    maxLines = 1
                                )
                            }
                            if (uiState.firebaseStatus.isConfigured) {
                                StatusBadge(
                                    text = "Connected",
                                    accentColor = c.safe,
                                    backgroundColor = c.safeSoft,
                                    pulse = isOnline
                                )
                            } else {
                                StatusBadge(
                                    text = "No Firebase",
                                    accentColor = c.warn,
                                    backgroundColor = c.warnSoft
                                )
                            }
                        }
                        if (!isOnline) {
                            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)) {
                                StatusBanner(
                                    icon = Icons.Rounded.WifiOff,
                                    message = "You're offline. Showing last loaded family snapshot.",
                                    tone = BannerTone.WARNING
                                )
                            }
                        }
                    }
                },
                bottomBar = {
                    ParentBottomBar(
                        currentDestination = currentDestination,
                        isChildProfileRoute = isChildProfileRoute,
                        onNavigate = ::navigateTo,
                        onOpenMenu = { scope.launch { drawerState.open() } }
                    )
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = ParentDestination.DASHBOARD.route,
                    enterTransition = { fadeIn() },
                    exitTransition = { fadeOut() },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable(ParentDestination.DASHBOARD.route) {
                        DashboardScreen(
                            uiState = uiState,
                            onRefreshStatus = viewModel::refreshStatus,
                            onNavigate = ::navigateTo,
                            onOpenChildProfile = ::openChildProfile,
                            onTogglePauseChild = viewModel::togglePauseSelectedChild
                        )
                    }
                    composable(ParentDestination.CHILDREN.route) {
                        ChildrenScreen(
                            uiState = uiState,
                            onCreateFamily = viewModel::createFamily,
                            onGenerateQr = viewModel::generatePairingQr,
                            onDismissQr = viewModel::dismissQr,
                            onRevokeDevice = viewModel::revokeDevice,
                            onLockDevice = viewModel::issueDeviceLock,
                            onRequestScreenShare = viewModel::requestScreenShare,
                            onRefresh = viewModel::refreshStatus,
                            onOpenChildProfile = ::openChildProfile
                        )
                    }
                    composable(ParentDestination.LIVE_MONITORING.route) {
                        LiveMonitoringScreen(
                            uiState = uiState,
                            onRequestScreenShare = viewModel::requestScreenShare,
                            onRequestVideoCall = viewModel::requestVideoAudioCall,
                            onEndSession = viewModel::endMonitoringSession,
                            onNavigate = ::navigateTo
                        )
                    }
                    composable(ParentDestination.LOCATION.route) {
                        LocationScreen(
                            uiState = uiState,
                            onSaveGeofence = viewModel::saveGeofence,
                            onDeleteGeofence = viewModel::deleteGeofence,
                            onRefresh = viewModel::refreshStatus
                        )
                    }
                    composable(ParentDestination.SCREEN_TIME.route) {
                        ScreenTimeScreen(
                            uiState = uiState,
                            onSelectChild = viewModel::selectChild,
                            onSavePolicy = viewModel::saveScreenTimePolicy
                        )
                    }
                    composable(ParentDestination.APP_MANAGEMENT.route) {
                        AppManagementScreen(
                            uiState = uiState,
                            onSelectChild = viewModel::selectChild,
                            onToggleAppAllowed = viewModel::toggleAppAllowed
                        )
                    }
                    composable(ParentDestination.DIGITAL_SAFETY.route) {
                        DigitalSafetyScreen(
                            uiState = uiState,
                            onSavePlatformPolicy = viewModel::saveDigitalSafetyPolicy,
                            onAddWebRule = viewModel::addWebFilterRule,
                            onDeleteWebRule = viewModel::deleteWebFilterRule,
                            onNavigate = ::navigateTo
                        )
                    }
                    composable(ParentDestination.REPORTS.route) {
                        ReportsScreen(uiState = uiState)
                    }
                    composable(ParentDestination.ALERTS.route) {
                        AlertsScreen(
                            uiState = uiState,
                            onRefresh = viewModel::refreshStatus,
                            onRespondTimeRequest = viewModel::respondTimeRequest,
                            onMarkNotificationRead = viewModel::markNotificationRead,
                            onAddEmergencyContact = viewModel::addEmergencyContact,
                            onDeleteEmergencyContact = viewModel::deleteEmergencyContact,
                            onSaveNotificationPreferences = viewModel::saveNotificationPreferences
                        )
                    }
                    composable(ParentDestination.SETTINGS.route) {
                        SettingsScreen(
                            uiState = uiState,
                            onRefreshStatus = viewModel::refreshStatus,
                            onInviteCoParent = viewModel::inviteCoParent,
                            onAcceptCoParentInvite = viewModel::acceptCoParentInvitation,
                            onAuthorizeCoParent = viewModel::authorizeCoParent,
                            onRevokeCoParentInvite = viewModel::revokeCoParentInvitation,
                            onRemoveCoParent = viewModel::removeCoParent,
                            onSetThemeMode = viewModel::setThemeMode,
                            onSetAppLockEnabled = viewModel::setAppLockEnabled,
                            onSignOut = viewModel::signOut,
                            onDeleteAccount = viewModel::deleteAccount
                        )
                    }
                    composable(
                        route = ParentDestination.CHILD_PROFILE_ROUTE,
                        arguments = listOf(navArgument(ParentDestination.CHILD_PROFILE_ARG) { type = NavType.StringType })
                    ) { entry ->
                        val childId = entry.arguments?.getString(ParentDestination.CHILD_PROFILE_ARG).orEmpty()
                        ChildProfileScreen(
                            childId = childId,
                            uiState = uiState,
                            onSelectChild = viewModel::selectChild,
                            onLockDevice = viewModel::issueDeviceLock,
                            onNavigate = ::navigateTo,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ParentBottomBar(
    currentDestination: ParentDestination,
    isChildProfileRoute: Boolean,
    onNavigate: (ParentDestination) -> Unit,
    onOpenMenu: () -> Unit
) {
    val c = SafetyTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(c.navBar)
            .border(1.dp, c.border.copy(alpha = 0.85f), RoundedCornerShape(22.dp))
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ParentDestination.bottomBarItems.forEach { dest ->
            val selected = !isChildProfileRoute && dest == currentDestination
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (selected) c.primaryBlue.copy(alpha = 0.18f) else Color.Transparent
                    )
                    .clickable { onNavigate(dest) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = dest.icon,
                    contentDescription = dest.title,
                    tint = if (selected) c.cyan else c.textMuted,
                    modifier = Modifier.size(21.dp)
                )
                Text(
                    text = dest.shortTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) c.textPrimary else c.textMuted,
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
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = "More sections",
                    tint = if (!isChildProfileRoute && !currentDestination.showInBottomBar) c.violet else c.textMuted,
                    modifier = Modifier.size(21.dp)
                )
            }
            Text(
                text = "More",
                style = MaterialTheme.typography.labelSmall,
                color = if (!isChildProfileRoute && !currentDestination.showInBottomBar) c.textPrimary else c.textMuted,
                maxLines = 1
            )
        }
    }
}
