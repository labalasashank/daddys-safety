package com.daddyssafety.parent.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.ui.graphics.vector.ImageVector

enum class ParentDestination(
    val route: String,
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val icon: ImageVector,
    val showInBottomBar: Boolean = false
) {
    DASHBOARD(
        route = "dashboard",
        title = "Dashboard",
        shortTitle = "Home",
        subtitle = "Family overview & live protection status",
        icon = Icons.Rounded.Dashboard,
        showInBottomBar = true
    ),
    CHILDREN(
        route = "children",
        title = "Children",
        shortTitle = "Children",
        subtitle = "Profiles, enrollment & QR pairing (max 3 devices)",
        icon = Icons.Rounded.ChildCare,
        showInBottomBar = true
    ),
    LIVE_MONITORING(
        route = "live_monitoring",
        title = "Live Monitoring",
        shortTitle = "Live",
        subtitle = "Child-approved screen share & audiovisual sessions",
        icon = Icons.Rounded.CastConnected,
        showInBottomBar = true
    ),
    LOCATION(
        route = "location",
        title = "Location",
        shortTitle = "Location",
        subtitle = "Consent-based sharing & geofences",
        icon = Icons.Rounded.LocationOn,
        showInBottomBar = true
    ),
    SCREEN_TIME(
        route = "screen_time",
        title = "Screen Time",
        shortTitle = "Screen Time",
        subtitle = "Daily limits, study & bedtime schedules",
        icon = Icons.Rounded.Schedule
    ),
    APP_MANAGEMENT(
        route = "app_management",
        title = "App Management",
        shortTitle = "Apps",
        subtitle = "Installed apps, allowances & extension requests",
        icon = Icons.Rounded.Apps
    ),
    DIGITAL_SAFETY(
        route = "digital_safety",
        title = "Digital Safety",
        shortTitle = "Safety",
        subtitle = "Web filters & social platform guidance",
        icon = Icons.Rounded.Shield
    ),
    REPORTS(
        route = "reports",
        title = "Reports",
        shortTitle = "Reports",
        subtitle = "Daily/weekly summaries & communication stats",
        icon = Icons.Rounded.Analytics
    ),
    ALERTS(
        route = "alerts",
        title = "Alerts",
        shortTitle = "Alerts",
        subtitle = "SOS, geofence, integrity & policy notifications",
        icon = Icons.Rounded.NotificationsActive
    ),
    SETTINGS(
        route = "settings",
        title = "Settings",
        shortTitle = "Settings",
        subtitle = "Roles, co-parent access, privacy & theme",
        icon = Icons.Rounded.Settings
    );

    companion object {
        const val CHILD_PROFILE_ARG = "childId"
        const val CHILD_PROFILE_ROUTE = "child_profile/{$CHILD_PROFILE_ARG}"

        fun childProfileRoute(childId: String): String = "child_profile/$childId"

        val bottomBarItems: List<ParentDestination> = entries.filter { it.showInBottomBar }
    }
}
