package com.example.util

import com.example.model.PaydayRule
import com.example.model.PaydayScheduleType
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

data class CalendarDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int,   // 1..31
) : Comparable<CalendarDate> {

    fun toDateKey(): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    override fun compareTo(other: CalendarDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }
}

object CalendarDateUtils {

    private val monthNames = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    private val shortMonthNames = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    private val weekdayNames = listOf(
        "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
    )

    private val shortWeekdayNames = listOf(
        "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"
    )

    fun today(): CalendarDate {
        val cal = Calendar.getInstance()
        return CalendarDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun parseDateKey(dateKey: String): CalendarDate? {
        val parts = dateKey.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        if (m !in 1..12) return null
        val maxD = daysInMonth(y, m)
        if (d !in 1..maxD) return null
        return CalendarDate(y, m, d)
    }

    fun isLeapYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

    fun daysInMonth(year: Int, month: Int): Int = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if (isLeapYear(year)) 29 else 28
        else -> 30
    }

    /**
     * ISO day of week: 1 = Monday .. 7 = Sunday.
     */
    fun dayOfWeekIso(date: CalendarDate): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(date.year, date.month - 1, date.day)
        }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
    }

    /**
     * Sunday-first column index: 0 = Sun, 1 = Mon .. 6 = Sat.
     */
    fun sundayFirstColumn(date: CalendarDate): Int {
        val iso = dayOfWeekIso(date)
        return if (iso == 7) 0 else iso
    }

    fun addDays(date: CalendarDate, days: Int): CalendarDate {
        val cal = Calendar.getInstance().apply {
            clear()
            set(date.year, date.month - 1, date.day)
            add(Calendar.DAY_OF_MONTH, days)
        }
        return CalendarDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun addMonthsClamped(date: CalendarDate, months: Int): CalendarDate {
        val totalMonths = (date.year * 12 + (date.month - 1)) + months
        val newYear = Math.floorDiv(totalMonths, 12)
        val newMonth = Math.floorMod(totalMonths, 12) + 1
        val maxDay = daysInMonth(newYear, newMonth)
        return CalendarDate(newYear, newMonth, date.day.coerceAtMost(maxDay))
    }

    fun toEpochDay(date: CalendarDate): Long {
        // Howard Hinnant civil-from-days inverse for fast exact day diff on API 24+
        val y = date.year - (if (date.month <= 2) 1 else 0)
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val m = date.month
        val doy = (153 * (m + (if (m > 2) -3 else 9)) + 2) / 5 + date.day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097L + doe - 719468L
    }

    fun daysBetween(start: CalendarDate, end: CalendarDate): Long =
        toEpochDay(end) - toEpochDay(start)

    fun monthYearTitle(year: Int, month: Int): String =
        "${monthNames.getOrElse(month - 1) { "Month" }} $year"

    fun friendlyDateLabel(date: CalendarDate): String {
        val dow = shortWeekdayNames.getOrElse(dayOfWeekIso(date) - 1) { "" }
        val mon = shortMonthNames.getOrElse(date.month - 1) { "" }
        return "$dow, $mon ${date.day}, ${date.year}"
    }

    fun weekdayName(isoDayOfWeek: Int): String =
        weekdayNames.getOrElse(isoDayOfWeek - 1) { "Wednesday" }

    fun ordinalLabel(ordinal: Int): String = when (ordinal) {
        1 -> "1st"
        2 -> "2nd"
        3 -> "3rd"
        4 -> "4th"
        5 -> "Last"
        else -> "${ordinal}th"
    }

    fun describePaydayRule(rule: PaydayRule): String = when (rule.scheduleEnum()) {
        PaydayScheduleType.NTH_WEEKDAY ->
            "Every ${ordinalLabel(rule.nthOrdinal.toInt())} ${weekdayName(rule.dayOfWeek.toInt())} monthly"
        PaydayScheduleType.DAY_OF_MONTH -> {
            val d = rule.dayOfMonth.toInt()
            val suffix = when {
                d in 11..13 -> "th"
                d % 10 == 1 -> "st"
                d % 10 == 2 -> "nd"
                d % 10 == 3 -> "rd"
                else -> "th"
            }
            "Every $d$suffix monthly"
        }
        PaydayScheduleType.BIWEEKLY -> "Every 2 weeks (from ${rule.anchorDate})"
        PaydayScheduleType.ONE_TIME -> "One-time on ${rule.anchorDate}"
    }

    fun matchesPaydayRule(date: CalendarDate, rule: PaydayRule): Boolean {
        if (!rule.active) return false
        return when (rule.scheduleEnum()) {
            PaydayScheduleType.DAY_OF_MONTH -> {
                val targetDay = rule.dayOfMonth.toInt().coerceIn(1, 31)
                val maxInMonth = daysInMonth(date.year, date.month)
                val effectiveTarget = targetDay.coerceAtMost(maxInMonth)
                date.day == effectiveTarget
            }
            PaydayScheduleType.NTH_WEEKDAY -> {
                val targetDow = rule.dayOfWeek.toInt().coerceIn(1, 7)
                if (dayOfWeekIso(date) != targetDow) return false
                val ordinal = rule.nthOrdinal.toInt().coerceIn(1, 5)
                if (ordinal == 5) {
                    // Last occurrence of this weekday in the month
                    date.day + 7 > daysInMonth(date.year, date.month)
                } else {
                    val occurrenceInMonth = ((date.day - 1) / 7) + 1
                    occurrenceInMonth == ordinal
                }
            }
            PaydayScheduleType.BIWEEKLY -> {
                val anchor = parseDateKey(rule.anchorDate) ?: return false
                val diff = daysBetween(anchor, date)
                diff >= 0L && diff % 14L == 0L
            }
            PaydayScheduleType.ONE_TIME -> {
                date.toDateKey() == rule.anchorDate
            }
        }
    }

    fun buildMonthGrid(year: Int, month: Int): List<CalendarDate> {
        val firstOfMonth = CalendarDate(year, month, 1)
        val leadingEmpty = sundayFirstColumn(firstOfMonth)
        val gridStart = addDays(firstOfMonth, -leadingEmpty)
        val daysCount = daysInMonth(year, month)
        val totalNeeded = leadingEmpty + daysCount
        val cellCount = if (totalNeeded > 35) 42 else 35
        return List(cellCount) { index -> addDays(gridStart, index) }
    }

    fun formatCurrency(cents: Long, includeSign: Boolean = false): String {
        val formatter = NumberFormat.getCurrencyInstance(Locale.US)
        val absDollars = abs(cents) / 100.0
        val formatted = formatter.format(absDollars)
        return when {
            cents < 0 -> "-$formatted"
            includeSign && cents > 0 -> "+$formatted"
            else -> formatted
        }
    }

    fun formatCompactCurrency(cents: Long): String {
        val absCents = abs(cents)
        val sign = if (cents < 0) "-" else ""
        return if (absCents % 100L == 0L) {
            "$sign$${absCents / 100L}"
        } else {
            "$sign$${String.format(Locale.US, "%.2f", absCents / 100.0)}"
        }
    }

    fun parseCurrencyToCents(input: String): Long {
        val cleaned = input.trim().replace("$", "").replace(",", "")
        if (cleaned.isBlank()) return 0L
        val value = cleaned.toDoubleOrNull() ?: return 0L
        return kotlin.math.round(value * 100.0).toLong().coerceIn(0L, 10_000_000_000L)
    }

    fun formatQuantity(qty: Double): String {
        val safe = qty.coerceIn(0.01, 99999.0)
        val rounded = kotlin.math.round(safe)
        return if (abs(safe - rounded) < 0.001) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", safe).trimEnd('0').trimEnd('.')
        }
    }

    fun parseQuantity(input: String): Double {
        val parsed = input.trim().toDoubleOrNull() ?: 1.0
        return parsed.coerceIn(0.01, 99999.0)
    }

    fun toTriggerMillis(date: CalendarDate, reminderTime: String): Long? {
        val parts = reminderTime.split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, date.year)
            set(Calendar.MONTH, date.month - 1)
            set(Calendar.DAY_OF_MONTH, date.day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun formatTime12Hour(hhmm: String): String {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return hhmm
        val hour24 = parts[0].toIntOrNull() ?: return hhmm
        val minute = parts[1].toIntOrNull() ?: return hhmm
        if (hour24 !in 0..23 || minute !in 0..59) return hhmm
        val suffix = if (hour24 >= 12) "PM" else "AM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%d:%02d %s", hour12, minute, suffix)
    }
}
