package com.kalam100.app.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.kalam100.app.R
import com.kalam100.app.data.AppRepository
import com.kalam100.app.data.AppSettings
import com.kalam100.app.data.GoalBoard
import com.kalam100.app.data.HabitCalculator
import com.kalam100.app.data.MoneyFormatter
import com.kalam100.app.data.NotificationPlanner
import com.kalam100.app.data.UndoEntry
import com.kalam100.app.ui.MainActivity
import com.kalam100.app.widget.SavingsWidgetProvider

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: ACTION_CHECK_REMINDERS
        val repo = AppRepository(context)
        val state = repo.load()

        when (action) {
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED -> {
                if (state.settings.reminderEnabled) {
                    ReminderScheduler.schedule(context, state.settings.reminderHour, state.settings.reminderMinute)
                }
                return
            }

            ACTION_DISMISS -> {
                val notifId = intent?.getIntExtra(EXTRA_NOTIF_ID, -1) ?: -1
                if (notifId > 0) NotificationManagerCompat.from(context).cancel(notifId)
                return
            }

            ACTION_SNOOZE -> {
                val goalId = intent?.getStringExtra(EXTRA_GOAL_ID) ?: state.activeGoalId
                val notifId = intent?.getIntExtra(EXTRA_NOTIF_ID, ReminderScheduler.notificationIdForGoal(goalId, 0)) ?: -1
                if (notifId > 0) NotificationManagerCompat.from(context).cancel(notifId)
                ReminderScheduler.scheduleSnooze(
                    context,
                    goalId,
                    state.settings.snoozeHour,
                    state.settings.snoozeMinute
                )
                return
            }

            ACTION_TICK_PAIR -> {
                val goalId = intent?.getStringExtra(EXTRA_GOAL_ID) ?: state.activeGoalId
                val goal = state.goals.firstOrNull { it.id == goalId } ?: state.activeGoal
                val notifId = intent?.getIntExtra(EXTRA_NOTIF_ID, ReminderScheduler.notificationIdForGoal(goal.id, 0))
                    ?: ReminderScheduler.notificationIdForGoal(goal.id, 0)
                val catchUp = HabitCalculator.catchUpStatus(goal)
                val remPairs = catchUp.totalPairs - catchUp.completedPairs
                val indices = if (catchUp.isBehind && remPairs >= 2) {
                    goal.suggestedNextPairIndices(2)
                } else {
                    goal.suggestedPair()?.indices.orEmpty()
                }
                if (indices.isEmpty()) {
                    NotificationManagerCompat.from(context).cancel(notifId)
                    return
                }
                val prevPct = goal.progressPercent().toInt()
                val addedSum = indices.sumOf { goal.amountFor(it) }
                val updated = goal.withTickMultiple(indices)
                val nowPct = updated.progressPercent().toInt()
                val milestone = NotificationPlanner.crossedMilestone(prevPct, nowPct, updated.notifiedMilestones)
                val finalGoal = if (milestone != null) {
                    updated.copy(notifiedMilestones = updated.notifiedMilestones + milestone)
                } else updated

                repo.save(state.withUpdatedGoal(finalGoal), synchronous = true)
                SavingsWidgetProvider.refreshAll(context, justTicked = true)

                if (canNotify(context)) {
                    showConfirmationNotification(context, finalGoal, state.settings, addedSum, indices.toIntArray(), notifId)
                    if (milestone != null && state.settings.reminderEnabled && state.settings.milestoneNotifEnabled && finalGoal.notificationsEnabled) {
                        showMilestoneNotification(context, finalGoal, state.settings, milestone)
                    }
                }
                return
            }

            ACTION_UNDO_TICK -> {
                val goalId = intent?.getStringExtra(EXTRA_GOAL_ID) ?: state.activeGoalId
                val indices = intent?.getIntArrayExtra(EXTRA_UNDO_INDICES) ?: return
                val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, ReminderScheduler.notificationIdForGoal(goalId, 0))
                val goal = state.goals.firstOrNull { it.id == goalId } ?: return
                val restored = goal.withTicksRestored(indices.map { UndoEntry(it, false, null) })
                repo.save(state.withUpdatedGoal(restored), synchronous = true)
                SavingsWidgetProvider.refreshAll(context)
                NotificationManagerCompat.from(context).cancel(notifId)
                return
            }
        }

        // Default: ACTION_CHECK_REMINDERS (daily alarm or snoozed reminder)
        if (!state.settings.reminderEnabled || !canNotify(context)) return
        ReminderScheduler.ensureChannel(context)
        val isSnooze = intent?.getBooleanExtra(EXTRA_IS_SNOOZE, false) ?: false
        val targetGoalId = intent?.getStringExtra(EXTRA_GOAL_ID)
        val goalsToCheck = if (targetGoalId != null) {
            state.goals.filter { it.id == targetGoalId }
        } else {
            state.goals
        }
        val nowMs = System.currentTimeMillis()
        var changed = false
        var updatedState = state

        for (goal in goalsToCheck) {
            if (isSnooze || NotificationPlanner.shouldSendSavingDayReminder(goal, state.settings, nowMs)) {
                if (!goal.archived && !goal.isComplete() && goal.notificationsEnabled && !HabitCalculator.isPairTickedInWeek(goal, nowMs)) {
                    showSavingDayNotification(context, goal, state.settings)
                }
            } else if (NotificationPlanner.shouldSendStreakNudge(goal, state.settings, nowMs)) {
                showStreakNudgeNotification(context, goal, state.settings)
                val marked = goal.copy(lastStreakNudgeWeekIndex = HabitCalculator.weekIndex(nowMs))
                updatedState = updatedState.withUpdatedGoal(marked)
                changed = true
            }
        }
        if (changed) {
            repo.save(updatedState, synchronous = true)
        }
    }

    companion object {
        const val ACTION_CHECK_REMINDERS = "com.kalam100.app.reminders.ACTION_CHECK_REMINDERS"
        const val ACTION_TICK_PAIR = "com.kalam100.app.reminders.ACTION_TICK_PAIR"
        const val ACTION_UNDO_TICK = "com.kalam100.app.reminders.ACTION_UNDO_TICK"
        const val ACTION_SNOOZE = "com.kalam100.app.reminders.ACTION_SNOOZE"
        const val ACTION_DISMISS = "com.kalam100.app.reminders.ACTION_DISMISS"

        const val EXTRA_GOAL_ID = "goal_id"
        const val EXTRA_NOTIF_ID = "notif_id"
        const val EXTRA_UNDO_INDICES = "undo_indices"
        const val EXTRA_IS_SNOOZE = "is_snooze"

        fun canNotify(context: Context): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else true

        private fun openGoalPendingIntent(
            context: Context,
            goalId: String,
            reqCode: Int,
            openCelebration: Boolean = false,
            shareAchievement: Boolean = false
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_OPEN_ACTIVE_GOAL, true)
                putExtra(EXTRA_GOAL_ID, goalId)
                if (openCelebration) putExtra(MainActivity.EXTRA_OPEN_CELEBRATION, true)
                if (shareAchievement) putExtra(MainActivity.EXTRA_SHARE_ACHIEVEMENT, true)
            }
            return PendingIntent.getActivity(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun showSavingDayNotification(context: Context, goal: GoalBoard, settings: AppSettings) {
            val pair = goal.suggestedPair() ?: return
            val catchUp = HabitCalculator.catchUpStatus(goal)
            val notifId = ReminderScheduler.notificationIdForGoal(goal.id, 0)
            val savedStr = MoneyFormatter.format(goal.totalSaved(), settings.currencySymbol, settings.currencyCode)
            val totalStr = MoneyFormatter.format(goal.totalGoal(), settings.currencySymbol, settings.currencyCode)
            val lowStr = MoneyFormatter.format(pair.lowAmount, settings.currencySymbol, settings.currencyCode)
            val highStr = MoneyFormatter.format(pair.highAmount, settings.currencySymbol, settings.currencyCode)
            val totPairStr = MoneyFormatter.format(pair.totalAmount, settings.currencySymbol, settings.currencyCode)

            val pairText = if (pair.isSingleRemaining) lowStr else "$lowStr + $highStr = $totPairStr"
            val title = if (catchUp.isBehind) {
                context.getString(R.string.notif_catchup_title, goal.title, catchUp.behindCount)
            } else {
                context.getString(R.string.reminder_title, goal.title)
            }
            val body = "$pairText • $savedStr / $totalStr"
            val tickLabel = if (catchUp.isBehind && (catchUp.totalPairs - catchUp.completedPairs) >= 2) {
                context.getString(R.string.catchup_tick_two)
            } else if (pair.isSingleRemaining) {
                context.getString(R.string.pair_tick_last)
            } else {
                context.getString(R.string.pair_tick_both)
            }

            val tickPi = PendingIntent.getBroadcast(
                context,
                notifId + 1,
                Intent(context, ReminderReceiver::class.java).apply {
                    action = ACTION_TICK_PAIR
                    putExtra(EXTRA_GOAL_ID, goal.id)
                    putExtra(EXTRA_NOTIF_ID, notifId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val snoozePi = PendingIntent.getBroadcast(
                context,
                notifId + 2,
                Intent(context, ReminderReceiver::class.java).apply {
                    action = ACTION_SNOOZE
                    putExtra(EXTRA_GOAL_ID, goal.id)
                    putExtra(EXTRA_NOTIF_ID, notifId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val openPi = openGoalPendingIntent(context, goal.id, notifId + 3)

            val notifColor = com.kalam100.app.ui.KalamColors.colorsFor(
                context,
                com.kalam100.app.ui.KalamColors.effectiveAccent(goal, settings)
            ).accent
            val n = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_save)
                .setColor(notifColor)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(openPi)
                .addAction(0, tickLabel, tickPi)
                .addAction(0, context.getString(R.string.notif_action_snooze), snoozePi)
                .addAction(0, context.getString(R.string.notif_action_open), openPi)
                .build()

            runCatching { NotificationManagerCompat.from(context).notify(notifId, n) }
        }

        private fun showStreakNudgeNotification(context: Context, goal: GoalBoard, settings: AppSettings) {
            val streak = HabitCalculator.weeklyStreak(goal).currentWeeks
            val notifId = ReminderScheduler.notificationIdForGoal(goal.id, 1)
            val tickPi = PendingIntent.getBroadcast(
                context,
                notifId + 1,
                Intent(context, ReminderReceiver::class.java).apply {
                    action = ACTION_TICK_PAIR
                    putExtra(EXTRA_GOAL_ID, goal.id)
                    putExtra(EXTRA_NOTIF_ID, notifId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val dismissPi = PendingIntent.getBroadcast(
                context,
                notifId + 2,
                Intent(context, ReminderReceiver::class.java).apply {
                    action = ACTION_DISMISS
                    putExtra(EXTRA_NOTIF_ID, notifId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val openPi = openGoalPendingIntent(context, goal.id, notifId + 3)
            val notifColor = com.kalam100.app.ui.KalamColors.colorsFor(
                context,
                com.kalam100.app.ui.KalamColors.effectiveAccent(goal, settings)
            ).accent

            val n = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_save)
                .setColor(notifColor)
                .setContentTitle(goal.title)
                .setContentText(context.getString(R.string.notif_streak_nudge_body, streak))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(openPi)
                .addAction(0, context.getString(R.string.pair_tick_both), tickPi)
                .addAction(0, context.getString(R.string.notif_action_dismiss), dismissPi)
                .build()

            runCatching { NotificationManagerCompat.from(context).notify(notifId, n) }
        }

        private fun showConfirmationNotification(
            context: Context,
            goal: GoalBoard,
            settings: AppSettings,
            addedAmount: Long,
            undoIndices: IntArray,
            notifId: Int
        ) {
            val addedStr = MoneyFormatter.format(addedAmount, settings.currencySymbol, settings.currencyCode)
            val weekStreak = HabitCalculator.weeklyStreak(goal).currentWeeks
            val undoPi = PendingIntent.getBroadcast(
                context,
                notifId + 10,
                Intent(context, ReminderReceiver::class.java).apply {
                    action = ACTION_UNDO_TICK
                    putExtra(EXTRA_GOAL_ID, goal.id)
                    putExtra(EXTRA_NOTIF_ID, notifId)
                    putExtra(EXTRA_UNDO_INDICES, undoIndices)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val openPi = openGoalPendingIntent(context, goal.id, notifId + 11)
            val notifColor = com.kalam100.app.ui.KalamColors.colorsFor(
                context,
                com.kalam100.app.ui.KalamColors.effectiveAccent(goal, settings)
            ).accent

            val n = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_save)
                .setColor(notifColor)
                .setContentTitle(context.getString(R.string.notif_saved_confirm, addedStr, weekStreak))
                .setContentText(goal.title)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setAutoCancel(true)
                .setContentIntent(openPi)
                .addAction(0, context.getString(R.string.action_undo), undoPi)
                .build()

            runCatching { NotificationManagerCompat.from(context).notify(notifId, n) }
        }

        fun showMilestoneNotification(
            context: Context,
            goal: GoalBoard,
            settings: AppSettings,
            milestonePct: Int
        ) {
            if (!settings.reminderEnabled || !settings.milestoneNotifEnabled || !goal.notificationsEnabled) return
            if (!canNotify(context)) return
            ReminderScheduler.ensureChannel(context)
            val notifId = ReminderScheduler.notificationIdForGoal(goal.id, 2)
            val savedStr = MoneyFormatter.format(goal.totalSaved(), settings.currencySymbol, settings.currencyCode)
            val title = if (milestonePct >= 100) {
                context.getString(R.string.complete_title)
            } else {
                context.getString(R.string.notif_milestone_title, goal.title, milestonePct)
            }
            val body = context.getString(R.string.notif_milestone_body, savedStr, goal.checkedCount(), goal.boxCount)
            val openPi = openGoalPendingIntent(context, goal.id, notifId + 1, openCelebration = milestonePct >= 100)
            val sharePi = openGoalPendingIntent(context, goal.id, notifId + 2, shareAchievement = true)
            val notifColor = com.kalam100.app.ui.KalamColors.colorsFor(
                context,
                com.kalam100.app.ui.KalamColors.effectiveAccent(goal, settings)
            ).accent

            val n = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_save)
                .setColor(notifColor)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(openPi)
                .addAction(0, context.getString(R.string.notif_action_open), openPi)
                .addAction(0, context.getString(R.string.action_share), sharePi)
                .build()

            runCatching { NotificationManagerCompat.from(context).notify(notifId, n) }
        }
    }
}
