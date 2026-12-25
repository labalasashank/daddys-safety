package com.daddyssafety.core.data.repository

import com.daddyssafety.core.data.local.CachedAuditLogEntity
import com.daddyssafety.core.data.local.CachedChildEntity
import com.daddyssafety.core.data.local.CachedDeviceEntity
import com.daddyssafety.core.data.local.EnrollmentPreferences
import com.daddyssafety.core.data.local.FamilyCacheDao
import com.daddyssafety.core.data.pairing.PairingTokenCodec
import com.daddyssafety.core.data.remote.SupabaseBackendClient
import com.daddyssafety.core.firebase.FirebaseStatusProvider
import com.daddyssafety.core.model.AppRestrictionRule
import com.daddyssafety.core.model.AppUsageRecord
import com.daddyssafety.core.model.AuditLogEntry
import com.daddyssafety.core.model.ChildProfile
import com.daddyssafety.core.model.CoParentInvitation
import com.daddyssafety.core.model.DeviceCommand
import com.daddyssafety.core.model.DeviceRecord
import com.daddyssafety.core.model.DigitalSafetyPolicy
import com.daddyssafety.core.model.EmergencyContact
import com.daddyssafety.core.model.EmergencyEvent
import com.daddyssafety.core.model.EnrollmentMode
import com.daddyssafety.core.model.Family
import com.daddyssafety.core.model.FamilyPolicyValidator
import com.daddyssafety.core.model.FamilyRole
import com.daddyssafety.core.model.GeofenceZone
import com.daddyssafety.core.model.LocationHistoryPoint
import com.daddyssafety.core.model.LocationSharingState
import com.daddyssafety.core.model.MonitoringSession
import com.daddyssafety.core.model.MonitoringSessionState
import com.daddyssafety.core.model.MonitoringSessionType
import com.daddyssafety.core.model.NotificationPreferences
import com.daddyssafety.core.model.PairingQrPayload
import com.daddyssafety.core.model.SafetyNotification
import com.daddyssafety.core.model.ScreenTimePolicy
import com.daddyssafety.core.model.UserAccount
import com.daddyssafety.core.model.WebFilterRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.net.URLEncoder
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

data class EnrollmentResult(
    val familyId: String,
    val childId: String,
    val deviceId: String,
    val childName: String,
    val enrolledAtEpochMs: Long
)

data class AppRestrictionInput(
    val packageName: String,
    val allowed: Boolean,
    val dailyLimitMinutes: Int? = null,
    val scheduleLabel: String? = null
)

data class ActivityEntryInput(
    val packageName: String,
    val appLabel: String,
    val foregroundMillis: Long
)

data class TimeRequestRecord(
    val id: String,
    val familyId: String,
    val childId: String,
    val deviceId: String,
    val requestedMinutes: Int,
    val reason: String,
    val status: String,
    val createdAtEpochMs: Long
)

data class FamilyStateBundle(
    val userAccount: UserAccount? = null,
    val family: Family? = null,
    val children: List<ChildProfile> = emptyList(),
    val devices: List<DeviceRecord> = emptyList(),
    val auditLogs: List<AuditLogEntry> = emptyList(),
    val coParentInvitations: List<CoParentInvitation> = emptyList(),
    val policies: List<ScreenTimePolicy> = emptyList(),
    val restrictions: List<AppRestrictionRule> = emptyList(),
    val usage: List<AppUsageRecord> = emptyList(),
    val locations: List<LocationSharingState> = emptyList(),
    val locationHistory: List<LocationHistoryPoint> = emptyList(),
    val geofences: List<GeofenceZone> = emptyList(),
    val notifications: List<SafetyNotification> = emptyList(),
    val emergencyEvents: List<EmergencyEvent> = emptyList(),
    val emergencyContacts: List<EmergencyContact> = emptyList(),
    val notificationPreferences: NotificationPreferences? = null,
    val timeRequests: List<TimeRequestRecord> = emptyList(),
    val monitoringSessions: List<MonitoringSession> = emptyList(),
    val deviceCommands: List<DeviceCommand> = emptyList(),
    val digitalSafetyPolicies: List<DigitalSafetyPolicy> = emptyList(),
    val webFilterRules: List<WebFilterRule> = emptyList()
)

/**
 * Single-source-of-truth repository for the Hybrid Backend Architecture:
 * • Identity: Firebase Authentication (ID tokens attached automatically)
 * • Data & Mutations: Supabase PostgreSQL (RLS) + Supabase Edge Functions
 * • Offline Cache: Local Room database + DataStore
 *
 * Firestore is intentionally unused (locked to default-deny).
 */
@Singleton
class FamilyRepository @Inject constructor(
    private val firebaseStatusProvider: FirebaseStatusProvider,
    private val supabaseClient: SupabaseBackendClient,
    private val familyCacheDao: FamilyCacheDao,
    private val enrollmentPreferences: EnrollmentPreferences
) {
    val isSupabaseConfigured: Boolean
        get() = supabaseClient.isConfigured()

    fun observeCachedChildren(familyId: String): Flow<List<ChildProfile>> =
        familyCacheDao.observeChildren(familyId).map { list ->
            list.map {
                ChildProfile(
                    id = it.id,
                    familyId = it.familyId,
                    displayName = it.displayName,
                    ageGroup = it.ageGroup,
                    deviceId = it.deviceId,
                    enrollmentMode = runCatching { EnrollmentMode.valueOf(it.enrollmentMode) }
                        .getOrDefault(EnrollmentMode.UNENROLLED),
                    active = it.active
                )
            }
        }

    fun observeCachedDevices(familyId: String): Flow<List<DeviceRecord>> =
        familyCacheDao.observeDevices(familyId).map { list ->
            list.map {
                DeviceRecord(
                    id = it.id,
                    familyId = it.familyId,
                    childId = it.childId,
                    deviceName = it.deviceName,
                    manufacturer = "",
                    model = it.model,
                    androidApiLevel = it.androidApiLevel,
                    appVersion = "",
                    enrollmentMode = runCatching { EnrollmentMode.valueOf(it.enrollmentMode) }
                        .getOrDefault(EnrollmentMode.STANDARD_SUPERVISION),
                    isDeviceOwner = it.isDeviceOwner,
                    online = it.online,
                    lastSeenEpochMs = it.lastSeenEpochMs,
                    revokedAtEpochMs = it.revokedAtEpochMs
                )
            }
        }

    fun observeCachedAuditLogs(familyId: String): Flow<List<AuditLogEntry>> =
        familyCacheDao.observeAuditLogs(familyId).map { list ->
            list.map {
                AuditLogEntry(
                    id = it.id,
                    familyId = it.familyId,
                    actorUid = it.actorUid,
                    actorRole = runCatching { FamilyRole.valueOf(it.actorRole) }
                        .getOrDefault(FamilyRole.PRIMARY_PARENT),
                    action = it.action,
                    targetId = it.targetId,
                    details = it.details,
                    createdAtEpochMs = it.createdAtEpochMs
                )
            }
        }

    suspend fun loadCurrentUserAccount(uid: String): Result<UserAccount?> = runCatching {
        val encodedUid = URLEncoder.encode(uid, "UTF-8")
        val rows = supabaseClient.queryArray(
            "users?firebase_uid=eq.$encodedUid&select=firebase_uid,family_id,email,display_name,role,co_parent_authorized_by_uid,created_at&limit=1"
        ).getOrThrow()
        val obj = rows.firstOrNull()?.jsonObject ?: return@runCatching null
        UserAccount(
            uid = obj.str("firebase_uid").ifBlank { uid },
            familyId = obj.strOrNull("family_id"),
            email = obj.str("email"),
            displayName = obj.str("display_name"),
            role = obj.strOrNull("role")?.let { runCatching { FamilyRole.valueOf(it) }.getOrNull() }
                ?: FamilyRole.PRIMARY_PARENT,
            createdAtEpochMs = obj.isoEpochMs("created_at"),
            coParentAuthorizedByUid = obj.strOrNull("co_parent_authorized_by_uid")
        )
    }

    suspend fun loadFamily(familyId: String): Result<Family?> = runCatching {
        val encodedId = URLEncoder.encode(familyId, "UTF-8")
        val rows = supabaseClient.queryArray(
            "families?id=eq.$encodedId&select=id,name,primary_parent_uid,co_parent_uid,created_at&limit=1"
        ).getOrThrow()
        val obj = rows.firstOrNull()?.jsonObject ?: return@runCatching null
        val activeDeviceRows = supabaseClient.queryArray(
            "devices?family_id=eq.$encodedId&revoked_at=is.null&select=id"
        ).getOrDefault(JsonArray(emptyList()))
        Family(
            id = obj.str("id"),
            name = obj.str("name"),
            primaryParentUid = obj.str("primary_parent_uid"),
            coParentUid = obj.strOrNull("co_parent_uid"),
            childDeviceIds = activeDeviceRows.mapNotNull { it.jsonObject.strOrNull("id") },
            createdAtEpochMs = obj.isoEpochMs("created_at")
        )
    }

    suspend fun syncFamilySnapshot(familyId: String): Result<Unit> = runCatching {
        val encodedId = URLEncoder.encode(familyId, "UTF-8")

        val childrenRows = supabaseClient.queryArray(
            "children?family_id=eq.$encodedId&select=id,family_id,display_name,age_group,enrollment_mode,active"
        ).getOrThrow()
        familyCacheDao.clearChildren(familyId)
        familyCacheDao.upsertChildren(
            childrenRows.map { elem ->
                val obj = elem.jsonObject
                CachedChildEntity(
                    id = obj.str("id"),
                    familyId = familyId,
                    displayName = obj.str("display_name"),
                    ageGroup = obj.str("age_group"),
                    deviceId = null,
                    enrollmentMode = obj.str("enrollment_mode").ifBlank { EnrollmentMode.UNENROLLED.name },
                    active = obj.bool("active", true)
                )
            }
        )

        val deviceRows = supabaseClient.queryArray(
            "devices?family_id=eq.$encodedId&select=id,family_id,child_id,device_name,model,android_api_level,enrollment_mode,is_device_owner,online,last_seen_at,revoked_at"
        ).getOrThrow()
        familyCacheDao.clearDevices(familyId)
        familyCacheDao.upsertDevices(
            deviceRows.map { elem ->
                val obj = elem.jsonObject
                CachedDeviceEntity(
                    id = obj.str("id"),
                    familyId = familyId,
                    childId = obj.strOrNull("child_id"),
                    deviceName = obj.str("device_name"),
                    model = obj.str("model"),
                    androidApiLevel = obj.int("android_api_level"),
                    enrollmentMode = obj.str("enrollment_mode").ifBlank { EnrollmentMode.STANDARD_SUPERVISION.name },
                    isDeviceOwner = obj.bool("is_device_owner", false),
                    online = obj.bool("online", false),
                    lastSeenEpochMs = obj.isoEpochMs("last_seen_at"),
                    revokedAtEpochMs = obj.strOrNull("revoked_at")?.let(::parseIsoEpochMs)
                )
            }
        )

        val auditRows = supabaseClient.queryArray(
            "audit_logs?family_id=eq.$encodedId&select=id,family_id,actor_uid,actor_role,action,target_id,details,created_at&order=created_at.desc&limit=50"
        ).getOrThrow()
        familyCacheDao.upsertAuditLogs(
            auditRows.map { elem ->
                val obj = elem.jsonObject
                CachedAuditLogEntity(
                    id = obj.str("id"),
                    familyId = familyId,
                    actorUid = obj.str("actor_uid"),
                    actorRole = obj.str("actor_role").ifBlank { FamilyRole.PRIMARY_PARENT.name },
                    action = obj.str("action"),
                    targetId = obj.strOrNull("target_id"),
                    details = obj.str("details"),
                    createdAtEpochMs = obj.isoEpochMs("created_at")
                )
            }
        )
    }

    suspend fun createFamily(familyName: String): Result<String> =
        supabaseClient.callFunction(
            "create-family",
            buildJsonObject { put("familyName", familyName.trim()) }
        ).map { resp ->
            requireNotNull(resp.strOrNull("familyId")) { "Server response missing familyId." }
        }

    suspend fun inviteCoParent(familyId: String, email: String): Result<String> =
        supabaseClient.callFunction(
            "invite-co-parent",
            buildJsonObject {
                put("familyId", familyId)
                put("email", email.trim().lowercase())
            }
        ).map { resp -> resp.str("invitationId") }

    suspend fun acceptCoParentInvitation(invitationId: String): Result<String> =
        supabaseClient.callFunction(
            "accept-co-parent-invitation",
            buildJsonObject { put("invitationId", invitationId) }
        ).map { resp -> resp.str("status") }

    suspend fun authorizeCoParent(
        familyId: String,
        invitationId: String,
        displayName: String = ""
    ): Result<String> =
        supabaseClient.callFunction(
            "authorize-co-parent",
            buildJsonObject {
                put("familyId", familyId)
                put("invitationId", invitationId)
                put("displayName", displayName.trim())
            }
        ).map { resp -> resp.str("coParentUid") }

    suspend fun revokeCoParentInvitation(familyId: String, invitationId: String): Result<Unit> =
        supabaseClient.callFunction(
            "revoke-co-parent-invitation",
            buildJsonObject {
                put("familyId", familyId)
                put("invitationId", invitationId)
            }
        ).map { }

    suspend fun removeCoParent(familyId: String): Result<Unit> =
        supabaseClient.callFunction(
            "remove-co-parent",
            buildJsonObject { put("familyId", familyId) }
        ).map { }

    suspend fun createPairingSession(
        familyId: String,
        targetChildName: String
    ): Result<PairingQrPayload> = runCatching {
        val rawToken = PairingTokenCodec.generateRawToken()
        val tokenHash = PairingTokenCodec.sha256Hex(rawToken)
        val fallbackExpiry = System.currentTimeMillis() + FamilyPolicyValidator.PAIRING_TTL_MS

        val response = supabaseClient.callFunction(
            "create-pairing-session",
            buildJsonObject {
                put("familyId", familyId)
                put("tokenHash", tokenHash)
                put("targetChildName", targetChildName.trim())
                put("ttlMs", FamilyPolicyValidator.PAIRING_TTL_MS)
            }
        ).getOrThrow()

        val sessionId = requireNotNull(response.strOrNull("sessionId")) {
            "Server response missing sessionId."
        }
        val serverExpiry = response["expiresAtEpochMs"]?.jsonPrimitive?.longOrNull ?: fallbackExpiry

        PairingQrPayload(
            version = 1,
            sessionId = sessionId,
            familyId = familyId,
            token = rawToken,
            expiresAtEpochMs = serverExpiry,
            childName = targetChildName.trim()
        )
    }

    suspend fun consumePairingToken(
        payload: PairingQrPayload,
        deviceName: String,
        manufacturer: String,
        model: String,
        androidApiLevel: Int,
        appVersion: String,
        isDeviceOwner: Boolean
    ): Result<EnrollmentResult> = runCatching {
        val auth = requireNotNull(firebaseStatusProvider.getAuthOrNull()) {
            "Firebase Auth is not configured."
        }
        if (auth.currentUser == null) {
            auth.signInAnonymously().await()
        }

        val tokenHash = PairingTokenCodec.sha256Hex(payload.token)
        val response = supabaseClient.callFunction(
            "consume-pairing-token",
            buildJsonObject {
                put("sessionId", payload.sessionId)
                put("familyId", payload.familyId)
                put("tokenHash", tokenHash)
                put("deviceName", deviceName)
                put("manufacturer", manufacturer)
                put("model", model)
                put("androidApiLevel", androidApiLevel)
                put("appVersion", appVersion)
                put("isDeviceOwner", isDeviceOwner)
            }
        ).getOrThrow()

        val childId = requireNotNull(response.strOrNull("childId")) { "Missing childId." }
        val deviceId = requireNotNull(response.strOrNull("deviceId")) { "Missing deviceId." }
        val enrolledAt = response["enrolledAtEpochMs"]?.jsonPrimitive?.longOrNull
            ?: System.currentTimeMillis()
        val childName = response.str("childName").ifBlank { payload.childName }

        enrollmentPreferences.saveEnrollment(
            familyId = payload.familyId,
            childId = childId,
            deviceId = deviceId,
            childName = childName,
            enrolledAtEpochMs = enrolledAt
        )

        EnrollmentResult(
            familyId = payload.familyId,
            childId = childId,
            deviceId = deviceId,
            childName = childName,
            enrolledAtEpochMs = enrolledAt
        )
    }

    suspend fun revokeDevice(familyId: String, deviceId: String): Result<Unit> =
        supabaseClient.callFunction(
            "revoke-device",
            buildJsonObject {
                put("familyId", familyId)
                put("deviceId", deviceId)
            }
        ).map { }

    suspend fun updateDevicePolicy(
        familyId: String,
        childId: String,
        dailyLimitMinutes: Int,
        warningThresholdMinutes: Int,
        studyStartMinute: Int? = null,
        studyEndMinute: Int? = null,
        bedtimeStartMinute: Int? = null,
        bedtimeEndMinute: Int? = null,
        breakIntervalMinutes: Int = 0,
        breakDurationMinutes: Int = 0,
        overrideActive: Boolean = false,
        appRestrictions: List<AppRestrictionInput> = emptyList()
    ): Result<Unit> =
        supabaseClient.callFunction(
            "update-device-policy",
            buildJsonObject {
                put("familyId", familyId)
                put("childId", childId)
                put("dailyLimitMinutes", dailyLimitMinutes)
                put("warningThresholdMinutes", warningThresholdMinutes)
                studyStartMinute?.let { put("studyStartMinute", it) }
                studyEndMinute?.let { put("studyEndMinute", it) }
                bedtimeStartMinute?.let { put("bedtimeStartMinute", it) }
                bedtimeEndMinute?.let { put("bedtimeEndMinute", it) }
                put("breakIntervalMinutes", breakIntervalMinutes)
                put("breakDurationMinutes", breakDurationMinutes)
                put("overrideActive", overrideActive)
                put("appRestrictions", buildJsonArray {
                    appRestrictions.forEach { rule ->
                        add(buildJsonObject {
                            put("packageName", rule.packageName)
                            put("allowed", rule.allowed)
                            rule.dailyLimitMinutes?.let { put("dailyLimitMinutes", it) }
                            rule.scheduleLabel?.let { put("scheduleLabel", it) }
                        })
                    }
                })
            }
        ).map { }

    suspend fun sendParentNotification(
        category: String,
        title: String,
        body: String
    ): Result<String> =
        supabaseClient.callFunction(
            "send-parent-notification",
            buildJsonObject {
                put("category", category)
                put("title", title)
                put("body", body)
            }
        ).map { resp -> resp.str("deliveryStatus") }

    suspend fun recordDeviceHeartbeat(
        batteryPercent: Int? = null,
        fcmToken: String? = null,
        appVersion: String = "",
        isDeviceOwner: Boolean = false
    ): Result<Unit> =
        supabaseClient.callFunction(
            "record-device-heartbeat",
            buildJsonObject {
                batteryPercent?.let { put("batteryPercent", it) }
                fcmToken?.let { put("fcmToken", it) }
                put("appVersion", appVersion)
                put("isDeviceOwner", isDeviceOwner)
            }
        ).map { }

    suspend fun submitDeviceActivity(
        dateKey: String,
        entries: List<ActivityEntryInput>
    ): Result<Int> =
        supabaseClient.callFunction(
            "submit-device-activity",
            buildJsonObject {
                put("dateKey", dateKey)
                put("entries", buildJsonArray {
                    entries.forEach { e ->
                        add(buildJsonObject {
                            put("packageName", e.packageName)
                            put("appLabel", e.appLabel)
                            put("foregroundMillis", e.foregroundMillis)
                        })
                    }
                })
            }
        ).map { resp -> resp.int("accepted") }

    suspend fun loadScreenTimePolicy(childId: String): Result<ScreenTimePolicy?> = runCatching {
        val encoded = URLEncoder.encode(childId, "UTF-8")
        val rows = supabaseClient.queryArray(
            "screen_time_policies?child_id=eq.$encoded&select=child_id,family_id,daily_limit_minutes,warning_threshold_minutes,study_start_minute,study_end_minute,bedtime_start_minute,bedtime_end_minute,updated_by_uid,updated_at&limit=1"
        ).getOrThrow()
        val obj = rows.firstOrNull()?.jsonObject ?: return@runCatching null
        ScreenTimePolicy(
            id = obj.str("child_id"),
            familyId = obj.str("family_id"),
            childId = obj.str("child_id"),
            dailyLimitMinutes = obj.int("daily_limit_minutes").takeIf { it > 0 } ?: 120,
            warningThresholdMinutes = obj.int("warning_threshold_minutes"),
            studyStartMinutesFromMidnight = obj.intOrNull("study_start_minute"),
            studyEndMinutesFromMidnight = obj.intOrNull("study_end_minute"),
            bedtimeStartMinutesFromMidnight = obj.intOrNull("bedtime_start_minute"),
            bedtimeEndMinutesFromMidnight = obj.intOrNull("bedtime_end_minute"),
            updatedAtEpochMs = obj.isoEpochMs("updated_at"),
            updatedByUid = obj.str("updated_by_uid")
        )
    }

    suspend fun loadAppRestrictions(childId: String): Result<List<AppRestrictionRule>> = runCatching {
        val encoded = URLEncoder.encode(childId, "UTF-8")
        val rows = supabaseClient.queryArray(
            "app_restrictions?child_id=eq.$encoded&select=id,family_id,child_id,package_name,allowed,daily_limit_minutes,schedule_label&order=package_name.asc"
        ).getOrThrow()
        rows.map { elem ->
            val obj = elem.jsonObject
            AppRestrictionRule(
                id = obj.str("id"),
                familyId = obj.str("family_id"),
                childId = obj.str("child_id"),
                packageName = obj.str("package_name"),
                allowed = obj.bool("allowed", true),
                dailyLimitMinutes = obj.intOrNull("daily_limit_minutes"),
                scheduleLabel = obj.strOrNull("schedule_label")
            )
        }
    }

    suspend fun loadAppUsageForDevice(deviceId: String, limit: Int = 200): Result<List<AppUsageRecord>> = runCatching {
        val encoded = URLEncoder.encode(deviceId, "UTF-8")
        val rows = supabaseClient.queryArray(
            "app_usage?device_id=eq.$encoded&select=id,device_id,package_name,app_label,date_key,foreground_millis&order=date_key.desc,foreground_millis.desc&limit=$limit"
        ).getOrThrow()
        rows.map { elem ->
            val obj = elem.jsonObject
            AppUsageRecord(
                id = obj.str("id"),
                deviceId = obj.str("device_id"),
                packageName = obj.str("package_name"),
                appLabel = obj.str("app_label"),
                dateKey = obj.str("date_key"),
                foregroundMillis = obj["foreground_millis"]?.jsonPrimitive?.longOrNull ?: 0L
            )
        }
    }

    suspend fun updateLocation(
        enabled: Boolean,
        latitude: Double? = null,
        longitude: Double? = null,
        accuracyMeters: Float? = null
    ): Result<Unit> =
        supabaseClient.callFunction(
            "update-location",
            buildJsonObject {
                put("enabled", enabled)
                latitude?.let { put("latitude", it) }
                longitude?.let { put("longitude", it) }
                accuracyMeters?.let { put("accuracyMeters", it.toDouble()) }
            }
        ).map { }

    suspend fun loadLocationSharing(familyId: String): Result<List<LocationSharingState>> = runCatching {
        val encoded = URLEncoder.encode(familyId, "UTF-8")
        val rows = supabaseClient.queryArray(
            "location_sharing?family_id=eq.$encoded&select=device_id,family_id,child_id,enabled,latitude,longitude,accuracy_meters,retention_days,updated_at"
        ).getOrThrow()
        rows.map { elem ->
            val obj = elem.jsonObject
            LocationSharingState(
                deviceId = obj.str("device_id"),
                familyId = obj.str("family_id"),
                childId = obj.str("child_id"),
                enabled = obj.bool("enabled", false),
                latitude = obj.doubleOrNull("latitude"),
                longitude = obj.doubleOrNull("longitude"),
                accuracyMeters = obj.doubleOrNull("accuracy_meters")?.toFloat(),
                retentionDays = obj.int("retention_days").takeIf { it > 0 } ?: 7,
                updatedAtEpochMs = obj.isoEpochMs("updated_at")
            )
        }
    }

    suspend fun loadGeofences(childId: String): Result<List<GeofenceZone>> = runCatching {
        val encoded = URLEncoder.encode(childId, "UTF-8")
        val rows = supabaseClient.queryArray(
            "geofences?child_id=eq.$encoded&select=id,family_id,child_id,name,latitude,longitude,radius_meters,notify_on_enter,notify_on_exit"
        ).getOrThrow()
        rows.map { elem ->
            val obj = elem.jsonObject
            GeofenceZone(
                id = obj.str("id"),
                familyId = obj.str("family_id"),
                childId = obj.str("child_id"),
                name = obj.str("name"),
                latitude = obj.doubleOrNull("latitude") ?: 0.0,
                longitude = obj.doubleOrNull("longitude") ?: 0.0,
                radiusMeters = obj.doubleOrNull("radius_meters")?.toFloat() ?: 200f,
                notifyOnEnter = obj.bool("notify_on_enter", true),
                notifyOnExit = obj.bool("notify_on_exit", true)
            )
        }
    }

    suspend fun saveGeofence(
        familyId: String,
        childId: String,
        name: String,
        latitude: Double,
        longitude: Double,
        radiusMeters: Float,
        placeType: String = "CUSTOM"
    ): Result<String> =
        supabaseClient.callFunction(
            "save-geofence",
            buildJsonObject {
                put("familyId", familyId)
                put("childId", childId)
                put("name", name.trim())
                put("latitude", latitude)
                put("longitude", longitude)
                put("radiusMeters", radiusMeters.toDouble())
                put("placeType", placeType)
            }
        ).map { resp -> resp.str("geofenceId") }

    suspend fun deleteGeofence(familyId: String, geofenceId: String): Result<Unit> =
        supabaseClient.callFunction(
            "delete-geofence",
            buildJsonObject {
                put("familyId", familyId)
                put("geofenceId", geofenceId)
            }
        ).map { }

    suspend fun registerParentFcmToken(fcmToken: String): Result<Unit> =
        supabaseClient.callFunction(
            "register-parent-fcm-token",
            buildJsonObject { put("fcmToken", fcmToken) }
        ).map { }

    suspend fun triggerSos(
        latitude: Double? = null,
        longitude: Double? = null
    ): Result<Pair<String, String>> =
        supabaseClient.callFunction(
            "trigger-sos",
            buildJsonObject {
                latitude?.let { put("latitude", it) }
                longitude?.let { put("longitude", it) }
            }
        ).map { resp -> resp.str("eventId") to resp.str("deliveryStatus") }

    suspend fun cancelSos(eventId: String): Result<Unit> =
        supabaseClient.callFunction(
            "cancel-sos",
            buildJsonObject { put("eventId", eventId) }
        ).map { }

    suspend fun loadNotifications(familyId: String, limit: Int = 50): Result<List<SafetyNotification>> = runCatching {
        val encoded = URLEncoder.encode(familyId, "UTF-8")
        val rows = supabaseClient.queryArray(
            "notifications?family_id=eq.$encoded&select=id,family_id,category,title,body,created_at,read&order=created_at.desc&limit=$limit"
        ).getOrThrow()
        rows.map { elem ->
            val obj = elem.jsonObject
            SafetyNotification(
                id = obj.str("id"),
                familyId = obj.str("family_id"),
                category = obj.str("category"),
                title = obj.str("title"),
                body = obj.str("body"),
                createdAtEpochMs = obj.isoEpochMs("created_at"),
                read = obj.bool("read", false)
            )
        }
    }

    suspend fun loadEmergencyEvents(familyId: String, limit: Int = 25): Result<List<EmergencyEvent>> = runCatching {
        val encoded = URLEncoder.encode(familyId, "UTF-8")
        val rows = supabaseClient.queryArray(
            "emergency_events?family_id=eq.$encoded&select=id,family_id,child_id,device_id,triggered_at,cancelled_at,latitude,longitude,delivery_status&order=triggered_at.desc&limit=$limit"
        ).getOrThrow()
        rows.map { elem ->
            val obj = elem.jsonObject
            EmergencyEvent(
                id = obj.str("id"),
                familyId = obj.str("family_id"),
                childId = obj.str("child_id"),
                deviceId = obj.str("device_id"),
                triggeredAtEpochMs = obj.isoEpochMs("triggered_at"),
                cancelledAtEpochMs = obj.strOrNull("cancelled_at")?.let(::parseIsoEpochMs),
                latitude = obj.doubleOrNull("latitude"),
                longitude = obj.doubleOrNull("longitude"),
                deliveryStatus = obj.str("delivery_status")
            )
        }
    }

    suspend fun submitTimeRequest(requestedMinutes: Int, reason: String): Result<String> =
        supabaseClient.callFunction(
            "submit-time-request",
            buildJsonObject {
                put("requestedMinutes", requestedMinutes)
                put("reason", reason.trim())
            }
        ).map { resp -> resp.str("requestId") }

    suspend fun respondTimeRequest(requestId: String, approve: Boolean): Result<String> =
        supabaseClient.callFunction(
            "respond-time-request",
            buildJsonObject {
                put("requestId", requestId)
                put("approve", approve)
            }
        ).map { resp -> resp.str("status") }

    suspend fun loadTimeRequests(familyId: String, limit: Int = 30): Result<List<TimeRequestRecord>> = runCatching {
        val encoded = URLEncoder.encode(familyId, "UTF-8")
        val rows = supabaseClient.queryArray(
            "time_requests?family_id=eq.$encoded&select=id,family_id,child_id,device_id,requested_minutes,reason,status,created_at&order=created_at.desc&limit=$limit"
        ).getOrThrow()
        rows.map { elem ->
            val obj = elem.jsonObject
            TimeRequestRecord(
                id = obj.str("id"),
                familyId = obj.str("family_id"),
                childId = obj.str("child_id"),
                deviceId = obj.str("device_id"),
                requestedMinutes = obj.int("requested_minutes"),
                reason = obj.str("reason"),
                status = obj.str("status"),
                createdAtEpochMs = obj.isoEpochMs("created_at")
            )
        }
    }

    suspend fun issueDeviceLock(familyId: String, deviceId: String): Result<String> =
        supabaseClient.callFunction(
            "issue-device-lock",
            buildJsonObject {
                put("familyId", familyId)
                put("deviceId", deviceId)
            }
        ).map { resp -> resp.str("status") }

    suspend fun requestMonitoringSession(
        childId: String,
        deviceId: String,
        type: String
    ): Result<String> =
        supabaseClient.callFunction(
            "manage-monitoring-session",
            buildJsonObject {
                put("action", "REQUEST")
                put("childId", childId)
                put("deviceId", deviceId)
                put("type", type)
            }
        ).map { resp -> resp.str("sessionId") }

    suspend fun updateMonitoringSession(sessionId: String, action: String): Result<String> =
        supabaseClient.callFunction(
            "manage-monitoring-session",
            buildJsonObject {
                put("action", action)
                put("sessionId", sessionId)
            }
        ).map { resp -> resp.str("state") }

    suspend fun ackDeviceCommand(commandId: String, status: String): Result<Unit> =
        supabaseClient.callFunction(
            "ack-device-command",
            buildJsonObject {
                put("commandId", commandId)
                put("status", status)
            }
        ).map { }

    suspend fun saveDigitalSafetyPolicy(
        childId: String,
        platformKey: String,
        enabled: Boolean,
        safeBrowsingMode: String = "STANDARD",
        dailyLimitMinutes: Int? = null
    ): Result<Unit> =
        supabaseClient.callFunction(
            "save-digital-safety",
            buildJsonObject {
                put("childId", childId)
                put("platformKey", platformKey)
                put("enabled", enabled)
                put("safeBrowsingMode", safeBrowsingMode)
                dailyLimitMinutes?.let { put("dailyLimitMinutes", it) }
            }
        ).map { }

    suspend fun addWebFilterRule(childId: String, domain: String, action: String): Result<Unit> =
        supabaseClient.callFunction(
            "save-digital-safety",
            buildJsonObject {
                put("childId", childId)
                put("domain", domain)
                put("action", action)
            }
        ).map { }

    suspend fun deleteWebFilterRule(ruleId: String): Result<Unit> =
        supabaseClient.callFunction(
            "delete-web-filter-rule",
            buildJsonObject { put("ruleId", ruleId) }
        ).map { }

    suspend fun markNotificationRead(notificationId: String? = null, markAll: Boolean = false): Result<Unit> =
        supabaseClient.callFunction(
            "mark-notification-read",
            buildJsonObject {
                if (markAll) put("markAll", true)
                notificationId?.let { put("notificationId", it) }
            }
        ).map { }

    suspend fun addEmergencyContact(name: String, phone: String, relationship: String): Result<String> =
        supabaseClient.callFunction(
            "manage-emergency-contact",
            buildJsonObject {
                put("name", name.trim())
                put("phone", phone.trim())
                put("relationship", relationship.trim())
            }
        ).map { resp -> resp.str("contactId") }

    suspend fun deleteEmergencyContact(contactId: String): Result<Unit> =
        supabaseClient.callFunction(
            "manage-emergency-contact",
            buildJsonObject { put("deleteId", contactId) }
        ).map { }

    suspend fun saveNotificationPreferences(prefs: NotificationPreferences): Result<Unit> =
        supabaseClient.callFunction(
            "save-notification-preferences",
            buildJsonObject {
                put("sosEnabled", prefs.sosEnabled)
                put("geofenceEnabled", prefs.geofenceEnabled)
                put("screenTimeEnabled", prefs.screenTimeEnabled)
                put("deviceStatusEnabled", prefs.deviceStatusEnabled)
                put("requestsEnabled", prefs.requestsEnabled)
            }
        ).map { }

    suspend fun updateLocationRetentionDays(retentionDays: Int, currentlyEnabled: Boolean): Result<Unit> =
        supabaseClient.callFunction(
            "update-location",
            buildJsonObject {
                put("enabled", currentlyEnabled)
                put("retentionDays", retentionDays)
            }
        ).map { }

    suspend fun deleteCurrentAccount(): Result<String> =
        supabaseClient.callFunction("delete-account", buildJsonObject { })
            .map { resp -> resp.str("scope") }

    /**
     * Loads the caller's complete authorized family state in ONE Edge Function call
     * (verified via Firebase RS256 JWKS — works 100% free on Firebase Spark with no custom claims).
     */
    suspend fun fetchFamilyState(): Result<FamilyStateBundle> =
        supabaseClient.callFunction("get-family-state", buildJsonObject { }).mapCatching { root ->
            val userObj = root["userAccount"]?.takeUnless { it is JsonPrimitive }?.jsonObject
            val account = userObj?.let { obj ->
                UserAccount(
                    uid = obj.str("firebase_uid"),
                    familyId = obj.strOrNull("family_id"),
                    email = obj.str("email"),
                    displayName = obj.str("display_name"),
                    role = obj.strOrNull("role")?.let { runCatching { FamilyRole.valueOf(it) }.getOrNull() }
                        ?: FamilyRole.PRIMARY_PARENT,
                    createdAtEpochMs = obj.isoEpochMs("created_at"),
                    coParentAuthorizedByUid = obj.strOrNull("co_parent_authorized_by_uid")
                )
            }

            val devices = root.arr("devices").map { elem ->
                val obj = elem.jsonObject
                DeviceRecord(
                    id = obj.str("id"),
                    familyId = obj.str("family_id"),
                    childId = obj.strOrNull("child_id"),
                    deviceName = obj.str("device_name"),
                    manufacturer = obj.str("manufacturer"),
                    model = obj.str("model"),
                    androidApiLevel = obj.int("android_api_level"),
                    appVersion = obj.str("app_version"),
                    enrollmentMode = obj.str("enrollment_mode").let {
                        runCatching { EnrollmentMode.valueOf(it) }.getOrDefault(EnrollmentMode.STANDARD_SUPERVISION)
                    },
                    isDeviceOwner = obj.bool("is_device_owner", false),
                    batteryPercent = obj.intOrNull("battery_percent"),
                    online = obj.bool("online", false),
                    lastSeenEpochMs = obj.isoEpochMs("last_seen_at"),
                    revokedAtEpochMs = obj.strOrNull("revoked_at")?.let(::parseIsoEpochMs)
                )
            }

            val famObj = root["family"]?.takeUnless { it is JsonPrimitive }?.jsonObject
            val family = famObj?.let { obj ->
                Family(
                    id = obj.str("id"),
                    name = obj.str("name"),
                    primaryParentUid = obj.str("primary_parent_uid"),
                    coParentUid = obj.strOrNull("co_parent_uid"),
                    childDeviceIds = devices.filter { it.revokedAtEpochMs == null }.map { it.id },
                    createdAtEpochMs = obj.isoEpochMs("created_at")
                )
            }

            val children = root.arr("children").map { elem ->
                val obj = elem.jsonObject
                val cid = obj.str("id")
                ChildProfile(
                    id = cid,
                    familyId = obj.str("family_id"),
                    displayName = obj.str("display_name"),
                    ageGroup = obj.str("age_group"),
                    deviceId = devices.firstOrNull { it.childId == cid && it.revokedAtEpochMs == null }?.id,
                    enrollmentMode = obj.str("enrollment_mode").let {
                        runCatching { EnrollmentMode.valueOf(it) }.getOrDefault(EnrollmentMode.STANDARD_SUPERVISION)
                    },
                    active = obj.bool("active", true)
                )
            }

            val auditLogs = root.arr("auditLogs").map { elem ->
                val obj = elem.jsonObject
                AuditLogEntry(
                    id = obj.str("id"),
                    familyId = obj.str("family_id"),
                    actorUid = obj.str("actor_uid"),
                    actorRole = obj.str("actor_role").let {
                        runCatching { FamilyRole.valueOf(it) }.getOrDefault(FamilyRole.PRIMARY_PARENT)
                    },
                    action = obj.str("action"),
                    targetId = obj.strOrNull("target_id"),
                    details = obj.str("details"),
                    createdAtEpochMs = obj.isoEpochMs("created_at")
                )
            }

            if (family != null) {
                familyCacheDao.clearChildren(family.id)
                familyCacheDao.upsertChildren(
                    children.map {
                        CachedChildEntity(it.id, it.familyId, it.displayName, it.ageGroup, it.deviceId, it.enrollmentMode.name, it.active)
                    }
                )
                familyCacheDao.clearDevices(family.id)
                familyCacheDao.upsertDevices(
                    devices.map {
                        CachedDeviceEntity(it.id, it.familyId, it.childId, it.deviceName, it.model, it.androidApiLevel, it.enrollmentMode.name, it.isDeviceOwner, it.online, it.lastSeenEpochMs, it.revokedAtEpochMs)
                    }
                )
                familyCacheDao.upsertAuditLogs(
                    auditLogs.map {
                        CachedAuditLogEntity(it.id, it.familyId, it.actorUid, it.actorRole.name, it.action, it.targetId, it.details, it.createdAtEpochMs)
                    }
                )
            }

            val policies = root.arr("screenTimePolicies").map { elem ->
                val obj = elem.jsonObject
                ScreenTimePolicy(
                    id = obj.str("child_id"),
                    familyId = obj.str("family_id"),
                    childId = obj.str("child_id"),
                    dailyLimitMinutes = obj.int("daily_limit_minutes").takeIf { it > 0 } ?: 120,
                    warningThresholdMinutes = obj.int("warning_threshold_minutes"),
                    studyStartMinutesFromMidnight = obj.intOrNull("study_start_minute"),
                    studyEndMinutesFromMidnight = obj.intOrNull("study_end_minute"),
                    bedtimeStartMinutesFromMidnight = obj.intOrNull("bedtime_start_minute"),
                    bedtimeEndMinutesFromMidnight = obj.intOrNull("bedtime_end_minute"),
                    breakIntervalMinutes = obj.int("break_interval_minutes"),
                    breakDurationMinutes = obj.int("break_duration_minutes"),
                    overrideActive = obj.bool("override_active", false),
                    updatedAtEpochMs = obj.isoEpochMs("updated_at"),
                    updatedByUid = obj.str("updated_by_uid")
                )
            }

            val restrictions = root.arr("appRestrictions").map { elem ->
                val obj = elem.jsonObject
                AppRestrictionRule(
                    id = obj.str("id"),
                    familyId = obj.str("family_id"),
                    childId = obj.str("child_id"),
                    packageName = obj.str("package_name"),
                    allowed = obj.bool("allowed", true),
                    dailyLimitMinutes = obj.intOrNull("daily_limit_minutes"),
                    scheduleLabel = obj.strOrNull("schedule_label"),
                    category = obj.str("category").ifBlank { "OTHER" }
                )
            }

            val coParentInvitations = root.arr("coParentInvitations").map { elem ->
                val obj = elem.jsonObject
                CoParentInvitation(
                    id = obj.str("id"),
                    familyId = obj.str("family_id"),
                    email = obj.str("email"),
                    status = obj.str("status"),
                    acceptedByUid = obj.strOrNull("accepted_by_uid"),
                    createdAtEpochMs = obj.isoEpochMs("created_at"),
                    expiresAtEpochMs = obj.isoEpochMs("expires_at")
                )
            }

            val locationHistory = root.arr("locationHistory").map { elem ->
                val obj = elem.jsonObject
                LocationHistoryPoint(
                    id = obj.str("id"),
                    familyId = obj.str("family_id"),
                    childId = obj.str("child_id"),
                    deviceId = obj.str("device_id"),
                    latitude = obj.doubleOrNull("latitude") ?: 0.0,
                    longitude = obj.doubleOrNull("longitude") ?: 0.0,
                    accuracyMeters = obj.doubleOrNull("accuracy_meters")?.toFloat(),
                    recordedAtEpochMs = obj.isoEpochMs("recorded_at")
                )
            }

            val emergencyContacts = root.arr("emergencyContacts").map { elem ->
                val obj = elem.jsonObject
                EmergencyContact(
                    id = obj.str("id"),
                    familyId = obj.str("family_id"),
                    name = obj.str("name"),
                    phone = obj.str("phone"),
                    relationship = obj.str("relationship")
                )
            }

            val prefsObj = root["notificationPreferences"]?.takeUnless { it is JsonPrimitive }?.jsonObject
            val notificationPreferences = prefsObj?.let { obj ->
                NotificationPreferences(
                    sosEnabled = obj.bool("sos_enabled", true),
                    geofenceEnabled = obj.bool("geofence_enabled", true),
                    screenTimeEnabled = obj.bool("screen_time_enabled", true),
                    deviceStatusEnabled = obj.bool("device_status_enabled", true),
                    requestsEnabled = obj.bool("requests_enabled", true)
                )
            }

            val monitoringSessions = root.arr("monitoringSessions").map { elem ->
                val obj = elem.jsonObject
                MonitoringSession(
                    id = obj.str("id"),
                    familyId = obj.str("family_id"),
                    childId = obj.str("child_id"),
                    deviceId = obj.str("device_id"),
                    requestedByUid = obj.str("requested_by_uid"),
                    type = runCatching { MonitoringSessionType.valueOf(obj.str("type")) }
                        .getOrDefault(MonitoringSessionType.SCREEN_SHARE),
                    state = runCatching { MonitoringSessionState.valueOf(obj.str("state")) }
                        .getOrDefault(MonitoringSessionState.REQUESTED),
                    requestedAtEpochMs = obj.isoEpochMs("requested_at"),
                    endedAtEpochMs = obj.strOrNull("ended_at")?.let(::parseIsoEpochMs)
                )
            }

            val deviceCommands = root.arr("deviceCommands").map { elem ->
                val obj = elem.jsonObject
                DeviceCommand(
                    id = obj.str("id"),
                    familyId = obj.str("family_id"),
                    deviceId = obj.str("device_id"),
                    commandType = obj.str("command"),
                    status = obj.str("status"),
                    createdAtEpochMs = obj.isoEpochMs("created_at"),
                    executedAtEpochMs = obj.strOrNull("executed_at")?.let(::parseIsoEpochMs)
                )
            }

            val digitalSafetyPolicies = root.arr("digitalSafetyPolicies").map { elem ->
                val obj = elem.jsonObject
                DigitalSafetyPolicy(
                    id = obj.str("id"),
                    familyId = obj.str("family_id"),
                    childId = obj.str("child_id"),
                    platformKey = obj.str("platform_key"),
                    enabled = obj.bool("enabled", true),
                    safeBrowsingMode = obj.str("safe_browsing_mode").ifBlank { "STANDARD" },
                    dailyLimitMinutes = obj.intOrNull("daily_limit_minutes"),
                    notes = obj.str("notes")
                )
            }

            val webFilterRules = root.arr("webFilterRules").map { elem ->
                val obj = elem.jsonObject
                WebFilterRule(
                    id = obj.str("id"),
                    familyId = obj.str("family_id"),
                    childId = obj.str("child_id"),
                    domain = obj.str("domain"),
                    action = obj.str("action")
                )
            }

            val usage = root.arr("appUsage").map { elem ->
                val obj = elem.jsonObject
                AppUsageRecord(
                    id = obj.str("id"),
                    deviceId = obj.str("device_id"),
                    packageName = obj.str("package_name"),
                    appLabel = obj.str("app_label"),
                    dateKey = obj.str("date_key"),
                    foregroundMillis = obj["foreground_millis"]?.jsonPrimitive?.longOrNull ?: 0L
                )
            }

            val locations = root.arr("locationSharing").map { elem ->
                val obj = elem.jsonObject
                LocationSharingState(
                    deviceId = obj.str("device_id"),
                    familyId = obj.str("family_id"),
                    childId = obj.str("child_id"),
                    enabled = obj.bool("enabled", false),
                    latitude = obj.doubleOrNull("latitude"),
                    longitude = obj.doubleOrNull("longitude"),
                    accuracyMeters = obj.doubleOrNull("accuracy_meters")?.toFloat(),
                    retentionDays = obj.int("retention_days").takeIf { it > 0 } ?: 7,
                    updatedAtEpochMs = obj.isoEpochMs("updated_at")
                )
            }

            val geofences = root.arr("geofences").map { elem ->
                val obj = elem.jsonObject
                GeofenceZone(
                    id = obj.str("id"),
                    familyId = obj.str("family_id"),
                    childId = obj.str("child_id"),
                    name = obj.str("name"),
                    latitude = obj.doubleOrNull("latitude") ?: 0.0,
                    longitude = obj.doubleOrNull("longitude") ?: 0.0,
                    radiusMeters = obj.doubleOrNull("radius_meters")?.toFloat() ?: 200f,
                    placeType = obj.str("place_type").ifBlank { "CUSTOM" },
                    notifyOnEnter = obj.bool("notify_on_enter", true),
                    notifyOnExit = obj.bool("notify_on_exit", true)
                )
            }

            val notifications = root.arr("notifications").map { elem ->
                val obj = elem.jsonObject
                SafetyNotification(
                    id = obj.str("id"),
                    familyId = obj.str("family_id"),
                    category = obj.str("category"),
                    title = obj.str("title"),
                    body = obj.str("body"),
                    priority = obj.str("priority").ifBlank { "NORMAL" },
                    createdAtEpochMs = obj.isoEpochMs("created_at"),
                    read = obj.bool("read", false)
                )
            }

            val emergencyEvents = root.arr("emergencyEvents").map { elem ->
                val obj = elem.jsonObject
                EmergencyEvent(
                    id = obj.str("id"),
                    familyId = obj.str("family_id"),
                    childId = obj.str("child_id"),
                    deviceId = obj.str("device_id"),
                    triggeredAtEpochMs = obj.isoEpochMs("triggered_at"),
                    cancelledAtEpochMs = obj.strOrNull("cancelled_at")?.let(::parseIsoEpochMs),
                    latitude = obj.doubleOrNull("latitude"),
                    longitude = obj.doubleOrNull("longitude"),
                    deliveryStatus = obj.str("delivery_status")
                )
            }

            val timeRequests = root.arr("timeRequests").map { elem ->
                val obj = elem.jsonObject
                TimeRequestRecord(
                    id = obj.str("id"),
                    familyId = obj.str("family_id"),
                    childId = obj.str("child_id"),
                    deviceId = obj.str("device_id"),
                    requestedMinutes = obj.int("requested_minutes"),
                    reason = obj.str("reason"),
                    status = obj.str("status"),
                    createdAtEpochMs = obj.isoEpochMs("created_at")
                )
            }

            FamilyStateBundle(
                userAccount = account,
                family = family,
                children = children,
                devices = devices,
                auditLogs = auditLogs,
                coParentInvitations = coParentInvitations,
                policies = policies,
                restrictions = restrictions,
                usage = usage,
                locations = locations,
                locationHistory = locationHistory,
                geofences = geofences,
                notifications = notifications,
                emergencyEvents = emergencyEvents,
                emergencyContacts = emergencyContacts,
                notificationPreferences = notificationPreferences,
                timeRequests = timeRequests,
                monitoringSessions = monitoringSessions,
                deviceCommands = deviceCommands,
                digitalSafetyPolicies = digitalSafetyPolicies,
                webFilterRules = webFilterRules
            )
        }

    suspend fun clearLocalCaches() {
        familyCacheDao.wipeAllChildren()
        familyCacheDao.wipeAllDevices()
        familyCacheDao.wipeAllAuditLogs()
        enrollmentPreferences.clear()
    }

    private fun JsonObject.arr(key: String): JsonArray =
        (this[key] as? JsonArray) ?: JsonArray(emptyList())

    private fun JsonObject.str(key: String): String =
        strOrNull(key).orEmpty()

    private fun JsonObject.strOrNull(key: String): String? {
        val elem = this[key] ?: return null
        if (elem is JsonPrimitive && !elem.isString && elem.content == "null") return null
        return runCatching { elem.jsonPrimitive.content }.getOrNull()?.takeUnless { it == "null" }
    }

    private fun JsonObject.bool(key: String, default: Boolean): Boolean =
        this[key]?.jsonPrimitive?.booleanOrNull ?: default

    private fun JsonObject.int(key: String): Int =
        this[key]?.jsonPrimitive?.intOrNull ?: 0

    private fun JsonObject.intOrNull(key: String): Int? =
        this[key]?.takeUnless { it is JsonPrimitive && !it.isString && it.content == "null" }
            ?.let { runCatching { it.jsonPrimitive.intOrNull }.getOrNull() }

    private fun JsonObject.doubleOrNull(key: String): Double? =
        this[key]?.takeUnless { it is JsonPrimitive && !it.isString && it.content == "null" }
            ?.let { runCatching { it.jsonPrimitive.content.toDouble() }.getOrNull() }

    private fun JsonObject.isoEpochMs(key: String): Long =
        strOrNull(key)?.let(::parseIsoEpochMs) ?: 0L

    private fun parseIsoEpochMs(raw: String): Long =
        runCatching { Instant.parse(raw).toEpochMilli() }.getOrDefault(0L)
}
