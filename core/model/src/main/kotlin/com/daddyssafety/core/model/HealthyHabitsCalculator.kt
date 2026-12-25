package com.daddyssafety.core.model

/**
 * Computes consecutive days within daily screen-time limit strictly from real
 * synced UsageStatsManager records — never fabricates streaks or rewards.
 */
data class HabitStreakSummary(
    val currentStreakDays: Int,
    val totalDaysTracked: Int,
    val daysWithinLimit: Int,
    val badgeTitle: String
)

object HealthyHabitsCalculator {
    fun evaluateStreak(
        dailyTotals: List<Pair<String, Long>>,
        dailyLimitMinutes: Int
    ): HabitStreakSummary {
        if (dailyTotals.isEmpty() || dailyLimitMinutes <= 0) {
            return HabitStreakSummary(0, 0, 0, "Getting Started")
        }
        val limitMs = dailyLimitMinutes.toLong() * 60_000L
        val sortedDesc = dailyTotals.sortedByDescending { it.first }
        var streak = 0
        for ((_, ms) in sortedDesc) {
            if (ms <= limitMs) streak++ else break
        }
        val within = sortedDesc.count { it.second <= limitMs }
        val badge = when {
            streak >= 14 -> "Safety Champion (14+ d)"
            streak >= 7 -> "Weekly Star (7+ d)"
            streak >= 3 -> "Balanced Streak (3+ d)"
            streak >= 1 -> "Great Start ($streak d)"
            else -> "Reset & Keep Going"
        }
        return HabitStreakSummary(
            currentStreakDays = streak,
            totalDaysTracked = sortedDesc.size,
            daysWithinLimit = within,
            badgeTitle = badge
        )
    }
}
