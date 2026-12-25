package com.daddyssafety.core.model

/**
 * Enforces explicit child-approval rules for visible monitoring sessions.
 * A parent can REQUEST or END a session, never unilaterally ACCEPT or ACTIVATE capture.
 */
object MonitoringSessionPolicy {
    fun canTransition(
        actorRole: FamilyRole,
        current: MonitoringSessionState,
        target: MonitoringSessionState
    ): Boolean = when (target) {
        MonitoringSessionState.ACCEPTED,
        MonitoringSessionState.REJECTED ->
            actorRole == FamilyRole.CHILD && current == MonitoringSessionState.REQUESTED
        MonitoringSessionState.ACTIVE ->
            actorRole == FamilyRole.CHILD && current == MonitoringSessionState.ACCEPTED
        MonitoringSessionState.ENDED ->
            current in setOf(
                MonitoringSessionState.REQUESTED,
                MonitoringSessionState.ACCEPTED,
                MonitoringSessionState.ACTIVE
            )
        MonitoringSessionState.REQUESTED,
        MonitoringSessionState.EXPIRED -> false
    }
}
