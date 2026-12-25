package com.daddyssafety.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MonitoringSessionPolicyTest {

    @Test
    fun parentCannotAcceptOrActivateMonitoringSession() {
        assertFalse(
            MonitoringSessionPolicy.canTransition(
                FamilyRole.PRIMARY_PARENT,
                MonitoringSessionState.REQUESTED,
                MonitoringSessionState.ACCEPTED
            )
        )
        assertFalse(
            MonitoringSessionPolicy.canTransition(
                FamilyRole.CO_PARENT,
                MonitoringSessionState.ACCEPTED,
                MonitoringSessionState.ACTIVE
            )
        )
    }

    @Test
    fun childCanAcceptRejectActivateAndEitherCanEnd() {
        assertTrue(
            MonitoringSessionPolicy.canTransition(
                FamilyRole.CHILD,
                MonitoringSessionState.REQUESTED,
                MonitoringSessionState.ACCEPTED
            )
        )
        assertTrue(
            MonitoringSessionPolicy.canTransition(
                FamilyRole.CHILD,
                MonitoringSessionState.REQUESTED,
                MonitoringSessionState.REJECTED
            )
        )
        assertTrue(
            MonitoringSessionPolicy.canTransition(
                FamilyRole.CHILD,
                MonitoringSessionState.ACCEPTED,
                MonitoringSessionState.ACTIVE
            )
        )
        assertTrue(
            MonitoringSessionPolicy.canTransition(
                FamilyRole.PRIMARY_PARENT,
                MonitoringSessionState.ACTIVE,
                MonitoringSessionState.ENDED
            )
        )
        assertTrue(
            MonitoringSessionPolicy.canTransition(
                FamilyRole.CHILD,
                MonitoringSessionState.ACTIVE,
                MonitoringSessionState.ENDED
            )
        )
    }
}
