package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.CalendarItem
import com.example.model.PaydayBillTemplate
import com.example.model.PaydayRule
import com.example.model.RecurringRuleKind

@Entity(tableName = "payday_rules")
data class PaydayRuleEntity(
    @PrimaryKey val id: String,
    val label: String,
    val amountCents: Long,
    val ruleKind: String = RecurringRuleKind.PAYDAY.name,
    val scheduleType: String,
    val dayOfMonth: Long,
    val nthOrdinal: Long,
    val dayOfWeek: Long,
    val anchorDate: String,
    val notes: String = "",
    val active: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Entity(tableName = "payday_bills")
data class PaydayBillEntity(
    @PrimaryKey val id: String,
    val paydayRuleId: String,
    val title: String,
    val amountCents: Long,
    val notes: String,
    val active: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Entity(tableName = "calendar_items")
data class CalendarItemEntity(
    @PrimaryKey val id: String,
    val dateKey: String,
    val itemType: String,
    val title: String,
    val amountCents: Long,
    val quantity: Double = 1.0,
    val unitCostCents: Long = 0L,
    val completed: Boolean,
    val skipped: Boolean = false,
    val notes: String,
    val reminderEnabled: Boolean,
    val reminderTime: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

fun PaydayRuleEntity.toDomain(): PaydayRule = PaydayRule(
    id = id,
    label = label,
    amountCents = amountCents,
    ruleKind = ruleKind,
    scheduleType = scheduleType,
    dayOfMonth = dayOfMonth,
    nthOrdinal = nthOrdinal,
    dayOfWeek = dayOfWeek,
    anchorDate = anchorDate,
    notes = notes,
    active = active,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
)

fun PaydayBillEntity.toDomain(): PaydayBillTemplate = PaydayBillTemplate(
    id = id,
    paydayRuleId = paydayRuleId,
    title = title,
    amountCents = amountCents,
    notes = notes,
    active = active,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
)

fun CalendarItemEntity.toDomain(): CalendarItem = CalendarItem(
    id = id,
    dateKey = dateKey,
    itemType = itemType,
    title = title,
    amountCents = amountCents,
    quantity = quantity,
    unitCostCents = unitCostCents,
    completed = completed,
    skipped = skipped,
    notes = notes,
    reminderEnabled = reminderEnabled,
    reminderTime = reminderTime,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
)
