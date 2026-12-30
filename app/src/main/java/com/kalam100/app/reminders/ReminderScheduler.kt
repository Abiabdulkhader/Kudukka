package com.kalam100.app.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.kalam100.app.R
import com.kalam100.app.data.NotificationPlanner
import java.util.Calendar

object ReminderScheduler {

    const val CHANNEL_ID = "daily_savings_reminder"
    private const val REQUEST_CODE_DAILY = 1007
    private const val REQUEST_CODE_SNOOZE = 1008

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.reminder_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = context.getString(R.string.reminder_channel_desc)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun schedule(context: Context, hour: Int, minute: Int) {
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_CHECK_REMINDERS
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_DAILY,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        // Battery-friendly repeating daily alarm — requires NO exact-alarm permission.
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }

    fun scheduleSnooze(context: Context, goalId: String, snoozeHour: Int, snoozeMinute: Int): Boolean {
        val fireAt = NotificationPlanner.computeSnoozeTimeMs(
            System.currentTimeMillis(),
            snoozeHour,
            snoozeMinute
        ) ?: return false
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_CHECK_REMINDERS
            putExtra(ReminderReceiver.EXTRA_GOAL_ID, goalId)
            putExtra(ReminderReceiver.EXTRA_IS_SNOOZE, true)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_SNOOZE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.set(AlarmManager.RTC_WAKEUP, fireAt, pendingIntent)
        return true
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val dailyPi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_DAILY,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_CHECK_REMINDERS
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val snoozePi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_SNOOZE,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_CHECK_REMINDERS
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(dailyPi)
        alarmManager.cancel(snoozePi)
    }

    fun notificationIdForGoal(goalId: String, kind: Int = 0): Int =
        2000 + ((goalId.hashCode() and 0x7FFF) % 500) * 4 + (kind and 3)

    fun cancelForGoal(context: Context, goalId: String) {
        val nm = NotificationManagerCompat.from(context)
        nm.cancel(notificationIdForGoal(goalId, 0))
        nm.cancel(notificationIdForGoal(goalId, 1))
    }
}
