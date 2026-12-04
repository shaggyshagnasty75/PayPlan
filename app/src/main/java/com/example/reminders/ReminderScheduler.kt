package com.example.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.model.CalendarItem
import com.example.model.CalendarItemType
import com.example.util.CalendarDateUtils

object ReminderScheduler {

    fun scheduleForItem(context: Context, item: CalendarItem) {
        if (item.id.isBlank() || !item.reminderEnabled || item.reminderTime.isBlank() || item.completed) {
            cancelForItemId(context, item.id)
            return
        }
        val date = CalendarDateUtils.parseDateKey(item.dateKey) ?: return
        val triggerAtMillis = CalendarDateUtils.toTriggerMillis(date, item.reminderTime) ?: return
        if (triggerAtMillis <= System.currentTimeMillis()) return

        ReminderBroadcastReceiver.ensureChannel(context)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val requestCode = item.id.hashCode()
        val intent = Intent(context, ReminderBroadcastReceiver::class.java).apply {
            putExtra(ReminderBroadcastReceiver.EXTRA_NOTIFICATION_ID, requestCode)
            putExtra(
                ReminderBroadcastReceiver.EXTRA_TITLE,
                when (item.typeEnum()) {
                    CalendarItemType.BILL -> "Bill Due: ${item.title}"
                    CalendarItemType.APPOINTMENT -> "Appointment Alarm: ${item.title}"
                    CalendarItemType.REMINDER -> "Reminder Alarm: ${item.title}"
                    else -> "${item.typeEnum().label}: ${item.title}"
                }
            )
            putExtra(
                ReminderBroadcastReceiver.EXTRA_BODY,
                buildString {
                    if (item.amountCents > 0L) {
                        append(CalendarDateUtils.formatCurrency(item.amountCents))
                        append(" • ")
                    }
                    append("Scheduled for ${item.dateKey} at ${CalendarDateUtils.formatTime12Hour(item.reminderTime)}")
                    if (item.notes.isNotBlank()) {
                        append("\n")
                        append(item.notes)
                    }
                }
            )
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }

    fun cancelForItemId(context: Context, itemId: String) {
        if (itemId.isBlank()) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderBroadcastReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            itemId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun syncReminders(context: Context, items: List<CalendarItem>) {
        items.forEach { item ->
            if (item.reminderEnabled && !item.completed) {
                scheduleForItem(context, item)
            } else {
                cancelForItemId(context, item.id)
            }
        }
    }
}
