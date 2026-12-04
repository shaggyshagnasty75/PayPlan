package com.example.ui

import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CalendarItem
import com.example.model.CalendarItemType
import com.example.model.PaydayRule
import com.example.model.PaydayTallySummary
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalPayPlanColors
import com.example.util.CalendarDate
import com.example.util.CalendarDateUtils
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayChecklistPanel(
    selectedDate: CalendarDate,
    selectedDayPaydays: List<PaydayRule>,
    selectedDayItems: List<CalendarItem>,
    activePaydayTally: PaydayTallySummary,
    includeShoppingInCushion: Boolean,
    isSelectedDatePinned: Boolean,
    isMutating: Boolean,
    initialQuickType: CalendarItemType? = null,
    onOpenNewEntryEditor: (CalendarItemType) -> Unit,
    onOpenEditEntry: (CalendarItem) -> Unit,
    onAdjustShoppingQty: (CalendarItem, Double) -> Unit,
    onToggleIncludeShoppingInCushion: (Boolean) -> Unit,
    onQuickAdjustMoney: (isAddition: Boolean, amountCents: Long, label: String) -> Unit,
    onAddItem: (
        itemType: CalendarItemType,
        title: String,
        amountCents: Long,
        quantity: Double,
        unitCostCents: Long,
        notes: String,
        reminderEnabled: Boolean,
        reminderTime: String,
        repeatMonthlyCount: Int,
    ) -> Unit,
    onAddBillToPaydayRule: (paydayRuleId: String, title: String, amountCents: Long, notes: String) -> Unit,
    onToggleItem: (CalendarItem) -> Unit,
    onToggleSkipped: (CalendarItem, Boolean) -> Unit,
    onToggleItemAlarm: (CalendarItem) -> Unit,
    onDeleteItem: (CalendarItem) -> Unit,
    onOpenCarryDialog: (CarryCategoryFilter) -> Unit,
    onTextSms: (onlyShopping: Boolean) -> Unit,
    onShareText: (onlyShopping: Boolean) -> Unit,
    onTogglePinToShade: () -> Unit,
    onOpenPaydaysSheet: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSendTestReminder: (CalendarItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val payPlanColors = LocalPayPlanColors.current
    var activeType by remember(initialQuickType) {
        mutableStateOf(initialQuickType ?: CalendarItemType.BILL)
    }
    var titleInput by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("") }
    var qtyInput by remember { mutableStateOf("1") }
    var unitCostInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }
    var reminderEnabled by remember { mutableStateOf(false) }
    var reminderTimeInput by remember { mutableStateOf("09:00") }
    var repeatMonthly by remember { mutableStateOf(false) }
    var linkToCurrentPayday by remember { mutableStateOf(false) }
    var showAddForm by remember(initialQuickType) {
        mutableStateOf(
            initialQuickType == CalendarItemType.BILL ||
                initialQuickType == CalendarItemType.INCOME ||
                initialQuickType == CalendarItemType.EXPENSE ||
                initialQuickType == CalendarItemType.TODO ||
                initialQuickType == CalendarItemType.NOTE
        )
    }

    val activeItems = selectedDayItems.filter { !it.skipped }
    val skippedItems = selectedDayItems.filter { it.skipped }
    val dayIncome = activeItems.filter { it.typeEnum() == CalendarItemType.INCOME }
    val dayBills = activeItems.filter { it.typeEnum() == CalendarItemType.BILL }
    val dayShopping = activeItems.filter { it.typeEnum() == CalendarItemType.SHOPPING }
    val dayAppointmentsAndReminders = activeItems.filter {
        it.typeEnum() == CalendarItemType.APPOINTMENT || it.typeEnum() == CalendarItemType.REMINDER
    }
    val dayOtherItems = activeItems.filter {
        val t = it.typeEnum()
        t == CalendarItemType.TODO || t == CalendarItemType.EXPENSE || t == CalendarItemType.NOTE
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Day Header Action Toolbar: + Add Entry | Carry Next Mo | Text / Share | Pin Shade
        DayActionToolbarCard(
            selectedDate = selectedDate,
            isPinnedToShade = isSelectedDatePinned,
            onOpenNewEntryEditor = { onOpenNewEntryEditor(activeType) },
            onOpenCarryDialog = { onOpenCarryDialog(CarryCategoryFilter.CHECKLIST_ALL) },
            onTextSms = onTextSms,
            onShareText = onShareText,
            onTogglePinToShade = onTogglePinToShade,
        )

        // 2. Payday & Cash Tally Card
        PaydayTallyCard(
            selectedDate = selectedDate,
            selectedDayPaydays = selectedDayPaydays,
            tally = activePaydayTally,
            onQuickAdjust = { isAdd, cents, label ->
                onQuickAdjustMoney(isAdd, cents, label)
            },
            onSelectAddMoneyForm = { isAdd ->
                activeType = if (isAdd) CalendarItemType.INCOME else CalendarItemType.EXPENSE
                showAddForm = true
            },
            onOpenPaydaysSheet = onOpenPaydaysSheet,
        )

        // 3. Dedicated Shopping List Section with Quantity, Unit Cost & Live Rough Estimate Total
        ShoppingListSectionCard(
            selectedDate = selectedDate,
            shoppingItems = dayShopping,
            includeShoppingInCushion = includeShoppingInCushion,
            isMutating = isMutating,
            onQuickAddShopping = { title, qty, unitCostCents ->
                onAddItem(
                    CalendarItemType.SHOPPING,
                    title,
                    0L,
                    qty,
                    unitCostCents,
                    "",
                    false,
                    "",
                    1,
                )
            },
            onToggleItem = onToggleItem,
            onAdjustQty = onAdjustShoppingQty,
            onEditItem = onOpenEditEntry,
            onDeleteItem = onDeleteItem,
            onCarryShopping = { onOpenCarryDialog(CarryCategoryFilter.SHOPPING) },
            onTextShopping = { onTextSms(true) },
            onToggleIncludeInCushion = onToggleIncludeShoppingInCushion,
        )

        // 4. Appointments & Reminders Section
        AppointmentsAndRemindersSection(
            selectedDate = selectedDate,
            appointments = dayAppointmentsAndReminders,
            isMutating = isMutating,
            initiallyExpanded = initialQuickType == CalendarItemType.APPOINTMENT ||
                initialQuickType == CalendarItemType.REMINDER,
            onSaveAppointment = { title, time, note, alarmOn ->
                if (alarmOn) onRequestNotificationPermission()
                onAddItem(
                    CalendarItemType.APPOINTMENT,
                    title,
                    0L,
                    1.0,
                    0L,
                    note,
                    alarmOn,
                    time,
                    1,
                )
            },
            onToggleCompleted = onToggleItem,
            onEditItem = onOpenEditEntry,
            onToggleAlarm = { item ->
                if (!item.reminderEnabled) onRequestNotificationPermission()
                onToggleItemAlarm(item)
            },
            onTestAlarm = onSendTestReminder,
            onDelete = onDeleteItem,
        )

        // 5. Inline Quick Add Card (tap any row below to edit via full modal)
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Quick Add to ${selectedDate.month}/${selectedDate.day}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val unpaidSum = dayBills.filter { !it.completed }.sumOf { it.amountCents }
                        Text(
                            text = if (dayBills.isNotEmpty()) {
                                "${dayBills.size} bill(s) • ${CalendarDateUtils.formatCurrency(unpaidSum)} unpaid"
                            } else {
                                "${activeItems.size} active item(s) • tap any row to Edit"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (unpaidSum > 0L) payPlanColors.billRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = { showAddForm = !showAddForm },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("toggle_add_form_button"),
                    ) {
                        Icon(
                            imageVector = if (showAddForm) Icons.Rounded.Remove else Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (showAddForm) "Hide Add" else "Quick Add")
                    }
                }

                AnimatedVisibility(visible = showAddForm) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            CalendarItemType.entries.forEach { type ->
                                val selected = activeType == type
                                val chipContainer = when (type) {
                                    CalendarItemType.BILL, CalendarItemType.EXPENSE -> payPlanColors.billRedContainer
                                    CalendarItemType.APPOINTMENT, CalendarItemType.REMINDER -> payPlanColors.reminderAmberContainer
                                    CalendarItemType.INCOME -> payPlanColors.paydayContainer
                                    CalendarItemType.TODO -> payPlanColors.todoBlueContainer
                                    CalendarItemType.SHOPPING -> payPlanColors.shoppingTealContainer
                                    CalendarItemType.NOTE -> payPlanColors.notePlumContainer
                                }
                                val chipText = when (type) {
                                    CalendarItemType.BILL, CalendarItemType.EXPENSE -> payPlanColors.billRed
                                    CalendarItemType.APPOINTMENT, CalendarItemType.REMINDER -> payPlanColors.reminderAmber
                                    CalendarItemType.INCOME -> payPlanColors.payday
                                    CalendarItemType.TODO -> payPlanColors.todoBlue
                                    CalendarItemType.SHOPPING -> payPlanColors.shoppingTeal
                                    CalendarItemType.NOTE -> payPlanColors.notePlum
                                }
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        activeType = type
                                        if (type == CalendarItemType.REMINDER || type == CalendarItemType.APPOINTMENT) {
                                            reminderEnabled = true
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = type.label,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = chipContainer,
                                        selectedLabelColor = chipText,
                                    ),
                                    modifier = Modifier.testTag("type_chip_${type.name.lowercase()}"),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = titleInput,
                                onValueChange = { titleInput = it.take(120) },
                                label = {
                                    Text(
                                        when (activeType) {
                                            CalendarItemType.BILL -> "Red Bill Name"
                                            CalendarItemType.APPOINTMENT -> "Appointment Title"
                                            CalendarItemType.TODO -> "To-Do Task"
                                            CalendarItemType.SHOPPING -> "Shopping Item"
                                            CalendarItemType.REMINDER -> "Reminder Title"
                                            CalendarItemType.NOTE -> "Quick Note"
                                            CalendarItemType.INCOME -> "Added Money Label"
                                            CalendarItemType.EXPENSE -> "Spent Money Label"
                                        }
                                    )
                                },
                                singleLine = activeType != CalendarItemType.NOTE,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_add_title_input"),
                            )

                            if (activeType == CalendarItemType.BILL ||
                                activeType == CalendarItemType.INCOME ||
                                activeType == CalendarItemType.EXPENSE
                            ) {
                                OutlinedTextField(
                                    value = amountInput,
                                    onValueChange = { amountInput = it },
                                    label = { Text("$ Amount") },
                                    placeholder = { Text("0.00") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .width(116.dp)
                                        .testTag("quick_add_amount_input"),
                                )
                            }
                        }

                        if (activeType == CalendarItemType.SHOPPING) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = qtyInput,
                                    onValueChange = { qtyInput = it },
                                    label = { Text("Quantity") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = unitCostInput,
                                    onValueChange = { unitCostInput = it },
                                    label = { Text("Unit Cost ($)") },
                                    placeholder = { Text("0.00") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1.2f),
                                )
                            }
                        }

                        if (activeType == CalendarItemType.NOTE ||
                            activeType == CalendarItemType.BILL ||
                            activeType == CalendarItemType.APPOINTMENT ||
                            activeType == CalendarItemType.REMINDER
                        ) {
                            OutlinedTextField(
                                value = notesInput,
                                onValueChange = { notesInput = it.take(500) },
                                label = { Text("Notes / Details (optional)") },
                                singleLine = false,
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        if (activeType == CalendarItemType.BILL ||
                            activeType == CalendarItemType.APPOINTMENT ||
                            activeType == CalendarItemType.REMINDER ||
                            activeType == CalendarItemType.TODO
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Switch(
                                        checked = reminderEnabled,
                                        onCheckedChange = { checked ->
                                            reminderEnabled = checked
                                            if (checked) onRequestNotificationPermission()
                                        },
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Remind me", style = MaterialTheme.typography.bodyMedium)
                                }
                                if (reminderEnabled) {
                                    OutlinedTextField(
                                        value = reminderTimeInput,
                                        onValueChange = { reminderTimeInput = it.take(5) },
                                        label = { Text("HH:mm") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                        },
                                        singleLine = true,
                                        modifier = Modifier.width(126.dp),
                                    )
                                }
                            }
                        }

                        if (activeType == CalendarItemType.BILL) {
                            if (selectedDayPaydays.isNotEmpty()) {
                                val firstPayday = selectedDayPaydays.first()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Switch(
                                        checked = linkToCurrentPayday,
                                        onCheckedChange = { checked ->
                                            linkToCurrentPayday = checked
                                            if (checked) repeatMonthly = false
                                        },
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Must-pay every \"${firstPayday.label}\" payday",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = payPlanColors.billRed,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            if (!linkToCurrentPayday) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Switch(checked = repeatMonthly, onCheckedChange = { repeatMonthly = it })
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Repeat monthly on day ${selectedDate.day} (6 months)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        val submitColor = when (activeType) {
                            CalendarItemType.BILL, CalendarItemType.EXPENSE -> payPlanColors.billRed
                            CalendarItemType.INCOME -> payPlanColors.payday
                            CalendarItemType.TODO -> payPlanColors.todoBlue
                            CalendarItemType.SHOPPING -> payPlanColors.shoppingTeal
                            CalendarItemType.APPOINTMENT, CalendarItemType.REMINDER -> payPlanColors.reminderAmber
                            CalendarItemType.NOTE -> payPlanColors.notePlum
                        }

                        Button(
                            onClick = {
                                val cents = CalendarDateUtils.parseCurrencyToCents(amountInput)
                                val qty = CalendarDateUtils.parseQuantity(qtyInput)
                                val unitCents = CalendarDateUtils.parseCurrencyToCents(unitCostInput)
                                val needsAlarm = reminderEnabled ||
                                    activeType == CalendarItemType.REMINDER ||
                                    activeType == CalendarItemType.APPOINTMENT
                                val time = if (needsAlarm) reminderTimeInput.ifBlank { "09:00" } else ""
                                if (needsAlarm) onRequestNotificationPermission()

                                if (activeType == CalendarItemType.BILL &&
                                    linkToCurrentPayday &&
                                    selectedDayPaydays.isNotEmpty()
                                ) {
                                    onAddBillToPaydayRule(
                                        selectedDayPaydays.first().id,
                                        titleInput,
                                        cents,
                                        notesInput,
                                    )
                                } else {
                                    onAddItem(
                                        activeType,
                                        titleInput,
                                        cents,
                                        if (activeType == CalendarItemType.SHOPPING) qty else 1.0,
                                        if (activeType == CalendarItemType.SHOPPING) unitCents else 0L,
                                        notesInput,
                                        needsAlarm,
                                        time,
                                        if (activeType == CalendarItemType.BILL && repeatMonthly) 6 else 1,
                                    )
                                }
                                titleInput = ""
                                amountInput = ""
                                qtyInput = "1"
                                unitCostInput = ""
                                notesInput = ""
                                repeatMonthly = false
                                linkToCurrentPayday = false
                            },
                            enabled = !isMutating && titleInput.trim().isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = submitColor,
                                contentColor = Color(0xFF091310),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("quick_add_submit_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Add ${activeType.label} to ${selectedDate.month}/${selectedDate.day}",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        // 6. Paydays & Income on This Date
        if (dayIncome.isNotEmpty()) {
            Text(
                text = "PAYDAYS & ADDED MONEY",
                style = MaterialTheme.typography.labelLarge,
                color = payPlanColors.payday,
                fontWeight = FontWeight.Bold,
            )
            dayIncome.forEach { incomeItem ->
                DayChecklistItemRow(
                    item = incomeItem,
                    onToggle = { onToggleItem(incomeItem) },
                    onEdit = { onOpenEditEntry(incomeItem) },
                    onToggleSkipped = if (incomeItem.isProjectedRecurring()) {
                        { skip -> onToggleSkipped(incomeItem, skip) }
                    } else null,
                    onDelete = { onDeleteItem(incomeItem) },
                    onTestReminder = { onSendTestReminder(incomeItem) },
                )
            }
        }

        // 7. Red Bills Checklist
        if (dayBills.isNotEmpty()) {
            val totalBillsCents = dayBills.sumOf { it.amountCents }
            val unpaidBillsCents = dayBills.filter { !it.completed }.sumOf { it.amountCents }
            val paidCount = dayBills.count { it.completed }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "BILLS TO PAY ($paidCount/${dayBills.size} PAID)",
                    style = MaterialTheme.typography.labelLarge,
                    color = payPlanColors.billRed,
                    fontWeight = FontWeight.Bold,
                )
                if (totalBillsCents > 0L) {
                    Text(
                        text = if (unpaidBillsCents > 0L) {
                            "${CalendarDateUtils.formatCurrency(unpaidBillsCents)} left"
                        } else {
                            "All ${CalendarDateUtils.formatCurrency(totalBillsCents)} paid"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                        color = if (unpaidBillsCents > 0L) payPlanColors.billRed else payPlanColors.payday,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            dayBills.forEach { bill ->
                RedBillChecklistRow(
                    bill = bill,
                    onToggle = { onToggleItem(bill) },
                    onEdit = { onOpenEditEntry(bill) },
                    onToggleSkipped = if (bill.isProjectedRecurring()) {
                        { skip -> onToggleSkipped(bill, skip) }
                    } else null,
                    onDelete = { onDeleteItem(bill) },
                    onTestReminder = { onSendTestReminder(bill) },
                )
            }
        }

        // 8. To-Dos, Extra Spend & Quick Notes
        if (dayOtherItems.isNotEmpty()) {
            Text(
                text = "TO-DOS, EXTRA SPEND & NOTES",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            dayOtherItems.forEach { item ->
                DayChecklistItemRow(
                    item = item,
                    onToggle = { onToggleItem(item) },
                    onEdit = { onOpenEditEntry(item) },
                    onDelete = { onDeleteItem(item) },
                    onTestReminder = { onSendTestReminder(item) },
                )
            }
        }

        // 9. Skipped Occurrences (one-tap restore)
        if (skippedItems.isNotEmpty()) {
            SkippedOccurrencesCard(
                skippedItems = skippedItems,
                onRestore = { item -> onToggleSkipped(item, false) },
            )
        }

        if (activeItems.isEmpty() && skippedItems.isEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Checklist,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = "Nothing scheduled yet for ${selectedDate.month}/${selectedDate.day}",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "Tap Add Entry above or use Shopping / Appointments / Quick Add.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppointmentsAndRemindersSection(
    selectedDate: CalendarDate,
    appointments: List<CalendarItem>,
    isMutating: Boolean,
    initiallyExpanded: Boolean,
    onSaveAppointment: (title: String, timeHHmm: String, note: String, alarmEnabled: Boolean) -> Unit,
    onToggleCompleted: (CalendarItem) -> Unit,
    onEditItem: (CalendarItem) -> Unit,
    onToggleAlarm: (CalendarItem) -> Unit,
    onTestAlarm: (CalendarItem) -> Unit,
    onDelete: (CalendarItem) -> Unit,
) {
    val context = LocalContext.current
    val payPlanColors = LocalPayPlanColors.current
    var showForm by remember(selectedDate) { mutableStateOf(initiallyExpanded || appointments.isEmpty()) }
    var apptTitle by remember(selectedDate) { mutableStateOf("") }
    var apptTime by remember(selectedDate) { mutableStateOf("09:00") }
    var apptNote by remember(selectedDate) { mutableStateOf("") }
    var alarmEnabled by remember(selectedDate) { mutableStateOf(true) }

    val openTimePicker = {
        val parts = apptTime.split(":")
        val initHour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
        val initMin = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        TimePickerDialog(
            context,
            { _, hourOfDay, minute ->
                apptTime = String.format(Locale.US, "%02d:%02d", hourOfDay, minute)
            },
            initHour,
            initMin,
            false,
        ).show()
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = payPlanColors.reminderAmberContainer.copy(alpha = 0.28f),
        ),
        border = BorderStroke(1.dp, payPlanColors.reminderAmber.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("appointments_reminders_section"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(payPlanColors.reminderAmberContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EventAvailable,
                            contentDescription = null,
                            tint = payPlanColors.reminderAmber,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Appointments & Reminders",
                            style = MaterialTheme.typography.titleMedium,
                            color = payPlanColors.reminderAmber,
                            fontWeight = FontWeight.Bold,
                        )
                        val activeAlarmCount = appointments.count { it.reminderEnabled && !it.completed }
                        Text(
                            text = if (appointments.isEmpty()) {
                                "Add appointment, time, note & alarm"
                            } else {
                                "${appointments.size} scheduled • $activeAlarmCount alarm(s) active"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                OutlinedButton(
                    onClick = { showForm = !showForm },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("toggle_appointment_form_button"),
                ) {
                    Icon(
                        imageVector = if (showForm) Icons.Rounded.Remove else Icons.Rounded.Add,
                        contentDescription = null,
                        tint = payPlanColors.reminderAmber,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (showForm) "Hide" else "Add",
                        color = payPlanColors.reminderAmber,
                    )
                }
            }

            AnimatedVisibility(visible = showForm) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = apptTitle,
                            onValueChange = { apptTitle = it.take(120) },
                            label = { Text("Appointment Title") },
                            placeholder = { Text("Doctor, Bank, Call...") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("appointment_title_input"),
                        )
                        OutlinedButton(
                            onClick = openTimePicker,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, payPlanColors.reminderAmber.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .height(56.dp)
                                .testTag("appointment_time_picker_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = "Pick time",
                                tint = payPlanColors.reminderAmber,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = CalendarDateUtils.formatTime12Hour(apptTime),
                                color = payPlanColors.reminderAmber,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf("08:30", "10:00", "12:00", "15:00", "17:30").forEach { preset ->
                            FilterChip(
                                selected = apptTime == preset,
                                onClick = { apptTime = preset },
                                label = { Text(CalendarDateUtils.formatTime12Hour(preset)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = payPlanColors.reminderAmberContainer,
                                    selectedLabelColor = payPlanColors.reminderAmber,
                                ),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = apptNote,
                        onValueChange = { apptNote = it.take(300) },
                        label = { Text("Quick Reminder Note") },
                        singleLine = false,
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("appointment_note_input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = alarmEnabled, onCheckedChange = { alarmEnabled = it })
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (alarmEnabled) "Alarm alert ON" else "Alarm muted",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (alarmEnabled) payPlanColors.reminderAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Button(
                            onClick = {
                                onSaveAppointment(apptTitle, apptTime, apptNote, alarmEnabled)
                                apptTitle = ""
                                apptNote = ""
                            },
                            enabled = !isMutating && apptTitle.trim().isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = payPlanColors.reminderAmber,
                                contentColor = Color(0xFF261400),
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("save_appointment_button"),
                        ) {
                            Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (appointments.isNotEmpty()) {
                HorizontalDivider(color = payPlanColors.reminderAmber.copy(alpha = 0.25f))
                appointments.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, payPlanColors.reminderAmber.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditItem(item) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = item.completed,
                                onCheckedChange = { onToggleCompleted(item) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = payPlanColors.reminderAmber,
                                    uncheckedColor = payPlanColors.reminderAmber,
                                ),
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (item.reminderTime.isNotBlank()) {
                                        Surface(
                                            color = payPlanColors.reminderAmberContainer,
                                            shape = RoundedCornerShape(6.dp),
                                        ) {
                                            Text(
                                                text = CalendarDateUtils.formatTime12Hour(item.reminderTime),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = payPlanColors.reminderAmber,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (item.notes.isNotBlank()) {
                                    Text(
                                        text = item.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onToggleAlarm(item) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = if (item.reminderEnabled) Icons.Rounded.Alarm else Icons.Rounded.AlarmOff,
                                    contentDescription = if (item.reminderEnabled) "Mute alarm" else "Enable alarm",
                                    tint = if (item.reminderEnabled) payPlanColors.reminderAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { onTestAlarm(item) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = "Ring alarm now for ${item.title}",
                                    tint = payPlanColors.reminderAmber,
                                )
                            }
                            IconButton(
                                onClick = { onDelete(item) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RemoveCircleOutline,
                                    contentDescription = "Remove ${item.title}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
