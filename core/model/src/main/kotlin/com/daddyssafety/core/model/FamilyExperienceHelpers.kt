package com.daddyssafety.core.model

/**
 * Computes the child's current live screen-time status from real policy + usage data.
 */
enum class FocusStatus(val label: String, val summary: String) {
    PAUSE_OVERRIDE("Paused by Parent", "Non-essential apps are paused right now."),
    BEDTIME("Bedtime Active", "Time to wind down and rest."),
    STUDY_TIME("Study Time Active", "Focus schedule is active."),
    LIMIT_REACHED("Daily Limit Reached", "Request extra time if needed."),
    WARNING("Running Low", "Daily screen time is almost used."),
    NORMAL("On Track", "Normal family supervision active.")
}

object FocusStatusCalculator {
    fun evaluate(
        policy: ScreenTimePolicy?,
        usedMillis: Long,
        minuteOfDay: Int
    ): FocusStatus {
        if (policy == null) return FocusStatus.NORMAL
        if (policy.overrideActive) return FocusStatus.PAUSE_OVERRIDE
        if (ScreenTimeCalculator.isMinuteInWindow(
                minuteOfDay,
                policy.bedtimeStartMinutesFromMidnight,
                policy.bedtimeEndMinutesFromMidnight
            )
        ) {
            return FocusStatus.BEDTIME
        }
        if (ScreenTimeCalculator.isMinuteInWindow(
                minuteOfDay,
                policy.studyStartMinutesFromMidnight,
                policy.studyEndMinutesFromMidnight
            )
        ) {
            return FocusStatus.STUDY_TIME
        }
        val remaining = ScreenTimeCalculator.remainingMinutes(policy.dailyLimitMinutes, usedMillis)
        return when {
            remaining <= 0 -> FocusStatus.LIMIT_REACHED
            policy.warningThresholdMinutes > 0 && remaining <= policy.warningThresholdMinutes -> FocusStatus.WARNING
            else -> FocusStatus.NORMAL
        }
    }
}

/**
 * Formats durations of visible, child-approved check-in / screen-share sessions.
 */
object SessionDurationFormatter {
    fun formatSessionDuration(session: MonitoringSession, nowEpochMs: Long = System.currentTimeMillis()): String {
        val end = session.endedAtEpochMs
        return when {
            session.state == MonitoringSessionState.REQUESTED -> "Awaiting approval"
            session.state == MonitoringSessionState.REJECTED -> "Declined"
            session.state == MonitoringSessionState.EXPIRED -> "Expired"
            end != null && end >= session.requestedAtEpochMs -> formatElapsed((end - session.requestedAtEpochMs) / 1000L)
            session.state == MonitoringSessionState.ACTIVE || session.state == MonitoringSessionState.ACCEPTED -> {
                val secs = ((nowEpochMs - session.requestedAtEpochMs) / 1000L).coerceAtLeast(0L)
                "Active (${formatElapsed(secs)})"
            }
            else -> "Completed"
        }
    }

    fun formatElapsed(totalSeconds: Long): String {
        val s = totalSeconds.coerceAtLeast(0L)
        val hours = s / 3600L
        val mins = (s % 3600L) / 60L
        val secs = s % 60L
        return when {
            hours > 0 -> "${hours}h ${mins}m"
            mins > 0 -> "${mins}m ${secs}s"
            else -> "${secs}s"
        }
    }
}

/**
 * Builds a clean, shareable plain-text weekly family summary from real synced data.
 */
object FamilyReportFormatter {
    fun buildTextSummary(
        familyName: String,
        childName: String,
        dailyTotals: List<Pair<String, Long>>,
        commReport: CommunicationTimeReport,
        topApps: List<Pair<String, Long>>,
        batteryPercent: Int?
    ): String = buildString {
        appendLine("Daddy's Safety — Family Report")
        appendLine("Family: $familyName")
        appendLine("Child: $childName")
        batteryPercent?.let { appendLine("Last Battery: $it%") }
        appendLine()
        val totalMs = dailyTotals.sumOf { it.second }
        appendLine("Weekly Screen Time: ${ScreenTimeCalculator.formatDuration(totalMs)}")
        dailyTotals.forEach { (date, ms) ->
            appendLine("  • $date: ${ScreenTimeCalculator.formatDuration(ms)}")
        }
        appendLine()
        appendLine("Communication & Calling Apps: ${ScreenTimeCalculator.formatDuration(commReport.totalMillis)} (Today: ${ScreenTimeCalculator.formatDuration(commReport.todayMillis)})")
        commReport.byApp.take(5).forEach { app ->
            appendLine("  • ${app.appLabel}: ${ScreenTimeCalculator.formatDuration(app.foregroundMillis)}")
        }
        if (topApps.isNotEmpty()) {
            appendLine()
            appendLine("Top Apps:")
            topApps.take(5).forEach { (label, ms) ->
                appendLine("  • $label: ${ScreenTimeCalculator.formatDuration(ms)}")
            }
        }
        appendLine()
        append("Generated transparently from UsageStatsManager data (no call audio or private messages).")
    }
}
