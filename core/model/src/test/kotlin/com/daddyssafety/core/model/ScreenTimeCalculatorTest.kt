package com.daddyssafety.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenTimeCalculatorTest {

    @Test
    fun remainingMinutes_clampsAtZeroAndConvertsCorrectly() {
        assertEquals(90, ScreenTimeCalculator.remainingMinutes(120, 30 * 60_000L))
        assertEquals(0, ScreenTimeCalculator.remainingMinutes(60, 90 * 60_000L))
        assertEquals(45, ScreenTimeCalculator.usedMinutes(45 * 60_000L + 50_000L))
    }

    @Test
    fun isMinuteInWindow_handlesStandardAndOvernightBedtime() {
        // Study: 16:00 (960) to 18:00 (1080)
        assertTrue(ScreenTimeCalculator.isMinuteInWindow(1000, 960, 1080))
        assertFalse(ScreenTimeCalculator.isMinuteInWindow(1080, 960, 1080))
        assertFalse(ScreenTimeCalculator.isMinuteInWindow(900, 960, 1080))

        // Bedtime: 22:00 (1320) to 07:00 (420)
        assertTrue(ScreenTimeCalculator.isMinuteInWindow(1350, 1320, 420))
        assertTrue(ScreenTimeCalculator.isMinuteInWindow(120, 1320, 420))
        assertFalse(ScreenTimeCalculator.isMinuteInWindow(600, 1320, 420))
        assertFalse(ScreenTimeCalculator.isMinuteInWindow(600, null, 420))
    }

    @Test
    fun formatters_andAggregationWorkAccurately() {
        assertEquals("2h 15m", ScreenTimeCalculator.formatDuration(135 * 60_000L))
        assertEquals("45m", ScreenTimeCalculator.formatDuration(45 * 60_000L))
        assertEquals("2h", ScreenTimeCalculator.formatDuration(120 * 60_000L))
        assertEquals("21:30", ScreenTimeCalculator.formatMinuteOfDay(21 * 60 + 30))

        val records = listOf(
            AppUsageRecord("1", "d1", "com.a", "A", "2026-12-22", 10_000L),
            AppUsageRecord("2", "d1", "com.b", "B", "2026-12-21", 5_000L),
            AppUsageRecord("3", "d1", "com.b", "B", "2026-12-22", 20_000L)
        )
        val totals = ScreenTimeCalculator.aggregateDailyTotals(records)
        assertEquals(listOf("2026-12-21" to 5_000L, "2026-12-22" to 30_000L), totals)
    }
}
