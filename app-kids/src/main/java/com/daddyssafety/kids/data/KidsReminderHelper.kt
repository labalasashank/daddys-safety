package com.daddyssafety.kids.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import com.daddyssafety.core.model.ScreenTimeCalculator
import com.daddyssafety.core.model.ScreenTimePolicy
import com.daddyssafety.kids.R
import java.time.LocalDate
import java.time.LocalTime

/**
 * Transparent local reminder notifications for screen-time limits, warnings,
 * Study/Bedtime schedules, and break reminders. Deduplicated via SharedPreferences
 * so the child is never spammed repeatedly on the same day/window.
 */
object KidsReminderHelper {
    private const val PREFS_NAME = "daddys_safety_reminders"
    private const val CHANNEL_ID = "daddys_safety_reminders"

    fun evaluateAndNotify(
        context: Context,
        policy: ScreenTimePolicy,
        usedMillis: Long
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val today = LocalDate.now().toString()
        val nowMinute = LocalTime.now().let { it.hour * 60 + it.minute }
        val remainingMin = ScreenTimeCalculator.remainingMinutes(policy.dailyLimitMinutes, usedMillis)
        val usedMin = ScreenTimeCalculator.usedMinutes(usedMillis)

        when {
            policy.overrideActive -> notifyOnce(
                context, prefs, "override_$today",
                2001,
                "Parent Pause Active",
                "Your parent paused non-essential device usage. Open Daddy's Safety Kids for details."
            )
            remainingMin <= 0 -> notifyOnce(
                context, prefs, "limit_$today",
                2002,
                "Daily Screen-Time Limit Reached",
                "You've used ${policy.dailyLimitMinutes}m today. Ask for extra time in Requests if needed."
            )
            policy.warningThresholdMinutes > 0 && remainingMin <= policy.warningThresholdMinutes -> notifyOnce(
                context, prefs, "warn_$today",
                2003,
                "Screen-Time Warning",
                "$remainingMin min remaining today (${policy.dailyLimitMinutes}m daily limit)."
            )
        }

        if (ScreenTimeCalculator.isMinuteInWindow(
                nowMinute,
                policy.studyStartMinutesFromMidnight,
                policy.studyEndMinutesFromMidnight
            )
        ) {
            notifyOnce(
                context, prefs, "study_$today",
                2004,
                "Study Schedule Active",
                "Focus time is active according to your family schedule."
            )
        }

        if (ScreenTimeCalculator.isMinuteInWindow(
                nowMinute,
                policy.bedtimeStartMinutesFromMidnight,
                policy.bedtimeEndMinutesFromMidnight
            )
        ) {
            notifyOnce(
                context, prefs, "bedtime_$today",
                2005,
                "Bedtime Schedule Active",
                "Time to wind down according to your family bedtime schedule."
            )
        }

        if (policy.breakIntervalMinutes > 0 && usedMin >= policy.breakIntervalMinutes) {
            val bucket = usedMin / policy.breakIntervalMinutes
            notifyOnce(
                context, prefs, "break_${today}_$bucket",
                2006,
                "Time for a Short Break",
                "You've been active for ${usedMin}m — take a ${policy.breakDurationMinutes.coerceAtLeast(5)}m screen break!"
            )
        }
    }

    private fun notifyOnce(
        context: Context,
        prefs: android.content.SharedPreferences,
        key: String,
        notificationId: Int,
        title: String,
        body: String
    ) {
        if (prefs.getBoolean(key, false)) return
        prefs.edit().putBoolean(key, true).apply()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Screen-Time & Schedule Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(notificationId, notification) }
    }
}
