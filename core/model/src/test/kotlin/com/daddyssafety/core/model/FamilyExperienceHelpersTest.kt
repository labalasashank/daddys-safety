package com.daddyssafety.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyExperienceHelpersTest {

    @Test
    fun focusStatusCalculator_respectsPriorityOrder() {
        val base = ScreenTimePolicy(
            id = "p1",
            familyId = "f1",
            childId = "c1",
            dailyLimitMinutes = 60,
            warningThresholdMinutes = 15,
            studyStartMinutesFromMidnight = 16 * 60,
            studyEndMinutesFromMidnight = 18 * 60,
            bedtimeStartMinutesFromMidnight = 22 * 60,
            bedtimeEndMinutesFromMidnight = 7 * 60,
            overrideActive = true
        )
        assertEquals(FocusStatus.PAUSE_OVERRIDE, FocusStatusCalculator.evaluate(base, 0L, 12 * 60))
        assertEquals(FocusStatus.BEDTIME, FocusStatusCalculator.evaluate(base.copy(overrideActive = false), 0L, 23 * 60))
        assertEquals(FocusStatus.STUDY_TIME, FocusStatusCalculator.evaluate(base.copy(overrideActive = false), 0L, 17 * 60))
        assertEquals(FocusStatus.LIMIT_REACHED, FocusStatusCalculator.evaluate(base.copy(overrideActive = false), 60 * 60_000L, 12 * 60))
        assertEquals(FocusStatus.WARNING, FocusStatusCalculator.evaluate(base.copy(overrideActive = false), 50 * 60_000L, 12 * 60))
        assertEquals(FocusStatus.NORMAL, FocusStatusCalculator.evaluate(base.copy(overrideActive = false), 10 * 60_000L, 12 * 60))
    }

    @Test
    fun sessionDurationFormatter_formatsEndedAndActiveSessions() {
        val ended = MonitoringSession(
            id = "s1",
            familyId = "f1",
            childId = "c1",
            deviceId = "d1",
            requestedByUid = "p1",
            type = MonitoringSessionType.VIDEO_AUDIO_CALL,
            state = MonitoringSessionState.ENDED,
            requestedAtEpochMs = 1_000_000L,
            endedAtEpochMs = 1_135_000L
        )
        assertEquals("2m 15s", SessionDurationFormatter.formatSessionDuration(ended))
        assertEquals("Awaiting approval", SessionDurationFormatter.formatSessionDuration(ended.copy(state = MonitoringSessionState.REQUESTED, endedAtEpochMs = null)))
        assertEquals("Active (1m 0s)", SessionDurationFormatter.formatSessionDuration(ended.copy(state = MonitoringSessionState.ACTIVE, endedAtEpochMs = null), nowEpochMs = 1_060_000L))
    }

    @Test
    fun familyReportFormatter_includesRealTotals() {
        val comm = CommunicationTimeReport(600_000L, 600_000L, listOf(CommunicationAppSummary("com.whatsapp", "WhatsApp", 600_000L)), emptyList())
        val text = FamilyReportFormatter.buildTextSummary(
            familyName = "Sashank Family",
            childName = "Child 1",
            dailyTotals = listOf("2026-12-25" to 1_800_000L),
            commReport = comm,
            topApps = listOf("YouTube" to 1_200_000L),
            batteryPercent = 82
        )
        assertTrue(text.contains("Sashank Family"))
        assertTrue(text.contains("WhatsApp"))
        assertTrue(text.contains("82%"))
        assertTrue(text.contains("YouTube"))
    }
}
