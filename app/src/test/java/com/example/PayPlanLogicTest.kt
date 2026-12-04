package com.example

import com.example.model.CalendarItem
import com.example.model.CalendarItemType
import com.example.model.PaydayRule
import com.example.model.PaydayScheduleType
import com.example.model.RecurringRuleKind
import com.example.util.BudgetCalculations
import com.example.util.CalendarDate
import com.example.util.CalendarDateUtils
import com.example.util.MessagesTextFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PayPlanLogicTest {

    @Test
    fun `shopping quantities unit costs cushion toggle and skipped recurring bill math`() {
        val paydayRule = PaydayRule(
            id = "r_pay",
            label = "3rd Wed Paycheck",
            amountCents = 200000L,
            ruleKind = RecurringRuleKind.PAYDAY.name,
            scheduleType = PaydayScheduleType.NTH_WEEKDAY.name,
            nthOrdinal = 3L,
            dayOfWeek = 3L,
            anchorDate = "2026-12-01",
            active = true,
        )
        val recurringBillRule = PaydayRule(
            id = "r_bill",
            label = "Fiber Internet",
            amountCents = 6500L,
            ruleKind = RecurringRuleKind.BILL.name,
            scheduleType = PaydayScheduleType.DAY_OF_MONTH.name,
            dayOfMonth = 12L,
            anchorDate = "2026-12-01",
            active = true,
        )
        val monthDates = CalendarDateUtils.buildMonthGrid(2026, 12)
        val rawSkipped = CalendarItem(
            id = "rb_r_bill_2026-12-12",
            dateKey = "2026-12-12",
            itemType = CalendarItemType.BILL.name,
            title = "Fiber Internet",
            amountCents = 6500L,
            skipped = true,
        )
        val shopMilk = CalendarItem(
            id = "s1",
            dateKey = "2026-12-10",
            itemType = CalendarItemType.SHOPPING.name,
            title = "Milk",
            quantity = 3.0,
            unitCostCents = 400L,
            completed = false,
        )
        val shopBread = CalendarItem(
            id = "s2",
            dateKey = "2026-12-10",
            itemType = CalendarItemType.SHOPPING.name,
            title = "Bread",
            quantity = 1.0,
            unitCostCents = 350L,
            completed = true,
        )

        val merged = BudgetCalculations.mergeTemplateBillsForWindow(
            centerDate = CalendarDate(2026, 12, 16),
            extraDates = monthDates,
            rules = listOf(paydayRule, recurringBillRule),
            templates = emptyList(),
            rawItems = listOf(rawSkipped, shopMilk, shopBread),
        )

        val withShopping = BudgetCalculations.computeMonthTally(
            year = 2026,
            month = 12,
            rules = listOf(paydayRule, recurringBillRule),
            items = merged,
            includeShoppingInCushion = true,
        )
        assertEquals(200000L, withShopping.totalAddedCents)
        assertEquals(0L, withShopping.allBillsCents)
        assertEquals(1550L, withShopping.shoppingTotalCents)
        assertEquals(1200L, withShopping.shoppingUncheckedCents)
        assertEquals(198450L, withShopping.leftoverCushionCents)

        val withoutShopping = BudgetCalculations.computeMonthTally(
            year = 2026,
            month = 12,
            rules = listOf(paydayRule, recurringBillRule),
            items = merged,
            includeShoppingInCushion = false,
        )
        assertEquals(200000L, withoutShopping.leftoverCushionCents)
    }

    @Test
    fun `messages formatter builds shopping day block with quantities and rough estimate total`() {
        val items = listOf(
            CalendarItem(
                id = "s1",
                dateKey = "2026-12-10",
                itemType = CalendarItemType.SHOPPING.name,
                title = "Milk",
                quantity = 2.0,
                unitCostCents = 425L,
            ),
            CalendarItem(
                id = "s2",
                dateKey = "2026-12-10",
                itemType = CalendarItemType.SHOPPING.name,
                title = "Eggs",
                quantity = 1.0,
                unitCostCents = 480L,
                completed = true,
            ),
        )
        val msg = MessagesTextFormatter.buildDayMessage(
            date = CalendarDate(2026, 12, 10),
            dayItems = items,
            onlyShopping = true,
        )
        assertTrue(msg.contains("2 x Milk @ $4.25 = $8.50"))
        assertTrue(msg.contains("Rough Estimate Total: $13.30"))
        assertTrue(msg.contains("Remaining (Unchecked): $8.50"))
    }

    @Test
    fun `nth weekday 3rd wednesday and month-end clamping match accurately`() {
        val wedRule = PaydayRule(
            id = "r_wed",
            label = "3rd Wed",
            amountCents = 150000L,
            ruleKind = RecurringRuleKind.PAYDAY.name,
            scheduleType = PaydayScheduleType.NTH_WEEKDAY.name,
            nthOrdinal = 3L,
            dayOfWeek = 3L, // Wednesday
            active = true,
        )
        val dom30Rule = PaydayRule(
            id = "r_30",
            label = "30th Benefit",
            amountCents = 90000L,
            ruleKind = RecurringRuleKind.PAYDAY.name,
            scheduleType = PaydayScheduleType.DAY_OF_MONTH.name,
            dayOfMonth = 30L,
            active = true,
        )

        // Dec 2026: 1st Wed is Dec 2, 2nd is Dec 9, 3rd is Dec 16
        assertTrue(CalendarDateUtils.matchesPaydayRule(CalendarDate(2026, 12, 16), wedRule))
        // Feb 2026 (non-leap): 30th rule clamps safely to Feb 28
        assertTrue(CalendarDateUtils.matchesPaydayRule(CalendarDate(2026, 2, 28), dom30Rule))
        // Carry over Jan 31 -> Feb 28 cleanly
        assertEquals(CalendarDate(2026, 2, 28), CalendarDateUtils.addMonthsClamped(CalendarDate(2026, 1, 31), 1))
    }
}
