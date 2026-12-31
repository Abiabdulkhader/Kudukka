package com.kalam100.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.kalam100.app.KalamApp
import com.kalam100.app.data.AppRepository
import com.kalam100.app.data.AppSettings
import com.kalam100.app.data.AppState
import com.kalam100.app.data.BoardStats
import com.kalam100.app.data.GoalBoard
import com.kalam100.app.data.StatsCalculator
import com.kalam100.app.data.UndoAction
import com.kalam100.app.reminders.ReminderScheduler
import com.kalam100.app.widget.SavingsWidgetProvider

class KalamViewModel(application: Application) : AndroidViewModel(application) {

    private val repo: AppRepository = (application as KalamApp).repository
    private val undoStack = ArrayDeque<UndoAction>()

    private val _state = MutableLiveData(repo.load())
    val state: LiveData<AppState> = _state

    private val _spotlightCompleted = MutableLiveData(false)
    val spotlightCompleted: LiveData<Boolean> = _spotlightCompleted

    private val _lastAnimatedIndex = MutableLiveData(-1)
    val lastAnimatedIndex: LiveData<Int> = _lastAnimatedIndex

    val canUndo: Boolean get() = undoStack.isNotEmpty()

    fun current(): AppState = _state.value ?: repo.load()

    fun currentGoal(): GoalBoard = current().activeGoal

    fun currentStats(): BoardStats = StatsCalculator.calculate(currentGoal())

    fun toggleSpotlight() {
        _spotlightCompleted.value = !(_spotlightCompleted.value ?: false)
    }

    fun clearSpotlight() {
        _spotlightCompleted.value = false
    }

    fun toggleBox(index: Int): Pair<Boolean, Int> {
        val app = current()
        val goal = app.activeGoal
        val wasTicked = goal.isTicked(index)
        val prevTs = goal.ticked[index]
        undoStack.addLast(UndoAction(goal.id, index, wasTicked, prevTs))
        if (undoStack.size > 120) undoStack.removeFirst()

        val (updatedGoal, nowTicked) = goal.withToggle(index)
        val (_, savedAt) = persist(app.withUpdatedGoal(updatedGoal), synchronous = false, animateIndex = index)
        _state.value = _state.value?.copy(lastSavedAt = savedAt)
        return nowTicked to updatedGoal.checkedCount()
    }

    fun tickSuggestedPair(): com.kalam100.app.data.PairSuggestion? {
        val app = current()
        val goal = app.activeGoal
        val pair = goal.suggestedPair() ?: return null
        val entries = pair.indices.map { idx ->
            com.kalam100.app.data.UndoEntry(idx, goal.isTicked(idx), goal.ticked[idx])
        }
        undoStack.addLast(UndoAction(goal.id, entries, isPair = !pair.isSingleRemaining))
        if (undoStack.size > 120) undoStack.removeFirst()

        val updatedGoal = goal.withTickMultiple(pair.indices)
        val (_, savedAt) = persist(app.withUpdatedGoal(updatedGoal), synchronous = false, animateIndex = pair.highIndex ?: pair.lowIndex)
        _state.value = _state.value?.copy(lastSavedAt = savedAt)
        com.kalam100.app.reminders.ReminderScheduler.cancelForGoal(getApplication(), updatedGoal.id)
        return pair
    }

    fun tickNextPairs(pairCount: Int): List<Int> {
        val app = current()
        val goal = app.activeGoal
        val indices = goal.suggestedNextPairIndices(pairCount)
        if (indices.isEmpty()) return emptyList()
        val entries = indices.map { idx ->
            com.kalam100.app.data.UndoEntry(idx, goal.isTicked(idx), goal.ticked[idx])
        }
        undoStack.addLast(UndoAction(goal.id, entries, isPair = true))
        if (undoStack.size > 120) undoStack.removeFirst()

        val updatedGoal = goal.withTickMultiple(indices)
        val (_, savedAt) = persist(app.withUpdatedGoal(updatedGoal), synchronous = false, animateIndex = indices.last())
        _state.value = _state.value?.copy(lastSavedAt = savedAt)
        com.kalam100.app.reminders.ReminderScheduler.cancelForGoal(getApplication(), updatedGoal.id)
        return indices
    }

    fun updateSavingDay(dayOfWeek: Int) {
        val app = current()
        val safeDay = dayOfWeek.coerceIn(java.util.Calendar.SUNDAY, java.util.Calendar.SATURDAY)
        val nextSettings = app.settings.copy(savingDayOfWeek = safeDay)
        persist(app.copy(settings = nextSettings), synchronous = false, animateIndex = -1)
    }

    fun updateGoalHabit(goalId: String, savingDayOfWeek: Int, potLocationTag: String, potLocationNote: String) {
        val app = current()
        val target = app.goals.firstOrNull { it.id == goalId } ?: return
        val updated = target.copy(
            savingDayOfWeek = if (savingDayOfWeek in 1..7) savingDayOfWeek else 0,
            potLocationTag = potLocationTag.trim(),
            potLocationNote = potLocationNote.trim()
        )
        persist(app.withUpdatedGoal(updated), synchronous = false, animateIndex = -1)
    }

    fun recordPotCheck(goalId: String, note: String, nowMs: Long = System.currentTimeMillis()) {
        val app = current()
        val target = app.goals.firstOrNull { it.id == goalId } ?: return
        val updated = target.copy(
            lastPotCheckMs = nowMs,
            lastPotCheckNote = note.trim()
        )
        persist(app.withUpdatedGoal(updated), synchronous = false, animateIndex = -1)
    }

    fun updateGoalNotifications(goalId: String, enabled: Boolean) {
        val app = current()
        val target = app.goals.firstOrNull { it.id == goalId } ?: return
        persist(app.withUpdatedGoal(target.copy(notificationsEnabled = enabled)), synchronous = false, animateIndex = -1)
        if (!enabled) {
            com.kalam100.app.reminders.ReminderScheduler.cancelForGoal(getApplication(), goalId)
        }
    }

    fun updateSnoozeTime(hour: Int, minute: Int) {
        val app = current()
        val next = app.settings.copy(snoozeHour = hour.coerceIn(0, 23), snoozeMinute = minute.coerceIn(0, 59))
        persist(app.copy(settings = next), synchronous = false, animateIndex = -1)
    }

    fun updateQuietHours(startHour: Int, endHour: Int) {
        val app = current()
        val next = app.settings.copy(quietStartHour = startHour.coerceIn(0, 23), quietEndHour = endHour.coerceIn(0, 23))
        persist(app.copy(settings = next), synchronous = false, animateIndex = -1)
    }

    fun updateStreakNudge(enabled: Boolean) {
        val app = current()
        persist(app.copy(settings = app.settings.copy(streakNudgeEnabled = enabled)), synchronous = false, animateIndex = -1)
    }

    fun updateMilestoneNotif(enabled: Boolean) {
        val app = current()
        persist(app.copy(settings = app.settings.copy(milestoneNotifEnabled = enabled)), synchronous = false, animateIndex = -1)
    }

    fun markWelcomeSeen() {
        val app = current()
        if (app.settings.welcomeSeen) return
        persist(app.copy(settings = app.settings.copy(welcomeSeen = true)), synchronous = true, animateIndex = -1)
    }

    fun updateAppIcon(iconId: String) {
        val safeId = com.kalam100.app.data.AppIconCatalog.validOrDefault(iconId)
        val app = current()
        persist(app.copy(settings = app.settings.copy(appIcon = safeId)), synchronous = true, animateIndex = -1)
        AppIconSwitcher.apply(getApplication(), safeId)
    }

    fun updateSoundEnabled(enabled: Boolean) {
        val app = current()
        persist(app.copy(settings = app.settings.copy(soundEnabled = enabled)), synchronous = false, animateIndex = -1)
    }

    fun markIntroSeen() {
        val app = current()
        if (app.settings.introSeen) return
        persist(app.copy(settings = app.settings.copy(introSeen = true)), synchronous = true, animateIndex = -1)
    }

    fun saveUserName(name: String, markPromptSeen: Boolean = true) {
        val app = current()
        val next = app.settings.copy(
            userName = name.trim(),
            namePromptSeen = app.settings.namePromptSeen || markPromptSeen
        )
        persist(app.copy(settings = next), synchronous = true, animateIndex = -1)
    }

    fun updateGoalAccentTheme(goalId: String, accentTheme: String) {
        val app = current()
        val target = app.goals.firstOrNull { it.id == goalId } ?: return
        val normalized = accentTheme.lowercase().takeIf { it in AppSettings.ALL_ACCENTS }.orEmpty()
        persist(app.withUpdatedGoal(target.copy(accentTheme = normalized)), synchronous = true, animateIndex = -1)
    }

    fun undo(): UndoAction? {
        if (undoStack.isEmpty()) return null
        val last = undoStack.removeLast()
        val app = current()
        val goal = app.goals.firstOrNull { it.id == last.goalId } ?: return null
        val restored = goal.withTicksRestored(last.entries)
        val nextApp = app.withUpdatedGoal(restored).copy(activeGoalId = restored.id)
        persist(nextApp, synchronous = false, animateIndex = last.index)
        return last
    }

    fun saveExplicitly(): Pair<Boolean, Long> {
        val app = current()
        val (ok, savedAt) = repo.save(app, synchronous = true)
        if (ok) {
            _lastAnimatedIndex.value = -1
            _state.value = app.copy(lastSavedAt = savedAt)
            SavingsWidgetProvider.refreshAll(getApplication())
        }
        return ok to savedAt
    }

    fun saveNoteAndMaybeTick(index: Int, note: String, tickIfPending: Boolean) {
        val app = current()
        val goal = app.activeGoal
        var updated = goal.withNote(index, note)
        if (tickIfPending && !goal.isTicked(index)) {
            undoStack.addLast(UndoAction(goal.id, index, false, null))
            updated = updated.withToggle(index).first
        }
        persist(app.withUpdatedGoal(updated), synchronous = true, animateIndex = index)
    }

    fun updateCurrency(code: String, symbol: String) {
        val app = current()
        val nextSettings = app.settings.copy(currencyCode = code, currencySymbol = symbol)
        persist(app.copy(settings = nextSettings), synchronous = true, animateIndex = -1)
    }

    fun updateTheme(themeMode: String) {
        val app = current()
        val nextSettings = app.settings.copy(themeMode = themeMode)
        persist(app.copy(settings = nextSettings), synchronous = true, animateIndex = -1)
        KalamApp.applyTheme(themeMode)
    }

    fun updateAccentTheme(accent: String) {
        val clean = accent.lowercase().takeIf { it in AppSettings.ALL_ACCENTS } ?: AppSettings.ACCENT_GREEN
        KalamColors.activeAccent = clean
        val app = current()
        val nextSettings = app.settings.copy(accentTheme = clean)
        persist(app.copy(settings = nextSettings), synchronous = true, animateIndex = -1)
    }

    fun updateLanguage(language: String) {
        val app = current()
        val nextSettings = app.settings.copy(language = language)
        persist(app.copy(settings = nextSettings), synchronous = true, animateIndex = -1)
        KalamApp.applyLanguage(language)
    }

    fun updateConfirmUntick(enabled: Boolean) {
        val app = current()
        val nextSettings = app.settings.copy(confirmUntick = enabled)
        persist(app.copy(settings = nextSettings), synchronous = true, animateIndex = -1)
    }

    fun updateReminder(enabled: Boolean, hour: Int, minute: Int) {
        val app = current()
        val nextSettings = app.settings.copy(
            reminderEnabled = enabled,
            reminderHour = hour.coerceIn(0, 23),
            reminderMinute = minute.coerceIn(0, 59)
        )
        persist(app.copy(settings = nextSettings), synchronous = true, animateIndex = -1)
        if (enabled) {
            ReminderScheduler.schedule(getApplication(), nextSettings.reminderHour, nextSettings.reminderMinute)
        } else {
            ReminderScheduler.cancel(getApplication())
        }
    }

    fun switchGoal(goalId: String) {
        val app = current()
        if (app.goals.none { it.id == goalId }) return
        _spotlightCompleted.value = false
        persist(app.copy(activeGoalId = goalId), synchronous = true, animateIndex = -1)
    }

    fun createGoal(
        title: String,
        targetAmount: Long,
        boxCount: Int,
        targetYear: Int,
        customAmounts: List<Long> = com.kalam100.app.data.AmountAllocator.generate(targetAmount, boxCount)
    ): GoalBoard {
        val app = current()
        val count = boxCount.coerceIn(1, 200)
        val alloc = if (customAmounts.size == count) customAmounts else com.kalam100.app.data.AmountAllocator.generate(targetAmount, count)
        val goal = GoalBoard(
            id = GoalBoard.newGoalId(),
            title = title.trim().ifEmpty { GoalBoard.DEFAULT_TITLE },
            startAmount = alloc.firstOrNull()?.toInt()?.coerceAtLeast(1) ?: 10,
            stepAmount = if (alloc.size >= 2) (alloc[1] - alloc[0]).toInt().coerceAtLeast(1) else 20,
            boxCount = count,
            columns = GoalBoard.recommendedColumns(count),
            targetYear = targetYear.coerceIn(2024, 2100),
            customAmounts = alloc,
            createdAt = System.currentTimeMillis()
        )
        _spotlightCompleted.value = false
        persist(app.withAddedGoal(goal, makeActive = true), synchronous = true, animateIndex = -1)
        return goal
    }

    fun editGoal(
        goalId: String,
        title: String,
        targetAmount: Long,
        boxCount: Int,
        targetYear: Int,
        customAmounts: List<Long> = com.kalam100.app.data.AmountAllocator.generate(targetAmount, boxCount)
    ) {
        val app = current()
        val target = app.goals.firstOrNull { it.id == goalId } ?: return
        val clampedCount = boxCount.coerceIn(1, 200)
        val alloc = if (customAmounts.size == clampedCount) customAmounts else com.kalam100.app.data.AmountAllocator.generate(targetAmount, clampedCount)
        val updated = target.copy(
            title = title.trim().ifEmpty { GoalBoard.DEFAULT_TITLE },
            startAmount = alloc.firstOrNull()?.toInt()?.coerceAtLeast(1) ?: target.startAmount,
            stepAmount = if (alloc.size >= 2) (alloc[1] - alloc[0]).toInt().coerceAtLeast(1) else target.stepAmount,
            boxCount = clampedCount,
            columns = GoalBoard.recommendedColumns(clampedCount),
            targetYear = targetYear.coerceIn(2024, 2100),
            customAmounts = alloc,
            ticked = target.ticked.filterKeys { it in 1..clampedCount },
            notes = target.notes.filterKeys { it in 1..clampedCount }
        )
        persist(app.withUpdatedGoal(updated), synchronous = true, animateIndex = -1)
    }

    fun applyTargetAmount(targetAmount: Long, boxCount: Int) {
        val g = currentGoal()
        editGoal(
            goalId = g.id,
            title = g.title,
            targetAmount = targetAmount,
            boxCount = boxCount,
            targetYear = g.displayTargetYear()
        )
    }

    fun setArchived(goalId: String, archived: Boolean) {
        val app = current()
        val target = app.goals.firstOrNull { it.id == goalId } ?: return
        val updated = target.copy(archived = archived)
        var nextApp = app.withUpdatedGoal(updated)
        if (archived && nextApp.activeGoalId == goalId) {
            val replacement = nextApp.activeGoals.firstOrNull()
            if (replacement != null) {
                nextApp = nextApp.copy(activeGoalId = replacement.id)
            }
        } else if (!archived) {
            nextApp = nextApp.copy(activeGoalId = goalId)
        }
        persist(nextApp, synchronous = true, animateIndex = -1)
    }

    fun deleteGoal(goalId: String) {
        val app = current()
        if (app.goals.size <= 1) return
        persist(app.withRemovedGoal(goalId), synchronous = true, animateIndex = -1)
    }

    fun resetActiveGoal() {
        val app = current()
        val cleared = app.activeGoal.copy(ticked = emptyMap(), notes = emptyMap(), lastSavedAt = System.currentTimeMillis())
        undoStack.clear()
        _spotlightCompleted.value = false
        persist(app.withUpdatedGoal(cleared), synchronous = true, animateIndex = -1)
    }

    fun exportJson(): String = repo.exportJson(current())

    fun importJson(raw: String): AppState {
        val imported = repo.importJson(raw)
        undoStack.clear()
        _spotlightCompleted.value = false
        KalamColors.activeAccent = imported.settings.accentTheme
        persist(imported, synchronous = true, animateIndex = -1)
        KalamApp.applyTheme(imported.settings.themeMode)
        KalamApp.applyLanguage(imported.settings.language)
        if (imported.settings.reminderEnabled) {
            ReminderScheduler.schedule(getApplication(), imported.settings.reminderHour, imported.settings.reminderMinute)
        } else {
            ReminderScheduler.cancel(getApplication())
        }
        return imported
    }

    fun flush() {
        repo.save(current(), synchronous = false)
        SavingsWidgetProvider.refreshAll(getApplication())
    }

    private fun persist(nextState: AppState, synchronous: Boolean, animateIndex: Int): Pair<Boolean, Long> {
        val (ok, savedAt) = repo.save(nextState, synchronous)
        _lastAnimatedIndex.value = animateIndex
        _state.value = nextState.copy(lastSavedAt = savedAt)
        SavingsWidgetProvider.refreshAll(getApplication())
        return ok to savedAt
    }
}
