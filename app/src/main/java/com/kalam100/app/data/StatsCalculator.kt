package com.kalam100.app.data

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.ceil
import kotlin.math.max

object StatsCalculator {

    private const val DAY_MS = 86_400_000L
    private const val MAX_PROJECTION_DAYS = 365L * 20L

    fun calculate(
        goal: GoalBoard,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): BoardStats {
        val validTicks = goal.ticked.filterKeys { it in 1..goal.boxCount }
        if (validTicks.isEmpty()) {
            return BoardStats(
                currentStreakDays = 0,
                bestStreakDays = 0,
                averagePerWeek = 0L,
                projectedFinishMs = null,
                isComplete = goal.isComplete()
            )
        }

        val dayKeys = validTicks.values
            .map { dayIndex(it, timeZone) }
            .distinct()
            .sorted()

        val today = dayIndex(nowMs, timeZone)

        // Best consecutive run of calendar days
        var best = 1
        var run = 1
        for (i in 1 until dayKeys.size) {
            if (dayKeys[i] == dayKeys[i - 1] + 1L) {
                run++
                if (run > best) best = run
            } else {
                run = 1
            }
        }

        // Current streak counts backwards from today, or yesterday if nothing ticked yet today
        val lastDay = dayKeys.last()
        var current = 0
        if (lastDay == today || lastDay == today - 1L) {
            val daySet = dayKeys.toHashSet()
            var cursor = lastDay
            while (daySet.contains(cursor)) {
                current++
                cursor--
            }
        }

        val firstTickDay = dayKeys.first()
        val daysTaken = max(1L, lastDay - firstTickDay + 1L).toInt()
        val daysElapsed = max(1L, today - firstTickDay + 1L)
        val weeksElapsed = max(1.0, daysElapsed.toDouble() / 7.0)
        val saved = goal.totalSaved()
        val avgPerWeek = (saved.toDouble() / weeksElapsed).toLong()

        val remaining = goal.remaining()
        val projectedFinishMs = if (remaining <= 0L || saved <= 0L) {
            null
        } else {
            val dailyPace = saved.toDouble() / daysElapsed.toDouble()
            val estDays = ceil(remaining.toDouble() / dailyPace).toLong()
                .coerceIn(1L, MAX_PROJECTION_DAYS)
            nowMs + estDays * DAY_MS
        }

        return BoardStats(
            currentStreakDays = current,
            bestStreakDays = best,
            averagePerWeek = avgPerWeek,
            projectedFinishMs = projectedFinishMs,
            isComplete = goal.isComplete(),
            daysTaken = daysTaken
        )
    }

    private fun dayIndex(epochMs: Long, tz: TimeZone): Long {
        val cal = Calendar.getInstance(tz)
        cal.timeInMillis = epochMs
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val offset = tz.getOffset(cal.timeInMillis)
        return (cal.timeInMillis + offset) / DAY_MS
    }
}
