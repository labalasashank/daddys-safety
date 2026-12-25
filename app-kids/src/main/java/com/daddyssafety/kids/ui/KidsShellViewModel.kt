package com.daddyssafety.kids.ui

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.daddyssafety.core.data.local.EnrollmentPreferences
import com.daddyssafety.core.data.local.LocalEnrollmentState
import com.daddyssafety.core.data.pairing.PairingTokenCodec
import com.daddyssafety.core.data.repository.ActivityEntryInput
import com.daddyssafety.core.data.repository.FamilyRepository
import com.daddyssafety.core.firebase.DeviceEnrollmentInspector
import com.daddyssafety.core.firebase.FirebaseStatusProvider
import com.daddyssafety.core.model.AppRestrictionRule
import com.daddyssafety.core.model.DigitalSafetyPolicy
import com.daddyssafety.core.model.EmergencyContact
import com.daddyssafety.core.model.EnrollmentMode
import com.daddyssafety.core.model.FirebaseRuntimeStatus
import com.daddyssafety.core.model.MonitoringSession
import com.daddyssafety.core.model.PermissionStatusItem
import com.daddyssafety.core.model.ScreenTimePolicy
import com.daddyssafety.core.model.WebFilterRule
import com.daddyssafety.kids.BuildConfig
import com.daddyssafety.kids.data.DeviceActivitySyncWorker
import com.daddyssafety.kids.data.KidsPermissionInspector
import com.daddyssafety.kids.data.LocalUsageSnapshot
import com.daddyssafety.kids.data.LocationSharingController
import com.daddyssafety.kids.data.OfflineActionQueue
import com.daddyssafety.kids.data.QueuedSafetyAction
import com.daddyssafety.kids.data.SafetyDnsVpnService
import com.daddyssafety.kids.data.ScreenShareConsentService
import com.daddyssafety.kids.data.UsageStatsCollector
import java.util.UUID
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class KidsShellUiState(
    val firebaseStatus: FirebaseRuntimeStatus,
    val enrollmentMode: EnrollmentMode,
    val localEnrollment: LocalEnrollmentState = LocalEnrollmentState(),
    val isDeviceOwner: Boolean,
    val isProfileOwner: Boolean,
    val deviceSummary: String,
    val permissions: List<PermissionStatusItem>,
    val usageSnapshot: LocalUsageSnapshot? = null,
    val screenTimePolicy: ScreenTimePolicy? = null,
    val appRestrictions: List<AppRestrictionRule> = emptyList(),
    val emergencyContacts: List<EmergencyContact> = emptyList(),
    val monitoringSessions: List<MonitoringSession> = emptyList(),
    val webFilterRules: List<WebFilterRule> = emptyList(),
    val digitalSafetyPolicies: List<DigitalSafetyPolicy> = emptyList(),
    val locationSharingEnabled: Boolean = false,
    val lastSharedCoords: String? = null,
    val activeSosEventId: String? = null,
    val activeSosStatus: String? = null,
    val pendingOfflineCount: Int = 0,
    val isScannerOpen: Boolean = false,
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val grantedCount: Int get() = permissions.count { it.granted }
    val packageName: String get() = BuildConfig.APPLICATION_ID
}

@HiltViewModel
class KidsShellViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val firebaseStatusProvider: FirebaseStatusProvider,
    private val deviceEnrollmentInspector: DeviceEnrollmentInspector,
    private val permissionInspector: KidsPermissionInspector,
    private val usageStatsCollector: UsageStatsCollector,
    private val locationSharingController: LocationSharingController,
    private val enrollmentPreferences: EnrollmentPreferences,
    private val familyRepository: FamilyRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(buildBaseState(LocalEnrollmentState()))
    val uiState: StateFlow<KidsShellUiState> = _uiState.asStateFlow()

    init {
        // Restore real enrollment state from Supabase if Firebase Auth already has a paired session
        // (e.g., after local DataStore was cleared or app reinstalled with backup).
        restoreEnrollmentFromServerIfSignedIn()
        viewModelScope.launch {
            enrollmentPreferences.state.collect { local ->
                _uiState.update { current ->
                    current.copy(
                        localEnrollment = local,
                        enrollmentMode = deviceEnrollmentInspector.detectEnrollmentMode(isPaired = local.isEnrolled),
                        isDeviceOwner = deviceEnrollmentInspector.isDeviceOwner(),
                        isProfileOwner = deviceEnrollmentInspector.isProfileOwner(),
                        permissions = permissionInspector.inspectAll(),
                        usageSnapshot = usageStatsCollector.collectToday()
                    )
                }
                if (local.isEnrolled && !local.childId.isNullOrBlank()) {
                    DeviceActivitySyncWorker.schedulePeriodic(context)
                    loadPolicyAndRestrictions(local.childId!!)
                }
            }
        }
    }

    private fun restoreEnrollmentFromServerIfSignedIn() {
        val currentUid = firebaseStatusProvider.getAuthOrNull()?.currentUser?.uid ?: return
        viewModelScope.launch {
            familyRepository.fetchFamilyState()
                .onSuccess { bundle ->
                    val acct = bundle.userAccount
                    val fam = bundle.family
                    val dev = bundle.devices.firstOrNull { it.revokedAtEpochMs == null }
                    if (acct?.familyId != null && fam != null && dev != null && dev.childId != null) {
                        val childName = bundle.children.firstOrNull { it.id == dev.childId }?.displayName
                            ?: acct.displayName
                        enrollmentPreferences.saveEnrollment(
                            familyId = fam.id,
                            childId = dev.childId!!,
                            deviceId = dev.id,
                            childName = childName,
                            enrolledAtEpochMs = dev.lastSeenEpochMs.takeIf { it > 0 } ?: System.currentTimeMillis()
                        )
                        _uiState.update {
                            it.copy(
                                screenTimePolicy = bundle.policies.firstOrNull { p -> p.childId == dev.childId },
                                appRestrictions = bundle.restrictions.filter { r -> r.childId == dev.childId },
                                statusMessage = "Synced enrollment for '$childName' (account ${currentUid.take(6)}…)."
                            )
                        }
                    } else if (acct == null || acct.familyId == null) {
                        // Server says this device was revoked by the parent — clear stale local state.
                        if (_uiState.value.localEnrollment.isEnrolled) {
                            enrollmentPreferences.clear()
                        }
                    }
                }
        }
    }

    fun refresh() {
        val local = _uiState.value.localEnrollment
        _uiState.update { current ->
            current.copy(
                firebaseStatus = firebaseStatusProvider.getStatus(),
                enrollmentMode = deviceEnrollmentInspector.detectEnrollmentMode(isPaired = local.isEnrolled),
                isDeviceOwner = deviceEnrollmentInspector.isDeviceOwner(),
                isProfileOwner = deviceEnrollmentInspector.isProfileOwner(),
                deviceSummary = deviceEnrollmentInspector.deviceSummary(),
                permissions = permissionInspector.inspectAll(),
                usageSnapshot = usageStatsCollector.collectToday(),
                pendingOfflineCount = OfflineActionQueue.pendingCount(context)
            )
        }
        if (local.isEnrolled && !local.childId.isNullOrBlank()) {
            loadPolicyAndRestrictions(local.childId!!)
            viewModelScope.launch {
                val flushed = DeviceActivitySyncWorker.flushOfflineQueue(context, familyRepository)
                if (flushed > 0) {
                    _uiState.update {
                        it.copy(
                            pendingOfflineCount = OfflineActionQueue.pendingCount(context),
                            statusMessage = "Sent $flushed queued offline alert(s)!"
                        )
                    }
                }
            }
        } else {
            restoreEnrollmentFromServerIfSignedIn()
        }
    }

    fun syncUsageNow() {
        val local = _uiState.value.localEnrollment
        val snapshot = usageStatsCollector.collectToday()
        _uiState.update { it.copy(usageSnapshot = snapshot, errorMessage = null, statusMessage = null) }

        if (!local.isEnrolled || local.childId.isNullOrBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Device is not paired yet. Local usage refreshed on-device only.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.recordDeviceHeartbeat(
                batteryPercent = usageStatsCollector.currentBatteryPercent(),
                appVersion = BuildConfig.VERSION_NAME,
                isDeviceOwner = deviceEnrollmentInspector.isDeviceOwner()
            )
            val entries = snapshot.apps
                .filter { it.foregroundMillis > 0L }
                .take(150)
                .map { ActivityEntryInput(it.packageName, it.appLabel, it.foregroundMillis) }

            if (!snapshot.usageAccessGranted) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = "Heartbeat sent. Grant Usage Access to upload daily app usage."
                    )
                }
                return@launch
            }
            if (entries.isEmpty()) {
                _uiState.update {
                    it.copy(isBusy = false, statusMessage = "Heartbeat sent. No foreground app usage recorded yet today.")
                }
                return@launch
            }
            familyRepository.submitDeviceActivity(snapshot.dateKey, entries)
                .onSuccess { count ->
                    _uiState.update {
                        it.copy(isBusy = false, statusMessage = "Synced $count apps for ${snapshot.dateKey} to Supabase.")
                    }
                    loadPolicyAndRestrictions(local.childId!!)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isBusy = false, errorMessage = err.message ?: "Usage sync failed.")
                    }
                }
        }
    }

    private fun loadPolicyAndRestrictions(childId: String) {
        viewModelScope.launch {
            familyRepository.fetchFamilyState()
                .onSuccess { bundle ->
                    val policy = bundle.policies.firstOrNull { it.childId == childId }
                    val restrictions = bundle.restrictions.filter { it.childId == childId }
                    val rules = bundle.webFilterRules.filter { r -> r.childId == childId }
                    // Keep running DNS VPN filter synchronized immediately with latest family web rules.
                    SafetyDnsVpnService.updateRules(
                        allow = rules.filter { it.action == "ALLOW" }.map { it.domain }.toSet(),
                        block = rules.filter { it.action == "BLOCK" }.map { it.domain }.toSet()
                    )
                    _uiState.update {
                        it.copy(
                            screenTimePolicy = policy,
                            appRestrictions = restrictions,
                            emergencyContacts = bundle.emergencyContacts,
                            monitoringSessions = bundle.monitoringSessions.filter { s -> s.childId == childId },
                            webFilterRules = rules,
                            digitalSafetyPolicies = bundle.digitalSafetyPolicies.filter { p -> p.childId == childId }
                        )
                    }
                }
        }
    }

    fun respondMonitoringSession(sessionId: String, accept: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            val action = if (accept) "ACCEPT" else "REJECT"
            familyRepository.updateMonitoringSession(sessionId, action)
                .onSuccess { state ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            statusMessage = if (accept) {
                                "Session $state. Screen sharing starts only after Android system capture approval."
                            } else {
                                "Monitoring request declined."
                            }
                        )
                    }
                    _uiState.value.localEnrollment.childId?.let(::loadPolicyAndRestrictions)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun activateApprovedSession(sessionId: String, sessionType: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.updateMonitoringSession(sessionId, "ACCEPT")
                .onSuccess {
                    familyRepository.updateMonitoringSession(sessionId, "ACTIVATE")
                    val svcIntent = android.content.Intent(context, ScreenShareConsentService::class.java).apply {
                        putExtra(ScreenShareConsentService.EXTRA_SESSION_ID, sessionId)
                        putExtra(ScreenShareConsentService.EXTRA_SESSION_TYPE, sessionType)
                    }
                    runCatching {
                        androidx.core.content.ContextCompat.startForegroundService(context, svcIntent)
                    }
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            statusMessage = if (sessionType == ScreenShareConsentService.TYPE_VIDEO_AUDIO_CALL) {
                                "Visible family call session active. Tap Stop anytime."
                            } else {
                                "Visible screen-share session active. Tap Stop anytime."
                            }
                        )
                    }
                    _uiState.value.localEnrollment.childId?.let(::loadPolicyAndRestrictions)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun endMonitoringSession(sessionId: String) {
        val stopIntent = android.content.Intent(context, ScreenShareConsentService::class.java).apply {
            action = ScreenShareConsentService.ACTION_STOP
            putExtra(ScreenShareConsentService.EXTRA_SESSION_ID, sessionId)
        }
        runCatching { context.startService(stopIntent) }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.updateMonitoringSession(sessionId, "END")
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Session stopped immediately.") }
                    _uiState.value.localEnrollment.childId?.let(::loadPolicyAndRestrictions)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun setLocationSharing(enabled: Boolean) {
        val local = _uiState.value.localEnrollment
        if (!local.isEnrolled) {
            _uiState.update { it.copy(errorMessage = "Pair this device with your family before sharing location.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            if (!enabled) {
                familyRepository.updateLocation(enabled = false)
                    .onSuccess {
                        _uiState.update {
                            it.copy(
                                isBusy = false,
                                locationSharingEnabled = false,
                                lastSharedCoords = null,
                                statusMessage = "Location sharing turned off."
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                    }
                return@launch
            }
            val loc = locationSharingController.fetchCurrentLocation()
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }.getOrNull() ?: return@launch

            familyRepository.updateLocation(
                enabled = true,
                latitude = loc.latitude,
                longitude = loc.longitude,
                accuracyMeters = loc.accuracy
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        locationSharingEnabled = true,
                        lastSharedCoords = "${"%.5f".format(loc.latitude)}, ${"%.5f".format(loc.longitude)} (±${loc.accuracy.toInt()}m)",
                        statusMessage = "Location shared transparently with parents."
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
            }
        }
    }

    fun triggerEmergencySos() {
        val local = _uiState.value.localEnrollment
        if (!local.isEnrolled) {
            _uiState.update {
                it.copy(errorMessage = "Device not paired. Call emergency services directly for immediate help.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            val loc = if (_uiState.value.locationSharingEnabled && locationSharingController.hasLocationPermission()) {
                locationSharingController.fetchCurrentLocation().getOrNull()
            } else null

            familyRepository.triggerSos(latitude = loc?.latitude, longitude = loc?.longitude)
                .onSuccess { (eventId, status) ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            activeSosEventId = eventId,
                            activeSosStatus = status,
                            statusMessage = "SOS sent (status: $status)."
                        )
                    }
                }
                .onFailure { err ->
                    OfflineActionQueue.enqueue(
                        context,
                        QueuedSafetyAction(
                            id = UUID.randomUUID().toString(),
                            type = "SOS",
                            title = "Emergency SOS",
                            body = "Queued offline SOS",
                            latitude = loc?.latitude,
                            longitude = loc?.longitude
                        )
                    )
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            pendingOfflineCount = OfflineActionQueue.pendingCount(context),
                            errorMessage = "Offline — SOS queued for automatic retry (${err.message ?: "network error"})."
                        )
                    }
                }
        }
    }

    fun cancelActiveSos() {
        val eventId = _uiState.value.activeSosEventId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            familyRepository.cancelSos(eventId)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            activeSosEventId = null,
                            activeSosStatus = "CANCELLED",
                            statusMessage = "SOS cancelled as accidental."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun submitTimeRequest(minutes: Int, reason: String) {
        if (!_uiState.value.localEnrollment.isEnrolled) {
            _uiState.update { it.copy(errorMessage = "Pair this device before sending requests.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.submitTimeRequest(minutes, reason)
                .onSuccess {
                    _uiState.update {
                        it.copy(isBusy = false, statusMessage = "Requested +${minutes}m from parents.")
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    /**
     * One-tap transparent "I'm Safe!" check-in ping to enabled parents.
     * Attaches coordinates ONLY if location sharing is currently enabled by the child.
     */
    fun sendSafeCheckIn() {
        val local = _uiState.value.localEnrollment
        if (!local.isEnrolled) {
            _uiState.update { it.copy(errorMessage = "Pair this device first to send a family check-in.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            val coordsText = if (_uiState.value.locationSharingEnabled && locationSharingController.hasLocationPermission()) {
                locationSharingController.fetchCurrentLocation().getOrNull()?.let { loc ->
                    " Location: ${"%.5f".format(loc.latitude)}, ${"%.5f".format(loc.longitude)}."
                }.orEmpty()
            } else ""
            val name = local.childName?.ifBlank { null } ?: "Child"
            val titleText = "$name checked in: I'm Safe!"
            val bodyText = "$name tapped the I'm Safe button.$coordsText"
            familyRepository.sendParentNotification(
                category = "SAFE_CHECK_IN",
                title = titleText,
                body = bodyText
            ).onSuccess {
                _uiState.update { it.copy(isBusy = false, statusMessage = "Check-in sent to your parents!") }
            }.onFailure {
                OfflineActionQueue.enqueue(
                    context,
                    QueuedSafetyAction(
                        id = UUID.randomUUID().toString(),
                        type = "CHECK_IN",
                        title = titleText,
                        body = bodyText
                    )
                )
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        pendingOfflineCount = OfflineActionQueue.pendingCount(context),
                        statusMessage = "Offline — Check-in saved and will auto-send when back online."
                    )
                }
            }
        }
    }

    fun openScanner() {
        _uiState.update { it.copy(isScannerOpen = true, errorMessage = null, statusMessage = null) }
    }

    fun closeScanner() {
        _uiState.update { it.copy(isScannerOpen = false) }
    }

    fun onQrCodeScanned(rawQrText: String) {
        _uiState.update { it.copy(isScannerOpen = false, isBusy = true, errorMessage = null, statusMessage = null) }
        val decoded = PairingTokenCodec.decodePayload(rawQrText)
        decoded.onFailure { err ->
            _uiState.update {
                it.copy(isBusy = false, errorMessage = err.message ?: "Unrecognized pairing QR code.")
            }
            return
        }
        val payload = decoded.getOrThrow()
        if (System.currentTimeMillis() >= payload.expiresAtEpochMs) {
            _uiState.update {
                it.copy(
                    isBusy = false,
                    errorMessage = "This pairing QR code has expired. Generate a fresh code in the Parent app."
                )
            }
            return
        }

        viewModelScope.launch {
            val deviceName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
            familyRepository.consumePairingToken(
                payload = payload,
                deviceName = deviceName,
                manufacturer = Build.MANUFACTURER,
                model = Build.MODEL,
                androidApiLevel = Build.VERSION.SDK_INT,
                appVersion = BuildConfig.VERSION_NAME,
                isDeviceOwner = deviceEnrollmentInspector.isDeviceOwner()
            ).onSuccess { result ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = "Paired as '${result.childName}' (device ${result.deviceId.take(8)}…)."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = err.message ?: "Device pairing failed."
                    )
                }
            }
        }
    }

    fun clearDeviceOwnerIfActive() {
        if (!deviceEnrollmentInspector.isDeviceOwner()) {
            _uiState.update {
                it.copy(errorMessage = "This app is not currently provisioned as Device Owner.")
            }
            return
        }
        runCatching {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            @Suppress("DEPRECATION")
            dpm.clearDeviceOwnerApp(context.packageName)
        }.onSuccess {
            refresh()
            _uiState.update {
                it.copy(statusMessage = "Device Owner privileges removed safely.")
            }
        }.onFailure { err ->
            _uiState.update {
                it.copy(errorMessage = err.message ?: "Failed to clear Device Owner status.")
            }
        }
    }

    fun clearLocalEnrollment() {
        viewModelScope.launch {
            enrollmentPreferences.clear()
            _uiState.update {
                it.copy(
                    screenTimePolicy = null,
                    appRestrictions = emptyList(),
                    statusMessage = "Cleared local pairing state. Parent revocation should also be performed in the Parent app.",
                    errorMessage = null
                )
            }
        }
    }

    private fun buildBaseState(local: LocalEnrollmentState): KidsShellUiState = KidsShellUiState(
        firebaseStatus = firebaseStatusProvider.getStatus(),
        enrollmentMode = deviceEnrollmentInspector.detectEnrollmentMode(isPaired = local.isEnrolled),
        localEnrollment = local,
        isDeviceOwner = deviceEnrollmentInspector.isDeviceOwner(),
        isProfileOwner = deviceEnrollmentInspector.isProfileOwner(),
        deviceSummary = deviceEnrollmentInspector.deviceSummary(),
        permissions = permissionInspector.inspectAll(),
        usageSnapshot = usageStatsCollector.collectToday()
    )
}
