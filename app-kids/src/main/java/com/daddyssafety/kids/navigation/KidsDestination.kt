package com.daddyssafety.kids.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreTime
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.ui.graphics.vector.ImageVector

enum class KidsDestination(
    val route: String,
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val icon: ImageVector,
    val showInBottomBar: Boolean = false
) {
    HOME(
        route = "home",
        title = "Home",
        shortTitle = "Home",
        subtitle = "Transparent supervision overview",
        icon = Icons.Rounded.Home,
        showInBottomBar = true
    ),
    MY_SCREEN_TIME(
        route = "my_screen_time",
        title = "My Screen Time",
        shortTitle = "Time",
        subtitle = "Daily allowance, study & bedtime",
        icon = Icons.Rounded.Schedule,
        showInBottomBar = true
    ),
    APP_RESTRICTIONS(
        route = "app_restrictions",
        title = "App Restrictions",
        shortTitle = "Apps",
        subtitle = "Allowed & limited apps on this phone",
        icon = Icons.Rounded.Apps
    ),
    SAFETY_STATUS(
        route = "safety_status",
        title = "Safety Status",
        shortTitle = "Safety",
        subtitle = "Enrollment mode & supervision integrity",
        icon = Icons.Rounded.VerifiedUser,
        showInBottomBar = true
    ),
    REQUESTS(
        route = "requests",
        title = "Requests",
        shortTitle = "Requests",
        subtitle = "Ask for extra screen time or app access",
        icon = Icons.Rounded.MoreTime
    ),
    EMERGENCY_SOS(
        route = "emergency_sos",
        title = "Emergency SOS",
        shortTitle = "SOS",
        subtitle = "Alert parents immediately with safety info",
        icon = Icons.Rounded.Emergency,
        showInBottomBar = true
    ),
    PRIVACY_PERMISSIONS(
        route = "privacy_permissions",
        title = "Privacy & Permissions",
        shortTitle = "Privacy",
        subtitle = "See & control every permission clearly",
        icon = Icons.Rounded.PrivacyTip
    );

    companion object {
        val bottomBarItems: List<KidsDestination> = entries.filter { it.showInBottomBar }
    }
}
