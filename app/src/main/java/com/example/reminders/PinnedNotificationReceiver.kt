package com.example.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.PayPlanRepository
import com.example.data.local.PayPlanDatabase
import com.example.data.local.toDomain
import com.example.model.CalendarItemType
import com.example.util.BudgetCalculations
import com.example.util.CalendarDateUtils
import com.example.widget.PayPlanWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PinnedNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val dateKey = intent.getStringExtra(EXTRA_DATE_KEY) ?: return
        val appContext = context.applicationContext

        when (intent.action) {
            ACTION_UNPIN_ONLY -> {
                PinnedNotificationManager.unpinDate(appContext, dateKey)
            }

            ACTION_MARK_DONE_AND_UNPIN -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val db = PayPlanDatabase.getInstance(appContext)
                        val dao = db.payPlanDao()
                        val repo = PayPlanRepository(appContext, dao)
                        val date = CalendarDateUtils.parseDateKey(dateKey)
                        if (date != null) {
                            val rules = dao.getAllPaydayRules().map { it.toDomain() }
                            val templates = dao.getAllPaydayBills().map { it.toDomain() }
                            val raw = dao.getAllCalendarItems().map { it.toDomain() }
                            val merged = BudgetCalculations.mergeTemplateBillsForWindow(
                                centerDate = date,
                                extraDates = listOf(date),
                                rules = rules,
                                templates = templates,
                                rawItems = raw,
                            )
                            merged
                                .filter { it.dateKey == dateKey && !it.skipped && !it.completed }
                                .filter {
                                    val t = it.typeEnum()
                                    t == CalendarItemType.BILL ||
                                        t == CalendarItemType.SHOPPING ||
                                        t == CalendarItemType.TODO ||
                                        t == CalendarItemType.APPOINTMENT ||
                                        t == CalendarItemType.REMINDER
                                }
                                .forEach { item ->
                                    if (item.isProjectedRecurring()) {
                                        repo.upsertRecurringOccurrence(
                                            docId = item.id,
                                            dateKey = item.dateKey,
                                            itemType = item.typeEnum(),
                                            title = item.title,
                                            amountCents = item.amountCents,
                                            notes = item.notes,
                                            completed = true,
                                            skipped = false,
                                        )
                                    } else {
                                        dao.updateItemCompleted(
                                            itemId = item.id,
                                            completed = true,
                                            updatedAtMillis = System.currentTimeMillis(),
                                        )
                                    }
                                }
                        }
                        PinnedNotificationManager.unpinDate(appContext, dateKey)
                        PayPlanWidgetUpdater.refreshAll(appContext)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_MARK_DONE_AND_UNPIN = "com.example.action.MARK_DONE_AND_UNPIN"
        const val ACTION_UNPIN_ONLY = "com.example.action.UNPIN_ONLY"
        const val EXTRA_DATE_KEY = "extra_date_key"
    }
}
