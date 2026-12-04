package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PayPlanRepository
import com.example.model.CalendarItem
import com.example.model.CalendarItemType
import com.example.model.PaydayBillTemplate
import com.example.model.PaydayRule
import com.example.model.PaydayScheduleType
import com.example.model.PaydayTallySummary
import com.example.model.RecurringRuleKind
import com.example.util.BudgetCalculations
import com.example.util.CalendarDate
import com.example.util.CalendarDateUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface PayPlanDataState {
    data object Loading : PayPlanDataState
    data class Ready(
        val paydayRules: List<PaydayRule>,
        val paydayBills: List<PaydayBillTemplate>,
        val calendarItems: List<CalendarItem>,
    ) : PayPlanDataState
    data class Error(val message: String) : PayPlanDataState
}

data class CalendarDayCellUi(
    val date: CalendarDate,
    val dateKey: String,
    val isCurrentMonth: Boolean,
    val isToday: Boolean,
    val isSelected: Boolean,
    val matchingPaydays: List<PaydayRule>,
    val items: List<CalendarItem>,
) {
    val activeItems: List<CalendarItem>
        get() = items.filter { !it.skipped }
    val bills: List<CalendarItem>
        get() = activeItems.filter { it.typeEnum() == CalendarItemType.BILL }
    val unpaidBillsCount: Int
        get() = bills.count { !it.completed }
    val appointmentsAndReminders: List<CalendarItem>
        get() = activeItems.filter {
            it.typeEnum() == CalendarItemType.APPOINTMENT ||
                it.typeEnum() == CalendarItemType.REMINDER
        }
    val appointmentsCount: Int
        get() = appointmentsAndReminders.count { !it.completed }
    val activeAlarmsCount: Int
        get() = activeItems.count { it.reminderEnabled && it.reminderTime.isNotBlank() && !it.completed }
    val todosCount: Int
        get() = activeItems.count { it.typeEnum() == CalendarItemType.TODO && !it.completed }
    val shoppingCount: Int
        get() = activeItems.count { it.typeEnum() == CalendarItemType.SHOPPING && !it.completed }
    val notesCount: Int
        get() = activeItems.count { it.typeEnum() == CalendarItemType.NOTE }
    val addedMoneyCents: Long
        get() = activeItems.filter { it.typeEnum() == CalendarItemType.INCOME }.sumOf { it.amountCents }
    val spentMoneyCents: Long
        get() = activeItems.filter { it.typeEnum() == CalendarItemType.EXPENSE }.sumOf { it.amountCents } +
            bills.filter { it.completed }.sumOf { it.amountCents }
}

data class PendingSnackbar(
    val message: String,
    val canUndo: Boolean = false,
)

data class PayPlanUiState(
    val viewedYear: Int,
    val viewedMonth: Int,
    val selectedDate: CalendarDate,
    val isCalendarExpanded: Boolean,
    val monthCells: List<CalendarDayCellUi>,
    val selectedDayPaydays: List<PaydayRule>,
    val selectedDayItems: List<CalendarItem>,
    val monthMergedItems: List<CalendarItem>,
    val rawCalendarItemsCount: Int,
    val savedPhoneNumber: String,
    val includeShoppingInCushion: Boolean,
    val isSelectedDatePinned: Boolean,
    val activePaydayTally: PaydayTallySummary,
    val monthTally: PaydayTallySummary,
    val allPaydayRules: List<PaydayRule>,
    val allPaydayBills: List<PaydayBillTemplate>,
    val allItemsWithReminders: List<CalendarItem>,
    val activeAlarmsCount: Int,
    val nextUpcomingAlarmItem: CalendarItem?,
    val isLoading: Boolean,
    val streamError: String?,
    val pendingSnackbar: PendingSnackbar?,
    val isMutating: Boolean,
)

private data class ViewSelectionState(
    val viewedYear: Int,
    val viewedMonth: Int,
    val selectedDate: CalendarDate,
    val isCalendarExpanded: Boolean,
    val savedPhoneNumber: String,
    val includeShoppingInCushion: Boolean,
    val pinRefreshCounter: Int,
    val pendingSnackbar: PendingSnackbar?,
    val isMutating: Boolean,
)

private sealed interface UndoSnapshot {
    data class DeletedItem(val item: CalendarItem) : UndoSnapshot
    data class SkippedOccurrence(val item: CalendarItem) : UndoSnapshot
    data class DeletedRule(val rule: PaydayRule, val linkedBills: List<PaydayBillTemplate>) : UndoSnapshot
}

class PayPlanViewModel(
    private val repository: PayPlanRepository,
) : ViewModel() {

    private val today = CalendarDateUtils.today()
    private var lastUndo: UndoSnapshot? = null

    private val _selection = MutableStateFlow(
        ViewSelectionState(
            viewedYear = today.year,
            viewedMonth = today.month,
            selectedDate = today,
            isCalendarExpanded = false,
            savedPhoneNumber = repository.getSavedPhoneNumber(),
            includeShoppingInCushion = repository.getIncludeShoppingInCushion(),
            pinRefreshCounter = 0,
            pendingSnackbar = null,
            isMutating = false,
        )
    )

    private val dataState: StateFlow<PayPlanDataState> = combine(
        repository.observePaydayRules(),
        repository.observePaydayBills(),
        repository.observeCalendarItems(),
    ) { rules, paydayBills, items ->
        PayPlanDataState.Ready(
            paydayRules = rules.sortedBy { it.label.lowercase() },
            paydayBills = paydayBills.sortedBy { it.title.lowercase() },
            calendarItems = items,
        ) as PayPlanDataState
    }.catch { error ->
        if (error is CancellationException) throw error
        Log.w(TAG, "Error observing PayPlan local data", error)
        emit(PayPlanDataState.Error(error.localizedMessage ?: "Failed to load budget calendar data"))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = PayPlanDataState.Loading,
    )

    val uiState: StateFlow<PayPlanUiState> = combine(dataState, _selection) { data, sel ->
        val rules = (data as? PayPlanDataState.Ready)?.paydayRules ?: emptyList()
        val paydayBills = (data as? PayPlanDataState.Ready)?.paydayBills ?: emptyList()
        val rawItems = (data as? PayPlanDataState.Ready)?.calendarItems ?: emptyList()

        val gridDates = CalendarDateUtils.buildMonthGrid(sel.viewedYear, sel.viewedMonth)
        val mergedItems = BudgetCalculations.mergeTemplateBillsForWindow(
            centerDate = sel.selectedDate,
            extraDates = gridDates,
            rules = rules,
            templates = paydayBills,
            rawItems = rawItems,
        )
        val itemsByDate = mergedItems.groupBy { it.dateKey }
        val selectedKey = sel.selectedDate.toDateKey()
        val todayDate = CalendarDateUtils.today()
        val activePaydayRules = rules.filter { it.active && it.kindEnum() == RecurringRuleKind.PAYDAY }

        val monthCells = gridDates.map { date ->
            val key = date.toDateKey()
            val matching = activePaydayRules.filter { CalendarDateUtils.matchesPaydayRule(date, it) }
            val dayItems = BudgetCalculations.sortDayItems(itemsByDate[key].orEmpty())
            CalendarDayCellUi(
                date = date,
                dateKey = key,
                isCurrentMonth = date.year == sel.viewedYear && date.month == sel.viewedMonth,
                isToday = date == todayDate,
                isSelected = key == selectedKey,
                matchingPaydays = matching,
                items = dayItems,
            )
        }

        val selectedDayPaydays = activePaydayRules.filter { CalendarDateUtils.matchesPaydayRule(sel.selectedDate, it) }
        val selectedDayItems = BudgetCalculations.sortDayItems(itemsByDate[selectedKey].orEmpty())
        val activePaydayTally = BudgetCalculations.computeActivePaydayTally(
            selectedDate = sel.selectedDate,
            rules = rules,
            items = mergedItems,
            includeShoppingInCushion = sel.includeShoppingInCushion,
        )
        val monthTally = BudgetCalculations.computeMonthTally(
            year = sel.viewedYear,
            month = sel.viewedMonth,
            rules = rules,
            items = mergedItems,
            includeShoppingInCushion = sel.includeShoppingInCushion,
        )
        val monthPrefix = String.format(java.util.Locale.US, "%04d-%02d-", sel.viewedYear, sel.viewedMonth)
        val monthMergedItems = mergedItems.filter { it.dateKey.startsWith(monthPrefix) }

        val activeReminderItems = rawItems
            .filter { it.reminderEnabled && it.reminderTime.isNotBlank() && !it.completed && !it.skipped }
            .sortedWith(compareBy<CalendarItem> { it.dateKey }.thenBy { it.reminderTime })
        val todayKey = todayDate.toDateKey()
        val nextUpcoming = activeReminderItems.firstOrNull { it.dateKey >= todayKey }
            ?: rawItems
                .filter {
                    (it.typeEnum() == CalendarItemType.APPOINTMENT || it.typeEnum() == CalendarItemType.REMINDER) &&
                        !it.completed && !it.skipped
                }
                .minWithOrNull(compareBy<CalendarItem> { it.dateKey }.thenBy { it.reminderTime })

        @Suppress("UNUSED_VARIABLE")
        val triggerPinEval = sel.pinRefreshCounter

        PayPlanUiState(
            viewedYear = sel.viewedYear,
            viewedMonth = sel.viewedMonth,
            selectedDate = sel.selectedDate,
            isCalendarExpanded = sel.isCalendarExpanded,
            monthCells = monthCells,
            selectedDayPaydays = selectedDayPaydays,
            selectedDayItems = selectedDayItems,
            monthMergedItems = monthMergedItems,
            rawCalendarItemsCount = rawItems.size,
            savedPhoneNumber = sel.savedPhoneNumber,
            includeShoppingInCushion = sel.includeShoppingInCushion,
            isSelectedDatePinned = repository.isDatePinned(selectedKey),
            activePaydayTally = activePaydayTally,
            monthTally = monthTally,
            allPaydayRules = rules,
            allPaydayBills = paydayBills,
            allItemsWithReminders = rawItems.filter { it.reminderEnabled && it.reminderTime.isNotBlank() },
            activeAlarmsCount = activeReminderItems.size,
            nextUpcomingAlarmItem = nextUpcoming,
            isLoading = data is PayPlanDataState.Loading,
            streamError = (data as? PayPlanDataState.Error)?.message,
            pendingSnackbar = sel.pendingSnackbar,
            isMutating = sel.isMutating,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = PayPlanUiState(
            viewedYear = today.year,
            viewedMonth = today.month,
            selectedDate = today,
            isCalendarExpanded = false,
            monthCells = emptyList(),
            selectedDayPaydays = emptyList(),
            selectedDayItems = emptyList(),
            monthMergedItems = emptyList(),
            rawCalendarItemsCount = 0,
            savedPhoneNumber = "",
            includeShoppingInCushion = true,
            isSelectedDatePinned = false,
            activePaydayTally = PaydayTallySummary("Loading", 0L, 0L, 0L, 0L, 0L),
            monthTally = PaydayTallySummary("Month", 0L, 0L, 0L, 0L, 0L),
            allPaydayRules = emptyList(),
            allPaydayBills = emptyList(),
            allItemsWithReminders = emptyList(),
            activeAlarmsCount = 0,
            nextUpcomingAlarmItem = null,
            isLoading = true,
            streamError = null,
            pendingSnackbar = null,
            isMutating = false,
        ),
    )

    fun selectDate(date: CalendarDate) {
        _selection.update {
            it.copy(
                selectedDate = date,
                viewedYear = date.year,
                viewedMonth = date.month,
            )
        }
        viewModelScope.launch {
            repository.persistSelectedDate(date.toDateKey())
        }
    }

    fun previousMonth() {
        var newKey = ""
        _selection.update { current ->
            val newMonth = if (current.viewedMonth == 1) 12 else current.viewedMonth - 1
            val newYear = if (current.viewedMonth == 1) current.viewedYear - 1 else current.viewedYear
            val maxD = CalendarDateUtils.daysInMonth(newYear, newMonth)
            val newDate = CalendarDate(newYear, newMonth, current.selectedDate.day.coerceAtMost(maxD))
            newKey = newDate.toDateKey()
            current.copy(
                viewedYear = newYear,
                viewedMonth = newMonth,
                selectedDate = newDate,
            )
        }
        if (newKey.isNotEmpty()) {
            viewModelScope.launch { repository.persistSelectedDate(newKey) }
        }
    }

    fun nextMonth() {
        var newKey = ""
        _selection.update { current ->
            val newMonth = if (current.viewedMonth == 12) 1 else current.viewedMonth + 1
            val newYear = if (current.viewedMonth == 12) current.viewedYear + 1 else current.viewedYear
            val maxD = CalendarDateUtils.daysInMonth(newYear, newMonth)
            val newDate = CalendarDate(newYear, newMonth, current.selectedDate.day.coerceAtMost(maxD))
            newKey = newDate.toDateKey()
            current.copy(
                viewedYear = newYear,
                viewedMonth = newMonth,
                selectedDate = newDate,
            )
        }
        if (newKey.isNotEmpty()) {
            viewModelScope.launch { repository.persistSelectedDate(newKey) }
        }
    }

    fun goToToday() {
        val now = CalendarDateUtils.today()
        _selection.update {
            it.copy(
                viewedYear = now.year,
                viewedMonth = now.month,
                selectedDate = now,
            )
        }
        viewModelScope.launch { repository.persistSelectedDate(now.toDateKey()) }
    }

    fun toggleCalendarExpanded() {
        _selection.update { it.copy(isCalendarExpanded = !it.isCalendarExpanded) }
    }

    fun updateSavedPhoneNumber(phone: String) {
        _selection.update { it.copy(savedPhoneNumber = phone) }
        repository.savePhoneNumber(phone)
    }

    fun toggleIncludeShoppingInCushion(include: Boolean) {
        _selection.update { it.copy(includeShoppingInCushion = include) }
        viewModelScope.launch {
            repository.setIncludeShoppingInCushion(include)
        }
    }

    fun togglePinDateToShade(dateKey: String) {
        viewModelScope.launch {
            val pinnedNow = repository.togglePinDateToShade(dateKey)
            _selection.update {
                it.copy(
                    pinRefreshCounter = it.pinRefreshCounter + 1,
                    pendingSnackbar = PendingSnackbar(
                        if (pinnedNow) "Pinned $dateKey checklist to notification shade"
                        else "Unpinned $dateKey from notification shade"
                    ),
                )
            }
        }
    }

    fun saveEntry(payload: EntrySavePayload, onSavedWithId: (CalendarItem) -> Unit = {}) {
        viewModelScope.launch {
            _selection.update { it.copy(isMutating = true, pendingSnackbar = null) }
            if (payload.existingId != null) {
                val isProjected = payload.existingId.startsWith("pb_") ||
                    payload.existingId.startsWith("pr_") ||
                    payload.existingId.startsWith("rb_")
                val result = if (isProjected) {
                    repository.upsertRecurringOccurrence(
                        docId = payload.existingId,
                        dateKey = payload.dateKey,
                        itemType = payload.itemType,
                        title = payload.title,
                        amountCents = payload.amountCents,
                        notes = payload.notes,
                        completed = payload.completed,
                        skipped = payload.skipped,
                    )
                } else {
                    repository.updateCalendarItemFull(
                        itemId = payload.existingId,
                        dateKey = payload.dateKey,
                        itemType = payload.itemType,
                        title = payload.title,
                        amountCents = payload.amountCents,
                        quantity = payload.quantity,
                        unitCostCents = payload.unitCostCents,
                        completed = payload.completed,
                        skipped = payload.skipped,
                        notes = payload.notes,
                        reminderEnabled = payload.reminderEnabled,
                        reminderTime = payload.reminderTime,
                    )
                }
                if (result.isSuccess && !isProjected) {
                    onSavedWithId(
                        CalendarItem(
                            id = payload.existingId,
                            dateKey = payload.dateKey,
                            itemType = payload.itemType.name,
                            title = payload.title,
                            amountCents = payload.amountCents,
                            quantity = payload.quantity,
                            unitCostCents = payload.unitCostCents,
                            completed = payload.completed,
                            skipped = payload.skipped,
                            notes = payload.notes,
                            reminderEnabled = payload.reminderEnabled,
                            reminderTime = payload.reminderTime,
                        )
                    )
                }
                _selection.update {
                    it.copy(
                        isMutating = false,
                        pendingSnackbar = PendingSnackbar(
                            result.fold(
                                onSuccess = { "Updated ${payload.title}" },
                                onFailure = { e -> e.localizedMessage ?: "Failed to update entry" },
                            )
                        ),
                    )
                }
            } else if (payload.linkToPaydayRuleId != null) {
                val result = repository.addPaydayBill(
                    paydayRuleId = payload.linkToPaydayRuleId,
                    title = payload.title,
                    amountCents = payload.amountCents,
                    notes = payload.notes,
                )
                _selection.update {
                    it.copy(
                        isMutating = false,
                        pendingSnackbar = PendingSnackbar(
                            result.fold(
                                onSuccess = { "Added recurring must-pay bill" },
                                onFailure = { e -> e.localizedMessage ?: "Failed to add bill" },
                            )
                        ),
                    )
                }
            } else if (payload.createRecurringRuleKind != null) {
                val result = repository.addPaydayRule(
                    label = payload.title,
                    amountCents = payload.amountCents,
                    scheduleType = payload.scheduleType,
                    dayOfMonth = payload.dayOfMonth,
                    nthOrdinal = payload.nthOrdinal,
                    dayOfWeek = payload.dayOfWeek,
                    anchorDate = payload.anchorDate,
                    ruleKind = payload.createRecurringRuleKind,
                    notes = payload.notes,
                )
                _selection.update {
                    it.copy(
                        isMutating = false,
                        pendingSnackbar = PendingSnackbar(
                            result.fold(
                                onSuccess = { "Created recurring ${payload.createRecurringRuleKind.displayName}" },
                                onFailure = { e -> e.localizedMessage ?: "Failed to create schedule" },
                            )
                        ),
                    )
                }
            } else {
                val result = repository.addCalendarItem(
                    dateKey = payload.dateKey,
                    itemType = payload.itemType,
                    title = payload.title,
                    amountCents = payload.amountCents,
                    quantity = payload.quantity,
                    unitCostCents = payload.unitCostCents,
                    completed = payload.completed,
                    notes = payload.notes,
                    reminderEnabled = payload.reminderEnabled,
                    reminderTime = payload.reminderTime,
                )
                result.onSuccess { newId ->
                    onSavedWithId(
                        CalendarItem(
                            id = newId,
                            dateKey = payload.dateKey,
                            itemType = payload.itemType.name,
                            title = payload.title,
                            amountCents = payload.amountCents,
                            quantity = payload.quantity,
                            unitCostCents = payload.unitCostCents,
                            completed = payload.completed,
                            notes = payload.notes,
                            reminderEnabled = payload.reminderEnabled,
                            reminderTime = payload.reminderTime,
                        )
                    )
                }
                _selection.update {
                    it.copy(
                        isMutating = false,
                        pendingSnackbar = PendingSnackbar(
                            result.fold(
                                onSuccess = { "${payload.itemType.label} added" },
                                onFailure = { e -> e.localizedMessage ?: "Failed to add item" },
                            )
                        ),
                    )
                }
            }
        }
    }

    fun addPaydayRule(
        label: String,
        amountCents: Long,
        scheduleType: PaydayScheduleType,
        dayOfMonth: Long,
        nthOrdinal: Long,
        dayOfWeek: Long,
        anchorDate: String,
        ruleKind: RecurringRuleKind = RecurringRuleKind.PAYDAY,
        notes: String = "",
    ) {
        viewModelScope.launch {
            _selection.update { it.copy(isMutating = true, pendingSnackbar = null) }
            val result = repository.addPaydayRule(
                label = label,
                amountCents = amountCents,
                scheduleType = scheduleType,
                dayOfMonth = dayOfMonth,
                nthOrdinal = nthOrdinal,
                dayOfWeek = dayOfWeek,
                anchorDate = anchorDate,
                ruleKind = ruleKind,
                notes = notes,
                active = true,
            )
            _selection.update {
                it.copy(
                    isMutating = false,
                    pendingSnackbar = PendingSnackbar(
                        result.fold(
                            onSuccess = { "${ruleKind.displayName} saved" },
                            onFailure = { e -> e.localizedMessage ?: "Could not save rule" },
                        )
                    ),
                )
            }
        }
    }

    fun updatePaydayRule(
        ruleId: String,
        label: String,
        amountCents: Long,
        scheduleType: PaydayScheduleType,
        dayOfMonth: Long,
        nthOrdinal: Long,
        dayOfWeek: Long,
        anchorDate: String,
        active: Boolean,
        ruleKind: RecurringRuleKind,
        notes: String,
        createdAtMillis: Long,
    ) {
        viewModelScope.launch {
            _selection.update { it.copy(isMutating = true, pendingSnackbar = null) }
            val result = repository.updatePaydayRule(
                ruleId = ruleId,
                label = label,
                amountCents = amountCents,
                scheduleType = scheduleType,
                dayOfMonth = dayOfMonth,
                nthOrdinal = nthOrdinal,
                dayOfWeek = dayOfWeek,
                anchorDate = anchorDate,
                active = active,
                ruleKind = ruleKind,
                notes = notes,
                createdAtMillis = createdAtMillis,
            )
            _selection.update {
                it.copy(
                    isMutating = false,
                    pendingSnackbar = PendingSnackbar(
                        result.fold(
                            onSuccess = { "Updated ${label.trim()}" },
                            onFailure = { e -> e.localizedMessage ?: "Could not update rule" },
                        )
                    ),
                )
            }
        }
    }

    fun togglePaydayRuleActive(rule: PaydayRule) {
        viewModelScope.launch {
            _selection.update { it.copy(isMutating = true) }
            val result = repository.updatePaydayRule(
                ruleId = rule.id,
                label = rule.label,
                amountCents = rule.amountCents,
                scheduleType = rule.scheduleEnum(),
                dayOfMonth = rule.dayOfMonth,
                nthOrdinal = rule.nthOrdinal,
                dayOfWeek = rule.dayOfWeek,
                anchorDate = rule.anchorDate,
                active = !rule.active,
                ruleKind = rule.kindEnum(),
                notes = rule.notes,
                createdAtMillis = rule.createdAtMillis,
            )
            _selection.update {
                it.copy(
                    isMutating = false,
                    pendingSnackbar = result.exceptionOrNull()?.localizedMessage?.let { msg -> PendingSnackbar(msg) },
                )
            }
        }
    }

    fun deletePaydayRule(ruleId: String) {
        viewModelScope.launch {
            _selection.update { it.copy(isMutating = true, pendingSnackbar = null) }
            val result = repository.deletePaydayRule(ruleId)
            result.onSuccess { (deletedRule, linkedBills) ->
                lastUndo = UndoSnapshot.DeletedRule(deletedRule, linkedBills)
            }
            _selection.update {
                it.copy(
                    isMutating = false,
                    pendingSnackbar = result.fold(
                        onSuccess = { PendingSnackbar("Removed recurring rule", canUndo = true) },
                        onFailure = { e -> PendingSnackbar(e.localizedMessage ?: "Could not delete rule") },
                    ),
                )
            }
        }
    }

    fun addPaydayBill(
        paydayRuleId: String,
        title: String,
        amountCents: Long,
        notes: String = "",
    ) {
        viewModelScope.launch {
            _selection.update { it.copy(isMutating = true, pendingSnackbar = null) }
            val result = repository.addPaydayBill(
                paydayRuleId = paydayRuleId,
                title = title,
                amountCents = amountCents,
                notes = notes,
            )
            _selection.update {
                it.copy(
                    isMutating = false,
                    pendingSnackbar = PendingSnackbar(
                        result.fold(
                            onSuccess = { "Payday must-pay bill added" },
                            onFailure = { e -> e.localizedMessage ?: "Could not add payday bill" },
                        )
                    ),
                )
            }
        }
    }

    fun deletePaydayBill(billId: String) {
        viewModelScope.launch {
            _selection.update { it.copy(isMutating = true, pendingSnackbar = null) }
            val result = repository.deletePaydayBill(billId)
            _selection.update {
                it.copy(
                    isMutating = false,
                    pendingSnackbar = PendingSnackbar(
                        result.fold(
                            onSuccess = { "Payday bill removed" },
                            onFailure = { e -> e.localizedMessage ?: "Could not remove payday bill" },
                        )
                    ),
                )
            }
        }
    }

    fun addCalendarItem(
        dateKey: String,
        itemType: CalendarItemType,
        title: String,
        amountCents: Long,
        quantity: Double = 1.0,
        unitCostCents: Long = 0L,
        notes: String = "",
        reminderEnabled: Boolean = false,
        reminderTime: String = "",
        repeatMonthlyCount: Int = 1,
        onSavedWithId: (CalendarItem) -> Unit = {},
    ) {
        viewModelScope.launch {
            _selection.update { it.copy(isMutating = true, pendingSnackbar = null) }
            if (itemType == CalendarItemType.BILL && repeatMonthlyCount > 1) {
                val result = repository.addRecurringMonthlyBills(
                    startDateKey = dateKey,
                    monthsCount = repeatMonthlyCount,
                    title = title,
                    amountCents = amountCents,
                    notes = notes,
                    reminderEnabled = reminderEnabled,
                    reminderTime = reminderTime,
                )
                _selection.update {
                    it.copy(
                        isMutating = false,
                        pendingSnackbar = PendingSnackbar(
                            result.fold(
                                onSuccess = { ids ->
                                    ids.forEachIndexed { idx, id ->
                                        val base = CalendarDateUtils.parseDateKey(dateKey)
                                        val targetKey = if (base != null) {
                                            CalendarDateUtils.addMonthsClamped(base, idx).toDateKey()
                                        } else {
                                            dateKey
                                        }
                                        onSavedWithId(
                                            CalendarItem(
                                                id = id,
                                                dateKey = targetKey,
                                                itemType = CalendarItemType.BILL.name,
                                                title = title.trim(),
                                                amountCents = amountCents,
                                                completed = false,
                                                notes = notes.trim(),
                                                reminderEnabled = reminderEnabled,
                                                reminderTime = reminderTime,
                                            )
                                        )
                                    }
                                    "Added bill across $repeatMonthlyCount months"
                                },
                                onFailure = { e -> e.localizedMessage ?: "Could not save bills" },
                            )
                        ),
                    )
                }
            } else {
                val result = repository.addCalendarItem(
                    dateKey = dateKey,
                    itemType = itemType,
                    title = title,
                    amountCents = amountCents,
                    quantity = quantity,
                    unitCostCents = unitCostCents,
                    completed = itemType == CalendarItemType.EXPENSE,
                    notes = notes,
                    reminderEnabled = reminderEnabled,
                    reminderTime = reminderTime,
                )
                _selection.update {
                    it.copy(
                        isMutating = false,
                        pendingSnackbar = PendingSnackbar(
                            result.fold(
                                onSuccess = { newId ->
                                    onSavedWithId(
                                        CalendarItem(
                                            id = newId,
                                            dateKey = dateKey,
                                            itemType = itemType.name,
                                            title = title.trim(),
                                            amountCents = amountCents,
                                            quantity = quantity,
                                            unitCostCents = unitCostCents,
                                            completed = itemType == CalendarItemType.EXPENSE,
                                            notes = notes.trim(),
                                            reminderEnabled = reminderEnabled,
                                            reminderTime = reminderTime,
                                        )
                                    )
                                    "${itemType.label} added"
                                },
                                onFailure = { e -> e.localizedMessage ?: "Could not save item" },
                            )
                        ),
                    )
                }
            }
        }
    }

    fun quickAdjustPaydayMoney(
        dateKey: String,
        isAddition: Boolean,
        amountCents: Long,
        label: String,
    ) {
        val type = if (isAddition) CalendarItemType.INCOME else CalendarItemType.EXPENSE
        val finalLabel = label.trim().ifEmpty {
            if (isAddition) "Added cash" else "Spent cash"
        }
        addCalendarItem(
            dateKey = dateKey,
            itemType = type,
            title = finalLabel,
            amountCents = amountCents,
        )
    }

    fun toggleItemCompleted(item: CalendarItem, onUpdated: (CalendarItem) -> Unit = {}) {
        val newCompleted = !item.completed
        viewModelScope.launch {
            val result = if (item.isProjectedRecurring()) {
                repository.upsertRecurringOccurrence(
                    docId = item.id,
                    dateKey = item.dateKey,
                    itemType = item.typeEnum(),
                    title = item.title,
                    amountCents = item.amountCents,
                    notes = item.notes,
                    completed = newCompleted,
                    skipped = item.skipped,
                )
            } else {
                repository.toggleItemCompleted(
                    itemId = item.id,
                    completed = newCompleted,
                )
            }
            result.onSuccess {
                onUpdated(item.copy(completed = newCompleted))
            }.onFailure { e ->
                _selection.update {
                    it.copy(pendingSnackbar = PendingSnackbar(e.localizedMessage ?: "Failed to update item"))
                }
            }
        }
    }

    fun adjustShoppingQuantity(item: CalendarItem, delta: Double) {
        val newQty = (item.quantity + delta).coerceIn(1.0, 9999.0)
        viewModelScope.launch {
            repository.updateCalendarItemFull(
                itemId = item.id,
                dateKey = item.dateKey,
                itemType = item.typeEnum(),
                title = item.title,
                amountCents = item.amountCents,
                quantity = newQty,
                unitCostCents = item.effectiveUnitCostCents(),
                completed = item.completed,
                skipped = item.skipped,
                notes = item.notes,
                reminderEnabled = item.reminderEnabled,
                reminderTime = item.reminderTime,
            )
        }
    }

    fun toggleOccurrenceSkipped(item: CalendarItem, skipped: Boolean) {
        viewModelScope.launch {
            val res = repository.toggleOccurrenceSkipped(item, skipped)
            res.onSuccess {
                _selection.update {
                    it.copy(
                        pendingSnackbar = PendingSnackbar(
                            if (skipped) "Skipped ${item.title} for this date" else "Restored ${item.title}"
                        )
                    )
                }
            }
        }
    }

    fun toggleItemAlarm(item: CalendarItem, onUpdated: (CalendarItem) -> Unit = {}) {
        val targetTime = item.reminderTime.ifBlank { "09:00" }
        val newEnabled = !item.reminderEnabled
        viewModelScope.launch {
            val result = repository.updateCalendarItemFull(
                itemId = item.id,
                dateKey = item.dateKey,
                itemType = item.typeEnum(),
                title = item.title,
                amountCents = item.amountCents,
                quantity = item.quantity,
                unitCostCents = item.unitCostCents,
                completed = item.completed,
                skipped = item.skipped,
                notes = item.notes,
                reminderEnabled = newEnabled,
                reminderTime = targetTime,
            )
            result.onSuccess {
                val updated = item.copy(reminderEnabled = newEnabled, reminderTime = targetTime)
                onUpdated(updated)
                _selection.update {
                    it.copy(
                        pendingSnackbar = PendingSnackbar(
                            if (newEnabled) {
                                "Alarm set for ${CalendarDateUtils.formatTime12Hour(targetTime)}"
                            } else {
                                "Alarm muted for ${item.title}"
                            }
                        )
                    )
                }
            }.onFailure { e ->
                _selection.update {
                    it.copy(pendingSnackbar = PendingSnackbar(e.localizedMessage ?: "Could not update alarm"))
                }
            }
        }
    }

    fun deleteCalendarItem(item: CalendarItem, onDeleted: (String) -> Unit = {}) {
        viewModelScope.launch {
            if (item.isProjectedRecurring()) {
                val res = repository.toggleOccurrenceSkipped(item, true)
                res.onSuccess {
                    lastUndo = UndoSnapshot.SkippedOccurrence(item)
                    onDeleted(item.id)
                    _selection.update {
                        it.copy(pendingSnackbar = PendingSnackbar("Skipped ${item.title} this month", canUndo = true))
                    }
                }.onFailure { e ->
                    _selection.update {
                        it.copy(pendingSnackbar = PendingSnackbar(e.localizedMessage ?: "Failed to skip item"))
                    }
                }
                return@launch
            }

            val result = repository.deleteCalendarItem(item.id)
            result.onSuccess { deleted ->
                if (deleted != null) {
                    lastUndo = UndoSnapshot.DeletedItem(deleted)
                }
                onDeleted(item.id)
                _selection.update {
                    it.copy(pendingSnackbar = PendingSnackbar("Deleted ${item.title}", canUndo = deleted != null))
                }
            }.onFailure { e ->
                _selection.update {
                    it.copy(pendingSnackbar = PendingSnackbar(e.localizedMessage ?: "Failed to delete item"))
                }
            }
        }
    }

    fun undoLastDelete(onRestoredItem: (CalendarItem) -> Unit = {}) {
        val snapshot = lastUndo ?: return
        lastUndo = null
        viewModelScope.launch {
            when (snapshot) {
                is UndoSnapshot.DeletedItem -> {
                    repository.restoreCalendarItem(snapshot.item).onSuccess {
                        onRestoredItem(snapshot.item)
                        showMessage("Restored ${snapshot.item.title}")
                    }
                }
                is UndoSnapshot.SkippedOccurrence -> {
                    repository.toggleOccurrenceSkipped(snapshot.item, false).onSuccess {
                        showMessage("Restored ${snapshot.item.title}")
                    }
                }
                is UndoSnapshot.DeletedRule -> {
                    repository.restoreRuleAndLinkedBills(snapshot.rule, snapshot.linkedBills).onSuccess {
                        showMessage("Restored ${snapshot.rule.label}")
                    }
                }
            }
        }
    }

    fun carryItemsToNextMonth(
        items: List<CalendarItem>,
        targetDateKey: String,
        moveItems: Boolean,
    ) {
        viewModelScope.launch {
            _selection.update { it.copy(isMutating = true, pendingSnackbar = null) }
            val result = repository.carryItemsToDate(items, targetDateKey, moveItems)
            _selection.update {
                it.copy(
                    isMutating = false,
                    pendingSnackbar = PendingSnackbar(
                        result.fold(
                            onSuccess = { count ->
                                val verb = if (moveItems) "Moved" else "Copied"
                                "$verb $count item(s) to $targetDateKey"
                            },
                            onFailure = { e -> e.localizedMessage ?: "Could not carry items" },
                        )
                    ),
                )
            }
        }
    }

    suspend fun prepareBackupExport(): Result<String> {
        _selection.update { it.copy(isMutating = true, pendingSnackbar = null) }
        val result = repository.exportBackupJson()
        _selection.update { it.copy(isMutating = false) }
        return result
    }

    fun restoreBackup(
        jsonText: String,
        replaceAll: Boolean,
        onRestored: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _selection.update { it.copy(isMutating = true, pendingSnackbar = null) }
            val result = repository.importBackupJson(jsonText, replaceAll = replaceAll)
            val refreshedPhone = repository.getSavedPhoneNumber()
            val refreshedIncludeShop = repository.getIncludeShoppingInCushion()
            _selection.update {
                it.copy(
                    isMutating = false,
                    savedPhoneNumber = refreshedPhone,
                    includeShoppingInCushion = refreshedIncludeShop,
                    pendingSnackbar = PendingSnackbar(
                        result.fold(
                            onSuccess = { stats ->
                                val mode = if (stats.replacedExisting) "Replaced with" else "Merged"
                                "$mode ${stats.rulesCount} rules, ${stats.paydayBillsCount} payday bills, ${stats.calendarItemsCount} items"
                            },
                            onFailure = { e -> e.localizedMessage ?: "Invalid backup file" },
                        )
                    ),
                )
            }
            if (result.isSuccess) {
                onRestored()
            }
        }
    }

    fun showMessage(message: String) {
        _selection.update { it.copy(pendingSnackbar = PendingSnackbar(message)) }
    }

    fun clearActionMessage() {
        _selection.update { it.copy(pendingSnackbar = null) }
    }

    private companion object {
        const val TAG = "PayPlanVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
