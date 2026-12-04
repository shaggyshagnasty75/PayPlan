package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.model.CalendarItem
import com.example.model.CalendarItemType
import com.example.model.PaydayRule
import com.example.model.PaydayTallySummary
import com.example.model.RecurringRuleKind

enum class MessagesLaunchOutcome {
    OPENED_GOOGLE_MESSAGES,
    OPENED_DEFAULT_SMS,
    OPENED_SHARE_SHEET,
    COPIED_AND_SHARED_FALLBACK,
}

object MessagesTextFormatter {

    private const val GOOGLE_MESSAGES_PACKAGE = "com.google.android.apps.messaging"

    fun buildSummaryMessage(
        viewedYear: Int,
        viewedMonth: Int,
        monthTally: PaydayTallySummary,
        rules: List<PaydayRule>,
        monthMergedItems: List<CalendarItem>,
        referenceDate: CalendarDate = CalendarDateUtils.today(),
    ): String {
        val refKey = referenceDate.toDateKey()
        val activePaydays = rules.filter { it.active && it.kindEnum() == RecurringRuleKind.PAYDAY }
        val activeItems = monthMergedItems.filter { !it.skipped }
        val upcomingBills = activeItems
            .filter { it.typeEnum() == CalendarItemType.BILL && !it.completed }
            .sortedWith(compareBy<CalendarItem> { it.dateKey }.thenBy { it.title.lowercase() })
        val shoppingItems = activeItems.filter { it.typeEnum() == CalendarItemType.SHOPPING }
        val upcomingAppointments = activeItems
            .filter {
                (it.typeEnum() == CalendarItemType.APPOINTMENT || it.typeEnum() == CalendarItemType.REMINDER) &&
                    !it.completed &&
                    it.dateKey >= refKey
            }
            .sortedWith(compareBy<CalendarItem> { it.dateKey }.thenBy { it.reminderTime })

        return buildString {
            appendLine("PayPlan Budget (${CalendarDateUtils.monthYearTitle(viewedYear, viewedMonth)})")
            appendLine("Leftover Cushion (Month Net): ${CalendarDateUtils.formatCurrency(monthTally.leftoverCushionCents)}")
            appendLine(
                "Total Income: ${CalendarDateUtils.formatCurrency(monthTally.totalAddedCents)} | " +
                    "Bills: ${CalendarDateUtils.formatCurrency(monthTally.allBillsCents)} " +
                    "(${CalendarDateUtils.formatCurrency(monthTally.billsPaidCents)} paid, " +
                    "${CalendarDateUtils.formatCurrency(monthTally.billsUnpaidCents)} left)"
            )
            if (monthTally.shoppingTotalCents > 0L) {
                appendLine(
                    "Shopping Rough Est: ${CalendarDateUtils.formatCurrency(monthTally.shoppingTotalCents)} " +
                        "(${CalendarDateUtils.formatCurrency(monthTally.shoppingUncheckedCents)} remaining)"
                )
            }

            if (activePaydays.isNotEmpty()) {
                appendLine()
                appendLine("Paydays:")
                activePaydays.take(5).forEach { rule ->
                    val amt = if (rule.amountCents > 0L) {
                        " (${CalendarDateUtils.formatCurrency(rule.amountCents)})"
                    } else {
                        ""
                    }
                    appendLine("- ${rule.label}$amt: ${CalendarDateUtils.describePaydayRule(rule)}")
                }
            }

            if (upcomingBills.isNotEmpty()) {
                appendLine()
                appendLine("Upcoming Red Bills (${upcomingBills.size}):")
                upcomingBills.take(8).forEach { bill ->
                    val amt = if (bill.amountCents > 0L) {
                        " ${CalendarDateUtils.formatCurrency(bill.amountCents)}"
                    } else {
                        ""
                    }
                    appendLine("- ${bill.dateKey}: ${bill.title}$amt")
                }
                if (upcomingBills.size > 8) {
                    appendLine("  (+${upcomingBills.size - 8} more bills)")
                }
            }

            if (shoppingItems.isNotEmpty()) {
                appendLine()
                appendLine("Shopping Rough Est (${shoppingItems.size} items): ${CalendarDateUtils.formatCurrency(monthTally.shoppingTotalCents)}")
            }

            if (upcomingAppointments.isNotEmpty()) {
                appendLine()
                appendLine("Appointments & Reminders (${upcomingAppointments.size}):")
                upcomingAppointments.take(6).forEach { appt ->
                    val timePart = if (appt.reminderTime.isNotBlank()) {
                        " at ${CalendarDateUtils.formatTime12Hour(appt.reminderTime)}"
                    } else {
                        ""
                    }
                    val notePart = if (appt.notes.isNotBlank()) " — ${appt.notes}" else ""
                    appendLine("- ${appt.dateKey}$timePart: ${appt.title}$notePart")
                }
            }
        }.trim()
    }

    fun buildDayMessage(
        date: CalendarDate,
        dayItems: List<CalendarItem>,
        monthTally: PaydayTallySummary? = null,
        onlyShopping: Boolean = false,
    ): String {
        val active = dayItems.filter { !it.skipped }
        val shopping = active.filter { it.typeEnum() == CalendarItemType.SHOPPING }

        if (onlyShopping && shopping.isNotEmpty()) {
            return formatShoppingListBlock(date, shopping)
        }

        val income = active.filter { it.typeEnum() == CalendarItemType.INCOME }
        val bills = active.filter { it.typeEnum() == CalendarItemType.BILL }
        val appts = active.filter {
            it.typeEnum() == CalendarItemType.APPOINTMENT || it.typeEnum() == CalendarItemType.REMINDER
        }
        val todos = active.filter { it.typeEnum() == CalendarItemType.TODO }
        val notes = active.filter { it.typeEnum() == CalendarItemType.NOTE }
        val expenses = active.filter { it.typeEnum() == CalendarItemType.EXPENSE }

        return buildString {
            appendLine("PayPlan • ${CalendarDateUtils.friendlyDateLabel(date)}")
            if (monthTally != null) {
                appendLine("Month Cushion: ${CalendarDateUtils.formatCurrency(monthTally.leftoverCushionCents)}")
            }

            if (income.isNotEmpty()) {
                appendLine()
                appendLine("Paydays / Income:")
                income.forEach { item ->
                    val status = if (item.completed) "[Received]" else "[Scheduled]"
                    appendLine("- $status ${item.title}: +${CalendarDateUtils.formatCurrency(item.amountCents)}")
                }
            }

            if (bills.isNotEmpty()) {
                appendLine()
                appendLine("Bills (${bills.count { !it.completed }} due):")
                bills.forEach { bill ->
                    val mark = if (bill.completed) "[PAID]" else "[DUE]"
                    val amt = if (bill.amountCents > 0L) " ${CalendarDateUtils.formatCurrency(bill.amountCents)}" else ""
                    appendLine("- $mark ${bill.title}$amt")
                }
            }

            if (shopping.isNotEmpty()) {
                appendLine()
                appendLine(formatShoppingItemsBody(shopping))
            }

            if (appts.isNotEmpty()) {
                appendLine()
                appendLine("Appointments & Reminders:")
                appts.forEach { appt ->
                    val mark = if (appt.completed) "[x]" else "[ ]"
                    val time = if (appt.reminderTime.isNotBlank()) " ${CalendarDateUtils.formatTime12Hour(appt.reminderTime)}" else ""
                    val note = if (appt.notes.isNotBlank()) " (${appt.notes})" else ""
                    appendLine("- $mark$time ${appt.title}$note")
                }
            }

            if (todos.isNotEmpty()) {
                appendLine()
                appendLine("To-Do List:")
                todos.forEach { todo ->
                    val mark = if (todo.completed) "[x]" else "[ ]"
                    appendLine("- $mark ${todo.title}")
                }
            }

            if (expenses.isNotEmpty()) {
                appendLine()
                appendLine("Extra Spend:")
                expenses.forEach { exp ->
                    appendLine("- ${exp.title}: -${CalendarDateUtils.formatCurrency(exp.amountCents)}")
                }
            }

            if (notes.isNotEmpty()) {
                appendLine()
                appendLine("Notes:")
                notes.forEach { note ->
                    val extra = if (note.notes.isNotBlank()) " — ${note.notes}" else ""
                    appendLine("- ${note.title}$extra")
                }
            }

            if (active.isEmpty()) {
                appendLine("No items scheduled for this date.")
            }
        }.trim()
    }

    private fun formatShoppingListBlock(date: CalendarDate, shopping: List<CalendarItem>): String =
        buildString {
            appendLine("Shopping List • ${CalendarDateUtils.friendlyDateLabel(date)}")
            appendLine()
            append(formatShoppingItemsBody(shopping))
        }.trim()

    private fun formatShoppingItemsBody(shopping: List<CalendarItem>): String {
        val total = shopping.sumOf { it.effectiveTotalCents() }
        val remaining = shopping.filter { !it.completed }.sumOf { it.effectiveTotalCents() }
        return buildString {
            appendLine("Shopping List (${shopping.size}):")
            shopping.forEach { item ->
                val mark = if (item.completed) "[x]" else "[ ]"
                val qty = CalendarDateUtils.formatQuantity(item.quantity)
                val unit = item.effectiveUnitCostCents()
                val lineTotal = item.effectiveTotalCents()
                val costStr = when {
                    unit > 0L -> " @ ${CalendarDateUtils.formatCurrency(unit)} = ${CalendarDateUtils.formatCurrency(lineTotal)}"
                    lineTotal > 0L -> " = ${CalendarDateUtils.formatCurrency(lineTotal)}"
                    else -> ""
                }
                appendLine("- $mark $qty x ${item.title}$costStr")
            }
            appendLine("Rough Estimate Total: ${CalendarDateUtils.formatCurrency(total)}")
            if (remaining != total) {
                appendLine("Remaining (Unchecked): ${CalendarDateUtils.formatCurrency(remaining)}")
            }
        }.trim()
    }

    fun launchGoogleMessages(
        context: Context,
        phoneNumber: String,
        messageBody: String,
    ): MessagesLaunchOutcome {
        val cleanPhone = phoneNumber.filter { it.isDigit() || it == '+' }.trim()
        val smsUri = if (cleanPhone.isNotEmpty()) {
            Uri.parse("smsto:${Uri.encode(cleanPhone)}")
        } else {
            Uri.parse("smsto:")
        }

        val googleIntent = Intent(Intent.ACTION_SENDTO, smsUri).apply {
            `package` = GOOGLE_MESSAGES_PACKAGE
            putExtra("sms_body", messageBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pm = context.packageManager
        if (googleIntent.resolveActivity(pm) != null) {
            context.startActivity(googleIntent)
            return MessagesLaunchOutcome.OPENED_GOOGLE_MESSAGES
        }

        val genericSmsIntent = Intent(Intent.ACTION_SENDTO, smsUri).apply {
            putExtra("sms_body", messageBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (genericSmsIntent.resolveActivity(pm) != null) {
            context.startActivity(genericSmsIntent)
            return MessagesLaunchOutcome.OPENED_DEFAULT_SMS
        }

        return shareTextAnywhere(context, messageBody, copyFirst = true)
    }

    fun shareTextAnywhere(
        context: Context,
        messageBody: String,
        copyFirst: Boolean = false,
    ): MessagesLaunchOutcome {
        if (copyFirst) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("PayPlan Summary", messageBody))
        }
        val shareIntent = Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, messageBody)
            },
            "Share PayPlan List",
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (shareIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(shareIntent)
            return if (copyFirst) {
                MessagesLaunchOutcome.COPIED_AND_SHARED_FALLBACK
            } else {
                MessagesLaunchOutcome.OPENED_SHARE_SHEET
            }
        }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("PayPlan Summary", messageBody))
        return MessagesLaunchOutcome.COPIED_AND_SHARED_FALLBACK
    }
}
