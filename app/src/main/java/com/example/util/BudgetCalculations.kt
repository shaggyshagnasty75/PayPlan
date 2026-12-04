package com.example.util

import com.example.model.CalendarItem
import com.example.model.CalendarItemType
import com.example.model.PaydayBillTemplate
import com.example.model.PaydayRule
import com.example.model.PaydayTallySummary
import com.example.model.RecurringRuleKind
import java.util.Locale

object BudgetCalculations {

    /**
     * Merges stored database items with projected recurring occurrences for:
     * - Payday rules (`pr_<ruleId>_<dateKey>`) as INCOME
     * - Standalone recurring bill rules (`rb_<ruleId>_<dateKey>`) as BILL
     * - Fixed must-pay bills attached to paydays (`pb_<templateId>_<dateKey>`) as BILL
     *
     * Whenever a user edits, marks Paid/Received, or marks Skipped on any occurrence,
     * the stored entity in `rawItems` uses the same deterministic ID and takes precedence.
     */
    fun mergeTemplateBillsForWindow(
        centerDate: CalendarDate,
        extraDates: List<CalendarDate>,
        rules: List<PaydayRule>,
        templates: List<PaydayBillTemplate>,
        rawItems: List<CalendarItem>,
    ): List<CalendarItem> {
        val activeRules = rules.filter { it.active }
        if (activeRules.isEmpty()) return rawItems

        val activeTemplates = templates.filter { it.active }
        val templatesByRule = activeTemplates.groupBy { it.paydayRuleId }

        val existingById = rawItems.associateBy { it.id }
        val datesToScan = LinkedHashSet<CalendarDate>(extraDates.size + 95)
        datesToScan.addAll(extraDates)
        val scanStart = CalendarDateUtils.addDays(centerDate, -45)
        for (offset in 0..90) {
            datesToScan.add(CalendarDateUtils.addDays(scanStart, offset))
        }

        val syntheticItems = mutableListOf<CalendarItem>()
        val addedIds = HashSet<String>(rawItems.size + 32)
        addedIds.addAll(existingById.keys)

        datesToScan.forEach { date ->
            val key = date.toDateKey()
            val matchingRules = activeRules.filter { CalendarDateUtils.matchesPaydayRule(date, it) }
            matchingRules.forEach { rule ->
                when (rule.kindEnum()) {
                    RecurringRuleKind.PAYDAY -> {
                        val paydayOccId = "pr_${rule.id}_$key"
                        if (!addedIds.contains(paydayOccId)) {
                            addedIds.add(paydayOccId)
                            syntheticItems += CalendarItem(
                                id = paydayOccId,
                                dateKey = key,
                                itemType = CalendarItemType.INCOME.name,
                                title = rule.label,
                                amountCents = rule.amountCents,
                                completed = false,
                                skipped = false,
                                notes = rule.notes.ifBlank { CalendarDateUtils.describePaydayRule(rule) },
                            )
                        }

                        // Linked payday must-pay bills (only project if the payday itself isn't skipped)
                        val paydayStored = existingById[paydayOccId]
                        if (paydayStored?.skipped != true) {
                            templatesByRule[rule.id].orEmpty().forEach { template ->
                                val billId = "pb_${template.id}_$key"
                                if (!addedIds.contains(billId)) {
                                    addedIds.add(billId)
                                    syntheticItems += CalendarItem(
                                        id = billId,
                                        dateKey = key,
                                        itemType = CalendarItemType.BILL.name,
                                        title = template.title,
                                        amountCents = template.amountCents,
                                        completed = false,
                                        skipped = false,
                                        notes = template.notes.ifBlank { "Must pay on ${rule.label}" },
                                    )
                                }
                            }
                        }
                    }

                    RecurringRuleKind.BILL -> {
                        val recBillId = "rb_${rule.id}_$key"
                        if (!addedIds.contains(recBillId)) {
                            addedIds.add(recBillId)
                            syntheticItems += CalendarItem(
                                id = recBillId,
                                dateKey = key,
                                itemType = CalendarItemType.BILL.name,
                                title = rule.label,
                                amountCents = rule.amountCents,
                                completed = false,
                                skipped = false,
                                notes = rule.notes.ifBlank { CalendarDateUtils.describePaydayRule(rule) },
                            )
                        }
                    }
                }
            }
        }

        return rawItems + syntheticItems
    }

    fun sortDayItems(items: List<CalendarItem>): List<CalendarItem> {
        val order = mapOf(
            CalendarItemType.INCOME to 0,
            CalendarItemType.BILL to 1,
            CalendarItemType.APPOINTMENT to 2,
            CalendarItemType.REMINDER to 3,
            CalendarItemType.SHOPPING to 4,
            CalendarItemType.EXPENSE to 5,
            CalendarItemType.TODO to 6,
            CalendarItemType.NOTE to 7,
        )
        return items.sortedWith(
            compareBy<CalendarItem> { it.skipped }
                .thenBy { order[it.typeEnum()] ?: 99 }
                .thenBy { it.completed }
                .thenBy { it.reminderTime }
                .thenBy { it.title.lowercase() }
        )
    }

    fun computeMonthTally(
        year: Int,
        month: Int,
        rules: List<PaydayRule>,
        items: List<CalendarItem>,
        includeShoppingInCushion: Boolean = true,
    ): PaydayTallySummary {
        val monthPrefix = String.format(Locale.US, "%04d-%02d-", year, month)
        val monthItems = items.filter { it.dateKey.startsWith(monthPrefix) }
        return buildSummary(
            label = CalendarDateUtils.monthYearTitle(year, month),
            scopedItems = monthItems,
            includeShoppingInCushion = includeShoppingInCushion,
        )
    }

    fun computeActivePaydayTally(
        selectedDate: CalendarDate,
        rules: List<PaydayRule>,
        items: List<CalendarItem>,
        includeShoppingInCushion: Boolean = true,
    ): PaydayTallySummary {
        val activePaydayRules = rules.filter {
            it.active && it.kindEnum() == RecurringRuleKind.PAYDAY
        }
        if (activePaydayRules.isEmpty()) {
            return computeMonthTally(
                year = selectedDate.year,
                month = selectedDate.month,
                rules = rules,
                items = items,
                includeShoppingInCushion = includeShoppingInCushion,
            ).copy(
                periodLabel = "${CalendarDateUtils.monthYearTitle(selectedDate.year, selectedDate.month)} Tally"
            )
        }

        val scanStart = CalendarDateUtils.addDays(selectedDate, -45)
        val paydayDates = mutableListOf<Pair<CalendarDate, List<PaydayRule>>>()
        for (offset in 0..90) {
            val d = CalendarDateUtils.addDays(scanStart, offset)
            val matched = activePaydayRules.filter { CalendarDateUtils.matchesPaydayRule(d, it) }
            if (matched.isNotEmpty()) {
                paydayDates += d to matched
            }
        }

        val currentCycle = paydayDates.lastOrNull { it.first <= selectedDate }
            ?: return computeMonthTally(
                year = selectedDate.year,
                month = selectedDate.month,
                rules = rules,
                items = items,
                includeShoppingInCushion = includeShoppingInCushion,
            ).copy(
                periodLabel = "${CalendarDateUtils.monthYearTitle(selectedDate.year, selectedDate.month)} Tally"
            )

        val cycleStart = currentCycle.first
        val nextCycleStart = paydayDates.firstOrNull { it.first > cycleStart }?.first
            ?: CalendarDateUtils.addDays(cycleStart, 31)

        val cycleStartKey = cycleStart.toDateKey()
        val nextCycleKey = nextCycleStart.toDateKey()

        val cycleItems = items.filter { it.dateKey >= cycleStartKey && it.dateKey < nextCycleKey }
        val paydayNames = currentCycle.second.joinToString(" + ") { it.label }
        val label = "$paydayNames (${cycleStart.month}/${cycleStart.day})"

        return buildSummary(
            label = label,
            scopedItems = cycleItems,
            includeShoppingInCushion = includeShoppingInCushion,
        )
    }

    fun buildSummary(
        label: String,
        scopedItems: List<CalendarItem>,
        includeShoppingInCushion: Boolean = true,
    ): PaydayTallySummary {
        val activeItems = scopedItems.filter { !it.skipped }

        val incomeItems = activeItems.filter { it.typeEnum() == CalendarItemType.INCOME }
        val paydayBase = incomeItems
            .filter { it.id.startsWith("pr_") }
            .sumOf { it.amountCents }
        val extraAdded = incomeItems
            .filter { !it.id.startsWith("pr_") }
            .sumOf { it.amountCents }

        val bills = activeItems.filter { it.typeEnum() == CalendarItemType.BILL }
        val billsPaid = bills.filter { it.completed }.sumOf { it.amountCents }
        val billsUnpaid = bills.filter { !it.completed }.sumOf { it.amountCents }

        val manualSpent = activeItems
            .filter { it.typeEnum() == CalendarItemType.EXPENSE }
            .sumOf { it.amountCents }

        val shoppingItems = activeItems.filter { it.typeEnum() == CalendarItemType.SHOPPING }
        val shoppingTotal = shoppingItems.sumOf { it.effectiveTotalCents() }
        val shoppingUnchecked = shoppingItems
            .filter { !it.completed }
            .sumOf { it.effectiveTotalCents() }

        return PaydayTallySummary(
            periodLabel = label,
            paydayBaseCents = paydayBase,
            extraAddedCents = extraAdded,
            billsPaidCents = billsPaid,
            billsUnpaidCents = billsUnpaid,
            manualSpentCents = manualSpent,
            shoppingTotalCents = shoppingTotal,
            shoppingUncheckedCents = shoppingUnchecked,
            includeShoppingInCushion = includeShoppingInCushion,
        )
    }
}
