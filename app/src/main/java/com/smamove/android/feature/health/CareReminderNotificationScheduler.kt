package com.smamove.android.feature.health

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.smamove.android.core.notifications.SmaNotificationManager
import java.util.Calendar

/**
 * Schedules and cancels local Android [AlarmManager] notifications for patient-created reminders.
 */
object CareReminderNotificationScheduler {

    fun schedule(context: Context, item: CareReminderItem, triggerAtMillis: Long? = null) {
        if (item.isCompleted) {
            cancel(context, item.id)
            return
        }

        SmaNotificationManager.ensureNotificationChannels(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val triggerTime = triggerAtMillis ?: item.snoozedUntilMillis ?: computeNextTriggerMillis(
            hourOfDay = item.hourOfDay,
            minute = item.minute
        )

        val intent = Intent(context, CareReminderReceiver::class.java).apply {
            putExtra(CareReminderReceiver.EXTRA_REMINDER_ID, item.id)
            putExtra(CareReminderReceiver.EXTRA_TITLE, item.title)
            putExtra(CareReminderReceiver.EXTRA_CATEGORY, item.category.label)
            putExtra(CareReminderReceiver.EXTRA_NOTES, item.notes)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            item.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
    }

    fun cancel(context: Context, reminderId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, CareReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reminderId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun computeNextTriggerMillis(hourOfDay: Int, minute: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hourOfDay.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= now.timeInMillis) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return target.timeInMillis
    }
}
