package com.daddyssafety.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class HealthyHabitsCalculatorTest {

    @Test
    fun evaluateStreak_countsConsecutiveDaysWithinLimit() {
        val data = listOf(
            "2026-12-20" to 150 * 60_000L, // over 120m
            "2026-12-21" to 90 * 60_000L,
            "2026-12-22" to 110 * 60_000L,
            "2026-12-23" to 60 * 60_000L
        )
        val result = HealthyHabitsCalculator.evaluateStreak(data, dailyLimitMinutes = 120)
        assertEquals(3, result.currentStreakDays)
        assertEquals(4, result.totalDaysTracked)
        assertEquals(3, result.daysWithinLimit)
        assertEquals("Balanced Streak (3+ d)", result.badgeTitle)
    }

    @Test
    fun evaluateStreak_handlesEmptyAndOverLimitToday() {
        assertEquals(0, HealthyHabitsCalculator.evaluateStreak(emptyList(), 120).currentStreakDays)
        val overToday = listOf("2026-12-23" to 200 * 60_000L)
        assertEquals(0, HealthyHabitsCalculator.evaluateStreak(overToday, 120).currentStreakDays)
    }
}
