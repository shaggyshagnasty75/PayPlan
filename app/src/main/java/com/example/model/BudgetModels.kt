package com.example.model

import kotlin.math.roundToLong

enum class RecurringRuleKind(val displayName: String) {
    PAYDAY("Recurring Payday"),
    BILL("Recurring Bill");

    companion object {
        fun fromRaw(raw: String): RecurringRuleKind =
            entries.firstOrNull { it.name == raw } ?: PAYDAY
    }
}

enum class PaydayScheduleType(val displayName: String) {
    NTH_WEEKDAY("Nth Weekday Monthly"),
    DAY_OF_MONTH("Day of Month"),
    BIWEEKLY("Every 2 Weeks"),
    ONE_TIME("One-Time Date");

    companion object {
        fun fromRaw(raw: String): PaydayScheduleType =
            entries.firstOrNull { it.name == raw } ?: DAY_OF_MONTH
    }
}

enum class CalendarItemType(val label: String) {
    BILL("Red Bill"),
    SHOPPING("Shopping"),
    APPOINTMENT("Appointment"),
    REMINDER("Reminder"),
    TODO("To-Do"),
    NOTE("Quick Note"),
    INCOME("Added Cash"),
    EXPENSE("Extra Spend");

    companion object {
        fun fromRaw(raw: String): CalendarItemType =
            entries.firstOrNull { it.name == raw } ?: TODO
    }
}

data class PaydayRule(
    val id: String = "",
    val label: String = "",
    val amountCents: Long = 0L,
    val ruleKind: String = RecurringRuleKind.PAYDAY.name,
    val scheduleType: String = PaydayScheduleType.DAY_OF_MONTH.name,
    val dayOfMonth: Long = 30L,
    val nthOrdinal: Long = 3L,
    val dayOfWeek: Long = 3L,
    val anchorDate: String = "2026-12-01",
    val notes: String = "",
    val active: Boolean = true,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
) {
    fun scheduleEnum(): PaydayScheduleType = PaydayScheduleType.fromRaw(scheduleType)
    fun kindEnum(): RecurringRuleKind = RecurringRuleKind.fromRaw(ruleKind)
}

data class CalendarItem(
    val id: String = "",
    val dateKey: String = "",
    val itemType: String = CalendarItemType.TODO.name,
    val title: String = "",
    val amountCents: Long = 0L,
    val quantity: Double = 1.0,
    val unitCostCents: Long = 0L,
    val completed: Boolean = false,
    val skipped: Boolean = false,
    val notes: String = "",
    val reminderEnabled: Boolean = false,
    val reminderTime: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
) {
    fun typeEnum(): CalendarItemType = CalendarItemType.fromRaw(itemType)

    fun effectiveUnitCostCents(): Long =
        if (unitCostCents > 0L) unitCostCents else if (typeEnum() == CalendarItemType.SHOPPING) amountCents else 0L

    fun effectiveTotalCents(): Long {
        if (skipped) return 0L
        return if (typeEnum() == CalendarItemType.SHOPPING) {
            val unit = effectiveUnitCostCents()
            if (unit > 0L) (quantity.coerceAtLeast(0.0) * unit).roundToLong() else amountCents
        } else {
            amountCents
        }
    }

    fun isProjectedRecurring(): Boolean =
        id.startsWith("pb_") || id.startsWith("pr_") || id.startsWith("rb_")
}

data class PaydayBillTemplate(
    val id: String = "",
    val paydayRuleId: String = "",
    val title: String = "",
    val amountCents: Long = 0L,
    val notes: String = "",
    val active: Boolean = true,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
)

data class PaydayTallySummary(
    val periodLabel: String,
    val paydayBaseCents: Long,
    val extraAddedCents: Long,
    val billsPaidCents: Long,
    val billsUnpaidCents: Long,
    val manualSpentCents: Long,
    val shoppingTotalCents: Long = 0L,
    val shoppingUncheckedCents: Long = 0L,
    val includeShoppingInCushion: Boolean = true,
) {
    val totalAddedCents: Long get() = paydayBaseCents + extraAddedCents
    val allBillsCents: Long get() = billsPaidCents + billsUnpaidCents
    val totalSpentCents: Long get() = billsPaidCents + manualSpentCents
    val extraAndShoppingCents: Long
        get() = manualSpentCents + if (includeShoppingInCushion) shoppingTotalCents else 0L
    val remainingCents: Long get() = totalAddedCents - totalSpentCents
    val projectedAfterUnpaidBillsCents: Long get() = remainingCents - billsUnpaidCents
    val leftoverCushionCents: Long
        get() = totalAddedCents - allBillsCents - extraAndShoppingCents
}
