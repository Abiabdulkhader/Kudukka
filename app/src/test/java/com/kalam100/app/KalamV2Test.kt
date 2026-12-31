package com.kalam100.app

import com.kalam100.app.data.AppIconCatalog

import com.kalam100.app.data.AppSettings
import com.kalam100.app.data.AppState
import com.kalam100.app.data.AppStateCodec
import com.kalam100.app.data.CurrencyCatalog
import com.kalam100.app.data.GoalBoard
import com.kalam100.app.data.HabitCalculator
import com.kalam100.app.data.MoneyFormatter
import com.kalam100.app.data.StatsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class KalamV2Test {

    @Test
    fun migratesV1BoardWithoutLosingAnyTickNoteOrSetting() {
        val v1Json = """
            {
              "version": 1,
              "title": "100 കളം",
              "currency": "₹",
              "stepAmount": 20,
              "boxCount": 100,
              "columns": 10,
              "lastSavedAt": 1766500000000,
              "ticked": {
                "1": 1766400000000,
                "25": 1766450000000,
                "100": 1766500000000
              },
              "notes": {
                "25": "Salary bonus\n\"jar\"",
                "100": "Final goal"
              }
            }
        """.trimIndent()

        val state = AppStateCodec.decodeAny(v1Json)
        assertEquals(1, state.goals.size)
        val g = state.activeGoal
        assertEquals(GoalBoard.DEFAULT_GOAL_ID, g.id)
        assertEquals("100 കളം", g.title)
        assertEquals(20, g.startAmount)
        assertEquals(20, g.stepAmount)
        assertEquals(100, g.boxCount)
        assertEquals(101000L, g.totalGoal())
        assertEquals(3, g.checkedCount())
        assertEquals(20L + 500L + 2000L, g.totalSaved())
        assertEquals(1766450000000L, g.ticked[25])
        assertEquals("Salary bonus\n\"jar\"", g.notes[25])
        assertEquals("INR", state.settings.currencyCode)
        assertEquals("₹", state.settings.currencySymbol)
    }

    @Test
    fun migratesV11ExactOneLakhBoardUntouched() {
        val v3Json = """
            {
              "version": 3,
              "preset": "kalam_100_lakh",
              "title": "100 കളം",
              "currencyCode": "AED",
              "currency": "د.إ",
              "startAmount": 10,
              "stepAmount": 20,
              "boxCount": 100,
              "columns": 10,
              "themeMode": "dark",
              "lastSavedAt": 1766700000000,
              "ticked": { "1": 1766600000000, "100": 1766700000000 },
              "notes": { "1": "Day 1" }
            }
        """.trimIndent()

        val state = AppStateCodec.decodeAny(v3Json)
        val g = state.activeGoal
        assertEquals(10, g.startAmount)
        assertEquals(20, g.stepAmount)
        assertEquals(100000L, g.totalGoal())
        assertEquals(10L + 1990L, g.totalSaved())
        assertEquals("AED", state.settings.currencyCode)
        assertEquals("د.إ", state.settings.currencySymbol)
        assertEquals("dark", state.settings.themeMode)
        assertEquals("Day 1", g.notes[1])
    }

    @Test
    fun multiGoalV4RoundTripPreservesEverything() {
        val g1 = GoalBoard(
            id = "primary",
            title = "100 കളം",
            startAmount = 20,
            stepAmount = 20,
            boxCount = 100,
            targetYear = 2027,
            ticked = mapOf(1 to 1000L, 50 to 2000L),
            notes = mapOf(50 to "Halfway!")
        )
        val g2 = GoalBoard(
            id = "goal_trip",
            title = "Dubai Trip",
            startAmount = 10,
            stepAmount = 20,
            boxCount = 100,
            targetYear = 2028,
            archived = true,
            ticked = mapOf(100 to 3000L)
        )
        val original = AppState(
            goals = listOf(g1, g2),
            activeGoalId = "primary",
            settings = AppSettings(
                currencyCode = "SAR",
                currencySymbol = "ر.س",
                themeMode = AppSettings.THEME_LIGHT,
                language = AppSettings.LANG_ML,
                confirmUntick = true,
                reminderEnabled = true,
                reminderHour = 9,
                reminderMinute = 30
            ),
            lastSavedAt = 9999L
        )

        val json = AppStateCodec.encodeAppState(original)
        val decoded = AppStateCodec.decodeAny(json)

        assertEquals(2, decoded.goals.size)
        assertEquals("primary", decoded.activeGoalId)
        assertEquals(1020L, decoded.activeGoal.totalSaved())
        assertEquals("Halfway!", decoded.activeGoal.notes[50])
        assertTrue(decoded.archivedGoals.first().archived)
        assertEquals(100000L, decoded.archivedGoals.first().totalGoal())
        assertEquals("SAR", decoded.settings.currencyCode)
        assertEquals("ر.س", decoded.settings.currencySymbol)
        assertEquals(AppSettings.THEME_LIGHT, decoded.settings.themeMode)
        assertEquals(AppSettings.LANG_ML, decoded.settings.language)
        assertTrue(decoded.settings.confirmUntick)
        assertTrue(decoded.settings.reminderEnabled)
        assertEquals(9, decoded.settings.reminderHour)
        assertEquals(30, decoded.settings.reminderMinute)
    }

    @Test
    fun statsCalculatorComputesStreaksAverageAndProjection() {
        val tz = TimeZone.getTimeZone("UTC")
        val day = 86_400_000L
        val base = 1_760_000_000_000L // fixed UTC reference
        val goal = GoalBoard(
            startAmount = 100,
            stepAmount = 0,
            boxCount = 10,
            ticked = mapOf(
                1 to base,
                2 to base + 1 * day,
                3 to base + 2 * day, // 3-day run
                4 to base + 5 * day,
                5 to base + 6 * day  // 2-day current run ending on day 6
            )
        )
        val stats = StatsCalculator.calculate(goal, nowMs = base + 6 * day, timeZone = tz)
        assertEquals(2, stats.currentStreakDays)
        assertEquals(3, stats.bestStreakDays)
        assertEquals(500L, stats.averagePerWeek)
        assertNotNull(stats.projectedFinishMs)

        // Broken streak (>1 day gap to today)
        val broken = StatsCalculator.calculate(goal, nowMs = base + 10 * day, timeZone = tz)
        assertEquals(0, broken.currentStreakDays)
        assertEquals(3, broken.bestStreakDays)

        // Empty board
        val empty = StatsCalculator.calculate(GoalBoard(), nowMs = base, timeZone = tz)
        assertEquals(0, empty.currentStreakDays)
        assertEquals(0L, empty.averagePerWeek)
        assertNull(empty.projectedFinishMs)
    }

    @Test
    fun currenciesAndFormattingMatchLocales() {
        val required = listOf("INR", "AED", "USD", "EUR", "GBP", "SAR")
        required.forEach { code ->
            assertNotNull("Missing currency $code", CurrencyCatalog.findByCode(code))
        }
        assertEquals("₹1,00,000", MoneyFormatter.format(100000L, "₹", "INR"))
        assertEquals("₹1,01,000", MoneyFormatter.format(101000L, "₹", "INR"))
        assertEquals("₹12,34,567", MoneyFormatter.format(1234567L, "₹", "INR"))
        assertEquals("\u200Eد.إ\u200E 100,000", MoneyFormatter.format(100000L, "د.إ", "AED"))
        assertEquals("$100,000", MoneyFormatter.format(100000L, "$", "USD"))
        assertEquals("€100,000", MoneyFormatter.format(100000L, "€", "EUR"))
        assertEquals("£100,000", MoneyFormatter.format(100000L, "£", "GBP"))
        assertEquals("\u200Eر.س\u200E 100,000", MoneyFormatter.format(100000L, "ر.س", "SAR"))
    }

    @Test
    fun multipleGoalOperationsKeepDataSafe() {
        var state = AppState()
        val extra = GoalBoard(id = "g2", title = "Second", startAmount = 10, stepAmount = 20, boxCount = 100)
        state = state.withAddedGoal(extra, makeActive = true)
        assertEquals(2, state.goals.size)
        assertEquals("g2", state.activeGoal.id)

        state = state.withRemovedGoal("g2")
        assertEquals(1, state.goals.size)
        assertEquals("primary", state.activeGoal.id)

        // Cannot delete the final remaining goal
        state = state.withRemovedGoal("primary")
        assertEquals(1, state.goals.size)
        assertFalse(state.goals.isEmpty())
    }

    @Test
    fun amountAllocatorProducesExactUniqueTotalsAndPersists() {
        val counts = listOf(30, 50, 70, 100)
        val targets = listOf(10000L, 25000L, 50000L, 100000L, 101000L, 12345L)
        for (target in targets) {
            for (count in counts) {
                val values = com.kalam100.app.data.AmountAllocator.generate(target, count)
                assertEquals("Wrong count for target=$target, count=$count", count, values.size)
                assertEquals("Wrong exact sum for target=$target, count=$count", target, values.sum())
                assertEquals("Values must be unique for target=$target, count=$count", count, values.toSet().size)
                for (i in 1 until values.size) {
                    assertTrue("Must be ascending for target=$target, count=$count", values[i] >= values[i - 1])
                }
            }
        }

        // Exact classic & exact 1L sequences match expectations
        val lakh100 = com.kalam100.app.data.AmountAllocator.generate(100000L, 100)
        assertEquals(10L, lakh100.first())
        assertEquals(1990L, lakh100.last())
        val classic100 = com.kalam100.app.data.AmountAllocator.generate(101000L, 100)
        assertEquals(20L, classic100.first())
        assertEquals(2000L, classic100.last())

        // Exact rectangles for 30/50/70/100
        assertEquals(5, com.kalam100.app.data.AmountAllocator.columnsForCount(30))
        assertEquals(5, com.kalam100.app.data.AmountAllocator.columnsForCount(50))
        assertEquals(7, com.kalam100.app.data.AmountAllocator.columnsForCount(70))
        assertEquals(10, com.kalam100.app.data.AmountAllocator.columnsForCount(100))

        // Small-target graceful fallback (sum must still be exact)
        val tiny = com.kalam100.app.data.AmountAllocator.generate(500L, 100)
        assertEquals(100, tiny.size)
        assertEquals(500L, tiny.sum())

        // JSON persistence round-trip preserves customAmounts
        val alloc50 = com.kalam100.app.data.AmountAllocator.generate(50000L, 50)
        val goal = GoalBoard(
            id = "custom_50",
            title = "50 Box Goal",
            boxCount = 50,
            columns = 5,
            customAmounts = alloc50,
            ticked = mapOf(1 to 1000L, 50 to 2000L)
        )
        val decoded = AppStateCodec.decodeAny(AppStateCodec.encodeAppState(AppState(goals = listOf(goal), activeGoalId = "custom_50")))
        assertEquals(alloc50, decoded.activeGoal.customAmounts)
        assertEquals(50000L, decoded.activeGoal.totalGoal())
        assertEquals(alloc50.first() + alloc50.last(), decoded.activeGoal.totalSaved())
    }

    @Test
    fun freshDefaultGoalIsKudukkaAndNamedMultiGoalsRoundTrip() {
        val fresh = AppState()
        assertEquals(1, fresh.goals.size)
        assertEquals("Kudukka", fresh.activeGoal.title)
        assertEquals(100, fresh.activeGoal.boxCount)
        assertEquals(100000L, fresh.activeGoal.totalGoal())
        assertEquals(10L, fresh.activeGoal.minAmount())
        assertEquals(1990L, fresh.activeGoal.maxAmount())

        val bikeAlloc = com.kalam100.app.data.AmountAllocator.generate(50000L, 50)
        val carAlloc = com.kalam100.app.data.AmountAllocator.generate(150000L, 100)
        val travelAlloc = com.kalam100.app.data.AmountAllocator.generate(25000L, 30)

        var state = fresh
            .withAddedGoal(GoalBoard(id = "g_bike", title = "Bike", boxCount = 50, columns = 5, customAmounts = bikeAlloc, ticked = mapOf(1 to 100L)))
            .withAddedGoal(GoalBoard(id = "g_car", title = "Car", boxCount = 100, columns = 10, customAmounts = carAlloc, ticked = mapOf(100 to 200L)))
            .withAddedGoal(GoalBoard(id = "g_travel", title = "Travel", boxCount = 30, columns = 5, customAmounts = travelAlloc))

        val decoded = AppStateCodec.decodeAny(AppStateCodec.encodeAppState(state))
        assertEquals(4, decoded.goals.size)
        assertEquals(listOf("Kudukka", "Bike", "Car", "Travel"), decoded.goals.map { it.title })
        assertEquals(50000L, decoded.goals.first { it.title == "Bike" }.totalGoal())
        assertEquals(150000L, decoded.goals.first { it.title == "Car" }.totalGoal())
        assertEquals(25000L, decoded.goals.first { it.title == "Travel" }.totalGoal())
        assertEquals(50, decoded.goals.first { it.title == "Bike" }.boxCount)
        assertEquals(30, decoded.goals.first { it.title == "Travel" }.boxCount)
    }

    @Test
    fun appearanceThemesRoundTripAndFallback() {
        for (accent in AppSettings.ALL_ACCENTS) {
            val state = AppState(settings = AppSettings(accentTheme = accent))
            val decoded = AppStateCodec.decodeAny(AppStateCodec.encodeAppState(state))
            assertEquals("Accent $accent failed round-trip", accent, decoded.settings.accentTheme)
        }
        // Invalid or missing accentTheme safely falls back to green
        val legacyJson = """{"version":4,"activeGoalId":"primary","settings":{"currencyCode":"INR","currencySymbol":"₹","accentTheme":"neon"},"goals":[{"id":"primary","title":"Kudukka"}]}"""
        val fallback = AppStateCodec.decodeAny(legacyJson)
        assertEquals(AppSettings.ACCENT_GREEN, fallback.settings.accentTheme)
    }

    @Test
    fun pairSelectionCoversFreshPartialOneLeftCompleteAndAllColumnCounts() {
        // 1. Fresh default 100-box board: 10 + 1990 = 2000, 0/50 pairs
        val fresh = GoalBoard()
        val p1 = fresh.suggestedPair()
        assertNotNull(p1)
        assertEquals(1, p1!!.lowIndex)
        assertEquals(100, p1.highIndex)
        assertEquals(10L, p1.lowAmount)
        assertEquals(1990L, p1.highAmount)
        assertEquals(2000L, p1.totalAmount)
        assertEquals(0, p1.pairsDone)
        assertEquals(50, p1.totalPairs)
        assertFalse(p1.isSingleRemaining)

        // 2. After ticking first pair -> 30 + 1970 = 2000, 1/50 pairs
        val afterFirstPair = fresh.withTickMultiple(p1.indices)
        val p2 = afterFirstPair.suggestedPair()!!
        assertEquals(2, p2.lowIndex)
        assertEquals(99, p2.highIndex)
        assertEquals(2000L, p2.totalAmount)
        assertEquals(1, p2.pairsDone)
        assertEquals(50, p2.totalPairs)

        // 3. Out-of-order manual ticks: tick #1 and #99 manually -> suggests #2 (30) + #100 (1990)
        val manual = fresh.withTickMultiple(listOf(1, 99))
        val pm = manual.suggestedPair()!!
        assertEquals(2, pm.lowIndex)
        assertEquals(100, pm.highIndex)
        assertEquals(2020L, pm.totalAmount)
        assertEquals(1, pm.pairsDone)

        // 4. Undo pair restores both boxes atomically
        val entries = p1.indices.map { com.kalam100.app.data.UndoEntry(it, false, null) }
        val undone = afterFirstPair.withTicksRestored(entries)
        assertEquals(0, undone.checkedCount())

        // 5. One box left (odd board with 5 boxes, 4 ticked)
        val odd = GoalBoard(boxCount = 5, columns = 5, startAmount = 100, stepAmount = 100, ticked = mapOf(1 to 1L, 2 to 2L, 4 to 4L, 5 to 5L))
        val lastOne = odd.suggestedPair()!!
        assertTrue(lastOne.isSingleRemaining)
        assertEquals(3, lastOne.lowIndex)
        assertNull(lastOne.highIndex)
        assertEquals(300L, lastOne.totalAmount)
        assertEquals(3, lastOne.totalPairs)
        assertEquals(2, lastOne.pairsDone)

        // 6. Complete board returns null
        val done = odd.withTickMultiple(listOf(3))
        assertNull(done.suggestedPair())

        // 7. Works for 30, 50, 70, and 100 columns with dynamic allocator
        for (count in listOf(30, 50, 70, 100)) {
            val alloc = com.kalam100.app.data.AmountAllocator.generate(100000L, count)
            val board = GoalBoard(boxCount = count, columns = GoalBoard.recommendedColumns(count), customAmounts = alloc)
            val pair = board.suggestedPair()!!
            assertEquals(1, pair.lowIndex)
            assertEquals(count, pair.highIndex)
            assertEquals(count / 2, pair.totalPairs)
            assertEquals(alloc.first() + alloc.last(), pair.totalAmount)
        }
    }

    @Test
    fun completionDetectionAndDaysTakenSummary() {
        val tz = java.util.TimeZone.getTimeZone("UTC")
        val dayMs = 86_400_000L
        val base = 1_767_000_000_000L

        // Fresh 4-box board is not complete
        val fresh = GoalBoard(boxCount = 4, columns = 2, startAmount = 250, stepAmount = 250)
        assertFalse(fresh.isComplete())
        assertEquals(0, StatsCalculator.calculate(fresh, base, tz).daysTaken)

        // Complete via single last box
        val threeTicked = fresh.copy(
            ticked = mapOf(
                1 to base,
                2 to base + dayMs,
                3 to base + 2 * dayMs
            )
        )
        assertFalse(threeTicked.isComplete())
        val doneBySingle = threeTicked.withToggle(4).first
        assertTrue(doneBySingle.isComplete())
        assertEquals(4, doneBySingle.checkedCount())

        // Complete via final Tick both pair (boxes 2 & 3 left)
        val twoTicked = fresh.copy(ticked = mapOf(1 to base, 4 to base + 4 * dayMs))
        val pair = twoTicked.suggestedPair()!!
        assertFalse(pair.isSingleRemaining)
        val doneByPair = twoTicked.withTickMultiple(pair.indices)
        assertTrue(doneByPair.isComplete())
        assertEquals(2500L, doneByPair.totalSaved())

        // daysTaken counts inclusive span from first tick day to last tick day
        val statsSpan = StatsCalculator.calculate(
            doneByPair.copy(ticked = mapOf(1 to base, 2 to base + dayMs, 3 to base + 2 * dayMs, 4 to base + 4 * dayMs)),
            base + 10 * dayMs,
            tz
        )
        assertTrue(statsSpan.isComplete)
        assertEquals(5, statsSpan.daysTaken)
        assertEquals(3, statsSpan.bestStreakDays)
    }

    @Test
    fun habitBundleWeeklyStreakCatchUpForecastPotCheckAndPersistence() {
        val tz = java.util.TimeZone.getTimeZone("UTC")
        val dayMs = 86_400_000L
        val weekMs = 7L * dayMs
        // Friday 2026-12-25 10:00 UTC
        val friday = java.util.Calendar.getInstance(tz).apply {
            set(2026, java.util.Calendar.DECEMBER, 25, 10, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        // 1. Weekly streak: 3 consecutive weeks (2 weeks ago, last week, this week)
        val threeWeeks = GoalBoard(
            boxCount = 10,
            columns = 5,
            startAmount = 100,
            stepAmount = 100,
            ticked = mapOf(
                1 to friday - 2 * weekMs, 10 to friday - 2 * weekMs,
                2 to friday - weekMs, 9 to friday - weekMs,
                3 to friday, 8 to friday
            )
        )
        val ws = com.kalam100.app.data.HabitCalculator.weeklyStreak(threeWeeks, friday, tz)
        assertEquals(3, ws.currentWeeks)
        assertEquals(3, ws.bestWeeks)
        assertTrue(ws.tickedThisWeek)

        // 2. Catch-up: behind when fewer pairs than weeks elapsed; suggestedNextPairIndices(2) returns 4 boxes
        val behind = GoalBoard(
            boxCount = 10,
            columns = 5,
            startAmount = 100,
            stepAmount = 100,
            ticked = mapOf(1 to friday - 3 * weekMs, 10 to friday - 3 * weekMs) // 1 pair done, 4 weeks elapsed
        )
        val cuBehind = com.kalam100.app.data.HabitCalculator.catchUpStatus(behind, friday, tz)
        assertTrue(cuBehind.isBehind)
        assertEquals(3, cuBehind.behindCount)
        assertEquals(listOf(2, 9, 3, 8), behind.suggestedNextPairIndices(2))

        // Ahead when more pairs than weeks elapsed
        val ahead = GoalBoard(
            boxCount = 10,
            columns = 5,
            startAmount = 100,
            stepAmount = 100,
            ticked = mapOf(1 to friday, 10 to friday, 2 to friday, 9 to friday) // 2 pairs in week 1
        )
        val cuAhead = com.kalam100.app.data.HabitCalculator.catchUpStatus(ahead, friday, tz)
        assertTrue(cuAhead.isAhead)
        assertEquals(1, cuAhead.aheadCount)

        // Archived goals excluded from catch-up
        val archivedBehind = behind.copy(archived = true)
        assertEquals(0, com.kalam100.app.data.HabitCalculator.catchUpStatus(archivedBehind, friday, tz).deltaPairs)

        // Odd box count: 5 boxes -> 3 total pairs; fresh = on track (delta 0)
        val oddFresh = GoalBoard(boxCount = 5, columns = 5, startAmount = 100, stepAmount = 100)
        val cuOdd = com.kalam100.app.data.HabitCalculator.catchUpStatus(oddFresh, friday, tz)
        assertEquals(3, cuOdd.totalPairs)
        assertEquals(0, cuOdd.deltaPairs)

        // 3. Forecast dates: fresh board uses plan finish; active board has +1 earlier than projected
        val fFresh = com.kalam100.app.data.HabitCalculator.forecast(oddFresh, friday, tz)
        assertEquals(friday + 3 * weekMs, fFresh.planFinishMs)
        assertTrue(fFresh.plusOneFinishMs!! < fFresh.planFinishMs)

        val fAhead = com.kalam100.app.data.HabitCalculator.forecast(ahead, friday, tz)
        assertTrue(fAhead.plusOneFinishMs!! < fAhead.projectedFinishMs!!)
        assertTrue(fAhead.minusOneFinishMs!! > fAhead.projectedFinishMs!!)

        // 4. Pot-check due logic: max once per month, waits 28 days initially, never when archived
        assertFalse(com.kalam100.app.data.HabitCalculator.isPotCheckDue(oddFresh, friday, tz))
        assertFalse(com.kalam100.app.data.HabitCalculator.isPotCheckDue(ahead, friday, tz))
        val oldGoal = behind.copy(ticked = mapOf(1 to friday - 35 * dayMs, 10 to friday - 35 * dayMs))
        assertTrue(com.kalam100.app.data.HabitCalculator.isPotCheckDue(oldGoal, friday, tz))
        assertFalse(com.kalam100.app.data.HabitCalculator.isPotCheckDue(oldGoal.copy(archived = true), friday, tz))
        assertFalse(com.kalam100.app.data.HabitCalculator.isPotCheckDue(oldGoal.copy(lastPotCheckMs = friday - dayMs), friday, tz))
        assertTrue(com.kalam100.app.data.HabitCalculator.isPotCheckDue(oldGoal.copy(lastPotCheckMs = friday - 35 * dayMs), friday, tz))

        // 5. Weekly reminder gating
        val remSettings = AppSettings(reminderEnabled = true, savingDayOfWeek = java.util.Calendar.FRIDAY)
        assertTrue(com.kalam100.app.data.HabitCalculator.shouldSendWeeklyReminder(behind, remSettings, friday, tz))
        assertFalse(com.kalam100.app.data.HabitCalculator.shouldSendWeeklyReminder(threeWeeks, remSettings, friday, tz))
        assertFalse(com.kalam100.app.data.HabitCalculator.shouldSendWeeklyReminder(behind, remSettings.copy(savingDayOfWeek = java.util.Calendar.MONDAY), friday, tz))

        // 6. Persistence round-trip preserves all v2.5.0 habit fields
        val state = AppState(
            goals = listOf(oldGoal.copy(savingDayOfWeek = java.util.Calendar.SUNDAY, potLocationTag = "rd", potLocationNote = "Post office", lastPotCheckMs = 123456L, lastPotCheckNote = "All good")),
            settings = remSettings
        )
        val decoded = AppStateCodec.decodeAny(AppStateCodec.encodeAppState(state))
        val dg = decoded.activeGoal
        assertEquals(java.util.Calendar.FRIDAY, decoded.settings.savingDayOfWeek)
        assertEquals(java.util.Calendar.SUNDAY, dg.savingDayOfWeek)
        assertEquals("rd", dg.potLocationTag)
        assertEquals("Post office", dg.potLocationNote)
        assertEquals(123456L, dg.lastPotCheckMs)
        assertEquals("All good", dg.lastPotCheckNote)
    }

    @Test
    fun notificationPlannerCoversQuietHoursRemindersStreakNudgeMilestonesAndSnooze() {
        val tz = java.util.TimeZone.getTimeZone("UTC")
        val dayMs = 86_400_000L
        val weekMs = 7L * dayMs

        // Quiet hours: overnight 22->7, same-day 13->15, equal disabled
        assertTrue(com.kalam100.app.data.NotificationPlanner.isInQuietHours(23, 22, 7))
        assertTrue(com.kalam100.app.data.NotificationPlanner.isInQuietHours(6, 22, 7))
        assertFalse(com.kalam100.app.data.NotificationPlanner.isInQuietHours(7, 22, 7))
        assertFalse(com.kalam100.app.data.NotificationPlanner.isInQuietHours(21, 22, 7))
        assertTrue(com.kalam100.app.data.NotificationPlanner.isInQuietHours(14, 13, 15))
        assertFalse(com.kalam100.app.data.NotificationPlanner.isInQuietHours(15, 13, 15))
        assertFalse(com.kalam100.app.data.NotificationPlanner.isInQuietHours(2, 10, 10))

        // Friday 2026-12-25 10:00 UTC and Thursday 2026-12-24 19:00 UTC
        val fridayMorning = java.util.Calendar.getInstance(tz).apply {
            set(2026, java.util.Calendar.DECEMBER, 25, 10, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val thursdayEvening = fridayMorning - 15 * 3_600_000L
        val fridayNight = fridayMorning + 13 * 3_600_000L

        val settingsOff = AppSettings(reminderEnabled = false, savingDayOfWeek = java.util.Calendar.FRIDAY)
        val settingsOn = settingsOff.copy(reminderEnabled = true)

        val twoWeekStreakGoal = GoalBoard(
            boxCount = 10,
            columns = 5,
            startAmount = 100,
            stepAmount = 100,
            ticked = mapOf(
                1 to fridayMorning - 2 * weekMs, 10 to fridayMorning - 2 * weekMs,
                2 to fridayMorning - weekMs, 9 to fridayMorning - weekMs
            )
        )

        // Saving-day reminder gating
        assertFalse(com.kalam100.app.data.NotificationPlanner.shouldSendSavingDayReminder(twoWeekStreakGoal, settingsOff, fridayMorning, tz))
        assertTrue(com.kalam100.app.data.NotificationPlanner.shouldSendSavingDayReminder(twoWeekStreakGoal, settingsOn, fridayMorning, tz))
        assertFalse(com.kalam100.app.data.NotificationPlanner.shouldSendSavingDayReminder(twoWeekStreakGoal, settingsOn, fridayNight, tz)) // quiet hours
        assertFalse(com.kalam100.app.data.NotificationPlanner.shouldSendSavingDayReminder(twoWeekStreakGoal.copy(notificationsEnabled = false), settingsOn, fridayMorning, tz))

        // Streak-at-risk nudge: fires Thursday evening (day before Friday), max once/week
        assertTrue(com.kalam100.app.data.NotificationPlanner.shouldSendStreakNudge(twoWeekStreakGoal, settingsOn, thursdayEvening, tz))
        assertFalse(com.kalam100.app.data.NotificationPlanner.shouldSendStreakNudge(twoWeekStreakGoal, settingsOn, fridayMorning, tz))
        assertFalse(com.kalam100.app.data.NotificationPlanner.shouldSendStreakNudge(twoWeekStreakGoal, settingsOn.copy(streakNudgeEnabled = false), thursdayEvening, tz))
        val alreadyNudged = twoWeekStreakGoal.copy(lastStreakNudgeWeekIndex = com.kalam100.app.data.HabitCalculator.weekIndex(thursdayEvening, tz))
        assertFalse(com.kalam100.app.data.NotificationPlanner.shouldSendStreakNudge(alreadyNudged, settingsOn, thursdayEvening, tz))

        // Milestone dedupe
        assertEquals(25, com.kalam100.app.data.NotificationPlanner.crossedMilestone(20, 26, emptySet()))
        assertNull(com.kalam100.app.data.NotificationPlanner.crossedMilestone(20, 26, setOf(25)))
        assertEquals(100, com.kalam100.app.data.NotificationPlanner.crossedMilestone(90, 100, setOf(25, 50, 75)))
        assertNull(com.kalam100.app.data.NotificationPlanner.crossedMilestone(10, 24, emptySet()))

        // Snooze timing
        val snoozeOk = com.kalam100.app.data.NotificationPlanner.computeSnoozeTimeMs(fridayMorning, 19, 0, tz)
        assertNotNull(snoozeOk)
        assertTrue(snoozeOk!! > fridayMorning)
        assertNull(com.kalam100.app.data.NotificationPlanner.computeSnoozeTimeMs(fridayMorning, 9, 0, tz))

        // JSON persistence round-trip for v2.5.1 notification fields
        val state = AppState(
            goals = listOf(alreadyNudged.copy(notificationsEnabled = false, notifiedMilestones = setOf(25, 50))),
            settings = settingsOn.copy(snoozeHour = 18, snoozeMinute = 30, quietStartHour = 23, quietEndHour = 6, streakNudgeEnabled = false, milestoneNotifEnabled = false)
        )
        val decoded = AppStateCodec.decodeAny(AppStateCodec.encodeAppState(state))
        assertEquals(18, decoded.settings.snoozeHour)
        assertEquals(30, decoded.settings.snoozeMinute)
        assertEquals(23, decoded.settings.quietStartHour)
        assertEquals(6, decoded.settings.quietEndHour)
        assertFalse(decoded.settings.streakNudgeEnabled)
        assertFalse(decoded.settings.milestoneNotifEnabled)
        assertFalse(decoded.activeGoal.notificationsEnabled)
        assertEquals(setOf(25, 50), decoded.activeGoal.notifiedMilestones)
        assertEquals(alreadyNudged.lastStreakNudgeWeekIndex, decoded.activeGoal.lastStreakNudgeWeekIndex)
    }

    @Test
    fun manifestHasNoInternetOrNetworkPermissions() {
        val candidates = listOf(
            java.io.File("src/main/AndroidManifest.xml"),
            java.io.File("app/src/main/AndroidManifest.xml")
        )
        val manifest = candidates.firstOrNull { it.exists() }
        assertNotNull("AndroidManifest.xml must be readable from unit test working directory", manifest)
        val xml = manifest!!.readText()
        assertFalse("Manifest must NEVER declare INTERNET permission", xml.contains("android.permission.INTERNET"))
        assertFalse("Manifest must NEVER declare ACCESS_NETWORK_STATE permission", xml.contains("android.permission.ACCESS_NETWORK_STATE"))
        assertFalse("Manifest must NEVER declare ACCESS_WIFI_STATE permission", xml.contains("android.permission.ACCESS_WIFI_STATE"))
    }

    @Test
    fun welcomeSeenFreshVsUpgradePersistence() {
        // Fresh default install must show welcome page
        assertFalse(AppSettings().welcomeSeen)

        // Upgrading from v2.5.1 JSON (no welcomeSeen key) must NOT force welcome
        val v251Json = """
            {
              "version": 4,
              "activeGoalId": "primary",
              "settings": { "currencyCode": "INR", "currencySymbol": "₹" },
              "goals": [{ "id": "primary", "title": "Kudukka", "boxCount": 100, "columns": 10, "startAmount": 10, "stepAmount": 20, "ticked": {"1": 1000} }]
            }
        """.trimIndent()
        val upgraded = AppStateCodec.decodeAny(v251Json)
        assertTrue("Upgrading existing user must default welcomeSeen=true", upgraded.settings.welcomeSeen)

        // Legacy v1 migration must also skip welcome
        val legacyJson = """{"stepAmount":20,"boxCount":100,"ticked":{"1":1000}}"""
        assertTrue(AppStateCodec.decodeAny(legacyJson).settings.welcomeSeen)

        // Explicit round-trip preserves both false and true
        val freshEncoded = AppStateCodec.encodeAppState(AppState(settings = AppSettings(welcomeSeen = false)))
        assertFalse(AppStateCodec.decodeAny(freshEncoded).settings.welcomeSeen)
        val seenEncoded = AppStateCodec.encodeAppState(AppState(settings = AppSettings(welcomeSeen = true)))
        assertTrue(AppStateCodec.decodeAny(seenEncoded).settings.welcomeSeen)
    }

    @Test
    fun appIconCatalogPersistenceAndManifestAliases() {
        // Catalog must have Default + 12 alternate icons with unique IDs & aliases
        assertEquals(13, AppIconCatalog.all.size)
        assertEquals(13, AppIconCatalog.allIds.size)
        assertEquals(13, AppIconCatalog.all.map { it.aliasRelativeName }.toSet().size)
        assertEquals(AppIconCatalog.DEFAULT_ID, AppIconCatalog.validOrDefault(null))
        assertEquals(AppIconCatalog.DEFAULT_ID, AppIconCatalog.validOrDefault("nonexistent"))
        assertEquals("icon_7", AppIconCatalog.validOrDefault("icon_7"))

        // JSON persistence round-trip + safe fallback for v2.5.2 JSON without appIcon
        val encoded = AppStateCodec.encodeAppState(AppState(settings = AppSettings(appIcon = "icon_5")))
        assertEquals("icon_5", AppStateCodec.decodeAny(encoded).settings.appIcon)
        val oldJson = """{"version":4,"activeGoalId":"primary","settings":{"currencyCode":"INR"},"goals":[{"id":"primary","title":"Kudukka"}]}"""
        assertEquals(AppIconCatalog.DEFAULT_ID, AppStateCodec.decodeAny(oldJson).settings.appIcon)

        // Verify AndroidManifest declares all 13 activity-alias entries with EXACTLY 1 enabled="true"
        val candidates = listOf(
            java.io.File("src/main/AndroidManifest.xml"),
            java.io.File("app/src/main/AndroidManifest.xml")
        )
        val manifest = candidates.firstOrNull { it.exists() }
        assertNotNull(manifest)
        val xml = manifest!!.readText()
        for (opt in AppIconCatalog.all) {
            assertTrue("Missing alias ${opt.aliasRelativeName}", xml.contains("""android:name="${opt.aliasRelativeName}""""))
        }
        val aliasBlocks = Regex("""<activity-alias[\s\S]*?</activity-alias>""").findAll(xml).map { it.value }.toList()
        assertEquals(13, aliasBlocks.size)
        val enabledCount = aliasBlocks.count { it.contains("""android:enabled="true"""") }
        assertEquals("Exactly one launcher activity-alias must be enabled by default", 1, enabledCount)

        // Picker grid has 12 unique icons (no duplicate #9): #1-#8, Default (#9), #10-#12
        assertEquals(12, AppIconCatalog.pickerOptions.size)
        assertEquals(12, AppIconCatalog.pickerOptions.map { it.id }.toSet().size)
        assertFalse(AppIconCatalog.pickerOptions.any { it.id == "icon_9" })
        assertTrue(AppIconCatalog.isSameAsDefault("default"))
        assertTrue(AppIconCatalog.isSameAsDefault("icon_9"))
        assertFalse(AppIconCatalog.isSameAsDefault("icon_5"))

        // Default adaptive launcher icon XMLs must point to icon #9
        val resDir = manifest.parentFile!!.resolve("res/mipmap-anydpi-v26")
        val icLauncher = resDir.resolve("ic_launcher.xml").readText()
        val icLauncherRound = resDir.resolve("ic_launcher_round.xml").readText()
        assertTrue(icLauncher.contains("@color/ic_alt_9_bg"))
        assertTrue(icLauncher.contains("@mipmap/ic_launcher_alt_9_fg"))
        assertTrue(icLauncherRound.contains("@color/ic_alt_9_bg"))
        assertTrue(icLauncherRound.contains("@mipmap/ic_launcher_alt_9_fg"))
    }

    @Test
    fun perPotThemePersistenceAndMigration() {
        // Default GoalBoard has empty accentTheme (inherits global theme)
        val fresh = GoalBoard(id = "g1", title = "Kudukka")
        assertEquals("", fresh.accentTheme)

        // Per-pot overrides persist independently across JSON export/import
        val app = AppState(
            activeGoalId = "g_bike",
            settings = AppSettings(accentTheme = AppSettings.ACCENT_RED),
            goals = listOf(
                GoalBoard(id = "g_home", title = "Kudukka", accentTheme = ""),
                GoalBoard(id = "g_bike", title = "Bike", accentTheme = AppSettings.ACCENT_PURPLE),
                GoalBoard(id = "g_travel", title = "Travel", accentTheme = AppSettings.ACCENT_BURGUNDY)
            )
        )
        val decoded = AppStateCodec.decodeAny(AppStateCodec.encodeAppState(app))
        assertEquals(AppSettings.ACCENT_RED, decoded.settings.accentTheme)
        assertEquals("", decoded.goals.first { it.id == "g_home" }.accentTheme)
        assertEquals(AppSettings.ACCENT_PURPLE, decoded.goals.first { it.id == "g_bike" }.accentTheme)
        assertEquals(AppSettings.ACCENT_BURGUNDY, decoded.goals.first { it.id == "g_travel" }.accentTheme)

        // Upgrading from v2.5.4 JSON (no per-goal accentTheme) inherits global settings.accentTheme
        val v254Json = """{"version":4,"activeGoalId":"primary","settings":{"currencyCode":"INR","accentTheme":"burgundy"},"goals":[{"id":"primary","title":"Kudukka","boxCount":100},{"id":"bike","title":"Bike","boxCount":50}]}"""
        val migrated = AppStateCodec.decodeAny(v254Json)
        assertEquals(AppSettings.ACCENT_BURGUNDY, migrated.settings.accentTheme)
        assertEquals(AppSettings.ACCENT_BURGUNDY, migrated.goals.first { it.id == "primary" }.accentTheme)
        assertEquals(AppSettings.ACCENT_BURGUNDY, migrated.goals.first { it.id == "bike" }.accentTheme)

        // Invalid per-pot theme safely falls back to inheriting global ("")
        val badGoalJson = """{"version":4,"activeGoalId":"primary","settings":{"currencyCode":"INR","accentTheme":"green"},"goals":[{"id":"primary","title":"Kudukka","accentTheme":"neon"}]}"""
        val safeDecoded = AppStateCodec.decodeAny(badGoalJson)
        assertEquals("", safeDecoded.goals.first().accentTheme)
    }

    @Test
    fun moneyPlaceMigrationAndPersistence() {
        // Default / empty / legacy "cash" map to Kudukka
        assertEquals(HabitCalculator.MoneyPlaceKind.KUDUKKA, HabitCalculator.moneyPlaceKind(""))
        assertEquals(HabitCalculator.MoneyPlaceKind.KUDUKKA, HabitCalculator.moneyPlaceKind("cash"))
        assertEquals("Kudukka", HabitCalculator.moneyPlaceDisplayLabel("", "", "Kudukka", "Bank", "Custom"))
        assertEquals("Kudukka", HabitCalculator.moneyPlaceDisplayLabel("cash", "", "Kudukka", "Bank", "Custom"))

        // Bank maps cleanly
        assertEquals(HabitCalculator.MoneyPlaceKind.BANK, HabitCalculator.moneyPlaceKind("bank"))
        assertEquals("Bank", HabitCalculator.moneyPlaceDisplayLabel("bank", "", "Kudukka", "Bank", "Custom"))

        // Legacy "rd" migrates to Custom showing "RD" (plus optional note)
        assertEquals(HabitCalculator.MoneyPlaceKind.CUSTOM, HabitCalculator.moneyPlaceKind("rd"))
        assertEquals("RD", HabitCalculator.moneyPlaceDisplayLabel("rd", "", "Kudukka", "Bank", "Custom"))
        assertEquals("RD • Post office", HabitCalculator.moneyPlaceDisplayLabel("rd", "Post office", "Kudukka", "Bank", "Custom"))

        // Custom name via "other" / "custom"
        assertEquals(HabitCalculator.MoneyPlaceKind.CUSTOM, HabitCalculator.moneyPlaceKind("other"))
        assertEquals("Wallet", HabitCalculator.moneyPlaceDisplayLabel("other", "Wallet", "Kudukka", "Bank", "Custom"))
        assertEquals("W", HabitCalculator.moneyPlaceInitial("Wallet"))
        assertEquals("R", HabitCalculator.moneyPlaceInitial("rd"))

        // Per-pot independence & JSON backup round-trip
        val state = AppState(
            goals = listOf(
                GoalBoard(id = "g1", title = "Home", potLocationTag = "cash", potLocationNote = ""),
                GoalBoard(id = "g2", title = "Bike", potLocationTag = "bank", potLocationNote = ""),
                GoalBoard(id = "g3", title = "Travel", potLocationTag = "other", potLocationNote = "Wallet")
            )
        )
        val decoded = AppStateCodec.decodeAny(AppStateCodec.encodeAppState(state))
        assertEquals("cash", decoded.goals.first { it.id == "g1" }.potLocationTag)
        assertEquals("bank", decoded.goals.first { it.id == "g2" }.potLocationTag)
        assertEquals("other", decoded.goals.first { it.id == "g3" }.potLocationTag)
        assertEquals("Wallet", decoded.goals.first { it.id == "g3" }.potLocationNote)
    }

    @Test
    fun soundEnabledPersistenceAndDefaultOn() {
        // Default is ON
        assertTrue(AppSettings().soundEnabled)

        // OFF persists cleanly across JSON round-trip
        val offState = AppState(settings = AppSettings(soundEnabled = false))
        val decodedOff = AppStateCodec.decodeAny(AppStateCodec.encodeAppState(offState))
        assertFalse(decodedOff.settings.soundEnabled)

        // ON persists cleanly
        val onState = AppState(settings = AppSettings(soundEnabled = true))
        val decodedOn = AppStateCodec.decodeAny(AppStateCodec.encodeAppState(onState))
        assertTrue(decodedOn.settings.soundEnabled)

        // Upgrading from v2.6.2 JSON (no soundEnabled key) defaults to ON
        val v262Json = """{"version":4,"activeGoalId":"primary","settings":{"currencyCode":"INR","accentTheme":"red"},"goals":[{"id":"primary","title":"Bike"}]}"""
        assertTrue(AppStateCodec.decodeAny(v262Json).settings.soundEnabled)
    }

    @Test
    fun greetingHelperAndIntroNameMigration() {
        assertEquals(com.kalam100.app.data.GreetingHelper.Period.MORNING, com.kalam100.app.data.GreetingHelper.periodForHour(5))
        assertEquals(com.kalam100.app.data.GreetingHelper.Period.MORNING, com.kalam100.app.data.GreetingHelper.periodForHour(11))
        assertEquals(com.kalam100.app.data.GreetingHelper.Period.AFTERNOON, com.kalam100.app.data.GreetingHelper.periodForHour(12))
        assertEquals(com.kalam100.app.data.GreetingHelper.Period.AFTERNOON, com.kalam100.app.data.GreetingHelper.periodForHour(16))
        assertEquals(com.kalam100.app.data.GreetingHelper.Period.EVENING, com.kalam100.app.data.GreetingHelper.periodForHour(17))
        assertEquals(com.kalam100.app.data.GreetingHelper.Period.EVENING, com.kalam100.app.data.GreetingHelper.periodForHour(20))
        assertEquals(com.kalam100.app.data.GreetingHelper.Period.NIGHT, com.kalam100.app.data.GreetingHelper.periodForHour(21))
        assertEquals(com.kalam100.app.data.GreetingHelper.Period.NIGHT, com.kalam100.app.data.GreetingHelper.periodForHour(0))
        assertEquals(com.kalam100.app.data.GreetingHelper.Period.NIGHT, com.kalam100.app.data.GreetingHelper.periodForHour(4))

        assertEquals("Good morning, Abi!", com.kalam100.app.data.GreetingHelper.formatGreeting("Good morning", "Abi"))
        assertEquals("Good morning!", com.kalam100.app.data.GreetingHelper.formatGreeting("Good morning", ""))
        assertEquals("Good morning!", com.kalam100.app.data.GreetingHelper.formatGreeting("Good morning", "   "))

        // Fresh install defaults: introSeen=false, namePromptSeen=false, userName=""
        val fresh = AppSettings()
        assertFalse(fresh.introSeen)
        assertFalse(fresh.namePromptSeen)
        assertEquals("", fresh.userName)

        // Round-trip persistence
        val saved = AppState(settings = AppSettings(userName = "Abi", introSeen = true, namePromptSeen = true))
        val decoded = AppStateCodec.decodeAny(AppStateCodec.encodeAppState(saved))
        assertEquals("Abi", decoded.settings.userName)
        assertTrue(decoded.settings.introSeen)
        assertTrue(decoded.settings.namePromptSeen)

        // Existing users upgrading from v2.6.3 JSON (no introSeen/namePromptSeen) open straight to Home
        val v263Json = """{"version":4,"activeGoalId":"primary","settings":{"currencyCode":"INR","soundEnabled":true},"goals":[{"id":"primary","title":"Bike"}]}"""
        val migrated = AppStateCodec.decodeAny(v263Json)
        assertTrue(migrated.settings.introSeen)
        assertTrue(migrated.settings.namePromptSeen)
        assertEquals("", migrated.settings.userName)
    }
}

