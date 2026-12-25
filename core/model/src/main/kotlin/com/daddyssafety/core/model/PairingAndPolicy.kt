package com.daddyssafety.core.model

import kotlinx.serialization.Serializable

/**
 * Payload encoded inside the single-use, expiring QR pairing code.
 * Never embeds Firebase credentials or permanent secrets.
 */
@Serializable
data class PairingQrPayload(
    val version: Int = 1,
    val sessionId: String,
    val familyId: String,
    val token: String,
    val expiresAtEpochMs: Long,
    val childName: String = ""
)

/**
 * Co-parent invitation status and data model.
 */
@Serializable
data class CoParentInvitation(
    val id: String,
    val familyId: String,
    val email: String,
    val invitedByUid: String = "",
    val status: String = "PENDING",
    val acceptedByUid: String? = null,
    val createdAtEpochMs: Long = 0L,
    val expiresAtEpochMs: Long = 0L,
    val authorizedAtEpochMs: Long? = null
)

/**
 * Pure domain validator enforcing RBAC, family limits, and pairing token rules.
 * Used by both apps locally for immediate UX validation and mirrored in Cloud Functions.
 */
object FamilyPolicyValidator {
    const val MAX_CO_PARENTS = 1
    const val MAX_CHILD_DEVICES = 3
    const val PAIRING_TTL_MS = 10 * 60 * 1000L // 10 minutes

    sealed interface ValidationResult {
        data object Valid : ValidationResult
        data class Invalid(val reason: String) : ValidationResult
    }

    fun canAuthorizeCoParent(actorRole: FamilyRole, family: Family): ValidationResult = when {
        actorRole != FamilyRole.PRIMARY_PARENT ->
            ValidationResult.Invalid("Only the primary parent can authorize a co-parent.")
        !family.coParentUid.isNullOrBlank() ->
            ValidationResult.Invalid("This family already has an authorized co-parent (maximum $MAX_CO_PARENTS).")
        else -> ValidationResult.Valid
    }

    fun canEnrollAnotherChildDevice(activeChildDeviceCount: Int): ValidationResult =
        if (activeChildDeviceCount >= MAX_CHILD_DEVICES) {
            ValidationResult.Invalid("Maximum of $MAX_CHILD_DEVICES child devices per family has been reached.")
        } else {
            ValidationResult.Valid
        }

    fun canRevokeDevice(actorRole: FamilyRole): ValidationResult =
        if (actorRole == FamilyRole.PRIMARY_PARENT) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid("Only the primary parent can revoke a child device.")
        }

    fun validatePairingSession(
        session: PairingSession,
        providedTokenHash: String,
        nowEpochMs: Long,
        activeChildDeviceCount: Int
    ): ValidationResult = when {
        session.consumedAtEpochMs != null ->
            ValidationResult.Invalid("This pairing QR code has already been used.")
        nowEpochMs >= session.expiresAtEpochMs ->
            ValidationResult.Invalid("This pairing QR code has expired. Generate a new code in the Parent app.")
        session.tokenHash != providedTokenHash ->
            ValidationResult.Invalid("Invalid pairing token signature.")
        activeChildDeviceCount >= MAX_CHILD_DEVICES ->
            ValidationResult.Invalid("Family already has the maximum of $MAX_CHILD_DEVICES active child devices.")
        else -> ValidationResult.Valid
    }
}
