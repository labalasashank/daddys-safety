package com.daddyssafety.core.firebase

/**
 * Shared Cloud Firestore collection names used identically by Parent, Kids, and Cloud Functions.
 */
object FirestoreCollections {
    const val FAMILIES = "families"
    const val USERS = "users"
    const val CHILDREN = "children"
    const val DEVICES = "devices"
    const val PAIRING_SESSIONS = "pairingSessions"
    const val APP_USAGE = "appUsage"
    const val APP_RESTRICTIONS = "appRestrictions"
    const val SCREEN_TIME_POLICIES = "screenTimePolicies"
    const val LOCATION_SHARING = "locationSharing"
    const val GEOFENCES = "geofences"
    const val NOTIFICATIONS = "notifications"
    const val EMERGENCY_EVENTS = "emergencyEvents"
    const val MONITORING_SESSIONS = "monitoringSessions"
    const val AUDIT_LOGS = "auditLogs"

    val ALL = listOf(
        FAMILIES,
        USERS,
        CHILDREN,
        DEVICES,
        PAIRING_SESSIONS,
        APP_USAGE,
        APP_RESTRICTIONS,
        SCREEN_TIME_POLICIES,
        LOCATION_SHARING,
        GEOFENCES,
        NOTIFICATIONS,
        EMERGENCY_EVENTS,
        MONITORING_SESSIONS,
        AUDIT_LOGS
    )
}
