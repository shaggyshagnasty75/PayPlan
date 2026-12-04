package com.example.data

import android.content.Context
import com.example.data.local.CalendarItemEntity
import com.example.data.local.PayPlanDao
import com.example.data.local.PayPlanDatabase
import com.example.data.local.PayPlanPrefs
import com.example.data.local.PaydayBillEntity
import com.example.data.local.PaydayRuleEntity
import com.example.data.local.SampleDataSeeder
import com.example.data.local.toDomain
import com.example.model.CalendarItem
import com.example.model.CalendarItemType
import com.example.model.PaydayBillTemplate
import com.example.model.PaydayRule
import com.example.model.PaydayScheduleType
import com.example.model.RecurringRuleKind
import com.example.reminders.PinnedNotificationManager
import com.example.util.CalendarDateUtils
import com.example.widget.PayPlanWidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.roundToLong

class PayPlanRepository(
    private val appContext: Context,
    private val dao: PayPlanDao = PayPlanDatabase.getInstance(appContext).payPlanDao(),
) {
    private val seedMutex = Mutex()

    @Volatile
    private var seeded = false

    private suspend fun ensureSeeded() {
        if (seeded) return
        seedMutex.withLock {
            if (!seeded) {
                withContext(Dispatchers.IO) {
                    SampleDataSeeder.seedIfNeeded(appContext, dao)
                }
                seeded = true
            }
        }
    }

    private suspend fun notifyConsumers() {
        PayPlanWidgetUpdater.refreshAll(appContext)
        withContext(Dispatchers.IO) {
            PinnedNotificationManager.refreshAllPinned(appContext, dao)
        }
    }

    fun observePaydayRules(): Flow<List<PaydayRule>> = flow {
        ensureSeeded()
        emitAll(
            dao.observePaydayRules().map { entities ->
                entities.map { it.toDomain() }
            }
        )
    }

    fun observePaydayBills(): Flow<List<PaydayBillTemplate>> = flow {
        ensureSeeded()
        emitAll(
            dao.observePaydayBills().map { entities ->
                entities.map { it.toDomain() }
            }
        )
    }

    fun observeCalendarItems(): Flow<List<CalendarItem>> = flow {
        ensureSeeded()
        emitAll(
            dao.observeCalendarItems().map { entities ->
                entities.map { it.toDomain() }
            }
        )
    }

    suspend fun getSnapshotForDate(dateKey: String): Triple<List<PaydayRule>, List<PaydayBillTemplate>, List<CalendarItem>> {
        ensureSeeded()
        return withContext(Dispatchers.IO) {
            Triple(
                dao.getAllPaydayRules().map { it.toDomain() },
                dao.getAllPaydayBills().map { it.toDomain() },
                dao.getAllCalendarItems().map { it.toDomain() },
            )
        }
    }

    suspend fun addPaydayRule(
        label: String,
        amountCents: Long,
        scheduleType: PaydayScheduleType,
        dayOfMonth: Long,
        nthOrdinal: Long,
        dayOfWeek: Long,
        anchorDate: String,
        ruleKind: RecurringRuleKind = RecurringRuleKind.PAYDAY,
        notes: String = "",
        active: Boolean = true,
    ): Result<String> {
        return try {
            ensureSeeded()
            val cleanLabel = label.trim().take(60)
            require(cleanLabel.isNotEmpty()) { "Rule label is required." }
            require(amountCents in 0L..10_000_000_000L) { "Amount out of bounds." }
            require(dayOfMonth in 1L..31L) { "Day of month must be 1..31." }
            require(nthOrdinal in 1L..5L) { "Ordinal must be 1..5." }
            require(dayOfWeek in 1L..7L) { "Day of week must be 1..7." }
            require(CalendarDateUtils.parseDateKey(anchorDate) != null) { "Invalid anchor date." }

            val now = System.currentTimeMillis()
            val id = UUID.randomUUID().toString()
            val entity = PaydayRuleEntity(
                id = id,
                label = cleanLabel,
                amountCents = amountCents,
                ruleKind = ruleKind.name,
                scheduleType = scheduleType.name,
                dayOfMonth = dayOfMonth,
                nthOrdinal = nthOrdinal,
                dayOfWeek = dayOfWeek,
                anchorDate = anchorDate,
                notes = notes.trim().take(300),
                active = active,
                createdAtMillis = now,
                updatedAtMillis = now,
            )
            withContext(Dispatchers.IO) {
                dao.upsertPaydayRule(entity)
            }
            notifyConsumers()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePaydayRule(
        ruleId: String,
        label: String,
        amountCents: Long,
        scheduleType: PaydayScheduleType,
        dayOfMonth: Long,
        nthOrdinal: Long,
        dayOfWeek: Long,
        anchorDate: String,
        active: Boolean,
        ruleKind: RecurringRuleKind = RecurringRuleKind.PAYDAY,
        notes: String = "",
        createdAtMillis: Long = System.currentTimeMillis(),
    ): Result<Unit> {
        return try {
            ensureSeeded()
            require(ruleId.isNotBlank()) { "Rule ID is required." }
            val cleanLabel = label.trim().take(60)
            require(cleanLabel.isNotEmpty()) { "Rule label is required." }
            require(amountCents in 0L..10_000_000_000L) { "Amount out of bounds." }
            require(dayOfMonth in 1L..31L) { "Day of month must be 1..31." }
            require(nthOrdinal in 1L..5L) { "Ordinal must be 1..5." }
            require(dayOfWeek in 1L..7L) { "Day of week must be 1..7." }
            require(CalendarDateUtils.parseDateKey(anchorDate) != null) { "Invalid anchor date." }

            val now = System.currentTimeMillis()
            val entity = PaydayRuleEntity(
                id = ruleId,
                label = cleanLabel,
                amountCents = amountCents,
                ruleKind = ruleKind.name,
                scheduleType = scheduleType.name,
                dayOfMonth = dayOfMonth,
                nthOrdinal = nthOrdinal,
                dayOfWeek = dayOfWeek,
                anchorDate = anchorDate,
                notes = notes.trim().take(300),
                active = active,
                createdAtMillis = if (createdAtMillis > 0L) createdAtMillis else now,
                updatedAtMillis = now,
            )
            withContext(Dispatchers.IO) {
                dao.upsertPaydayRule(entity)
            }
            notifyConsumers()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePaydayRule(ruleId: String): Result<Pair<PaydayRule, List<PaydayBillTemplate>>> {
        return try {
            ensureSeeded()
            require(ruleId.isNotBlank()) { "Rule ID is required." }
            val deletedSnapshot = withContext(Dispatchers.IO) {
                val rule = dao.getAllPaydayRules().firstOrNull { it.id == ruleId }?.toDomain()
                val bills = dao.getAllPaydayBills().filter { it.paydayRuleId == ruleId }.map { it.toDomain() }
                dao.deleteRuleAndLinkedBills(ruleId)
                rule to bills
            }
            notifyConsumers()
            val rule = deletedSnapshot.first ?: return Result.failure(IllegalStateException("Rule not found"))
            Result.success(rule to deletedSnapshot.second)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreRuleAndLinkedBills(
        rule: PaydayRule,
        linkedBills: List<PaydayBillTemplate>,
    ): Result<Unit> {
        return try {
            ensureSeeded()
            withContext(Dispatchers.IO) {
                dao.upsertPaydayRule(
                    PaydayRuleEntity(
                        id = rule.id,
                        label = rule.label,
                        amountCents = rule.amountCents,
                        ruleKind = rule.ruleKind,
                        scheduleType = rule.scheduleType,
                        dayOfMonth = rule.dayOfMonth,
                        nthOrdinal = rule.nthOrdinal,
                        dayOfWeek = rule.dayOfWeek,
                        anchorDate = rule.anchorDate,
                        notes = rule.notes,
                        active = rule.active,
                        createdAtMillis = rule.createdAtMillis,
                        updatedAtMillis = System.currentTimeMillis(),
                    )
                )
                if (linkedBills.isNotEmpty()) {
                    dao.upsertPaydayBills(
                        linkedBills.map { b ->
                            PaydayBillEntity(
                                id = b.id,
                                paydayRuleId = b.paydayRuleId,
                                title = b.title,
                                amountCents = b.amountCents,
                                notes = b.notes,
                                active = b.active,
                                createdAtMillis = b.createdAtMillis,
                                updatedAtMillis = System.currentTimeMillis(),
                            )
                        }
                    )
                }
            }
            notifyConsumers()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addCalendarItem(
        dateKey: String,
        itemType: CalendarItemType,
        title: String,
        amountCents: Long,
        quantity: Double = 1.0,
        unitCostCents: Long = 0L,
        completed: Boolean = false,
        skipped: Boolean = false,
        notes: String = "",
        reminderEnabled: Boolean = false,
        reminderTime: String = "",
        explicitId: String? = null,
    ): Result<String> {
        return try {
            ensureSeeded()
            val cleanTitle = title.trim().take(120)
            val cleanNotes = notes.trim().take(500)
            val cleanTime = normalizeReminderTime(reminderTime)
            require(CalendarDateUtils.parseDateKey(dateKey) != null) { "Invalid date key." }
            require(cleanTitle.isNotEmpty()) { "Title cannot be empty." }
            val safeQty = quantity.coerceIn(0.01, 99999.0)
            val safeUnitCost = unitCostCents.coerceIn(0L, 10_000_000_000L)
            val effectiveAmount = if (itemType == CalendarItemType.SHOPPING && safeUnitCost > 0L) {
                (safeQty * safeUnitCost).roundToLong().coerceIn(0L, 10_000_000_000L)
            } else {
                amountCents.coerceIn(0L, 10_000_000_000L)
            }

            val now = System.currentTimeMillis()
            val id = explicitId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
            val entity = CalendarItemEntity(
                id = id,
                dateKey = dateKey,
                itemType = itemType.name,
                title = cleanTitle,
                amountCents = effectiveAmount,
                quantity = safeQty,
                unitCostCents = safeUnitCost,
                completed = completed,
                skipped = skipped,
                notes = cleanNotes,
                reminderEnabled = reminderEnabled && cleanTime.isNotEmpty(),
                reminderTime = cleanTime,
                createdAtMillis = now,
                updatedAtMillis = now,
            )
            withContext(Dispatchers.IO) {
                dao.upsertCalendarItem(entity)
            }
            notifyConsumers()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateCalendarItemFull(
        itemId: String,
        dateKey: String,
        itemType: CalendarItemType,
        title: String,
        amountCents: Long,
        quantity: Double = 1.0,
        unitCostCents: Long = 0L,
        completed: Boolean = false,
        skipped: Boolean = false,
        notes: String = "",
        reminderEnabled: Boolean = false,
        reminderTime: String = "",
    ): Result<Unit> {
        return try {
            ensureSeeded()
            require(itemId.isNotBlank()) { "Item ID is required." }
            require(CalendarDateUtils.parseDateKey(dateKey) != null) { "Invalid date key." }
            val cleanTitle = title.trim().take(120)
            val cleanNotes = notes.trim().take(500)
            val cleanTime = normalizeReminderTime(reminderTime)
            require(cleanTitle.isNotEmpty()) { "Title cannot be empty." }
            val safeQty = quantity.coerceIn(0.01, 99999.0)
            val safeUnitCost = unitCostCents.coerceIn(0L, 10_000_000_000L)
            val effectiveAmount = if (itemType == CalendarItemType.SHOPPING && safeUnitCost > 0L) {
                (safeQty * safeUnitCost).roundToLong().coerceIn(0L, 10_000_000_000L)
            } else {
                amountCents.coerceIn(0L, 10_000_000_000L)
            }

            val now = System.currentTimeMillis()
            withContext(Dispatchers.IO) {
                val existing = dao.getCalendarItemById(itemId)
                if (existing != null) {
                    dao.updateCalendarItemFull(
                        itemId = itemId,
                        dateKey = dateKey,
                        itemType = itemType.name,
                        title = cleanTitle,
                        amountCents = effectiveAmount,
                        quantity = safeQty,
                        unitCostCents = safeUnitCost,
                        completed = completed,
                        skipped = skipped,
                        notes = cleanNotes,
                        reminderEnabled = reminderEnabled && cleanTime.isNotEmpty(),
                        reminderTime = cleanTime,
                        updatedAtMillis = now,
                    )
                } else {
                    dao.upsertCalendarItem(
                        CalendarItemEntity(
                            id = itemId,
                            dateKey = dateKey,
                            itemType = itemType.name,
                            title = cleanTitle,
                            amountCents = effectiveAmount,
                            quantity = safeQty,
                            unitCostCents = safeUnitCost,
                            completed = completed,
                            skipped = skipped,
                            notes = cleanNotes,
                            reminderEnabled = reminderEnabled && cleanTime.isNotEmpty(),
                            reminderTime = cleanTime,
                            createdAtMillis = now,
                            updatedAtMillis = now,
                        )
                    )
                }
            }
            notifyConsumers()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreCalendarItem(item: CalendarItem): Result<Unit> {
        return try {
            ensureSeeded()
            val now = System.currentTimeMillis()
            withContext(Dispatchers.IO) {
                dao.upsertCalendarItem(
                    CalendarItemEntity(
                        id = item.id,
                        dateKey = item.dateKey,
                        itemType = item.itemType,
                        title = item.title,
                        amountCents = item.amountCents,
                        quantity = item.quantity,
                        unitCostCents = item.unitCostCents,
                        completed = item.completed,
                        skipped = item.skipped,
                        notes = item.notes,
                        reminderEnabled = item.reminderEnabled,
                        reminderTime = item.reminderTime,
                        createdAtMillis = if (item.createdAtMillis > 0L) item.createdAtMillis else now,
                        updatedAtMillis = now,
                    )
                )
            }
            notifyConsumers()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addRecurringMonthlyBills(
        startDateKey: String,
        monthsCount: Int,
        title: String,
        amountCents: Long,
        notes: String,
        reminderEnabled: Boolean,
        reminderTime: String,
    ): Result<List<String>> {
        return try {
            ensureSeeded()
            val startDate = CalendarDateUtils.parseDateKey(startDateKey)
                ?: throw IllegalArgumentException("Invalid start date.")
            val cleanTitle = title.trim().take(120)
            val cleanNotes = notes.trim().take(500)
            val cleanTime = normalizeReminderTime(reminderTime)
            require(cleanTitle.isNotEmpty()) { "Title cannot be empty." }
            require(amountCents in 0L..10_000_000_000L) { "Amount out of bounds." }

            val now = System.currentTimeMillis()
            val count = monthsCount.coerceIn(1, 12)
            val entities = (0 until count).map { offset ->
                val targetDate = CalendarDateUtils.addMonthsClamped(startDate, offset)
                CalendarItemEntity(
                    id = UUID.randomUUID().toString(),
                    dateKey = targetDate.toDateKey(),
                    itemType = CalendarItemType.BILL.name,
                    title = cleanTitle,
                    amountCents = amountCents,
                    quantity = 1.0,
                    unitCostCents = 0L,
                    completed = false,
                    skipped = false,
                    notes = cleanNotes,
                    reminderEnabled = reminderEnabled && cleanTime.isNotEmpty(),
                    reminderTime = cleanTime,
                    createdAtMillis = now,
                    updatedAtMillis = now,
                )
            }
            withContext(Dispatchers.IO) {
                dao.upsertCalendarItems(entities)
            }
            notifyConsumers()
            Result.success(entities.map { it.id })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleItemCompleted(
        itemId: String,
        completed: Boolean,
    ): Result<Unit> {
        return try {
            ensureSeeded()
            require(itemId.isNotBlank()) { "Item ID is required." }
            withContext(Dispatchers.IO) {
                dao.updateItemCompleted(
                    itemId = itemId,
                    completed = completed,
                    updatedAtMillis = System.currentTimeMillis(),
                )
            }
            notifyConsumers()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleOccurrenceSkipped(
        item: CalendarItem,
        skipped: Boolean,
    ): Result<Unit> {
        return try {
            ensureSeeded()
            val now = System.currentTimeMillis()
            withContext(Dispatchers.IO) {
                val existing = dao.getCalendarItemById(item.id)
                if (existing != null) {
                    dao.updateItemSkipped(item.id, skipped, now)
                } else {
                    dao.upsertCalendarItem(
                        CalendarItemEntity(
                            id = item.id,
                            dateKey = item.dateKey,
                            itemType = item.itemType,
                            title = item.title,
                            amountCents = item.amountCents,
                            quantity = item.quantity,
                            unitCostCents = item.unitCostCents,
                            completed = item.completed,
                            skipped = skipped,
                            notes = item.notes,
                            reminderEnabled = item.reminderEnabled,
                            reminderTime = item.reminderTime,
                            createdAtMillis = now,
                            updatedAtMillis = now,
                        )
                    )
                }
            }
            notifyConsumers()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCalendarItem(itemId: String): Result<CalendarItem?> {
        return try {
            ensureSeeded()
            require(itemId.isNotBlank()) { "Item ID is required." }
            val deleted = withContext(Dispatchers.IO) {
                val existing = dao.getCalendarItemById(itemId)?.toDomain()
                dao.deleteCalendarItemById(itemId)
                existing
            }
            notifyConsumers()
            Result.success(deleted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addPaydayBill(
        paydayRuleId: String,
        title: String,
        amountCents: Long,
        notes: String = "",
    ): Result<String> {
        return try {
            ensureSeeded()
            val cleanTitle = title.trim().take(120)
            val cleanNotes = notes.trim().take(500)
            require(paydayRuleId.isNotBlank()) { "Payday rule ID is required." }
            require(cleanTitle.isNotEmpty()) { "Bill title is required." }
            require(amountCents in 0L..10_000_000_000L) { "Amount out of bounds." }

            val now = System.currentTimeMillis()
            val id = UUID.randomUUID().toString()
            val entity = PaydayBillEntity(
                id = id,
                paydayRuleId = paydayRuleId,
                title = cleanTitle,
                amountCents = amountCents,
                notes = cleanNotes,
                active = true,
                createdAtMillis = now,
                updatedAtMillis = now,
            )
            withContext(Dispatchers.IO) {
                dao.upsertPaydayBill(entity)
            }
            notifyConsumers()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePaydayBill(billId: String): Result<Unit> {
        return try {
            ensureSeeded()
            require(billId.isNotBlank()) { "Payday bill ID is required." }
            withContext(Dispatchers.IO) {
                dao.deletePaydayBillById(billId)
            }
            notifyConsumers()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upsertRecurringOccurrence(
        docId: String,
        dateKey: String,
        itemType: CalendarItemType,
        title: String,
        amountCents: Long,
        notes: String,
        completed: Boolean,
        skipped: Boolean = false,
    ): Result<Unit> {
        return try {
            ensureSeeded()
            val cleanTitle = title.trim().take(120)
            val cleanNotes = notes.trim().take(500)
            require(docId.isNotBlank()) { "Document ID required." }
            require(CalendarDateUtils.parseDateKey(dateKey) != null) { "Invalid date key." }
            require(cleanTitle.isNotEmpty()) { "Title required." }
            require(amountCents in 0L..10_000_000_000L) { "Amount out of bounds." }

            val now = System.currentTimeMillis()
            withContext(Dispatchers.IO) {
                val existing = dao.getCalendarItemById(docId)
                if (existing != null) {
                    dao.updateCalendarItemFull(
                        itemId = docId,
                        dateKey = dateKey,
                        itemType = itemType.name,
                        title = cleanTitle,
                        amountCents = amountCents,
                        quantity = existing.quantity,
                        unitCostCents = existing.unitCostCents,
                        completed = completed,
                        skipped = skipped,
                        notes = cleanNotes,
                        reminderEnabled = existing.reminderEnabled,
                        reminderTime = existing.reminderTime,
                        updatedAtMillis = now,
                    )
                } else {
                    dao.upsertCalendarItem(
                        CalendarItemEntity(
                            id = docId,
                            dateKey = dateKey,
                            itemType = itemType.name,
                            title = cleanTitle,
                            amountCents = amountCents,
                            quantity = 1.0,
                            unitCostCents = 0L,
                            completed = completed,
                            skipped = skipped,
                            notes = cleanNotes,
                            reminderEnabled = false,
                            reminderTime = "",
                            createdAtMillis = now,
                            updatedAtMillis = now,
                        )
                    )
                }
            }
            notifyConsumers()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upsertPaydayBillOccurrence(
        docId: String,
        dateKey: String,
        title: String,
        amountCents: Long,
        notes: String,
        completed: Boolean,
    ): Result<Unit> = upsertRecurringOccurrence(
        docId = docId,
        dateKey = dateKey,
        itemType = CalendarItemType.BILL,
        title = title,
        amountCents = amountCents,
        notes = notes,
        completed = completed,
        skipped = false,
    )

    suspend fun carryItemsToDate(
        sourceItems: List<CalendarItem>,
        targetDateKey: String,
        moveItems: Boolean,
    ): Result<Int> {
        return try {
            ensureSeeded()
            require(CalendarDateUtils.parseDateKey(targetDateKey) != null) { "Invalid target date." }
            if (sourceItems.isEmpty()) return Result.success(0)

            val now = System.currentTimeMillis()
            val carried = sourceItems.map { item ->
                CalendarItemEntity(
                    id = UUID.randomUUID().toString(),
                    dateKey = targetDateKey,
                    itemType = item.itemType,
                    title = item.title,
                    amountCents = item.effectiveTotalCents().let {
                        if (item.typeEnum() == CalendarItemType.SHOPPING && item.effectiveUnitCostCents() > 0L) {
                            (item.quantity * item.effectiveUnitCostCents()).roundToLong()
                        } else {
                            item.amountCents
                        }
                    },
                    quantity = item.quantity,
                    unitCostCents = item.effectiveUnitCostCents(),
                    completed = false,
                    skipped = false,
                    notes = item.notes,
                    reminderEnabled = item.reminderEnabled,
                    reminderTime = item.reminderTime,
                    createdAtMillis = now,
                    updatedAtMillis = now,
                )
            }
            val deleteIds = if (moveItems) {
                sourceItems.filter { !it.isProjectedRecurring() }.map { it.id }
            } else {
                emptyList()
            }
            withContext(Dispatchers.IO) {
                dao.carryItems(carried, deleteIds)
                if (moveItems) {
                    // For projected recurring bills/items moved away, mark the source month's occurrence skipped
                    sourceItems.filter { it.isProjectedRecurring() }.forEach { proj ->
                        dao.upsertCalendarItem(
                            CalendarItemEntity(
                                id = proj.id,
                                dateKey = proj.dateKey,
                                itemType = proj.itemType,
                                title = proj.title,
                                amountCents = proj.amountCents,
                                quantity = proj.quantity,
                                unitCostCents = proj.unitCostCents,
                                completed = false,
                                skipped = true,
                                notes = proj.notes,
                                reminderEnabled = false,
                                reminderTime = "",
                                createdAtMillis = now,
                                updatedAtMillis = now,
                            )
                        )
                    }
                }
            }
            notifyConsumers()
            Result.success(carried.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportBackupJson(): Result<String> {
        return try {
            ensureSeeded()
            val json = withContext(Dispatchers.IO) {
                val rules = dao.getAllPaydayRules()
                val bills = dao.getAllPaydayBills()
                val items = dao.getAllCalendarItems()
                val phone = PayPlanPrefs.getSavedPhoneNumber(appContext)
                val includeShopping = PayPlanPrefs.getIncludeShoppingInCushion(appContext)
                PayPlanBackupManager.encodeBackupJson(
                    rules = rules,
                    bills = bills,
                    items = items,
                    savedPhoneNumber = phone,
                    includeShoppingInCushion = includeShopping,
                )
            }
            Result.success(json)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importBackupJson(
        jsonText: String,
        replaceAll: Boolean = true,
    ): Result<BackupRestoreStats> {
        return try {
            val decoded = withContext(Dispatchers.IO) {
                val parsed = PayPlanBackupManager.decodeBackupJson(jsonText)
                if (replaceAll) {
                    dao.replaceAllFromBackup(
                        rules = parsed.paydayRules,
                        bills = parsed.paydayBills,
                        items = parsed.calendarItems,
                    )
                } else {
                    dao.mergeFromBackup(
                        rules = parsed.paydayRules,
                        bills = parsed.paydayBills,
                        items = parsed.calendarItems,
                    )
                }
                PayPlanPrefs.markSampleSeeded(appContext)
                if (parsed.savedPhoneNumber.isNotEmpty()) {
                    PayPlanPrefs.setSavedPhoneNumber(appContext, parsed.savedPhoneNumber)
                }
                if (replaceAll) {
                    PayPlanPrefs.setIncludeShoppingInCushion(appContext, parsed.includeShoppingInCushion)
                }
                seeded = true
                BackupRestoreStats(
                    rulesCount = parsed.paydayRules.size,
                    paydayBillsCount = parsed.paydayBills.size,
                    calendarItemsCount = parsed.calendarItems.size,
                    replacedExisting = replaceAll,
                )
            }
            notifyConsumers()
            Result.success(decoded)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getSavedPhoneNumber(): String = PayPlanPrefs.getSavedPhoneNumber(appContext)

    fun savePhoneNumber(phone: String) {
        PayPlanPrefs.setSavedPhoneNumber(appContext, phone)
    }

    fun getIncludeShoppingInCushion(): Boolean = PayPlanPrefs.getIncludeShoppingInCushion(appContext)

    suspend fun setIncludeShoppingInCushion(include: Boolean) {
        PayPlanPrefs.setIncludeShoppingInCushion(appContext, include)
        notifyConsumers()
    }

    suspend fun persistSelectedDate(dateKey: String) {
        PayPlanPrefs.setSelectedDateKey(appContext, dateKey)
        CalendarDateUtils.parseDateKey(dateKey)?.let { d ->
            PayPlanPrefs.setWidgetYearMonth(appContext, d.year, d.month)
        }
        PayPlanWidgetUpdater.refreshAll(appContext)
    }

    fun isDatePinned(dateKey: String): Boolean = PayPlanPrefs.isDatePinned(appContext, dateKey)

    suspend fun togglePinDateToShade(dateKey: String): Boolean {
        return if (PayPlanPrefs.isDatePinned(appContext, dateKey)) {
            PinnedNotificationManager.unpinDate(appContext, dateKey)
            false
        } else {
            PinnedNotificationManager.pinDateAndNotify(appContext, dao, dateKey)
            true
        }
    }

    private fun normalizeReminderTime(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val regex = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")
        return if (regex.matches(trimmed)) trimmed else ""
    }
}
