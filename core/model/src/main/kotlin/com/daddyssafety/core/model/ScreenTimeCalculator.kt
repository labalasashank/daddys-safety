package com.daddyssafety.core.model

/**
 * Pure Kotlin helpers for daily remaining time, midnight-wrapping schedules (e.g., bedtime 22:00–07:00),
 * and usage formatting/aggregation. Used identically by Parent, Kids, and unit tests.
 */
object ScreenTimeCalculator {

    fun remainingMinutes(dailyLimitMinutes: Int, usedMillis: Long): Int {
        val usedMinutes = (usedMillis.coerceAtLeast(0L) / 60_000L).toInt()
        return (dailyLimitMinutes.coerceAtLeast(0) - usedMinutes).coerceAtLeast(0)
    }

    fun usedMinutes(usedMillis: Long): Int =
        (usedMillis.coerceAtLeast(0L) / 60_000L).toInt()

    /**
     * Checks whether [minuteOfDay] (0..1439) falls inside [startMinute]..[endMinute].
     * Correctly handles overnight windows such as bedtime 1320 (22:00) -> 420 (07:00).
     */
    fun isMinuteInWindow(minuteOfDay: Int, startMinute: Int?, endMinute: Int?): Boolean {
        if (startMinute == null || endMinute == null) return false
        if (startMinute == endMinute) return false
        val m = minuteOfDay.coerceIn(0, 1439)
        return if (startMinute < endMinute) {
            m in startMinute until endMinute
        } else {
            m >= startMinute || m < endMinute
        }
    }

    fun formatDuration(millis: Long): String {
        val totalMinutes = (millis.coerceAtLeast(0L) / 60_000L)
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes}m"
        }
    }

    fun formatMinuteOfDay(minute: Int): String {
        val clamped = minute.coerceIn(0, 1439)
        val h = clamped / 60
        val m = clamped % 60
        return "%02d:%02d".format(h, m)
    }

    /**
     * Sums foreground milliseconds per YYYY-MM-DD dateKey and returns ascending date order.
     */
    fun aggregateDailyTotals(records: List<AppUsageRecord>): List<Pair<String, Long>> =
        records.groupBy { it.dateKey }
            .mapValues { (_, items) -> items.sumOf { it.foregroundMillis.coerceAtLeast(0L) } }
            .toSortedMap()
            .toList()
}
