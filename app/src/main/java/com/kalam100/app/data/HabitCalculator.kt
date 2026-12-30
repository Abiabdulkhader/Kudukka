package com.kalam100.app.data

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.ceil
import kotlin.math.max

data class WeeklyStreakInfo(
    val currentWeeks: Int,
    val bestWeeks: Int,
    val tickedThisWeek: Boolean
)

data class CatchUpStatus(
    val completedPairs: Int,
    val expectedPairs: Int,
    val totalPairs: Int,
    val deltaPairs: Int, // <0 behind, 0 on track, >0 ahead
    val weeksElapsed: Int
) {
    val isBehind: Boolean get() = deltaPairs < 0
    val isAhead: Boolean get() = deltaPairs > 0
    val behindCount: Int get() = if (deltaPairs < 0) -deltaPairs else 0
    val aheadCount: Int get() = if (deltaPairs > 0) deltaPairs else 0
}

data class ForecastInfo(
    val remainingPairs: Int,
    val currentPacePairsPerWeek: Double,
    val projectedFinishMs: Long?,
    val planFinishMs: Long,
    val plusOneFinishMs: Long?,
    val minusOneFinishMs: Long?,
    val isComplete: Boolean
)

object HabitCalculator {

    private const val DAY_MS = 86_400_000L
    private const val WEEK_MS = DAY_MS * 7L
    private const val POT_CHECK_INITIAL_DELAY_MS = DAY_MS * 28L

    val ORDERED_SAVING_DAYS: List<Int> = listOf(
        Calendar.MONDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY,
        Calendar.THURSDAY,
        Calendar.FRIDAY,
        Calendar.SATURDAY,
        Calendar.SUNDAY
    )

    const val TAG_BANK = "bank"
    const val TAG_CASH = "cash"
    const val TAG_RD = "rd"
    const val TAG_OTHER = "other"

    fun effectiveSavingDay(goal: GoalBoard, settings: AppSettings): Int {
        if (goal.savingDayOfWeek in Calendar.SUNDAY..Calendar.SATURDAY) return goal.savingDayOfWeek
        if (settings.savingDayOfWeek in Calendar.SUNDAY..Calendar.SATURDAY) return settings.savingDayOfWeek
        return Calendar.FRIDAY
    }

    /**
     * Returns a monotonic Monday-anchored week index for [epochMs] in [timeZone].
     */
    fun weekIndex(epochMs: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = epochMs
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        // Shift so Monday = 0, Tuesday = 1, ..., Sunday = 6
        val dayOffset = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
        cal.add(Calendar.DAY_OF_YEAR, -dayOffset)
        val utcDays = (cal.timeInMillis + timeZone.getOffset(cal.timeInMillis)) / DAY_MS
        return Math.floorDiv(utcDays, 7L)
    }

    /**
     * True if the goal has at least a full pair ticked in the current week
     * (2+ boxes ticked this week, OR the goal is complete, OR the user ticked
     * at least 1 box on a single-remaining odd board).
     */
    fun isPairTickedInWeek(
        goal: GoalBoard,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        if (goal.isComplete()) return true
        val thisWeek = weekIndex(nowMs, timeZone)
        val ticksThisWeek = goal.ticked.filterKeys { it in 1..goal.boxCount }
            .values
            .count { weekIndex(it, timeZone) == thisWeek }
        return ticksThisWeek >= 2
    }

    /**
     * Counts consecutive active weeks (at least 2 boxes ticked, OR saved >= median pair
     * amount, OR final odd box completed). Anchored on the current week or previous
     * week so a user on saving day morning hasn't lost their streak yet.
     */
    fun weeklyStreak(
        goal: GoalBoard,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): WeeklyStreakInfo {
        val valid = goal.ticked.filterKeys { it in 1..goal.boxCount }
        if (valid.isEmpty()) return WeeklyStreakInfo(0, 0, false)

        val minAmt = goal.minAmount()
        val maxAmt = goal.maxAmount()
        val pairThreshold = (minAmt + maxAmt).coerceAtLeast(1L)

        val byWeek = valid.entries.groupBy { weekIndex(it.value, timeZone) }
        val activeWeeks = byWeek.filter { (_, entries) ->
            val sum = entries.sumOf { goal.amountFor(it.key) }
            entries.size >= 2 || sum >= pairThreshold || (goal.isComplete() && entries.isNotEmpty())
        }.keys.sorted()

        if (activeWeeks.isEmpty()) return WeeklyStreakInfo(0, 0, false)

        val thisWeek = weekIndex(nowMs, timeZone)
        val tickedThisWeek = activeWeeks.contains(thisWeek)

        var best = 1
        var run = 1
        for (i in 1 until activeWeeks.size) {
            if (activeWeeks[i] == activeWeeks[i - 1] + 1L) {
                run++
                if (run > best) best = run
            } else {
                run = 1
            }
        }

        val lastWeek = activeWeeks.last()
        var current = 0
        if (lastWeek == thisWeek || lastWeek == thisWeek - 1L) {
            val weekSet = activeWeeks.toHashSet()
            var cursor = lastWeek
            while (weekSet.contains(cursor)) {
                current++
                cursor--
            }
        }

        return WeeklyStreakInfo(current, best, tickedThisWeek)
    }

    /**
     * Computes expected vs completed pairs since the first tick (or goal creation).
     * Archived/paused goals are excluded (delta = 0). Brand-new goals with zero ticks
     * stay calmly "on track" (delta = 0) so the user never sees guilt language.
     */
    fun catchUpStatus(
        goal: GoalBoard,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): CatchUpStatus {
        val totalPairs = (goal.boxCount + 1) / 2
        val checked = goal.checkedCount()
        val completedPairs = if (goal.isComplete()) totalPairs else checked / 2
        if (goal.archived || goal.isComplete() || checked == 0) {
            return CatchUpStatus(
                completedPairs = completedPairs,
                expectedPairs = completedPairs,
                totalPairs = totalPairs,
                deltaPairs = 0,
                weeksElapsed = if (checked == 0) 0 else 1
            )
        }

        val firstTickMs = goal.ticked.filterKeys { it in 1..goal.boxCount }.values.minOrNull()
            ?: goal.createdAt
        val weeksElapsed = max(1L, weekIndex(nowMs, timeZone) - weekIndex(firstTickMs, timeZone) + 1L).toInt()
        val expectedPairs = weeksElapsed.coerceIn(1, totalPairs)
        val delta = completedPairs - expectedPairs

        return CatchUpStatus(
            completedPairs = completedPairs,
            expectedPairs = expectedPairs,
            totalPairs = totalPairs,
            deltaPairs = delta,
            weeksElapsed = weeksElapsed
        )
    }

    /**
     * Finish-date forecast at current pairs/week pace plus "+1 pair/week" and "−1 pair/week" what-ifs.
     * When no boxes are ticked yet, shows the plan finish date (now + totalPairs weeks).
     */
    fun forecast(
        goal: GoalBoard,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): ForecastInfo {
        val totalPairs = (goal.boxCount + 1) / 2
        val checked = goal.checkedCount()
        val completedPairs = if (goal.isComplete()) totalPairs else checked / 2
        val remainingPairs = (totalPairs - completedPairs).coerceAtLeast(0)
        val planFinishMs = nowMs + remainingPairs.toLong() * WEEK_MS

        if (goal.isComplete() || remainingPairs == 0) {
            return ForecastInfo(
                remainingPairs = 0,
                currentPacePairsPerWeek = 0.0,
                projectedFinishMs = null,
                planFinishMs = nowMs,
                plusOneFinishMs = null,
                minusOneFinishMs = null,
                isComplete = true
            )
        }

        if (checked == 0) {
            return ForecastInfo(
                remainingPairs = remainingPairs,
                currentPacePairsPerWeek = 0.0,
                projectedFinishMs = planFinishMs,
                planFinishMs = planFinishMs,
                plusOneFinishMs = nowMs + ceil(remainingPairs / 2.0).toLong() * WEEK_MS,
                minusOneFinishMs = null,
                isComplete = false
            )
        }

        val firstTickMs = goal.ticked.filterKeys { it in 1..goal.boxCount }.values.minOrNull()
            ?: goal.createdAt
        val weeksElapsed = max(1L, weekIndex(nowMs, timeZone) - weekIndex(firstTickMs, timeZone) + 1L)
        val pace = (completedPairs.coerceAtLeast(1)).toDouble() / weeksElapsed.toDouble()
        val projectedWeeks = ceil(remainingPairs.toDouble() / pace).toLong().coerceAtLeast(1L)
        val plusWeeks = ceil(remainingPairs.toDouble() / (pace + 1.0)).toLong().coerceAtLeast(1L)
        val minusPace = pace - 1.0
        val minusFinishMs = if (minusPace >= 0.25) {
            nowMs + ceil(remainingPairs.toDouble() / minusPace).toLong().coerceAtLeast(1L) * WEEK_MS
        } else {
            null
        }

        return ForecastInfo(
            remainingPairs = remainingPairs,
            currentPacePairsPerWeek = pace,
            projectedFinishMs = nowMs + projectedWeeks * WEEK_MS,
            planFinishMs = planFinishMs,
            plusOneFinishMs = nowMs + plusWeeks * WEEK_MS,
            minusOneFinishMs = minusFinishMs,
            isComplete = false
        )
    }

    /**
     * Dismissible monthly pot-check prompt: max once per calendar month per goal,
     * never for archived/empty goals, and waits 28 days after first tick before the very first check.
     */
    fun isPotCheckDue(
        goal: GoalBoard,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        if (goal.archived || goal.checkedCount() == 0) return false
        val nowCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }
        val nowYm = nowCal.get(Calendar.YEAR) * 12 + nowCal.get(Calendar.MONTH)

        if (goal.lastPotCheckMs > 0L) {
            val lastCal = Calendar.getInstance(timeZone).apply { timeInMillis = goal.lastPotCheckMs }
            val lastYm = lastCal.get(Calendar.YEAR) * 12 + lastCal.get(Calendar.MONTH)
            return nowYm > lastYm
        }

        val firstTickMs = goal.ticked.filterKeys { it in 1..goal.boxCount }.values.minOrNull()
            ?: return false
        return (nowMs - firstTickMs) >= POT_CHECK_INITIAL_DELAY_MS
    }

    /**
     * True iff the weekly reminder notification should fire right now:
     * reminder enabled, active non-complete goal, today matches saving day,
     * and the user has not yet ticked a pair this week.
     */
    fun shouldSendWeeklyReminder(
        goal: GoalBoard,
        settings: AppSettings,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        if (!settings.reminderEnabled || goal.archived || goal.isComplete()) return false
        val today = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }.get(Calendar.DAY_OF_WEEK)
        if (today != effectiveSavingDay(goal, settings)) return false
        return !isPairTickedInWeek(goal, nowMs, timeZone)
    }

    enum class MoneyPlaceKind { KUDUKKA, BANK, CUSTOM }

    /**
     * Maps persisted `potLocationTag` / `potLocationNote` (including legacy v2.5.x tags)
     * into the 3-option money-place selector: Kudukka, Bank, or Custom.
     */
    fun moneyPlaceKind(tag: String): MoneyPlaceKind = when (tag.trim().lowercase()) {
        TAG_BANK -> MoneyPlaceKind.BANK
        TAG_RD, TAG_OTHER, "custom" -> MoneyPlaceKind.CUSTOM
        else -> MoneyPlaceKind.KUDUKKA // "", "cash" -> Kudukka clay pot
    }

    fun customMoneyPlaceName(tag: String, note: String): String {
        val cleanNote = note.trim()
        return when (tag.trim().lowercase()) {
            TAG_RD -> if (cleanNote.isNotEmpty() && !cleanNote.equals("rd", ignoreCase = true)) "RD • $cleanNote" else "RD"
            TAG_OTHER, "custom" -> cleanNote
            else -> ""
        }
    }

    fun moneyPlaceDisplayLabel(
        tag: String,
        note: String,
        kudukkaLabel: String,
        bankLabel: String,
        customFallbackLabel: String
    ): String = when (moneyPlaceKind(tag)) {
        MoneyPlaceKind.KUDUKKA -> kudukkaLabel
        MoneyPlaceKind.BANK -> bankLabel
        MoneyPlaceKind.CUSTOM -> customMoneyPlaceName(tag, note).ifBlank { customFallbackLabel }
    }

    fun moneyPlaceInitial(name: String): String {
        val first = name.trim().firstOrNull { it.isLetterOrDigit() } ?: return "C"
        return first.uppercaseChar().toString()
    }
}
