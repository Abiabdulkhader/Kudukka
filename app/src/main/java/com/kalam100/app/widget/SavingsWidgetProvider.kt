package com.kalam100.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.kalam100.app.R
import com.kalam100.app.data.AppRepository
import com.kalam100.app.data.HabitCalculator
import com.kalam100.app.data.MoneyFormatter
import com.kalam100.app.ui.KalamColors
import com.kalam100.app.ui.MainActivity
import java.util.Calendar
import java.util.Locale

class SavingsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateOne(context, appWidgetManager, appWidgetId, justTicked = false)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TICK_PAIR) {
            val repo = AppRepository(context)
            val state = repo.load()
            val goal = state.activeGoal
            val pair = goal.suggestedPair() ?: return
            val prevPct = goal.progressPercent().toInt()
            val updated = goal.withTickMultiple(pair.indices)
            val nowPct = updated.progressPercent().toInt()
            val milestone = com.kalam100.app.data.NotificationPlanner.crossedMilestone(
                prevPct,
                nowPct,
                updated.notifiedMilestones
            )
            val finalGoal = if (milestone != null) {
                updated.copy(notifiedMilestones = updated.notifiedMilestones + milestone)
            } else updated
            repo.save(state.withUpdatedGoal(finalGoal), synchronous = true)
            com.kalam100.app.reminders.ReminderScheduler.cancelForGoal(context, finalGoal.id)
            if (milestone != null) {
                com.kalam100.app.reminders.ReminderReceiver.showMilestoneNotification(
                    context,
                    finalGoal,
                    state.settings,
                    milestone
                )
            }
            refreshAll(context, justTicked = true)
        }
    }

    companion object {
        const val ACTION_TICK_PAIR = "com.kalam100.app.widget.ACTION_TICK_PAIR"

        fun refreshAll(context: Context, justTicked: Boolean = false) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, SavingsWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                for (id in ids) {
                    updateOne(context, manager, id, justTicked)
                }
            }
        }

        private fun localizedDayName(context: Context, dayOfWeek: Int): String = when (dayOfWeek) {
            Calendar.MONDAY -> context.getString(R.string.day_mon)
            Calendar.TUESDAY -> context.getString(R.string.day_tue)
            Calendar.WEDNESDAY -> context.getString(R.string.day_wed)
            Calendar.THURSDAY -> context.getString(R.string.day_thu)
            Calendar.FRIDAY -> context.getString(R.string.day_fri)
            Calendar.SATURDAY -> context.getString(R.string.day_sat)
            else -> context.getString(R.string.day_sun)
        }

        private fun updateOne(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            justTicked: Boolean
        ) {
            val state = AppRepository(context).load()
            val goal = state.activeGoal
            KalamColors.activeAccent = KalamColors.effectiveAccent(goal, state.settings)
            val accent = KalamColors.positive(context)
            val tickGreen = KalamColors.tickFill(context)
            val onTick = KalamColors.onTick(context)
            val surface = KalamColors.surfaceContainer(context)
            val onSurface = KalamColors.onSurface(context)
            val onSurfaceVar = KalamColors.onSurfaceVariant(context)
            val savedStr = MoneyFormatter.format(
                goal.totalSaved(),
                state.settings.currencySymbol,
                state.settings.currencyCode
            )
            val totalStr = MoneyFormatter.format(
                goal.totalGoal(),
                state.settings.currencySymbol,
                state.settings.currencyCode
            )
            val pctStr = String.format(Locale.US, "%.0f%%", goal.progressPercent())
            val dayName = localizedDayName(context, HabitCalculator.effectiveSavingDay(goal, state.settings))

            val views = RemoteViews(context.packageName, R.layout.widget_savings).apply {
                setTextViewText(R.id.widgetTitle, goal.title)
                setTextColor(R.id.widgetTitle, onSurfaceVar)
                setTextViewText(R.id.widgetSaved, "$savedStr / $totalStr")
                setTextColor(R.id.widgetSaved, onSurface)
                setTextViewText(
                    R.id.widgetBoxes,
                    context.getString(R.string.widget_boxes_day_format, goal.checkedCount(), goal.boxCount, dayName)
                )
                setTextColor(R.id.widgetBoxes, onSurfaceVar)
                val pair = goal.suggestedPair()
                val pairLabel = when {
                    pair == null -> context.getString(R.string.widget_complete)
                    justTicked -> context.getString(R.string.widget_pair_ticked)
                    pair.isSingleRemaining -> context.getString(
                        R.string.widget_pair_format,
                        MoneyFormatter.format(pair.lowAmount, state.settings.currencySymbol, state.settings.currencyCode)
                    )
                    else -> context.getString(
                        R.string.widget_pair_format,
                        "${MoneyFormatter.format(pair.lowAmount, state.settings.currencySymbol, state.settings.currencyCode)} + ${MoneyFormatter.format(pair.highAmount, state.settings.currencySymbol, state.settings.currencyCode)}"
                    )
                }
                setTextViewText(R.id.widgetPair, pairLabel)
                setTextColor(R.id.widgetPair, tickGreen)
                setTextViewText(R.id.widgetPercent, pctStr)
                setTextColor(R.id.widgetPercent, accent)
                setProgressBar(
                    R.id.widgetProgress,
                    1000,
                    (goal.progressFraction() * 1000.0).toInt().coerceIn(0, 1000),
                    false
                )

                if (pair == null) {
                    setViewVisibility(R.id.widgetTickPair, View.GONE)
                } else {
                    setViewVisibility(R.id.widgetTickPair, View.VISIBLE)
                    setTextViewText(
                        R.id.widgetTickPair,
                        if (pair.isSingleRemaining) context.getString(R.string.pair_tick_last)
                        else context.getString(R.string.pair_tick_both)
                    )
                    setTextColor(R.id.widgetTickPair, onTick)
                    val tickIntent = Intent(context, SavingsWidgetProvider::class.java).apply {
                        action = ACTION_TICK_PAIR
                    }
                    val tickPending = PendingIntent.getBroadcast(
                        context,
                        widgetId + 100,
                        tickIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    setOnClickPendingIntent(R.id.widgetTickPair, tickPending)
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setColorStateList(R.id.widgetProgress, "setProgressTintList", ColorStateList.valueOf(accent))
                    setColorStateList(R.id.widgetTickPair, "setBackgroundTintList", ColorStateList.valueOf(tickGreen))
                    setColorStateList(R.id.widgetRoot, "setBackgroundTintList", ColorStateList.valueOf(surface))
                }

                val launchIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MainActivity.EXTRA_OPEN_ACTIVE_GOAL, true)
                }
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    0,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widgetRoot, pendingIntent)
            }

            manager.updateAppWidget(widgetId, views)
        }
    }
}
