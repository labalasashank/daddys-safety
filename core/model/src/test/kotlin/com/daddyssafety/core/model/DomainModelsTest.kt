package com.daddyssafety.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainModelsTest {

    @Test
    fun familyConstraints_enforcePlatformLimits() {
        val constraints = FamilyConstraints()
        assertEquals(2, constraints.maxParents)
        assertEquals(1, constraints.maxCoParents)
        assertEquals(3, constraints.maxChildDevices)
    }

    @Test
    fun enrollmentModes_clearlyDifferentiateStandardAndAdvanced() {
        assertTrue(EnrollmentMode.STANDARD_SUPERVISION.summary.contains("Cannot block uninstall"))
        assertTrue(EnrollmentMode.ADVANCED_SUPERVISION.summary.contains("DevicePolicyManager"))
        assertTrue(EnrollmentMode.ADVANCED_SUPERVISION.summary.contains("factory reset"))
    }
}
