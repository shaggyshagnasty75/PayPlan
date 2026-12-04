package com.example.data.local

import android.content.Context
import com.example.model.CalendarItemType
import com.example.model.PaydayScheduleType
import com.example.model.RecurringRuleKind
import com.example.util.CalendarDateUtils

object SampleDataSeeder {

    suspend fun seedIfNeeded(context: Context, dao: PayPlanDao) {
        if (PayPlanPrefs.isSampleSeeded(context)) return

        val hasRules = dao.countPaydayRules() > 0
        val hasItems = dao.countCalendarItems() > 0
        if (hasRules || hasItems) {
            PayPlanPrefs.markSampleSeeded(context)
            return
        }

        val now = System.currentTimeMillis()
        val today = CalendarDateUtils.today()
        val todayKey = today.toDateKey()
        val anchorDateKey = todayKey

        val rules = listOf(
            PaydayRuleEntity(
                id = "sample_rule_3rd_wed",
                label = "3rd Wed Paycheck",
                amountCents = 185_000L, // $1,850.00
                ruleKind = RecurringRuleKind.PAYDAY.name,
                scheduleType = PaydayScheduleType.NTH_WEEKDAY.name,
                dayOfMonth = 15L,
                nthOrdinal = 3L,
                dayOfWeek = 3L, // Wednesday
                anchorDate = anchorDateKey,
                notes = "Primary monthly direct deposit",
                active = true,
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
            PaydayRuleEntity(
                id = "sample_rule_30th",
                label = "30th Fixed Benefit",
                amountCents = 92_000L, // $920.00
                ruleKind = RecurringRuleKind.PAYDAY.name,
                scheduleType = PaydayScheduleType.DAY_OF_MONTH.name,
                dayOfMonth = 30L,
                nthOrdinal = 1L,
                dayOfWeek = 3L,
                anchorDate = anchorDateKey,
                notes = "Fixed end-of-month deposit",
                active = true,
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
            PaydayRuleEntity(
                id = "sample_bill_rule_internet",
                label = "Fiber Internet",
                amountCents = 6_500L, // $65.00
                ruleKind = RecurringRuleKind.BILL.name,
                scheduleType = PaydayScheduleType.DAY_OF_MONTH.name,
                dayOfMonth = 12L,
                nthOrdinal = 1L,
                dayOfWeek = 1L,
                anchorDate = anchorDateKey,
                notes = "Auto-draft every 12th",
                active = true,
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
        )

        val paydayBills = listOf(
            PaydayBillEntity(
                id = "sample_bill_rent",
                paydayRuleId = "sample_rule_3rd_wed",
                title = "Rent",
                amountCents = 95_000L,
                notes = "Must pay on 3rd Wed paycheck",
                active = true,
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
            PaydayBillEntity(
                id = "sample_bill_electric",
                paydayRuleId = "sample_rule_3rd_wed",
                title = "Electric",
                amountCents = 12_500L,
                notes = "Monthly power bill",
                active = true,
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
            PaydayBillEntity(
                id = "sample_bill_phone",
                paydayRuleId = "sample_rule_3rd_wed",
                title = "Phone Plan",
                amountCents = 5_500L,
                notes = "Fixed monthly plan",
                active = true,
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
            PaydayBillEntity(
                id = "sample_bill_insurance",
                paydayRuleId = "sample_rule_30th",
                title = "Insurance",
                amountCents = 14_000L,
                notes = "Must pay on 30th deposit",
                active = true,
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
            PaydayBillEntity(
                id = "sample_bill_water",
                paydayRuleId = "sample_rule_30th",
                title = "Water & Trash",
                amountCents = 6_500L,
                notes = "City utility",
                active = true,
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
        )

        val tomorrowKey = CalendarDateUtils.addDays(today, 1).toDateKey()
        val items = listOf(
            CalendarItemEntity(
                id = "sample_item_streaming",
                dateKey = todayKey,
                itemType = CalendarItemType.BILL.name,
                title = "Streaming Bundle",
                amountCents = 1_800L,
                quantity = 1.0,
                unitCostCents = 0L,
                completed = false,
                skipped = false,
                notes = "Tap checkbox once paid",
                reminderEnabled = false,
                reminderTime = "",
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
            CalendarItemEntity(
                id = "sample_item_cash_back",
                dateKey = todayKey,
                itemType = CalendarItemType.INCOME.name,
                title = "Cash back bonus",
                amountCents = 5_000L,
                quantity = 1.0,
                unitCostCents = 0L,
                completed = true,
                skipped = false,
                notes = "Extra cash added to tally",
                reminderEnabled = false,
                reminderTime = "",
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
            CalendarItemEntity(
                id = "sample_item_gas",
                dateKey = todayKey,
                itemType = CalendarItemType.EXPENSE.name,
                title = "Gas fill-up",
                amountCents = 2_450L,
                quantity = 1.0,
                unitCostCents = 0L,
                completed = true,
                skipped = false,
                notes = "Subtracted from payday tally",
                reminderEnabled = false,
                reminderTime = "",
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
            CalendarItemEntity(
                id = "sample_item_shop_milk",
                dateKey = todayKey,
                itemType = CalendarItemType.SHOPPING.name,
                title = "Milk (Gallon)",
                amountCents = 850L,
                quantity = 2.0,
                unitCostCents = 425L,
                completed = false,
                skipped = false,
                notes = "Dairy aisle",
                reminderEnabled = false,
                reminderTime = "",
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
            CalendarItemEntity(
                id = "sample_item_shop_eggs",
                dateKey = todayKey,
                itemType = CalendarItemType.SHOPPING.name,
                title = "Large Eggs (18 ct)",
                amountCents = 480L,
                quantity = 1.0,
                unitCostCents = 480L,
                completed = false,
                skipped = false,
                notes = "",
                reminderEnabled = false,
                reminderTime = "",
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
            CalendarItemEntity(
                id = "sample_item_shop_coffee",
                dateKey = todayKey,
                itemType = CalendarItemType.SHOPPING.name,
                title = "Ground Coffee",
                amountCents = 950L,
                quantity = 1.0,
                unitCostCents = 950L,
                completed = true,
                skipped = false,
                notes = "Purchased earlier",
                reminderEnabled = false,
                reminderTime = "",
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
            CalendarItemEntity(
                id = "sample_item_todo",
                dateKey = todayKey,
                itemType = CalendarItemType.TODO.name,
                title = "Review monthly payday bills",
                amountCents = 0L,
                quantity = 1.0,
                unitCostCents = 0L,
                completed = false,
                skipped = false,
                notes = "",
                reminderEnabled = false,
                reminderTime = "",
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
            CalendarItemEntity(
                id = "sample_item_appointment",
                dateKey = todayKey,
                itemType = CalendarItemType.APPOINTMENT.name,
                title = "Dentist Checkup",
                amountCents = 0L,
                quantity = 1.0,
                unitCostCents = 0L,
                completed = false,
                skipped = false,
                notes = "Arrive 10 min early with card",
                reminderEnabled = true,
                reminderTime = "10:30",
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
            CalendarItemEntity(
                id = "sample_item_reminder",
                dateKey = todayKey,
                itemType = CalendarItemType.REMINDER.name,
                title = "Call pharmacy",
                amountCents = 0L,
                quantity = 1.0,
                unitCostCents = 0L,
                completed = false,
                skipped = false,
                notes = "Refill pickup confirmation",
                reminderEnabled = true,
                reminderTime = "15:30",
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
            CalendarItemEntity(
                id = "sample_item_note",
                dateKey = todayKey,
                itemType = CalendarItemType.NOTE.name,
                title = "Check bank balance after 3rd Wed deposit",
                amountCents = 0L,
                quantity = 1.0,
                unitCostCents = 0L,
                completed = false,
                skipped = false,
                notes = "Compare leftover cash after Rent + Electric clear.",
                reminderEnabled = false,
                reminderTime = "",
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
            CalendarItemEntity(
                id = "sample_item_groceries_tomorrow",
                dateKey = tomorrowKey,
                itemType = CalendarItemType.SHOPPING.name,
                title = "Fresh Produce & Fruit",
                amountCents = 1_600L,
                quantity = 2.0,
                unitCostCents = 800L,
                completed = false,
                skipped = false,
                notes = "Bananas, apples, spinach",
                reminderEnabled = false,
                reminderTime = "",
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
        )

        dao.insertSampleSeed(rules = rules, bills = paydayBills, items = items)
        PayPlanPrefs.markSampleSeeded(context)
    }
}
