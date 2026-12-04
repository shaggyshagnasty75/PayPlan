package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.PayPlanBackupManager
import com.example.data.PayPlanRepository
import com.example.data.local.CalendarItemEntity
import com.example.data.local.PayPlanDatabase
import com.example.data.local.PayPlanPrefs
import com.example.data.local.PaydayBillEntity
import com.example.data.local.PaydayRuleEntity
import com.example.model.CalendarItem
import com.example.model.CalendarItemType
import com.example.model.PaydayRule
import com.example.model.PaydayScheduleType
import com.example.model.PaydayTallySummary
import com.example.model.RecurringRuleKind
import com.example.util.BudgetCalculations
import com.example.util.CalendarDate
import com.example.util.CalendarDateUtils
import com.example.util.MessagesTextFormatter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PayPlanUpgradeTest {

    private lateinit var context: Context
    private lateinit var db: PayPlanDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("payplan_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(context, PayPlanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `backup encode and decode round trip preserves rules bills items quantities and phone`() {
        val rules = listOf(
            PaydayRuleEntity(
                id = "r1",
                label = "3rd Wed Check",
                amountCents = 145000L,
                ruleKind = RecurringRuleKind.PAYDAY.name,
                scheduleType = PaydayScheduleType.NTH_WEEKDAY.name,
                dayOfMonth = 15L,
                nthOrdinal = 3L,
                dayOfWeek = 3L,
                anchorDate = "2026-12-01",
                notes = "Primary deposit",
                active = true,
                createdAtMillis = 100L,
                updatedAtMillis = 200L,
            ),
            PaydayRuleEntity(
                id = "r2",
                label = "Fiber Internet",
                amountCents = 6500L,
                ruleKind = RecurringRuleKind.BILL.name,
                scheduleType = PaydayScheduleType.DAY_OF_MONTH.name,
                dayOfMonth = 12L,
                nthOrdinal = 1L,
                dayOfWeek = 1L,
                anchorDate = "2026-12-01",
                notes = "Auto-draft",
                active = true,
                createdAtMillis = 100L,
                updatedAtMillis = 200L,
            ),
        )
        val bills = listOf(
            PaydayBillEntity(
                id = "b1",
                paydayRuleId = "r1",
                title = "Electric Bill",
                amountCents = 12850L,
                notes = "Auto-draft",
                active = true,
                createdAtMillis = 100L,
                updatedAtMillis = 200L,
            )
        )
        val items = listOf(
            CalendarItemEntity(
                id = "i1",
                dateKey = "2026-12-16",
                itemType = CalendarItemType.SHOPPING.name,
                title = "Organic Milk",
                amountCents = 850L,
                quantity = 2.0,
                unitCostCents = 425L,
                completed = false,
                skipped = false,
                notes = "Whole milk",
                reminderEnabled = false,
                reminderTime = "",
                createdAtMillis = 100L,
                updatedAtMillis = 200L,
            )
        )

        val json = PayPlanBackupManager.encodeBackupJson(
            rules = rules,
            bills = bills,
            items = items,
            savedPhoneNumber = "+15551234567",
            includeShoppingInCushion = true,
            exportedAtMillis = 999L,
        )
        val decoded = PayPlanBackupManager.decodeBackupJson(json)

        assertEquals("+15551234567", decoded.savedPhoneNumber)
        assertTrue(decoded.includeShoppingInCushion)
        assertEquals(2, decoded.paydayRules.size)
        assertEquals(RecurringRuleKind.BILL.name, decoded.paydayRules[1].ruleKind)
        assertEquals(1, decoded.paydayBills.size)
        assertEquals(1, decoded.calendarItems.size)
        assertEquals(2.0, decoded.calendarItems.first().quantity, 0.001)
        assertEquals(425L, decoded.calendarItems.first().unitCostCents)
    }

    @Test
    fun `repository export and import supports both replace and merge modes`() = runBlocking {
        val repository = PayPlanRepository(context, db.payPlanDao())
        repository.savePhoneNumber("+15558675309")

        repository.addCalendarItem(
            dateKey = "2026-12-20",
            itemType = CalendarItemType.BILL,
            title = "Water Utility",
            amountCents = 6400L,
            notes = "Monthly water",
        ).getOrThrow()

        val exportedJson = repository.exportBackupJson().getOrThrow()

        // Wipe and replace
        db.payPlanDao().clearAllCalendarItems()
        db.payPlanDao().clearAllPaydayBills()
        db.payPlanDao().clearAllPaydayRules()
        repository.savePhoneNumber("")

        val replaceStats = repository.importBackupJson(exportedJson, replaceAll = true).getOrThrow()
        assertTrue(replaceStats.replacedExisting)
        assertTrue(replaceStats.rulesCount >= 2)
        assertTrue(replaceStats.paydayBillsCount >= 5)

        // Add another local item, then merge the backup back in without losing the new local item
        repository.addCalendarItem(
            dateKey = "2026-12-22",
            itemType = CalendarItemType.TODO,
            title = "Keep During Merge",
            amountCents = 0L,
        ).getOrThrow()

        val mergeStats = repository.importBackupJson(exportedJson, replaceAll = false).getOrThrow()
        assertFalse(mergeStats.replacedExisting)

        val restoredItems = repository.observeCalendarItems().first()
        assertTrue(restoredItems.any { it.title == "Water Utility" && it.amountCents == 6400L })
        assertTrue(restoredItems.any { it.title == "Keep During Merge" })
        assertEquals("+15558675309", repository.getSavedPhoneNumber())
    }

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
        // Dec 2026 3rd Wed is 2026-12-16; Fiber bill is 2026-12-12
        val monthDates = CalendarDateUtils.buildMonthGrid(2026, 12)
        // Skip the Fiber bill occurrence for Dec 2026 without deleting master rule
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
            unitCostCents = 400L, // $12.00 subtotal
            completed = false,
        )
        val shopBread = CalendarItem(
            id = "s2",
            dateKey = "2026-12-10",
            itemType = CalendarItemType.SHOPPING.name,
            title = "Bread",
            quantity = 1.0,
            unitCostCents = 350L, // $3.50 subtotal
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
        // Fiber Internet is skipped -> 0 bills; Shopping = 1200 + 350 = 1550; Cushion = 200000 - 1550 = 198450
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
    fun `carryItemsToDate preserves shopping quantities unit costs and supports copy vs move`() = runBlocking {
        val repository = PayPlanRepository(context, db.payPlanDao())
        val itemId = repository.addCalendarItem(
            dateKey = "2026-12-15",
            itemType = CalendarItemType.SHOPPING,
            title = "Olive Oil",
            amountCents = 0L,
            quantity = 2.0,
            unitCostCents = 850L,
            completed = false,
        ).getOrThrow()

        val sourceItem = repository.observeCalendarItems().first().first { it.id == itemId }
        val copiedCount = repository.carryItemsToDate(
            sourceItems = listOf(sourceItem),
            targetDateKey = "2027-01-15",
            moveItems = false,
        ).getOrThrow()
        assertEquals(1, copiedCount)

        var all = repository.observeCalendarItems().first()
        val copied = all.first { it.dateKey == "2027-01-15" && it.title == "Olive Oil" }
        assertEquals(2.0, copied.quantity, 0.001)
        assertEquals(850L, copied.unitCostCents)
        assertEquals(1700L, copied.effectiveTotalCents())
        assertTrue(all.any { it.id == itemId && it.dateKey == "2026-12-15" })

        // Now move the source item to Feb
        repository.carryItemsToDate(
            sourceItems = listOf(sourceItem),
            targetDateKey = "2027-02-15",
            moveItems = true,
        ).getOrThrow()
        all = repository.observeCalendarItems().first()
        assertFalse(all.any { it.id == itemId })
        assertTrue(all.any { it.dateKey == "2027-02-15" && it.title == "Olive Oil" && it.quantity == 2.0 })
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
    fun `prefs stores selected date phone number pinned dates and widget month`() {
        PayPlanPrefs.setSelectedDateKey(context, "2026-12-30")
        PayPlanPrefs.setSavedPhoneNumber(context, "555-234-5678")
        PayPlanPrefs.setWidgetYearMonth(context, 2027, 1)
        PayPlanPrefs.addPinnedDateKey(context, "2026-12-30")

        assertEquals(CalendarDate(2026, 12, 30), PayPlanPrefs.getSelectedDate(context))
        assertEquals("555-234-5678", PayPlanPrefs.getSavedPhoneNumber(context))
        assertEquals(2027 to 1, PayPlanPrefs.getWidgetYearMonth(context))
        assertTrue(PayPlanPrefs.isDatePinned(context, "2026-12-30"))
    }
}
