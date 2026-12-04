package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.PaydayBillTemplate
import com.example.model.PaydayRule
import com.example.model.PaydayScheduleType
import com.example.model.RecurringRuleKind
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalPayPlanColors
import com.example.util.CalendarDate
import com.example.util.CalendarDateUtils
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PaydayRulesSheet(
    selectedDate: CalendarDate,
    rules: List<PaydayRule>,
    paydayBills: List<PaydayBillTemplate>,
    isMutating: Boolean,
    onAddRule: (
        label: String,
        amountCents: Long,
        scheduleType: PaydayScheduleType,
        dayOfMonth: Long,
        nthOrdinal: Long,
        dayOfWeek: Long,
        anchorDate: String,
        ruleKind: RecurringRuleKind,
        notes: String,
    ) -> Unit,
    onUpdateRule: (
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
    ) -> Unit,
    onToggleActive: (PaydayRule) -> Unit,
    onDeleteRule: (String) -> Unit,
    onAddPaydayBill: (paydayRuleId: String, title: String, amountCents: Long) -> Unit,
    onDeletePaydayBill: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val payPlanColors = LocalPayPlanColors.current

    var editingRule by remember { mutableStateOf<PaydayRule?>(null) }
    var ruleKind by remember { mutableStateOf(RecurringRuleKind.PAYDAY) }
    var label by remember { mutableStateOf("Paycheck") }
    var amountInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }
    var scheduleType by remember { mutableStateOf(PaydayScheduleType.NTH_WEEKDAY) }
    var nthOrdinal by remember { mutableIntStateOf(3) }
    var dayOfWeek by remember { mutableIntStateOf(3) }
    var dayOfMonthInput by remember { mutableStateOf("30") }
    var anchorDateInput by remember(selectedDate) { mutableStateOf(selectedDate.toDateKey()) }

    fun loadRuleForEdit(rule: PaydayRule) {
        editingRule = rule
        ruleKind = rule.kindEnum()
        label = rule.label
        amountInput = if (rule.amountCents > 0L) String.format(Locale.US, "%.2f", rule.amountCents / 100.0) else ""
        notesInput = rule.notes
        scheduleType = rule.scheduleEnum()
        nthOrdinal = rule.nthOrdinal.toInt().coerceIn(1, 5)
        dayOfWeek = rule.dayOfWeek.toInt().coerceIn(1, 7)
        dayOfMonthInput = rule.dayOfMonth.toString()
        anchorDateInput = rule.anchorDate
    }

    fun resetForm() {
        editingRule = null
        label = if (ruleKind == RecurringRuleKind.PAYDAY) "Paycheck" else ""
        amountInput = ""
        notesInput = ""
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = payPlanColors.paydayContainer,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EventRepeat,
                        contentDescription = null,
                        tint = payPlanColors.payday,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (editingRule != null) "Edit Recurring Rule" else "Recurring Paydays & Bills",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Configure Nth-weekday (e.g. 3rd Wed), monthly day, or biweekly paydays & recurring bills.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (editingRule != null) {
                    TextButton(onClick = ::resetForm) {
                        Text("New Rule")
                    }
                }
            }

            // Rule Kind Selector: Recurring Payday vs Recurring Bill
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RecurringRuleKind.entries.forEach { kind ->
                    val isSelected = ruleKind == kind
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            ruleKind = kind
                            if (editingRule == null && (label == "Paycheck" || label.isBlank())) {
                                label = if (kind == RecurringRuleKind.PAYDAY) "Paycheck" else "Monthly Bill"
                            }
                        },
                        label = { Text(kind.displayName, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (kind == RecurringRuleKind.PAYDAY) payPlanColors.paydayContainer else payPlanColors.billRedContainer,
                            selectedLabelColor = if (kind == RecurringRuleKind.PAYDAY) payPlanColors.payday else payPlanColors.billRed,
                        ),
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AssistChip(
                    onClick = {
                        ruleKind = RecurringRuleKind.PAYDAY
                        label = "3rd Wed Payday"
                        scheduleType = PaydayScheduleType.NTH_WEEKDAY
                        nthOrdinal = 3
                        dayOfWeek = 3
                    },
                    label = { Text("3rd Wed Payday") },
                )
                AssistChip(
                    onClick = {
                        ruleKind = RecurringRuleKind.PAYDAY
                        label = "30th Payday"
                        scheduleType = PaydayScheduleType.DAY_OF_MONTH
                        dayOfMonthInput = "30"
                    },
                    label = { Text("30th Payday") },
                )
                AssistChip(
                    onClick = {
                        ruleKind = RecurringRuleKind.PAYDAY
                        label = "Biweekly Paycheck"
                        scheduleType = PaydayScheduleType.BIWEEKLY
                        anchorDateInput = selectedDate.toDateKey()
                    },
                    label = { Text("Biweekly Pay") },
                )
                AssistChip(
                    onClick = {
                        ruleKind = RecurringRuleKind.BILL
                        label = "Monthly Rent"
                        scheduleType = PaydayScheduleType.DAY_OF_MONTH
                        dayOfMonthInput = "1"
                    },
                    label = { Text("1st Monthly Bill") },
                )
            }

            OutlinedTextField(
                value = label,
                onValueChange = { label = it.take(60) },
                label = { Text(if (ruleKind == RecurringRuleKind.PAYDAY) "Payday Label" else "Recurring Bill Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payday_label_input"),
            )

            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = it },
                label = { Text(if (ruleKind == RecurringRuleKind.PAYDAY) "Paycheck Amount ($)" else "Bill Cost ($)") },
                placeholder = { Text("0.00") },
                leadingIcon = {
                    Icon(Icons.Rounded.AttachMoney, contentDescription = null)
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payday_amount_input"),
            )

            OutlinedTextField(
                value = notesInput,
                onValueChange = { notesInput = it.take(300) },
                label = { Text("Notes (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = "Schedule Pattern",
                style = MaterialTheme.typography.labelLarge,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PaydayScheduleType.entries.forEach { type ->
                    FilterChip(
                        selected = scheduleType == type,
                        onClick = { scheduleType = type },
                        label = { Text(type.displayName) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = payPlanColors.paydayContainer,
                            selectedLabelColor = payPlanColors.onPaydayContainer,
                        ),
                    )
                }
            }

            when (scheduleType) {
                PaydayScheduleType.NTH_WEEKDAY -> {
                    Text(
                        text = "Which occurrence in the month?",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1 to "1st", 2 to "2nd", 3 to "3rd", 4 to "4th", 5 to "Last").forEach { (ord, name) ->
                            FilterChip(
                                selected = nthOrdinal == ord,
                                onClick = { nthOrdinal = ord },
                                label = { Text(name) },
                            )
                        }
                    }
                    Text(
                        text = "Day of week",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            1 to "Mon",
                            2 to "Tue",
                            3 to "Wed",
                            4 to "Thu",
                            5 to "Fri",
                            6 to "Sat",
                            7 to "Sun",
                        ).forEach { (dow, name) ->
                            FilterChip(
                                selected = dayOfWeek == dow,
                                onClick = { dayOfWeek = dow },
                                label = { Text(name) },
                            )
                        }
                    }
                }

                PaydayScheduleType.DAY_OF_MONTH -> {
                    OutlinedTextField(
                        value = dayOfMonthInput,
                        onValueChange = { raw ->
                            dayOfMonthInput = raw.filter { it.isDigit() }.take(2)
                        },
                        label = { Text("Day of Month (1–31)") },
                        supportingText = { Text("Shorter months clamp cleanly (e.g., Feb 28/29 for 30th).") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                PaydayScheduleType.BIWEEKLY, PaydayScheduleType.ONE_TIME -> {
                    OutlinedTextField(
                        value = anchorDateInput,
                        onValueChange = { anchorDateInput = it.take(10) },
                        label = {
                            Text(
                                if (scheduleType == PaydayScheduleType.BIWEEKLY) {
                                    "Starting Date (YYYY-MM-DD)"
                                } else {
                                    "Date (YYYY-MM-DD)"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Button(
                onClick = {
                    val dom = (dayOfMonthInput.toLongOrNull() ?: 30L).coerceIn(1L, 31L)
                    val cents = CalendarDateUtils.parseCurrencyToCents(amountInput)
                    val safeAnchor = if (CalendarDateUtils.parseDateKey(anchorDateInput) != null) {
                        anchorDateInput
                    } else {
                        selectedDate.toDateKey()
                    }
                    val currentEditing = editingRule
                    if (currentEditing != null) {
                        onUpdateRule(
                            currentEditing.id,
                            label.ifBlank { currentEditing.label },
                            cents,
                            scheduleType,
                            dom,
                            nthOrdinal.toLong(),
                            dayOfWeek.toLong(),
                            safeAnchor,
                            currentEditing.active,
                            ruleKind,
                            notesInput,
                            currentEditing.createdAtMillis,
                        )
                    } else {
                        onAddRule(
                            label.ifBlank { if (ruleKind == RecurringRuleKind.PAYDAY) "Payday" else "Recurring Bill" },
                            cents,
                            scheduleType,
                            dom,
                            nthOrdinal.toLong(),
                            dayOfWeek.toLong(),
                            safeAnchor,
                            ruleKind,
                            notesInput,
                        )
                    }
                    resetForm()
                },
                enabled = !isMutating && label.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (ruleKind == RecurringRuleKind.PAYDAY) payPlanColors.payday else payPlanColors.billRed,
                    contentColor = Color(0xFF002416),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_payday_rule_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (editingRule != null) "Save Rule Changes" else "Save ${ruleKind.displayName}",
                    fontWeight = FontWeight.Bold,
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Text(
                text = "Saved Recurring Paydays & Bills (${rules.size})",
                style = MaterialTheme.typography.titleMedium,
            )

            if (rules.isEmpty()) {
                Text(
                    text = "No recurring rules added yet. Tap a preset above like \"3rd Wed Payday\" or \"1st Monthly Bill\" to start.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                rules.forEach { rule ->
                    val linkedBills = paydayBills.filter { it.paydayRuleId == rule.id }
                    RecurringRuleCard(
                        rule = rule,
                        linkedBills = linkedBills,
                        isMutating = isMutating,
                        onEdit = { loadRuleForEdit(rule) },
                        onToggleActive = { onToggleActive(rule) },
                        onDeleteRule = { onDeleteRule(rule.id) },
                        onAddPaydayBill = { title, cents ->
                            onAddPaydayBill(rule.id, title, cents)
                        },
                        onDeletePaydayBill = onDeletePaydayBill,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecurringRuleCard(
    rule: PaydayRule,
    linkedBills: List<PaydayBillTemplate>,
    isMutating: Boolean,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
    onDeleteRule: () -> Unit,
    onAddPaydayBill: (title: String, amountCents: Long) -> Unit,
    onDeletePaydayBill: (String) -> Unit,
) {
    val payPlanColors = LocalPayPlanColors.current
    val isPayday = rule.kindEnum() == RecurringRuleKind.PAYDAY
    val accent = if (isPayday) payPlanColors.payday else payPlanColors.billRed
    var billTitle by remember { mutableStateOf("") }
    var billAmount by remember { mutableStateOf("") }
    val totalLinkedCents = linkedBills.sumOf { it.amountCents }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${rule.kindEnum().displayName.uppercase()} • ${rule.label}",
                        style = MaterialTheme.typography.titleSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = CalendarDateUtils.describePaydayRule(rule),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (rule.amountCents > 0L) {
                        Text(
                            text = if (isPayday) {
                                "+${CalendarDateUtils.formatCurrency(rule.amountCents)}"
                            } else {
                                "-${CalendarDateUtils.formatCurrency(rule.amountCents)}"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                            color = accent,
                        )
                    }
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit rule ${rule.label}",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Switch(
                    checked = rule.active,
                    onCheckedChange = { onToggleActive() },
                )
                IconButton(
                    onClick = onDeleteRule,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete rule ${rule.label}",
                        tint = payPlanColors.billRed,
                    )
                }
            }

            if (isPayday) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Must-Pay Red Bills on This Payday",
                        style = MaterialTheme.typography.labelLarge,
                        color = payPlanColors.billRed,
                    )
                    if (totalLinkedCents > 0L) {
                        Text(
                            text = "Total ${CalendarDateUtils.formatCurrency(totalLinkedCents)}",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                            color = payPlanColors.billRed,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                linkedBills.forEach { bill ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = payPlanColors.billRedContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = bill.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = payPlanColors.billRed,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = CalendarDateUtils.formatCurrency(bill.amountCents),
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                color = payPlanColors.billRed,
                                fontWeight = FontWeight.Bold,
                            )
                            IconButton(
                                onClick = { onDeletePaydayBill(bill.id) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RemoveCircleOutline,
                                    contentDescription = "Remove must-pay bill ${bill.title}",
                                    tint = payPlanColors.billRed,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = billTitle,
                        onValueChange = { billTitle = it.take(120) },
                        label = { Text("Bill Name") },
                        placeholder = { Text("Rent, Electric...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = billAmount,
                        onValueChange = { billAmount = it },
                        label = { Text("$ Cost") },
                        placeholder = { Text("0.00") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.width(98.dp),
                    )
                }
                OutlinedButton(
                    onClick = {
                        val cents = CalendarDateUtils.parseCurrencyToCents(billAmount)
                        onAddPaydayBill(billTitle, cents)
                        billTitle = ""
                        billAmount = ""
                    },
                    enabled = !isMutating && billTitle.trim().isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, payPlanColors.billRed.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = payPlanColors.billRed,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Add Must-Pay Bill to ${rule.label}",
                        color = payPlanColors.billRed,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
