package com.kalam100.app.data

import java.util.Calendar
import java.util.TimeZone

/**
 * Pure-Kotlin notification decision engine for v2.5.1 rich local notifications.
 * Zero Android dependencies so every edge case is unit-tested on the JVM.
 */
object NotificationPlanner {

    val MILESTONES: List<Int> = listOf(25, 50, 75, 100)

    /**
     * Returns true if [hour] (0..23) falls inside the quiet-hours window
     * [quietStartHour, quietEndHour). Supports overnight windows (e.g. 22 -> 7),
     * same-day windows (e.g. 13 -> 15), and equal start/end (quiet hours disabled).
     */
    fun isInQuietHours(hour: Int, quietStartHour: Int, quietEndHour: Int): Boolean {
        val h = hour.coerceIn(0, 23)
        val start = quietStartHour.coerceIn(0, 23)
        val end = quietEndHour.coerceIn(0, 23)
        if (start == end) return false
        return if (start < end) {
            h in start until end
        } else {
            h >= start || h < end
        }
    }

    fun shouldSendSavingDayReminder(
        goal: GoalBoard,
        settings: AppSettings,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        if (!settings.reminderEnabled || !goal.notificationsEnabled) return false
        if (goal.archived || goal.isComplete()) return false
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }
        if (isInQuietHours(cal.get(Calendar.HOUR_OF_DAY), settings.quietStartHour, settings.quietEndHour)) {
            return false
        }
        val today = cal.get(Calendar.DAY_OF_WEEK)
        if (today != HabitCalculator.effectiveSavingDay(goal, settings)) return false
        return !HabitCalculator.isPairTickedInWeek(goal, nowMs, timeZone)
    }

    /**
     * Gentle evening nudge on the day BEFORE the user's weekly saving day when
     * weekly streak >= 2 and no pair has been ticked yet this week.
     * Fires at most once per calendar week per goal.
     */
    fun shouldSendStreakNudge(
        goal: GoalBoard,
        settings: AppSettings,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        if (!settings.reminderEnabled || !settings.streakNudgeEnabled || !goal.notificationsEnabled) return false
        if (goal.archived || goal.isComplete()) return false
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }
        if (isInQuietHours(cal.get(Calendar.HOUR_OF_DAY), settings.quietStartHour, settings.quietEndHour)) {
            return false
        }
        val savingDay = HabitCalculator.effectiveSavingDay(goal, settings)
        val dayBefore = if (savingDay == Calendar.SUNDAY) Calendar.SATURDAY else savingDay - 1
        if (cal.get(Calendar.DAY_OF_WEEK) != dayBefore) return false

        val thisWeek = HabitCalculator.weekIndex(nowMs, timeZone)
        if (goal.lastStreakNudgeWeekIndex == thisWeek) return false
        if (HabitCalculator.isPairTickedInWeek(goal, nowMs, timeZone)) return false

        val streak = HabitCalculator.weeklyStreak(goal, nowMs, timeZone)
        return streak.currentWeeks >= 2
    }

    /**
     * Returns the highest newly crossed milestone in {25, 50, 75, 100} that has not
     * yet been recorded in [alreadyNotified], or null if none was crossed.
     */
    fun crossedMilestone(
        prevPercent: Int,
        nowPercent: Int,
        alreadyNotified: Set<Int>
    ): Int? {
        if (nowPercent <= prevPercent) return null
        return MILESTONES.lastOrNull { m ->
            prevPercent < m && nowPercent >= m && !alreadyNotified.contains(m)
        }
    }

    /**
     * Returns the epoch ms for today's snooze time if it is still at least 1 minute
     * in the future; otherwise null.
     */
    fun computeSnoozeTimeMs(
        nowMs: Long,
        snoozeHour: Int,
        snoozeMinute: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, snoozeHour.coerceIn(0, 23))
            set(Calendar.MINUTE, snoozeMinute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return if (cal.timeInMillis > nowMs + 60_000L) cal.timeInMillis else null
    }
}
