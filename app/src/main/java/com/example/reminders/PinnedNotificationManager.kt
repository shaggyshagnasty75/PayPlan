package com.example.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.DayPopupActivity
import com.example.R
import com.example.data.local.PayPlanDao
import com.example.data.local.PayPlanPrefs
import com.example.data.local.toDomain
import com.example.model.CalendarItem
import com.example.model.CalendarItemType
import com.example.util.BudgetCalculations
import com.example.util.CalendarDateUtils

object PinnedNotificationManager {

    const val CHANNEL_ID = "payplan_pinned_shade_lists"
    private const val NOTIFICATION_BASE_ID = 42000

    fun notificationIdForDate(dateKey: String): Int =
        NOTIFICATION_BASE_ID + (dateKey.hashCode() and 0x7FFF)

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Pinned Day Lists",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "Ongoing checklist, shopping list, and bill cards pinned to the notification shade"
                    setShowBadge(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun pinDateAndNotify(context: Context, dao: PayPlanDao, dateKey: String): Boolean {
        if (!hasNotificationPermission(context)) return false
        PayPlanPrefs.addPinnedDateKey(context, dateKey)
        postOrUpdateForDate(context, dao, dateKey)
        return true
    }

    fun unpinDate(context: Context, dateKey: String) {
        PayPlanPrefs.removePinnedDateKey(context, dateKey)
        NotificationManagerCompat.from(context.applicationContext)
            .cancel(notificationIdForDate(dateKey))
    }

    suspend fun refreshAllPinned(context: Context, dao: PayPlanDao) {
        val pinnedKeys = PayPlanPrefs.getPinnedDateKeys(context)
        if (pinnedKeys.isEmpty()) return
        if (!hasNotificationPermission(context)) return
        pinnedKeys.forEach { key ->
            postOrUpdateForDate(context, dao, key)
        }
    }

    suspend fun postOrUpdateForDate(context: Context, dao: PayPlanDao, dateKey: String) {
        val date = CalendarDateUtils.parseDateKey(dateKey) ?: return
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val rules = dao.getAllPaydayRules().map { it.toDomain() }
        val templates = dao.getAllPaydayBills().map { it.toDomain() }
        val rawItems = dao.getAllCalendarItems().map { it.toDomain() }
        val merged = BudgetCalculations.mergeTemplateBillsForWindow(
            centerDate = date,
            extraDates = listOf(date),
            rules = rules,
            templates = templates,
            rawItems = rawItems,
        )
        val dayItems = BudgetCalculations.sortDayItems(
            merged.filter { it.dateKey == dateKey && !it.skipped }
        )
        showPinnedNotification(context, dateKey, dayItems)
    }

    fun showPinnedNotification(
        context: Context,
        dateKey: String,
        dayItems: List<CalendarItem>,
    ) {
        if (!hasNotificationPermission(context)) return
        val date = CalendarDateUtils.parseDateKey(dateKey) ?: return
        ensureChannel(context)

        val notifId = notificationIdForDate(dateKey)
        val openPopupIntent = Intent(context, DayPopupActivity::class.java).apply {
            putExtra(DayPopupActivity.EXTRA_DATE_KEY, dateKey)
            data = Uri.parse("payplan://shade/$dateKey")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            openPopupIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val markDoneIntent = Intent(context, PinnedNotificationReceiver::class.java).apply {
            action = PinnedNotificationReceiver.ACTION_MARK_DONE_AND_UNPIN
            putExtra(PinnedNotificationReceiver.EXTRA_DATE_KEY, dateKey)
        }
        val markDonePending = PendingIntent.getBroadcast(
            context,
            notifId + 1,
            markDoneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val unpinIntent = Intent(context, PinnedNotificationReceiver::class.java).apply {
            action = PinnedNotificationReceiver.ACTION_UNPIN_ONLY
            putExtra(PinnedNotificationReceiver.EXTRA_DATE_KEY, dateKey)
        }
        val unpinPending = PendingIntent.getBroadcast(
            context,
            notifId + 2,
            unpinIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val shopping = dayItems.filter { it.typeEnum() == CalendarItemType.SHOPPING }
        val checkable = dayItems.filter {
            it.typeEnum() != CalendarItemType.INCOME &&
                it.typeEnum() != CalendarItemType.EXPENSE &&
                it.typeEnum() != CalendarItemType.NOTE
        }
        val remaining = checkable.filter { !it.completed }

        val titleText = "PayPlan • ${CalendarDateUtils.friendlyDateLabel(date)}"
        val summaryLine = buildString {
            append("${remaining.size} open item(s)")
            if (shopping.isNotEmpty()) {
                val est = shopping.sumOf { it.effectiveTotalCents() }
                if (est > 0L) {
                    append(" • Shop Est ${CalendarDateUtils.formatCurrency(est)}")
                }
            }
        }

        val inboxStyle = NotificationCompat.InboxStyle()
            .setBigContentTitle(titleText)
            .setSummaryText(summaryLine)

        val linesSource = if (remaining.isNotEmpty()) remaining else dayItems
        if (linesSource.isEmpty()) {
            inboxStyle.addLine("All items complete for this day")
        } else {
            linesSource.take(6).forEach { item ->
                val t = item.typeEnum()
                val mark = if (item.completed) "✓" else "•"
                val line = when (t) {
                    CalendarItemType.SHOPPING -> {
                        val qty = CalendarDateUtils.formatQuantity(item.quantity)
                        val cost = item.effectiveTotalCents()
                        val costPart = if (cost > 0L) " (${CalendarDateUtils.formatCurrency(cost)})" else ""
                        "$mark $qty× ${item.title}$costPart"
                    }
                    CalendarItemType.BILL -> {
                        val amt = if (item.amountCents > 0L) " ${CalendarDateUtils.formatCurrency(item.amountCents)}" else ""
                        "$mark BILL: ${item.title}$amt"
                    }
                    else -> {
                        val time = if (item.reminderTime.isNotBlank()) " ${CalendarDateUtils.formatTime12Hour(item.reminderTime)}" else ""
                        "$mark ${item.title}$time"
                    }
                }
                inboxStyle.addLine(line)
            }
            if (linesSource.size > 6) {
                inboxStyle.addLine("+${linesSource.size - 6} more — tap to open")
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(titleText)
            .setContentText(summaryLine)
            .setStyle(inboxStyle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "Mark Done / Unpin", markDonePending)
            .addAction(0, "Unpin", unpinPending)
            .build()

        NotificationManagerCompat.from(context.applicationContext).notify(notifId, notification)
    }
}
