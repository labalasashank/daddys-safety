package com.daddyssafety.core.model

import kotlinx.serialization.Serializable

/**
 * Core role definitions enforcing RBAC across Daddy's Safety.
 * Per platform rules: 1 primary parent, up to 1 co-parent, up to 3 child devices.
 */
@Serializable
enum class FamilyRole {
    PRIMARY_PARENT,
    CO_PARENT,
    CHILD
}

/**
 * Honest supervision enrollment modes reflecting real Android API capabilities.
 */
@Serializable
enum class EnrollmentMode(val displayName: String, val summary: String) {
    UNENROLLED(
        displayName = "Not Enrolled",
        summary = "Device has not yet been paired with a family account."
    ),
    STANDARD_SUPERVISION(
        displayName = "Standard Supervision",
        summary = "User-installed mode with UsageStatsManager, location sharing, and visible alerts. Cannot block uninstall or silently lock system settings."
    ),
    ADVANCED_SUPERVISION(
        displayName = "Advanced Supervision (Device Owner)",
        summary = "Enterprise DevicePolicyManager provisioning (usually requires factory reset). Enables supported app suspension, lock policies, and stronger integrity protections."
    )
}

/**
 * Honest implementation and runtime availability state for every platform capability.
 */
@Serializable
enum class CapabilityState(val label: String) {
    IMPLEMENTED("Implemented"),
    PARTIAL("Partial"),
    PLANNED("Planned"),
    UNAVAILABLE("Unavailable"),
    NOT_CONFIGURED("Not Configured"),
    PERMISSION_REQUIRED("Permission Required"),
    DEVICE_OWNER_REQUIRED("Device Owner Required")
}

@Serializable
data class FamilyConstraints(
    val maxParents: Int = 2,
    val maxCoParents: Int = 1,
    val maxChildDevices: Int = 3
)

@Serializable
data class Family(
    val id: String,
    val name: String,
    val primaryParentUid: String,
    val coParentUid: String? = null,
    val childDeviceIds: List<String> = emptyList(),
    val createdAtEpochMs: Long = 0L,
    val constraints: FamilyConstraints = FamilyConstraints()
)

@Serializable
data class UserAccount(
    val uid: String,
    val familyId: String? = null,
    val email: String = "",
    val displayName: String = "",
    val role: FamilyRole = FamilyRole.PRIMARY_PARENT,
    val createdAtEpochMs: Long = 0L,
    val coParentAuthorizedByUid: String? = null
)

@Serializable
data class ChildProfile(
    val id: String,
    val familyId: String,
    val displayName: String,
    val ageGroup: String = "",
    val deviceId: String? = null,
    val enrollmentMode: EnrollmentMode = EnrollmentMode.UNENROLLED,
    val active: Boolean = true
)

@Serializable
data class DeviceRecord(
    val id: String,
    val familyId: String,
    val childId: String? = null,
    val deviceName: String,
    val manufacturer: String,
    val model: String,
    val androidApiLevel: Int,
    val appVersion: String,
    val enrollmentMode: EnrollmentMode,
    val isDeviceOwner: Boolean = false,
    val batteryPercent: Int? = null,
    val online: Boolean = false,
    val lastSeenEpochMs: Long = 0L,
    val revokedAtEpochMs: Long? = null
)

@Serializable
data class PairingSession(
    val id: String,
    val familyId: String,
    val createdByUid: String,
    val tokenHash: String,
    val expiresAtEpochMs: Long,
    val consumedAtEpochMs: Long? = null,
    val consumedByDeviceId: String? = null,
    val targetChildName: String = ""
)

@Serializable
data class AppUsageRecord(
    val id: String,
    val deviceId: String,
    val packageName: String,
    val appLabel: String,
    val dateKey: String,
    val foregroundMillis: Long
)

@Serializable
data class AppRestrictionRule(
    val id: String,
    val familyId: String,
    val childId: String,
    val packageName: String,
    val allowed: Boolean = true,
    val dailyLimitMinutes: Int? = null,
    val scheduleLabel: String? = null,
    val category: String = "OTHER"
)

@Serializable
data class ScreenTimePolicy(
    val id: String,
    val familyId: String,
    val childId: String,
    val dailyLimitMinutes: Int = 120,
    val warningThresholdMinutes: Int = 15,
    val studyStartMinutesFromMidnight: Int? = null,
    val studyEndMinutesFromMidnight: Int? = null,
    val bedtimeStartMinutesFromMidnight: Int? = null,
    val bedtimeEndMinutesFromMidnight: Int? = null,
    val breakIntervalMinutes: Int = 0,
    val breakDurationMinutes: Int = 0,
    val overrideActive: Boolean = false,
    val updatedAtEpochMs: Long = 0L,
    val updatedByUid: String = ""
)

@Serializable
data class LocationSharingState(
    val deviceId: String,
    val familyId: String,
    val childId: String,
    val enabled: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val retentionDays: Int = 7,
    val updatedAtEpochMs: Long = 0L
)

@Serializable
data class GeofenceZone(
    val id: String,
    val familyId: String,
    val childId: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Float,
    val placeType: String = "CUSTOM",
    val notifyOnEnter: Boolean = true,
    val notifyOnExit: Boolean = true
)

@Serializable
data class SafetyNotification(
    val id: String,
    val familyId: String,
    val category: String,
    val title: String,
    val body: String,
    val priority: String = "NORMAL",
    val createdAtEpochMs: Long,
    val read: Boolean = false
)

@Serializable
data class EmergencyEvent(
    val id: String,
    val familyId: String,
    val childId: String,
    val deviceId: String,
    val triggeredAtEpochMs: Long,
    val cancelledAtEpochMs: Long? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val deliveryStatus: String = "PENDING"
)

@Serializable
data class MonitoringSession(
    val id: String,
    val familyId: String,
    val childId: String,
    val deviceId: String,
    val requestedByUid: String,
    val type: MonitoringSessionType,
    val state: MonitoringSessionState,
    val requestedAtEpochMs: Long,
    val endedAtEpochMs: Long? = null
)

@Serializable
enum class MonitoringSessionType {
    SCREEN_SHARE,
    VIDEO_AUDIO_CALL
}

@Serializable
enum class MonitoringSessionState {
    REQUESTED,
    ACCEPTED,
    REJECTED,
    ACTIVE,
    ENDED,
    EXPIRED
}

@Serializable
data class AuditLogEntry(
    val id: String,
    val familyId: String,
    val actorUid: String,
    val actorRole: FamilyRole,
    val action: String,
    val targetId: String? = null,
    val details: String = "",
    val createdAtEpochMs: Long = 0L
)

/**
 * Runtime snapshot of Firebase readiness — never fakes a connected state.
 */
@Serializable
data class FirebaseRuntimeStatus(
    val isConfigured: Boolean,
    val appName: String? = null,
    val projectId: String? = null,
    val applicationId: String? = null,
    val detail: String
)

/**
 * Live Android permission state item displayed transparently in the Kids app.
 */
@Serializable
data class PermissionStatusItem(
    val key: String,
    val title: String,
    val purpose: String,
    val granted: Boolean,
    val enrollmentNote: String
)
