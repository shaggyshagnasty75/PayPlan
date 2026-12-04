package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface PayPlanDao {

    @Query("SELECT * FROM payday_rules ORDER BY label ASC")
    fun observePaydayRules(): Flow<List<PaydayRuleEntity>>

    @Query("SELECT * FROM payday_bills ORDER BY title ASC")
    fun observePaydayBills(): Flow<List<PaydayBillEntity>>

    @Query("SELECT * FROM calendar_items ORDER BY dateKey ASC, title ASC")
    fun observeCalendarItems(): Flow<List<CalendarItemEntity>>

    @Query("SELECT * FROM payday_rules ORDER BY label ASC")
    suspend fun getAllPaydayRules(): List<PaydayRuleEntity>

    @Query("SELECT * FROM payday_bills ORDER BY title ASC")
    suspend fun getAllPaydayBills(): List<PaydayBillEntity>

    @Query("SELECT * FROM calendar_items ORDER BY dateKey ASC, title ASC")
    suspend fun getAllCalendarItems(): List<CalendarItemEntity>

    @Query("SELECT * FROM calendar_items WHERE dateKey = :dateKey ORDER BY title ASC")
    suspend fun getCalendarItemsForDate(dateKey: String): List<CalendarItemEntity>

    @Query("SELECT COUNT(*) FROM payday_rules")
    suspend fun countPaydayRules(): Int

    @Query("SELECT COUNT(*) FROM calendar_items")
    suspend fun countCalendarItems(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPaydayRule(rule: PaydayRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPaydayRules(rules: List<PaydayRuleEntity>)

    @Query("DELETE FROM payday_rules WHERE id = :ruleId")
    suspend fun deletePaydayRuleById(ruleId: String)

    @Query("DELETE FROM payday_bills WHERE paydayRuleId = :ruleId")
    suspend fun deletePaydayBillsForRule(ruleId: String)

    @Transaction
    suspend fun deleteRuleAndLinkedBills(ruleId: String) {
        deletePaydayBillsForRule(ruleId)
        deletePaydayRuleById(ruleId)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPaydayBill(bill: PaydayBillEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPaydayBills(bills: List<PaydayBillEntity>)

    @Query("DELETE FROM payday_bills WHERE id = :billId")
    suspend fun deletePaydayBillById(billId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCalendarItem(item: CalendarItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCalendarItems(items: List<CalendarItemEntity>)

    @Query("SELECT * FROM calendar_items WHERE id = :itemId LIMIT 1")
    suspend fun getCalendarItemById(itemId: String): CalendarItemEntity?

    @Query("UPDATE calendar_items SET completed = :completed, updatedAtMillis = :updatedAtMillis WHERE id = :itemId")
    suspend fun updateItemCompleted(itemId: String, completed: Boolean, updatedAtMillis: Long)

    @Query("UPDATE calendar_items SET skipped = :skipped, updatedAtMillis = :updatedAtMillis WHERE id = :itemId")
    suspend fun updateItemSkipped(itemId: String, skipped: Boolean, updatedAtMillis: Long)

    @Query(
        "UPDATE calendar_items SET dateKey = :dateKey, itemType = :itemType, title = :title, " +
            "amountCents = :amountCents, quantity = :quantity, unitCostCents = :unitCostCents, " +
            "completed = :completed, skipped = :skipped, notes = :notes, " +
            "reminderEnabled = :reminderEnabled, reminderTime = :reminderTime, updatedAtMillis = :updatedAtMillis " +
            "WHERE id = :itemId"
    )
    suspend fun updateCalendarItemFull(
        itemId: String,
        dateKey: String,
        itemType: String,
        title: String,
        amountCents: Long,
        quantity: Double,
        unitCostCents: Long,
        completed: Boolean,
        skipped: Boolean,
        notes: String,
        reminderEnabled: Boolean,
        reminderTime: String,
        updatedAtMillis: Long,
    )

    @Query("DELETE FROM calendar_items WHERE id = :itemId")
    suspend fun deleteCalendarItemById(itemId: String)

    @Query("DELETE FROM calendar_items WHERE id IN (:itemIds)")
    suspend fun deleteCalendarItemsByIds(itemIds: List<String>)

    @Query("DELETE FROM payday_rules")
    suspend fun clearAllPaydayRules()

    @Query("DELETE FROM payday_bills")
    suspend fun clearAllPaydayBills()

    @Query("DELETE FROM calendar_items")
    suspend fun clearAllCalendarItems()

    @Transaction
    suspend fun insertSampleSeed(
        rules: List<PaydayRuleEntity>,
        bills: List<PaydayBillEntity>,
        items: List<CalendarItemEntity>,
    ) {
        upsertPaydayRules(rules)
        upsertPaydayBills(bills)
        upsertCalendarItems(items)
    }

    @Transaction
    suspend fun replaceAllFromBackup(
        rules: List<PaydayRuleEntity>,
        bills: List<PaydayBillEntity>,
        items: List<CalendarItemEntity>,
    ) {
        clearAllPaydayBills()
        clearAllPaydayRules()
        clearAllCalendarItems()
        if (rules.isNotEmpty()) upsertPaydayRules(rules)
        if (bills.isNotEmpty()) upsertPaydayBills(bills)
        if (items.isNotEmpty()) upsertCalendarItems(items)
    }

    @Transaction
    suspend fun mergeFromBackup(
        rules: List<PaydayRuleEntity>,
        bills: List<PaydayBillEntity>,
        items: List<CalendarItemEntity>,
    ) {
        if (rules.isNotEmpty()) upsertPaydayRules(rules)
        if (bills.isNotEmpty()) upsertPaydayBills(bills)
        if (items.isNotEmpty()) upsertCalendarItems(items)
    }

    @Transaction
    suspend fun carryItems(
        newItems: List<CalendarItemEntity>,
        deleteSourceIds: List<String>,
    ) {
        if (newItems.isNotEmpty()) upsertCalendarItems(newItems)
        if (deleteSourceIds.isNotEmpty()) deleteCalendarItemsByIds(deleteSourceIds)
    }
}
