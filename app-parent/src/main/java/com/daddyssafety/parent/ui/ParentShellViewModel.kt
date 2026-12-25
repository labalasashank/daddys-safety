package com.daddyssafety.parent.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.daddyssafety.core.data.local.ThemePreferences
import com.daddyssafety.core.data.pairing.PairingTokenCodec
import com.daddyssafety.core.data.repository.AppRestrictionInput
import com.daddyssafety.core.data.repository.AuthRepository
import com.daddyssafety.core.data.repository.AuthenticatedUser
import com.daddyssafety.core.data.repository.FamilyRepository
import com.daddyssafety.core.data.repository.FamilyStateBundle
import com.daddyssafety.core.data.repository.TimeRequestRecord
import com.daddyssafety.core.firebase.DeviceEnrollmentInspector
import com.daddyssafety.core.firebase.FirebaseStatusProvider
import com.daddyssafety.core.firebase.FirestoreCollections
import com.daddyssafety.core.model.AppRestrictionRule
import com.daddyssafety.core.model.AppUsageRecord
import com.daddyssafety.core.model.AuditLogEntry
import com.daddyssafety.core.model.ChildProfile
import com.daddyssafety.core.model.CoParentInvitation
import com.daddyssafety.core.model.DeviceRecord
import com.daddyssafety.core.model.DigitalSafetyPolicy
import com.daddyssafety.core.model.EmergencyContact
import com.daddyssafety.core.model.EmergencyEvent
import com.daddyssafety.core.model.Family
import com.daddyssafety.core.model.FamilyPolicyValidator
import com.daddyssafety.core.model.FirebaseRuntimeStatus
import com.daddyssafety.core.model.GeofenceZone
import com.daddyssafety.core.model.LocationHistoryPoint
import com.daddyssafety.core.model.LocationSharingState
import com.daddyssafety.core.model.MonitoringSession
import com.daddyssafety.core.model.NotificationPreferences
import com.daddyssafety.core.model.PairingQrPayload
import com.daddyssafety.core.model.SafetyNotification
import com.daddyssafety.core.model.ScreenTimePolicy
import com.daddyssafety.core.model.UserAccount
import com.daddyssafety.core.model.WebFilterRule
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

data class ActiveQrSession(
    val payload: PairingQrPayload,
    val encodedText: String
)

data class ParentShellUiState(
    val firebaseStatus: FirebaseRuntimeStatus,
    val deviceSummary: String,
    val collections: List<String> = FirestoreCollections.ALL,
    val authUser: AuthenticatedUser? = null,
    val userAccount: UserAccount? = null,
    val family: Family? = null,
    val children: List<ChildProfile> = emptyList(),
    val devices: List<DeviceRecord> = emptyList(),
    val auditLogs: List<AuditLogEntry> = emptyList(),
    val coParentInvitations: List<CoParentInvitation> = emptyList(),
    val selectedChildId: String? = null,
    val selectedPolicy: ScreenTimePolicy? = null,
    val selectedRestrictions: List<AppRestrictionRule> = emptyList(),
    val selectedUsage: List<AppUsageRecord> = emptyList(),
    val locationStates: List<LocationSharingState> = emptyList(),
    val locationHistory: List<LocationHistoryPoint> = emptyList(),
    val geofences: List<GeofenceZone> = emptyList(),
    val notifications: List<SafetyNotification> = emptyList(),
    val emergencyEvents: List<EmergencyEvent> = emptyList(),
    val emergencyContacts: List<EmergencyContact> = emptyList(),
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val timeRequests: List<TimeRequestRecord> = emptyList(),
    val monitoringSessions: List<MonitoringSession> = emptyList(),
    val digitalSafetyPolicies: List<DigitalSafetyPolicy> = emptyList(),
    val webFilterRules: List<WebFilterRule> = emptyList(),
    val themeModeKey: String = "DARK",
    val appLockEnabled: Boolean = false,
    val activeQr: ActiveQrSession? = null,
    val isBusy: Boolean = false,
    val isRefreshing: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val activeChildren: List<ChildProfile>
        get() = children.filter { it.active }

    val activeChildDevices: List<DeviceRecord>
        get() = devices.filter { it.revokedAtEpochMs == null }

    val selectedChild: ChildProfile?
        get() = activeChildren.firstOrNull { it.id == selectedChildId } ?: activeChildren.firstOrNull()
}

@HiltViewModel
class ParentShellViewModel @Inject constructor(
    private val firebaseStatusProvider: FirebaseStatusProvider,
    private val deviceEnrollmentInspector: DeviceEnrollmentInspector,
    private val authRepository: AuthRepository,
    private val familyRepository: FamilyRepository,
    private val themePreferences: ThemePreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ParentShellUiState(
            firebaseStatus = firebaseStatusProvider.getStatus(),
            deviceSummary = deviceEnrollmentInspector.deviceSummary(),
            authUser = authRepository.currentUser
        )
    )
    val uiState: StateFlow<ParentShellUiState> = _uiState.asStateFlow()

    // In-memory snapshot for zero-latency child switching (no network storm, no Room feedback loop).
    private var lastBundle: FamilyStateBundle? = null
    private val fetchInFlight = AtomicBoolean(false)
    private var lastRegisteredFcmToken: String? = null

    init {
        viewModelScope.launch {
            themePreferences.themeModeKey.collect { key ->
                _uiState.update { it.copy(themeModeKey = key) }
            }
        }
        viewModelScope.launch {
            themePreferences.appLockEnabled.collect { enabled ->
                _uiState.update { it.copy(appLockEnabled = enabled) }
            }
        }
        viewModelScope.launch {
            authRepository.observeAuthState().collect { user ->
                _uiState.update { it.copy(authUser = user, errorMessage = null) }
                if (user != null) {
                    refreshFamilyState(registerFcm = true)
                } else {
                    lastBundle = null
                    lastRegisteredFcmToken = null
                    _uiState.update {
                        it.copy(
                            userAccount = null,
                            family = null,
                            children = emptyList(),
                            devices = emptyList(),
                            auditLogs = emptyList(),
                            coParentInvitations = emptyList(),
                            selectedChildId = null,
                            selectedPolicy = null,
                            selectedRestrictions = emptyList(),
                            selectedUsage = emptyList(),
                            locationStates = emptyList(),
                            locationHistory = emptyList(),
                            geofences = emptyList(),
                            notifications = emptyList(),
                            emergencyEvents = emptyList(),
                            emergencyContacts = emptyList(),
                            timeRequests = emptyList(),
                            monitoringSessions = emptyList(),
                            digitalSafetyPolicies = emptyList(),
                            webFilterRules = emptyList(),
                            activeQr = null,
                            isRefreshing = false
                        )
                    }
                }
            }
        }
    }

    fun refreshStatus() {
        _uiState.update {
            it.copy(
                firebaseStatus = firebaseStatusProvider.getStatus(),
                deviceSummary = deviceEnrollmentInspector.deviceSummary(),
                errorMessage = null
            )
        }
        if (_uiState.value.authUser != null) {
            refreshFamilyState(registerFcm = false)
        }
    }

    /** Instant local slice from lastBundle — zero extra API call or flicker. */
    fun selectChild(childId: String) {
        val bundle = lastBundle
        if (bundle == null) {
            _uiState.update { it.copy(selectedChildId = childId) }
            return
        }
        applyBundle(bundle, requestedChildId = childId, checkNewDevice = false)
    }

    fun saveScreenTimePolicy(
        dailyLimitMinutes: Int,
        warningThresholdMinutes: Int,
        studyStartMinute: Int?,
        studyEndMinute: Int?,
        bedtimeStartMinute: Int?,
        bedtimeEndMinute: Int?,
        breakIntervalMinutes: Int = 0,
        breakDurationMinutes: Int = 0,
        overrideActive: Boolean = false
    ) {
        val state = _uiState.value
        val family = state.family
        val child = state.selectedChild
        if (family == null || child == null) {
            _uiState.update { it.copy(errorMessage = "Select an enrolled child before saving policy.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.updateDevicePolicy(
                familyId = family.id,
                childId = child.id,
                dailyLimitMinutes = dailyLimitMinutes,
                warningThresholdMinutes = warningThresholdMinutes,
                studyStartMinute = studyStartMinute,
                studyEndMinute = studyEndMinute,
                bedtimeStartMinute = bedtimeStartMinute,
                bedtimeEndMinute = bedtimeEndMinute,
                breakIntervalMinutes = breakIntervalMinutes,
                breakDurationMinutes = breakDurationMinutes,
                overrideActive = overrideActive
            ).onSuccess {
                _uiState.update { it.copy(isBusy = false, statusMessage = "Saved policy for ${child.displayName}.") }
                refreshFamilyState(registerFcm = false)
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, errorMessage = err.message ?: "Failed to save policy.") }
            }
        }
    }

    fun togglePauseSelectedChild() {
        val state = _uiState.value
        val policy = state.selectedPolicy
        val nextOverride = !(policy?.overrideActive ?: false)
        saveScreenTimePolicy(
            dailyLimitMinutes = policy?.dailyLimitMinutes ?: 120,
            warningThresholdMinutes = policy?.warningThresholdMinutes ?: 15,
            studyStartMinute = policy?.studyStartMinutesFromMidnight,
            studyEndMinute = policy?.studyEndMinutesFromMidnight,
            bedtimeStartMinute = policy?.bedtimeStartMinutesFromMidnight,
            bedtimeEndMinute = policy?.bedtimeEndMinutesFromMidnight,
            breakIntervalMinutes = policy?.breakIntervalMinutes ?: 0,
            breakDurationMinutes = policy?.breakDurationMinutes ?: 0,
            overrideActive = nextOverride
        )
    }

    fun setThemeMode(modeKey: String) {
        viewModelScope.launch {
            themePreferences.setThemeModeKey(modeKey)
        }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setAppLockEnabled(enabled)
        }
    }

    fun acceptCoParentInvitation(invitationId: String) {
        if (invitationId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter a valid invitation ID.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.acceptCoParentInvitation(invitationId.trim())
                .onSuccess { status ->
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Invitation status: $status. Awaiting primary parent authorization.") }
                    refreshFamilyState(registerFcm = false)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun authorizeCoParent(invitationId: String) {
        val family = _uiState.value.family ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.authorizeCoParent(family.id, invitationId)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Co-parent authorized!") }
                    refreshFamilyState(registerFcm = false)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun revokeCoParentInvitation(invitationId: String) {
        val family = _uiState.value.family ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.revokeCoParentInvitation(family.id, invitationId)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Invitation cancelled.") }
                    refreshFamilyState(registerFcm = false)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun removeCoParent() {
        val family = _uiState.value.family ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.removeCoParent(family.id)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Co-parent access removed.") }
                    refreshFamilyState(registerFcm = false)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun saveDigitalSafetyPolicy(platformKey: String, enabled: Boolean, safeBrowsingMode: String = "STANDARD") {
        val child = _uiState.value.selectedChild ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.saveDigitalSafetyPolicy(child.id, platformKey, enabled, safeBrowsingMode)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Updated safety policy for $platformKey.") }
                    refreshFamilyState(registerFcm = false)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun addWebFilterRule(domain: String, action: String) {
        val child = _uiState.value.selectedChild ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.addWebFilterRule(child.id, domain, action)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Saved $action rule for $domain.") }
                    refreshFamilyState(registerFcm = false)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun deleteWebFilterRule(ruleId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.deleteWebFilterRule(ruleId)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Web rule deleted.") }
                    refreshFamilyState(registerFcm = false)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun markNotificationRead(notificationId: String? = null, markAll: Boolean = false) {
        viewModelScope.launch {
            familyRepository.markNotificationRead(notificationId, markAll)
                .onSuccess { refreshFamilyState(registerFcm = false) }
                .onFailure { err -> _uiState.update { it.copy(errorMessage = err.message) } }
        }
    }

    fun addEmergencyContact(name: String, phone: String, relationship: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.addEmergencyContact(name, phone, relationship)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Added emergency contact '$name'.") }
                    refreshFamilyState(registerFcm = false)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun deleteEmergencyContact(contactId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.deleteEmergencyContact(contactId)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Emergency contact deleted.") }
                    refreshFamilyState(registerFcm = false)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun saveNotificationPreferences(prefs: NotificationPreferences) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.saveNotificationPreferences(prefs)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, notificationPreferences = prefs, statusMessage = "Alert preferences saved.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun endMonitoringSession(sessionId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.updateMonitoringSession(sessionId, "END")
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Monitoring session ended.") }
                    refreshFamilyState(registerFcm = false)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun toggleAppAllowed(packageName: String, allowed: Boolean, dailyLimitMinutes: Int? = null) {
        val state = _uiState.value
        val family = state.family ?: return
        val child = state.selectedChild ?: return
        val currentLimit = state.selectedPolicy?.dailyLimitMinutes ?: 120
        val currentWarn = state.selectedPolicy?.warningThresholdMinutes ?: 15

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.updateDevicePolicy(
                familyId = family.id,
                childId = child.id,
                dailyLimitMinutes = currentLimit,
                warningThresholdMinutes = currentWarn,
                studyStartMinute = state.selectedPolicy?.studyStartMinutesFromMidnight,
                studyEndMinute = state.selectedPolicy?.studyEndMinutesFromMidnight,
                bedtimeStartMinute = state.selectedPolicy?.bedtimeStartMinutesFromMidnight,
                bedtimeEndMinute = state.selectedPolicy?.bedtimeEndMinutesFromMidnight,
                breakIntervalMinutes = state.selectedPolicy?.breakIntervalMinutes ?: 0,
                breakDurationMinutes = state.selectedPolicy?.breakDurationMinutes ?: 0,
                overrideActive = state.selectedPolicy?.overrideActive ?: false,
                appRestrictions = listOf(
                    AppRestrictionInput(
                        packageName = packageName,
                        allowed = allowed,
                        dailyLimitMinutes = dailyLimitMinutes
                    )
                )
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = when {
                            !allowed -> "Restricted $packageName."
                            dailyLimitMinutes != null -> "Set ${dailyLimitMinutes}m/day limit for $packageName."
                            else -> "Allowed $packageName."
                        }
                    )
                }
                refreshFamilyState(registerFcm = false)
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, errorMessage = err.message ?: "Failed to update app rule.") }
            }
        }
    }

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.length < 6) {
            _uiState.update { it.copy(errorMessage = "Enter a valid email and password (6+ characters).") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            authRepository.signIn(email, password)
                .onSuccess { user ->
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Signed in as ${user.email}.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message ?: "Sign-in failed.") }
                }
        }
    }

    fun register(displayName: String, email: String, password: String) {
        if (displayName.isBlank() || email.isBlank() || password.length < 8) {
            _uiState.update {
                it.copy(errorMessage = "Provide your name, valid email, and a password of 8+ characters.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            authRepository.register(email, password, displayName)
                .onSuccess { user ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            statusMessage = "Account created for ${user.email}. Verification email requested."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message ?: "Registration failed.") }
                }
        }
    }

    fun sendPasswordReset(email: String) {
        if (email.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter your email address first.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            authRepository.sendPasswordReset(email)
                .onSuccess {
                    _uiState.update {
                        it.copy(isBusy = false, statusMessage = "Password reset email sent to ${email.trim()}.")
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isBusy = false, errorMessage = err.message ?: "Could not send reset email.")
                    }
                }
        }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.deleteCurrentAccount()
                .onSuccess {
                    lastBundle = null
                    lastRegisteredFcmToken = null
                    familyRepository.clearLocalCaches()
                    val firebaseUser = FirebaseAuth.getInstance().currentUser
                    val deletedAuth = runCatching { firebaseUser?.delete()?.await() }.isSuccess
                    if (!deletedAuth) {
                        authRepository.signOut()
                    }
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            statusMessage = if (deletedAuth) {
                                "Account and family data deleted."
                            } else {
                                "Family data deleted. Re-authenticate to finish deleting your Firebase login."
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isBusy = false, errorMessage = err.message ?: "Account deletion failed.")
                    }
                }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            lastBundle = null
            lastRegisteredFcmToken = null
            familyRepository.clearLocalCaches()
            authRepository.signOut()
            _uiState.update {
                it.copy(
                    statusMessage = "Signed out.",
                    errorMessage = null,
                    activeQr = null
                )
            }
        }
    }

    fun createFamily(familyName: String) {
        if (familyName.trim().length < 2) {
            _uiState.update { it.copy(errorMessage = "Family name must be at least 2 characters.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.createFamily(familyName)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Family '$familyName' created.") }
                    refreshFamilyState(registerFcm = true)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun inviteCoParent(email: String) {
        val state = _uiState.value
        val family = state.family
        val account = state.userAccount
        if (family == null || account == null) {
            _uiState.update { it.copy(errorMessage = "Create your family account first.") }
            return
        }
        val check = FamilyPolicyValidator.canAuthorizeCoParent(account.role, family)
        if (check is FamilyPolicyValidator.ValidationResult.Invalid) {
            _uiState.update { it.copy(errorMessage = check.reason) }
            return
        }
        if (!email.contains("@")) {
            _uiState.update { it.copy(errorMessage = "Enter a valid co-parent email address.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.inviteCoParent(family.id, email)
                .onSuccess {
                    _uiState.update {
                        it.copy(isBusy = false, statusMessage = "Co-parent invitation recorded for ${email.trim()}.")
                    }
                    refreshFamilyState(registerFcm = false)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun generatePairingQr(childName: String) {
        val state = _uiState.value
        val family = state.family
        if (family == null) {
            _uiState.update { it.copy(errorMessage = "Create your family account before generating a pairing QR.") }
            return
        }
        val check = FamilyPolicyValidator.canEnrollAnotherChildDevice(state.activeChildDevices.size)
        if (check is FamilyPolicyValidator.ValidationResult.Invalid) {
            _uiState.update { it.copy(errorMessage = check.reason) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.createPairingSession(family.id, childName.ifBlank { "Child Device" })
                .onSuccess { payload ->
                    val encoded = PairingTokenCodec.encodePayload(payload)
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            activeQr = ActiveQrSession(payload = payload, encodedText = encoded),
                            statusMessage = "Single-use QR code created (expires in 10 min)."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun dismissQr() {
        _uiState.update { it.copy(activeQr = null) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun revokeDevice(deviceId: String) {
        val family = _uiState.value.family ?: return
        val role = _uiState.value.userAccount?.role ?: return
        val check = FamilyPolicyValidator.canRevokeDevice(role)
        if (check is FamilyPolicyValidator.ValidationResult.Invalid) {
            _uiState.update { it.copy(errorMessage = check.reason) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.revokeDevice(family.id, deviceId)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Device revoked.") }
                    refreshFamilyState(registerFcm = false)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun saveGeofence(name: String, latitude: Double, longitude: Double, radiusMeters: Float, placeType: String = "CUSTOM") {
        val family = _uiState.value.family ?: return
        val child = _uiState.value.selectedChild ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.saveGeofence(family.id, child.id, name, latitude, longitude, radiusMeters, placeType)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Geofence '$name' saved.") }
                    refreshFamilyState(registerFcm = false)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun deleteGeofence(geofenceId: String) {
        val family = _uiState.value.family ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.deleteGeofence(family.id, geofenceId)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Geofence deleted.") }
                    refreshFamilyState(registerFcm = false)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun respondTimeRequest(requestId: String, approve: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.respondTimeRequest(requestId, approve)
                .onSuccess { status ->
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Request marked $status.") }
                    refreshFamilyState(registerFcm = false)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun issueDeviceLock(deviceId: String) {
        val family = _uiState.value.family ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.issueDeviceLock(family.id, deviceId)
                .onSuccess { status ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            statusMessage = if (status == "UNSUPPORTED") {
                                "Remote lock requires Device Owner mode (recorded as UNSUPPORTED)."
                            } else {
                                "LOCK_NOW command queued ($status)."
                            }
                        )
                    }
                    refreshFamilyState(registerFcm = false)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun requestScreenShare(childId: String, deviceId: String) {
        requestSession(childId, deviceId, "SCREEN_SHARE", "Screen-share")
    }

    fun requestVideoAudioCall(childId: String, deviceId: String) {
        requestSession(childId, deviceId, "VIDEO_AUDIO_CALL", "Visible video/audio call")
    }

    private fun requestSession(childId: String, deviceId: String, type: String, label: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            familyRepository.requestMonitoringSession(childId, deviceId, type)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            statusMessage = "$label request sent. Child must explicitly approve on their device."
                        )
                    }
                    refreshFamilyState(registerFcm = false)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    /**
     * Guarded single-flight fetch of the entire authorized family slice.
     * Prevents overlapping requests and completely eliminates the Room feedback loop.
     */
    private fun refreshFamilyState(registerFcm: Boolean) {
        if (!fetchInFlight.compareAndSet(false, true)) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            try {
                familyRepository.fetchFamilyState()
                    .onSuccess { bundle ->
                        lastBundle = bundle
                        applyBundle(bundle, requestedChildId = _uiState.value.selectedChildId, checkNewDevice = true)
                        if (registerFcm && bundle.family != null) {
                            registerParentFcmOnce()
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(errorMessage = err.message ?: "Unable to load family state from Supabase.")
                        }
                    }
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
                fetchInFlight.set(false)
            }
        }
    }

    private fun applyBundle(
        bundle: FamilyStateBundle,
        requestedChildId: String?,
        checkNewDevice: Boolean
    ) {
        val activeChildren = bundle.children.filter { it.active }
        val nextChildId = requestedChildId
            ?.takeIf { id -> activeChildren.any { it.id == id } }
            ?: activeChildren.firstOrNull()?.id
        val childDeviceIds = bundle.devices
            .filter { it.childId == nextChildId && it.revokedAtEpochMs == null }
            .map { it.id }
            .toSet()

        val prevActiveCount = _uiState.value.activeChildDevices.size
        val newActiveCount = bundle.devices.count { it.revokedAtEpochMs == null }
        val pairedJustNow = checkNewDevice && _uiState.value.activeQr != null && newActiveCount > prevActiveCount

        _uiState.update {
            it.copy(
                userAccount = bundle.userAccount,
                family = bundle.family,
                children = bundle.children,
                devices = bundle.devices,
                auditLogs = bundle.auditLogs,
                coParentInvitations = bundle.coParentInvitations,
                selectedChildId = nextChildId,
                selectedPolicy = bundle.policies.firstOrNull { p -> p.childId == nextChildId },
                selectedRestrictions = bundle.restrictions.filter { r -> r.childId == nextChildId },
                selectedUsage = bundle.usage.filter { u -> u.deviceId in childDeviceIds },
                locationStates = bundle.locations,
                locationHistory = bundle.locationHistory.filter { h -> h.childId == nextChildId },
                geofences = bundle.geofences.filter { g -> g.childId == nextChildId },
                notifications = bundle.notifications,
                emergencyEvents = bundle.emergencyEvents,
                emergencyContacts = bundle.emergencyContacts,
                notificationPreferences = bundle.notificationPreferences ?: NotificationPreferences(),
                timeRequests = bundle.timeRequests,
                monitoringSessions = bundle.monitoringSessions,
                digitalSafetyPolicies = bundle.digitalSafetyPolicies.filter { p -> p.childId == nextChildId },
                webFilterRules = bundle.webFilterRules.filter { r -> r.childId == nextChildId },
                activeQr = if (pairedJustNow) null else it.activeQr,
                statusMessage = if (pairedJustNow) "Child device paired!" else it.statusMessage
            )
        }
    }

    private fun registerParentFcmOnce() {
        viewModelScope.launch {
            val token = runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull() ?: return@launch
            if (token == lastRegisteredFcmToken) return@launch
            familyRepository.registerParentFcmToken(token).onSuccess {
                lastRegisteredFcmToken = token
            }
        }
    }
}
