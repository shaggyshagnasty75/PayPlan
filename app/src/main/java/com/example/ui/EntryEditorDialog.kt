package com.example.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.CalendarItem
import com.example.model.CalendarItemType
import com.example.model.PaydayRule
import com.example.model.PaydayScheduleType
import com.example.model.RecurringRuleKind
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalPayPlanColors
import com.example.util.CalendarDateUtils
import java.util.Locale
import kotlin.math.roundToLong

data class EntrySavePayload(
    val existingId: String?,
    val dateKey: String,
    val itemType: CalendarItemType,
    val title: String,
    val amountCents: Long,
    val quantity: Double,
    val unitCostCents: Long,
    val completed: Boolean,
    val skipped: Boolean,
    val notes: String,
    val reminderEnabled: Boolean,
    val reminderTime: String,
    val linkToPaydayRuleId: String? = null,
    val createRecurringRuleKind: RecurringRuleKind? = null,
    val scheduleType: PaydayScheduleType = PaydayScheduleType.NTH_WEEKDAY,
    val dayOfMonth: Long = 1L,
    val nthOrdinal: Long = 3L,
    val dayOfWeek: Long = 3L,
    val anchorDate: String = dateKey,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EntryEditorDialog(
    initialDateKey: String,
    existingItem: CalendarItem? = null,
    initialType: CalendarItemType = CalendarItemType.BILL,
    matchingPaydays: List<PaydayRule> = emptyList(),
    onRequestNotificationPermission: () -> Unit = {},
    onSave: (EntrySavePayload) -> Unit,
    onDelete: ((CalendarItem) -> Unit)? = null,
    onToggleSkipped: ((CalendarItem, Boolean) -> Unit)? = null,
    onOpenPaydaysSheet: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val payPlanColors = LocalPayPlanColors.current
    val isEditing = existingItem != null
    val initialDate = CalendarDateUtils.parseDateKey(existingItem?.dateKey ?: initialDateKey)
        ?: CalendarDateUtils.today()

    var selectedType by remember(existingItem, initialType) {
        mutableStateOf(existingItem?.typeEnum() ?: initialType)
    }
    var dateKey by remember(existingItem, initialDateKey) {
        mutableStateOf(existingItem?.dateKey ?: initialDateKey)
    }
    var title by remember(existingItem) {
        mutableStateOf(existingItem?.title ?: "")
    }
    var amountInput by remember(existingItem) {
        val cents = existingItem?.amountCents ?: 0L
        mutableStateOf(if (cents > 0L) String.format(Locale.US, "%.2f", cents / 100.0) else "")
    }
    var quantityInput by remember(existingItem) {
        mutableStateOf(CalendarDateUtils.formatQuantity(existingItem?.quantity ?: 1.0))
    }
    var unitCostInput by remember(existingItem) {
        val unit = existingItem?.effectiveUnitCostCents() ?: 0L
        mutableStateOf(if (unit > 0L) String.format(Locale.US, "%.2f", unit / 100.0) else "")
    }
    var notes by remember(existingItem) {
        mutableStateOf(existingItem?.notes ?: "")
    }
    var completed by remember(existingItem) {
        mutableStateOf(existingItem?.completed ?: false)
    }
    var skipped by remember(existingItem) {
        mutableStateOf(existingItem?.skipped ?: false)
    }
    var reminderEnabled by remember(existingItem) {
        mutableStateOf(
            existingItem?.reminderEnabled ?: (initialType == CalendarItemType.APPOINTMENT || initialType == CalendarItemType.REMINDER)
        )
    }
    var reminderTime by remember(existingItem) {
        mutableStateOf(existingItem?.reminderTime?.ifBlank { "09:00" } ?: "09:00")
    }

    // Add-only recurring options
    var repeatAsRule by remember { mutableStateOf(false) }
    var linkToCurrentPayday by remember { mutableStateOf(false) }
    var scheduleType by remember { mutableStateOf(PaydayScheduleType.NTH_WEEKDAY) }
    var nthOrdinal by remember { mutableIntStateOf(3) }
    var dayOfWeek by remember { mutableIntStateOf(CalendarDateUtils.dayOfWeekIso(initialDate)) }
    var dayOfMonthInput by remember { mutableStateOf(initialDate.day.toString()) }
    var confirmDelete by remember { mutableStateOf(false) }

    val parsedQty = CalendarDateUtils.parseQuantity(quantityInput)
    val parsedUnitCents = CalendarDateUtils.parseCurrencyToCents(unitCostInput)
    val computedShoppingSubtotalCents = if (parsedUnitCents > 0L) {
        (parsedQty * parsedUnitCents).roundToLong()
    } else {
        CalendarDateUtils.parseCurrencyToCents(amountInput)
    }

    val openDatePicker = {
        val current = CalendarDateUtils.parseDateKey(dateKey) ?: CalendarDateUtils.today()
        DatePickerDialog(
            context,
            { _, year, month0, day ->
                dateKey = String.format(Locale.US, "%04d-%02d-%02d", year, month0 + 1, day)
            },
            current.year,
            current.month - 1,
            current.day,
        ).show()
    }

    val openTimePicker = {
        val parts = reminderTime.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        TimePickerDialog(
            context,
            { _, hour, min ->
                reminderTime = String.format(Locale.US, "%02d:%02d", hour, min)
            },
            h,
            m,
            false,
        ).show()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp)
                .testTag("entry_editor_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isEditing) "Edit ${selectedType.label}" else "New Entry",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    OutlinedButton(
                        onClick = openDatePicker,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = "Pick date",
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(dateKey, style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (existingItem?.isProjectedRecurring() == true) {
                    Surface(
                        color = payPlanColors.reminderAmberContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "This is a recurring monthly occurrence. Saving updates this date only; Skip ignores it for this month without deleting the rule.",
                                style = MaterialTheme.typography.bodySmall,
                                color = payPlanColors.reminderAmber,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (onToggleSkipped != null) {
                                    OutlinedButton(
                                        onClick = {
                                            val nextSkip = !skipped
                                            skipped = nextSkip
                                            onToggleSkipped(existingItem, nextSkip)
                                            onDismiss()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Text(if (skipped) "Restore Occurrence" else "Skip This Month")
                                    }
                                }
                                if (onOpenPaydaysSheet != null) {
                                    TextButton(
                                        onClick = {
                                            onDismiss()
                                            onOpenPaydaysSheet()
                                        }
                                    ) {
                                        Text("Edit Master Rule")
                                    }
                                }
                            }
                        }
                    }
                }

                // Entry Type Selector
                if (!isEditing || existingItem?.isProjectedRecurring() != true) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        CalendarItemType.entries.forEach { type ->
                            val selected = selectedType == type
                            val chipContainer = when (type) {
                                CalendarItemType.BILL, CalendarItemType.EXPENSE -> payPlanColors.billRedContainer
                                CalendarItemType.INCOME -> payPlanColors.paydayContainer
                                CalendarItemType.SHOPPING -> payPlanColors.shoppingTealContainer
                                CalendarItemType.APPOINTMENT, CalendarItemType.REMINDER -> payPlanColors.reminderAmberContainer
                                CalendarItemType.TODO -> payPlanColors.todoBlueContainer
                                CalendarItemType.NOTE -> payPlanColors.notePlumContainer
                            }
                            val chipText = when (type) {
                                CalendarItemType.BILL, CalendarItemType.EXPENSE -> payPlanColors.billRed
                                CalendarItemType.INCOME -> payPlanColors.payday
                                CalendarItemType.SHOPPING -> payPlanColors.shoppingTeal
                                CalendarItemType.APPOINTMENT, CalendarItemType.REMINDER -> payPlanColors.reminderAmber
                                CalendarItemType.TODO -> payPlanColors.todoBlue
                                CalendarItemType.NOTE -> payPlanColors.notePlum
                            }
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedType = type
                                    if (type == CalendarItemType.APPOINTMENT || type == CalendarItemType.REMINDER) {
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
                                modifier = Modifier.testTag("editor_type_${type.name.lowercase()}"),
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = {
                        Text(
                            when (selectedType) {
                                CalendarItemType.SHOPPING -> "Shopping Item Name"
                                CalendarItemType.BILL -> "Bill Name"
                                CalendarItemType.INCOME -> "Payday / Income Label"
                                CalendarItemType.EXPENSE -> "Expense Description"
                                CalendarItemType.APPOINTMENT -> "Appointment Title"
                                CalendarItemType.REMINDER -> "Reminder Title"
                                CalendarItemType.TODO -> "To-Do Task"
                                CalendarItemType.NOTE -> "Note Title"
                            }
                        )
                    },
                    singleLine = selectedType != CalendarItemType.NOTE,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_title_input"),
                )

                if (selectedType == CalendarItemType.SHOPPING) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = {
                                val next = (parsedQty - 1.0).coerceAtLeast(1.0)
                                quantityInput = CalendarDateUtils.formatQuantity(next)
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity")
                        }
                        OutlinedTextField(
                            value = quantityInput,
                            onValueChange = { quantityInput = it },
                            label = { Text("Qty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .width(84.dp)
                                .testTag("editor_quantity_input"),
                        )
                        OutlinedButton(
                            onClick = {
                                val next = (parsedQty + 1.0).coerceAtMost(9999.0)
                                quantityInput = CalendarDateUtils.formatQuantity(next)
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase quantity")
                        }
                        OutlinedTextField(
                            value = unitCostInput,
                            onValueChange = { unitCostInput = it },
                            label = { Text("Unit $") },
                            placeholder = { Text("0.00") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("editor_unit_cost_input"),
                        )
                    }
                    Surface(
                        color = payPlanColors.shoppingTealContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Line Subtotal (${CalendarDateUtils.formatQuantity(parsedQty)} × ${
                                    CalendarDateUtils.formatCurrency(parsedUnitCents)
                                })",
                                style = MaterialTheme.typography.labelLarge,
                                color = payPlanColors.shoppingTeal,
                            )
                            Text(
                                text = CalendarDateUtils.formatCurrency(computedShoppingSubtotalCents),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                                color = payPlanColors.shoppingTeal,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                } else if (selectedType == CalendarItemType.BILL ||
                    selectedType == CalendarItemType.INCOME ||
                    selectedType == CalendarItemType.EXPENSE
                ) {
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("Dollar Amount ($)") },
                        placeholder = { Text("0.00") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_amount_input"),
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(500) },
                    label = { Text("Notes / Details (optional)") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_notes_input"),
                )

                if (selectedType != CalendarItemType.NOTE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(
                                checked = completed,
                                onCheckedChange = { completed = it },
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when (selectedType) {
                                    CalendarItemType.BILL -> if (completed) "Paid" else "Unpaid / Due"
                                    CalendarItemType.INCOME -> if (completed) "Received" else "Scheduled"
                                    CalendarItemType.SHOPPING -> if (completed) "Purchased" else "Need to Buy"
                                    else -> if (completed) "Completed" else "Open"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }

                // Reminder / Alarm section
                if (selectedType == CalendarItemType.BILL ||
                    selectedType == CalendarItemType.APPOINTMENT ||
                    selectedType == CalendarItemType.REMINDER ||
                    selectedType == CalendarItemType.TODO
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(
                                checked = reminderEnabled,
                                onCheckedChange = { checked ->
                                    reminderEnabled = checked
                                    if (checked) onRequestNotificationPermission()
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Alarm Reminder", style = MaterialTheme.typography.bodyMedium)
                        }
                        if (reminderEnabled) {
                            OutlinedButton(
                                onClick = openTimePicker,
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(CalendarDateUtils.formatTime12Hour(reminderTime))
                            }
                        }
                    }
                }

                // Recurring options in Create mode for Bills & Income
                if (!isEditing && (selectedType == CalendarItemType.BILL || selectedType == CalendarItemType.INCOME)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    if (selectedType == CalendarItemType.BILL && matchingPaydays.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Switch(
                                checked = linkToCurrentPayday,
                                onCheckedChange = { checked ->
                                    linkToCurrentPayday = checked
                                    if (checked) repeatAsRule = false
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Attach as Must-Pay Bill on \"${matchingPaydays.first().label}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = payPlanColors.billRed,
                            )
                        }
                    }
                    if (!linkToCurrentPayday) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Switch(
                                checked = repeatAsRule,
                                onCheckedChange = { repeatAsRule = it },
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.Rounded.EventRepeat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (selectedType == CalendarItemType.INCOME) {
                                    "Save as Recurring Payday Rule"
                                } else {
                                    "Save as Recurring Bill Rule"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (repeatAsRule) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                PaydayScheduleType.NTH_WEEKDAY,
                                PaydayScheduleType.DAY_OF_MONTH,
                                PaydayScheduleType.BIWEEKLY,
                            ).forEach { st ->
                                FilterChip(
                                    selected = scheduleType == st,
                                    onClick = { scheduleType = st },
                                    label = { Text(st.displayName) },
                                )
                            }
                        }
                        when (scheduleType) {
                            PaydayScheduleType.NTH_WEEKDAY -> {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(1 to "1st", 2 to "2nd", 3 to "3rd", 4 to "4th", 5 to "Last").forEach { (o, l) ->
                                        FilterChip(selected = nthOrdinal == o, onClick = { nthOrdinal = o }, label = { Text(l) })
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun").forEach { (d, l) ->
                                        FilterChip(selected = dayOfWeek == d, onClick = { dayOfWeek = d }, label = { Text(l) })
                                    }
                                }
                            }
                            PaydayScheduleType.DAY_OF_MONTH -> {
                                OutlinedTextField(
                                    value = dayOfMonthInput,
                                    onValueChange = { dayOfMonthInput = it.filter { ch -> ch.isDigit() }.take(2) },
                                    label = { Text("Day of Month (1–31)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            else -> {
                                Text(
                                    text = "Repeats every 2 weeks starting $dateKey",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isEditing && onDelete != null) {
                        if (!confirmDelete) {
                            OutlinedButton(
                                onClick = { confirmDelete = true },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, payPlanColors.billRed.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("editor_delete_button"),
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete item",
                                    tint = payPlanColors.billRed,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Delete", color = payPlanColors.billRed)
                            }
                        } else {
                            Button(
                                onClick = {
                                    onDelete(existingItem!!)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = payPlanColors.billRed,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("editor_confirm_delete_button"),
                            ) {
                                Text("Confirm Delete", fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text("Cancel")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isEditing) {
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Text("Cancel")
                            }
                        }
                        Button(
                            onClick = {
                                val finalCents = if (selectedType == CalendarItemType.SHOPPING) {
                                    computedShoppingSubtotalCents
                                } else {
                                    CalendarDateUtils.parseCurrencyToCents(amountInput)
                                }
                                if (reminderEnabled) onRequestNotificationPermission()
                                onSave(
                                    EntrySavePayload(
                                        existingId = existingItem?.id,
                                        dateKey = dateKey,
                                        itemType = selectedType,
                                        title = title.trim(),
                                        amountCents = finalCents,
                                        quantity = if (selectedType == CalendarItemType.SHOPPING) parsedQty else 1.0,
                                        unitCostCents = if (selectedType == CalendarItemType.SHOPPING) parsedUnitCents else 0L,
                                        completed = completed,
                                        skipped = skipped,
                                        notes = notes.trim(),
                                        reminderEnabled = reminderEnabled,
                                        reminderTime = if (reminderEnabled) reminderTime else "",
                                        linkToPaydayRuleId = if (!isEditing && selectedType == CalendarItemType.BILL && linkToCurrentPayday) {
                                            matchingPaydays.firstOrNull()?.id
                                        } else {
                                            null
                                        },
                                        createRecurringRuleKind = if (!isEditing && repeatAsRule) {
                                            if (selectedType == CalendarItemType.INCOME) RecurringRuleKind.PAYDAY else RecurringRuleKind.BILL
                                        } else {
                                            null
                                        },
                                        scheduleType = scheduleType,
                                        dayOfMonth = (dayOfMonthInput.toLongOrNull() ?: initialDate.day.toLong()).coerceIn(1L, 31L),
                                        nthOrdinal = nthOrdinal.toLong(),
                                        dayOfWeek = dayOfWeek.toLong(),
                                        anchorDate = dateKey,
                                    )
                                )
                                onDismiss()
                            },
                            enabled = title.trim().isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = payPlanColors.payday,
                                contentColor = Color(0xFF003824),
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("editor_save_button"),
                        ) {
                            Text("Save", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
