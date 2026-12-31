package com.kalam100.app.data

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import kotlin.math.ceil

data class CurrencyOption(
    val code: String,
    val symbol: String,
    val displayName: String,
    val useIndianGrouping: Boolean = false
)

object CurrencyCatalog {
    val all: List<CurrencyOption> = listOf(
        CurrencyOption("INR", "₹", "Indian Rupee", useIndianGrouping = true),
        CurrencyOption("AED", "د.إ", "UAE Dirham"),
        CurrencyOption("USD", "$", "US Dollar"),
        CurrencyOption("EUR", "€", "Euro"),
        CurrencyOption("GBP", "£", "British Pound"),
        CurrencyOption("SAR", "ر.س", "Saudi Riyal"),
        CurrencyOption("QAR", "QAR", "Qatari Riyal"),
        CurrencyOption("OMR", "OMR", "Omani Rial"),
        CurrencyOption("KWD", "KWD", "Kuwaiti Dinar"),
        CurrencyOption("BHD", "BHD", "Bahraini Dinar"),
        CurrencyOption("SGD", "S$", "Singapore Dollar"),
        CurrencyOption("AUD", "A$", "Australian Dollar"),
        CurrencyOption("CAD", "CA$", "Canadian Dollar"),
        CurrencyOption("MYR", "RM", "Malaysian Ringgit")
    )

    fun findByCode(code: String?): CurrencyOption? =
        all.firstOrNull { it.code.equals(code, ignoreCase = true) }

    fun findBySymbol(symbol: String?): CurrencyOption? =
        all.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) }

    fun pillLabel(code: String, symbol: String): String =
        if (code.isNotBlank() && !symbol.equals(code, ignoreCase = true)) "$symbol $code" else symbol
}

data class GoalBoard(
    val id: String = DEFAULT_GOAL_ID,
    val title: String = DEFAULT_TITLE,
    val startAmount: Int = DEFAULT_START,
    val stepAmount: Int = DEFAULT_STEP,
    val boxCount: Int = DEFAULT_BOX_COUNT,
    val columns: Int = DEFAULT_COLUMNS,
    val targetYear: Int = DEFAULT_TARGET_YEAR,
    val targetDateMs: Long = 0L,
    val archived: Boolean = false,
    val customAmounts: List<Long> = emptyList(),
    val ticked: Map<Int, Long> = emptyMap(),
    val notes: Map<Int, String> = emptyMap(),
    val createdAt: Long = System.currentTimeMillis(),
    val lastSavedAt: Long = 0L,
    val savingDayOfWeek: Int = 0, // 0 = inherit AppSettings.savingDayOfWeek; 1..7 = Calendar.SUNDAY..SATURDAY
    val potLocationTag: String = "", // "", "bank", "cash", "rd", "other"
    val potLocationNote: String = "",
    val lastPotCheckMs: Long = 0L,
    val lastPotCheckNote: String = "",
    val notificationsEnabled: Boolean = true,
    val notifiedMilestones: Set<Int> = emptySet(),
    val lastStreakNudgeWeekIndex: Long = 0L,
    val accentTheme: String = "" // "" = inherit global AppSettings.accentTheme
) {
    fun amountFor(index: Int): Long {
        if (index !in 1..boxCount) return 0L
        if (customAmounts.size == boxCount) {
            return customAmounts[index - 1]
        }
        return startAmount.toLong() + (index - 1).toLong() * stepAmount.toLong()
    }

    fun minAmount(): Long = amountFor(1)

    fun maxAmount(): Long = amountFor(boxCount)

    fun totalGoal(): Long {
        if (customAmounts.size == boxCount) {
            return customAmounts.sum()
        }
        val n = boxCount.toLong()
        return n * (2L * startAmount.toLong() + (n - 1L) * stepAmount.toLong()) / 2L
    }

    fun totalSaved(): Long {
        var sum = 0L
        for (idx in ticked.keys) {
            if (idx in 1..boxCount) {
                sum += amountFor(idx)
            }
        }
        return sum
    }

    fun checkedCount(): Int = ticked.keys.count { it in 1..boxCount }

    fun remaining(): Long = (totalGoal() - totalSaved()).coerceAtLeast(0L)

    fun progressFraction(): Double {
        val goal = totalGoal()
        if (goal <= 0L) return 0.0
        return (totalSaved().toDouble() / goal.toDouble()).coerceIn(0.0, 1.0)
    }

    fun progressPercent(): Double = progressFraction() * 100.0

    fun isTicked(index: Int): Boolean = ticked.containsKey(index)

    fun rowCount(): Int = ceil(boxCount.toDouble() / columns.coerceAtLeast(1).toDouble()).toInt()

    fun isComplete(): Boolean = boxCount > 0 && checkedCount() == boxCount

    fun displayTargetYear(): Int {
        if (targetDateMs > 0L) {
            val cal = Calendar.getInstance()
            cal.timeInMillis = targetDateMs
            return cal.get(Calendar.YEAR)
        }
        return if (targetYear > 0) targetYear else DEFAULT_TARGET_YEAR
    }

    fun withToggle(index: Int, timestampMs: Long = System.currentTimeMillis()): Pair<GoalBoard, Boolean> {
        if (index !in 1..boxCount) return this to false
        val mutable = ticked.toMutableMap()
        val nowTicked = if (mutable.containsKey(index)) {
            mutable.remove(index)
            false
        } else {
            mutable[index] = timestampMs
            true
        }
        return copy(ticked = mutable, lastSavedAt = timestampMs) to nowTicked
    }

    fun withTickMultiple(indices: List<Int>, timestampMs: Long = System.currentTimeMillis()): GoalBoard {
        val mutable = ticked.toMutableMap()
        indices.forEach { idx ->
            if (idx in 1..boxCount) mutable[idx] = timestampMs
        }
        return copy(ticked = mutable, lastSavedAt = timestampMs)
    }

    fun withTicksRestored(entries: List<UndoEntry>): GoalBoard {
        val mutable = ticked.toMutableMap()
        entries.forEach { entry ->
            if (entry.index in 1..boxCount) {
                if (entry.wasTicked) {
                    mutable[entry.index] = entry.previousTimestamp ?: System.currentTimeMillis()
                } else {
                    mutable.remove(entry.index)
                }
            }
        }
        return copy(ticked = mutable, lastSavedAt = System.currentTimeMillis())
    }

    /**
     * Suggests the next savings pair: smallest unticked box + largest unticked box.
     * Works deterministically for fresh boards, out-of-order manual ticks, 1 box left,
     * completed boards, any column count (30/50/70/100), and custom target allocations.
     */
    fun suggestedPair(): PairSuggestion? {
        val unticked = (1..boxCount)
            .filter { !ticked.containsKey(it) }
            .sortedWith(compareBy<Int>({ amountFor(it) }, { it }))
        if (unticked.isEmpty()) return null

        val totalPairs = (boxCount + 1) / 2
        val pairsDone = checkedCount() / 2

        return if (unticked.size == 1) {
            val only = unticked.first()
            val amt = amountFor(only)
            PairSuggestion(
                lowIndex = only,
                highIndex = null,
                lowAmount = amt,
                highAmount = 0L,
                totalAmount = amt,
                pairsDone = pairsDone,
                totalPairs = totalPairs,
                isSingleRemaining = true
            )
        } else {
            val lowIdx = unticked.first()
            val highIdx = unticked.last()
            val lowAmt = amountFor(lowIdx)
            val highAmt = amountFor(highIdx)
            PairSuggestion(
                lowIndex = lowIdx,
                highIndex = highIdx,
                lowAmount = lowAmt,
                highAmount = highAmt,
                totalAmount = lowAmt + highAmt,
                pairsDone = pairsDone,
                totalPairs = totalPairs,
                isSingleRemaining = false
            )
        }
    }

    /**
     * Returns box indices for the next [pairCount] smallest+largest unticked pairs.
     * Used by the gentle catch-up "Tick 2 pairs" action.
     */
    fun suggestedNextPairIndices(pairCount: Int): List<Int> {
        if (pairCount <= 0) return emptyList()
        var current = this
        val out = ArrayList<Int>(pairCount * 2)
        repeat(pairCount) {
            val pair = current.suggestedPair() ?: return out
            out.addAll(pair.indices)
            current = current.withTickMultiple(pair.indices)
        }
        return out
    }

    fun withTickRestored(index: Int, wasTicked: Boolean, previousTimestamp: Long?): GoalBoard =
        withTicksRestored(listOf(UndoEntry(index, wasTicked, previousTimestamp)))

    fun withNote(index: Int, note: String): GoalBoard {
        val clean = note.trim()
        val mutable = notes.toMutableMap()
        if (clean.isEmpty()) {
            mutable.remove(index)
        } else {
            mutable[index] = clean
        }
        return copy(notes = mutable, lastSavedAt = System.currentTimeMillis())
    }

    companion object {
        const val DEFAULT_GOAL_ID = "primary"
        const val DEFAULT_TITLE = "Kudukka"
        const val DEFAULT_START = 10
        const val DEFAULT_STEP = 20
        const val DEFAULT_BOX_COUNT = 100
        const val DEFAULT_COLUMNS = 10
        const val DEFAULT_TARGET_YEAR = 2027

        fun newGoalId(): String = "goal_${UUID.randomUUID().toString().take(8)}"

        fun recommendedColumns(boxCount: Int): Int = AmountAllocator.columnsForCount(boxCount)
    }
}

data class PairSuggestion(
    val lowIndex: Int,
    val highIndex: Int?,
    val lowAmount: Long,
    val highAmount: Long,
    val totalAmount: Long,
    val pairsDone: Int,
    val totalPairs: Int,
    val isSingleRemaining: Boolean
) {
    val indices: List<Int> get() = if (highIndex != null) listOf(lowIndex, highIndex) else listOf(lowIndex)
}

data class AppSettings(
    val currencyCode: String = DEFAULT_CURRENCY_CODE,
    val currencySymbol: String = DEFAULT_CURRENCY_SYMBOL,
    val themeMode: String = THEME_SYSTEM,
    val accentTheme: String = ACCENT_GREEN,
    val language: String = LANG_SYSTEM,
    val confirmUntick: Boolean = false,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val savingDayOfWeek: Int = Calendar.FRIDAY,
    val snoozeHour: Int = 19,
    val snoozeMinute: Int = 0,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7,
    val streakNudgeEnabled: Boolean = true,
    val milestoneNotifEnabled: Boolean = true,
    val welcomeSeen: Boolean = false,
    val appIcon: String = AppIconCatalog.DEFAULT_ID,
    val soundEnabled: Boolean = true,
    val userName: String = "",
    val introSeen: Boolean = false,
    val namePromptSeen: Boolean = false
) {
    fun currencyPillText(): String = CurrencyCatalog.pillLabel(currencyCode, currencySymbol)

    companion object {
        const val DEFAULT_CURRENCY_CODE = "INR"
        const val DEFAULT_CURRENCY_SYMBOL = "₹"

        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"

        const val ACCENT_GREEN = "green"
        const val ACCENT_RED = "red"
        const val ACCENT_PURPLE = "purple"
        const val ACCENT_BURGUNDY = "burgundy"

        val ALL_ACCENTS = listOf(ACCENT_GREEN, ACCENT_RED, ACCENT_PURPLE, ACCENT_BURGUNDY)

        const val LANG_SYSTEM = "system"
        const val LANG_EN = "en"
        const val LANG_ML = "ml"
    }
}

data class AppState(
    val goals: List<GoalBoard> = listOf(GoalBoard()),
    val activeGoalId: String = GoalBoard.DEFAULT_GOAL_ID,
    val settings: AppSettings = AppSettings(),
    val lastSavedAt: Long = 0L
) {
    val activeGoal: GoalBoard
        get() = goals.firstOrNull { it.id == activeGoalId }
            ?: goals.firstOrNull { !it.archived }
            ?: goals.firstOrNull()
            ?: GoalBoard()

    val activeGoals: List<GoalBoard> get() = goals.filter { !it.archived }
    val archivedGoals: List<GoalBoard> get() = goals.filter { it.archived }

    fun withUpdatedGoal(updated: GoalBoard): AppState {
        val next = goals.map { if (it.id == updated.id) updated else it }
        return copy(goals = next)
    }

    fun withAddedGoal(goal: GoalBoard, makeActive: Boolean = true): AppState {
        val next = goals + goal
        return copy(goals = next, activeGoalId = if (makeActive) goal.id else activeGoalId)
    }

    fun withRemovedGoal(goalId: String): AppState {
        if (goals.size <= 1) return this
        val next = goals.filterNot { it.id == goalId }
        val nextActive = if (activeGoalId == goalId) {
            next.firstOrNull { !it.archived }?.id ?: next.first().id
        } else {
            activeGoalId
        }
        return copy(goals = next, activeGoalId = nextActive)
    }
}

data class UndoEntry(
    val index: Int,
    val wasTicked: Boolean,
    val previousTimestamp: Long?
)

data class UndoAction(
    val goalId: String,
    val entries: List<UndoEntry>,
    val isPair: Boolean = false
) {
    constructor(goalId: String, index: Int, wasTicked: Boolean, previousTimestamp: Long?) : this(
        goalId = goalId,
        entries = listOf(UndoEntry(index, wasTicked, previousTimestamp)),
        isPair = false
    )

    val index: Int get() = entries.first().index
}

data class BoardStats(
    val currentStreakDays: Int,
    val bestStreakDays: Int,
    val averagePerWeek: Long,
    val projectedFinishMs: Long?,
    val isComplete: Boolean,
    val daysTaken: Int = 0
)

enum class LogFilter { ALL, WITH_NOTES, LAST_7_DAYS }
enum class LogSort { NEWEST, HIGHEST, BOX_NUMBER }

object MoneyFormatter {
    fun format(amount: Long, symbol: String = "₹", code: String? = null): String {
        val clean = symbol.trim().ifEmpty { "₹" }
        val useIndian = code?.equals("INR", ignoreCase = true) == true || clean == "₹"
        val numberStr = if (useIndian) {
            formatIndian(amount)
        } else {
            DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US)).format(amount)
        }
        val hasRtl = clean.any { it in '\u0600'..'\u06FF' }
        return when {
            hasRtl -> "\u200E$clean\u200E $numberStr"
            clean.length > 1 -> "$clean $numberStr"
            else -> "$clean$numberStr"
        }
    }

    fun formatIndian(amount: Long): String {
        val negative = amount < 0
        val digits = kotlin.math.abs(amount).toString()
        if (digits.length <= 3) return if (negative) "-$digits" else digits
        val lastThree = digits.substring(digits.length - 3)
        val rest = digits.substring(0, digits.length - 3)
        val sb = StringBuilder()
        var count = 0
        for (i in rest.length - 1 downTo 0) {
            sb.append(rest[i])
            count++
            if (count == 2 && i > 0) {
                sb.append(',')
                count = 0
            }
        }
        val out = "${sb.reverse()},$lastThree"
        return if (negative) "-$out" else out
    }
}
