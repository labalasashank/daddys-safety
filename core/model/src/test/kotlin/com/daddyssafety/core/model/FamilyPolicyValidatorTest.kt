package com.daddyssafety.core.model

import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyPolicyValidatorTest {

    private val baseFamily = Family(
        id = "fam_1",
        name = "Test Family",
        primaryParentUid = "parent_1",
        coParentUid = null,
        childDeviceIds = listOf("dev_1")
    )

    private val baseSession = PairingSession(
        id = "sess_1",
        familyId = "fam_1",
        createdByUid = "parent_1",
        tokenHash = "a".repeat(64),
        expiresAtEpochMs = 10_000L
    )

    @Test
    fun authorizeCoParent_allowsPrimaryWhenSlotEmpty() {
        val result = FamilyPolicyValidator.canAuthorizeCoParent(FamilyRole.PRIMARY_PARENT, baseFamily)
        assertTrue(result is FamilyPolicyValidator.ValidationResult.Valid)
    }

    @Test
    fun authorizeCoParent_blocksCoParentOrSecondCoParent() {
        assertTrue(
            FamilyPolicyValidator.canAuthorizeCoParent(FamilyRole.CO_PARENT, baseFamily)
                is FamilyPolicyValidator.ValidationResult.Invalid
        )
        assertTrue(
            FamilyPolicyValidator.canAuthorizeCoParent(
                FamilyRole.PRIMARY_PARENT,
                baseFamily.copy(coParentUid = "parent_2")
            ) is FamilyPolicyValidator.ValidationResult.Invalid
        )
    }

    @Test
    fun enrollChildDevice_enforcesMaxThree() {
        assertTrue(FamilyPolicyValidator.canEnrollAnotherChildDevice(2) is FamilyPolicyValidator.ValidationResult.Valid)
        assertTrue(FamilyPolicyValidator.canEnrollAnotherChildDevice(3) is FamilyPolicyValidator.ValidationResult.Invalid)
    }

    @Test
    fun revokeDevice_onlyPrimaryParentAllowed() {
        assertTrue(FamilyPolicyValidator.canRevokeDevice(FamilyRole.PRIMARY_PARENT) is FamilyPolicyValidator.ValidationResult.Valid)
        assertTrue(FamilyPolicyValidator.canRevokeDevice(FamilyRole.CO_PARENT) is FamilyPolicyValidator.ValidationResult.Invalid)
        assertTrue(FamilyPolicyValidator.canRevokeDevice(FamilyRole.CHILD) is FamilyPolicyValidator.ValidationResult.Invalid)
    }

    @Test
    fun validatePairingSession_acceptsValidAndRejectsExpiredReusedOrBadHash() {
        assertTrue(
            FamilyPolicyValidator.validatePairingSession(baseSession, "a".repeat(64), 5_000L, 1)
                is FamilyPolicyValidator.ValidationResult.Valid
        )
        assertTrue(
            FamilyPolicyValidator.validatePairingSession(baseSession, "a".repeat(64), 10_000L, 1)
                is FamilyPolicyValidator.ValidationResult.Invalid
        )
        assertTrue(
            FamilyPolicyValidator.validatePairingSession(
                baseSession.copy(consumedAtEpochMs = 4_000L), "a".repeat(64), 5_000L, 1
            ) is FamilyPolicyValidator.ValidationResult.Invalid
        )
        assertTrue(
            FamilyPolicyValidator.validatePairingSession(baseSession, "b".repeat(64), 5_000L, 1)
                is FamilyPolicyValidator.ValidationResult.Invalid
        )
        assertTrue(
            FamilyPolicyValidator.validatePairingSession(baseSession, "a".repeat(64), 5_000L, 3)
                is FamilyPolicyValidator.ValidationResult.Invalid
        )
    }
}
