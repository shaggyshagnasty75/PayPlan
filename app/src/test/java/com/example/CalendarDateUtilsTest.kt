package com.example

import com.example.model.PaydayRule
import com.example.model.PaydayScheduleType
import com.example.util.CalendarDate
import com.example.util.CalendarDateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarDateUtilsTest {

    @Test
    fun matchesEveryThirdWednesdayMonthly() {
        val rule = PaydayRule(
            label = "3rd Wed Payday",
            scheduleType = PaydayScheduleType.NTH_WEEKDAY.name,
            nthOrdinal = 3L,
            dayOfWeek = 3L, // Wednesday
            active = true,
        )
        // Dec 2026: Dec 2 (1st Wed), Dec 9 (2nd Wed), Dec 16 (3rd Wed), Dec 23 (4th Wed)
        assertFalse(CalendarDateUtils.matchesPaydayRule(CalendarDate(2026, 12, 9), rule))
        assertTrue(CalendarDateUtils.matchesPaydayRule(CalendarDate(2026, 12, 16), rule))
        assertFalse(CalendarDateUtils.matchesPaydayRule(CalendarDate(2026, 12, 23), rule))
    }

    @Test
    fun matchesEvery30thMonthlyWithFebruaryClamp() {
        val rule = PaydayRule(
            label = "30th Payday",
            scheduleType = PaydayScheduleType.DAY_OF_MONTH.name,
            dayOfMonth = 30L,
            active = true,
        )
        assertTrue(CalendarDateUtils.matchesPaydayRule(CalendarDate(2026, 12, 30), rule))
        assertFalse(CalendarDateUtils.matchesPaydayRule(CalendarDate(2026, 12, 29), rule))
        assertTrue(CalendarDateUtils.matchesPaydayRule(CalendarDate(2026, 2, 28), rule))
        assertTrue(CalendarDateUtils.matchesPaydayRule(CalendarDate(2024, 2, 29), rule))
        assertFalse(CalendarDateUtils.matchesPaydayRule(CalendarDate(2024, 2, 28), rule))
    }

    @Test
    fun currencyParsingAndFormattingWorkCorrectly() {
        assertEquals(245050L, CalendarDateUtils.parseCurrencyToCents("$2,450.50"))
        assertEquals("+$50.00", CalendarDateUtils.formatCurrency(5000L, includeSign = true))
        assertEquals("-$20.00", CalendarDateUtils.formatCurrency(-2000L))
    }

    @Test
    fun monthNetSubtractsBothPaidAndUpcomingBillsForLeftoverCushion() {
        val summary = com.example.model.PaydayTallySummary(
            periodLabel = "December 2026",
            paydayBaseCents = 277_000L, // $2,770.00
            extraAddedCents = 5_000L,   // +$50.00 = $2,820.00 total
            billsPaidCents = 95_000L,   // $950.00 paid
            billsUnpaidCents = 40_500L, // $405.00 upcoming
            manualSpentCents = 2_450L,  // $24.50 extra spent
        )
        assertEquals(135_500L, summary.allBillsCents)
        assertEquals(144_050L, summary.leftoverCushionCents)
        assertEquals(summary.projectedAfterUnpaidBillsCents, summary.leftoverCushionCents)
    }

    @Test
    fun formatsAppointmentTimesIn12HourClock() {
        assertEquals("9:00 AM", CalendarDateUtils.formatTime12Hour("09:00"))
        assertEquals("3:30 PM", CalendarDateUtils.formatTime12Hour("15:30"))
        assertEquals("12:15 AM", CalendarDateUtils.formatTime12Hour("00:15"))
    }
}
