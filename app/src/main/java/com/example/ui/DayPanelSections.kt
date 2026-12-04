package com.example.ui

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
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayActionToolbarCard(
    selectedDate: CalendarDate,
    isPinnedToShade: Boolean,
    onOpenNewEntryEditor: () -> Unit,
    onOpenCarryDialog: () -> Unit,
    onTextSms: (onlyShopping: Boolean) -> Unit,
    onShareText: (onlyShopping: Boolean) -> Unit,
    onTogglePinToShade: () -> Unit,
) {
    val payPlanColors = LocalPayPlanColors.current
    var showShareMenu by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = CalendarDateUtils.friendlyDateLabel(selectedDate),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = onOpenNewEntryEditor,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = payPlanColors.payday,
                        contentColor = Color(0xFF003824),
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("day_full_add_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Entry", fontWeight = FontWeight.Bold)
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AssistChip(
                    onClick = onOpenCarryDialog,
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.DriveFileMove,
                            contentDescription = null,
                            tint = payPlanColors.shoppingTeal,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = { Text("Carry Next Mo") },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = payPlanColors.shoppingTealContainer,
                        labelColor = payPlanColors.shoppingTeal,
                    ),
                    modifier = Modifier.testTag("day_carry_next_month_chip"),
                )

                Box {
                    AssistChip(
                        onClick = { showShareMenu = true },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Sms,
                                contentDescription = null,
                                tint = payPlanColors.todoBlue,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text("Text / Share") },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = payPlanColors.todoBlueContainer,
                            labelColor = payPlanColors.todoBlue,
                        ),
                        modifier = Modifier.testTag("day_text_share_chip"),
                    )
                    DropdownMenu(
                        expanded = showShareMenu,
                        onDismissRequest = { showShareMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Text Day Summary (SMS)") },
                            leadingIcon = { Icon(Icons.Rounded.Sms, contentDescription = null) },
                            onClick = {
                                showShareMenu = false
                                onTextSms(false)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Text Shopping List Only") },
                            leadingIcon = { Icon(Icons.Rounded.ShoppingCart, contentDescription = null) },
                            onClick = {
                                showShareMenu = false
                                onTextSms(true)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Share to Any App") },
                            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                            onClick = {
                                showShareMenu = false
                                onShareText(false)
                            },
                        )
                    }
                }

                AssistChip(
                    onClick = onTogglePinToShade,
                    leadingIcon = {
                        Icon(
                            if (isPinnedToShade) Icons.Rounded.NotificationsOff else Icons.Rounded.PushPin,
                            contentDescription = null,
                            tint = if (isPinnedToShade) payPlanColors.reminderAmber else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = { Text(if (isPinnedToShade) "Pinned (Tap Unpin)" else "Pin Shade") },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (isPinnedToShade) payPlanColors.reminderAmberContainer else MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = if (isPinnedToShade) payPlanColors.reminderAmber else MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier.testTag("day_pin_shade_chip"),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShoppingListSectionCard(
    selectedDate: CalendarDate,
    shoppingItems: List<CalendarItem>,
    includeShoppingInCushion: Boolean,
    isMutating: Boolean,
    onQuickAddShopping: (title: String, qty: Double, unitCostCents: Long) -> Unit,
    onToggleItem: (CalendarItem) -> Unit,
    onAdjustQty: (CalendarItem, Double) -> Unit,
    onEditItem: (CalendarItem) -> Unit,
    onDeleteItem: (CalendarItem) -> Unit,
    onCarryShopping: () -> Unit,
    onTextShopping: () -> Unit,
    onToggleIncludeInCushion: (Boolean) -> Unit,
) {
    val payPlanColors = LocalPayPlanColors.current
    var itemInput by remember { mutableStateOf("") }
    var qtyInput by remember { mutableStateOf("1") }
    var unitCostInput by remember { mutableStateOf("") }
    var showInlineAdd by remember(selectedDate) { mutableStateOf(shoppingItems.isEmpty()) }

    val totalEstimateCents = shoppingItems.sumOf { it.effectiveTotalCents() }
    val remainingEstimateCents = shoppingItems.filter { !it.completed }.sumOf { it.effectiveTotalCents() }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = payPlanColors.shoppingTealContainer.copy(alpha = 0.25f)),
        border = BorderStroke(1.dp, payPlanColors.shoppingTeal.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shopping_list_section"),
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
                            .background(payPlanColors.shoppingTealContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShoppingCart,
                            contentDescription = null,
                            tint = payPlanColors.shoppingTeal,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Shopping List (${shoppingItems.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = payPlanColors.shoppingTeal,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Qty × Unit Cost -> live Rough Estimate Total",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                OutlinedButton(
                    onClick = { showInlineAdd = !showInlineAdd },
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(
                        if (showInlineAdd) Icons.Rounded.Remove else Icons.Rounded.Add,
                        contentDescription = null,
                        tint = payPlanColors.shoppingTeal,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (showInlineAdd) "Hide" else "Add", color = payPlanColors.shoppingTeal)
                }
            }

            if (showInlineAdd) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = itemInput,
                            onValueChange = { itemInput = it.take(100) },
                            label = { Text("Item Name") },
                            placeholder = { Text("Milk, Eggs, Coffee...") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.4f)
                                .testTag("shopping_inline_title"),
                        )
                        OutlinedTextField(
                            value = qtyInput,
                            onValueChange = { qtyInput = it },
                            label = { Text("Qty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .width(72.dp)
                                .testTag("shopping_inline_qty"),
                        )
                        OutlinedTextField(
                            value = unitCostInput,
                            onValueChange = { unitCostInput = it },
                            label = { Text("Unit $") },
                            placeholder = { Text("0.00") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .width(92.dp)
                                .testTag("shopping_inline_unit_cost"),
                        )
                    }
                    Button(
                        onClick = {
                            val qty = CalendarDateUtils.parseQuantity(qtyInput)
                            val unit = CalendarDateUtils.parseCurrencyToCents(unitCostInput)
                            onQuickAddShopping(itemInput, qty, unit)
                            itemInput = ""
                            qtyInput = "1"
                            unitCostInput = ""
                        },
                        enabled = !isMutating && itemInput.trim().isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = payPlanColors.shoppingTeal,
                            contentColor = Color(0xFF042524),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("shopping_inline_add_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add to Shopping List", fontWeight = FontWeight.Bold)
                    }
                }
            }

            shoppingItems.forEach { item ->
                val unitCost = item.effectiveUnitCostCents()
                val lineTotal = item.effectiveTotalCents()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, payPlanColors.shoppingTeal.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditItem(item) }
                        .testTag("shopping_item_${item.id}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = item.completed,
                            onCheckedChange = { onToggleItem(item) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = payPlanColors.shoppingTeal,
                                uncheckedColor = payPlanColors.shoppingTeal,
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    append("Qty ${CalendarDateUtils.formatQuantity(item.quantity)}")
                                    if (unitCost > 0L) {
                                        append(" @ ${CalendarDateUtils.formatCurrency(unitCost)}")
                                    }
                                    if (item.notes.isNotBlank()) {
                                        append(" • ${item.notes}")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { onAdjustQty(item, -1.0) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease qty", tint = payPlanColors.shoppingTeal)
                        }
                        IconButton(
                            onClick = { onAdjustQty(item, 1.0) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase qty", tint = payPlanColors.shoppingTeal)
                        }
                        if (lineTotal > 0L) {
                            Text(
                                text = CalendarDateUtils.formatCurrency(lineTotal),
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                color = payPlanColors.shoppingTeal,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        IconButton(
                            onClick = { onDeleteItem(item) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                Icons.Rounded.RemoveCircleOutline,
                                contentDescription = "Delete ${item.title}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Prominent Rough Estimate Total Footer
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, payPlanColors.shoppingTeal.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shopping_rough_estimate_footer"),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Rough Estimate Total",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Remaining (unchecked): ${CalendarDateUtils.formatCurrency(remainingEstimateCents)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = CalendarDateUtils.formatCurrency(totalEstimateCents),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                            color = payPlanColors.shoppingTeal,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Factor shopping estimate into Month Cushion",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = includeShoppingInCushion,
                            onCheckedChange = onToggleIncludeInCushion,
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AssistChip(
                            onClick = onCarryShopping,
                            label = { Text("Carry Shopping to Next Mo") },
                            leadingIcon = {
                                Icon(Icons.Rounded.DriveFileMove, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                        )
                        AssistChip(
                            onClick = onTextShopping,
                            label = { Text("Text Shopping List") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaydayTallyCard(
    selectedDate: CalendarDate,
    selectedDayPaydays: List<PaydayRule>,
    tally: PaydayTallySummary,
    onQuickAdjust: (isAddition: Boolean, amountCents: Long, label: String) -> Unit,
    onSelectAddMoneyForm: (isAddition: Boolean) -> Unit,
    onOpenPaydaysSheet: () -> Unit,
) {
    val payPlanColors = LocalPayPlanColors.current
    val isPayday = selectedDayPaydays.isNotEmpty()

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isPayday) {
                payPlanColors.paydayContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isPayday) 1.5.dp else 1.dp,
            color = if (isPayday) payPlanColors.payday else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPayday) "PAYDAY MONEY TALLY" else "ACTIVE PAYDAY TALLY",
                        style = MaterialTheme.typography.labelSmall,
                        color = payPlanColors.payday,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = tally.periodLabel,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                AssistChip(
                    onClick = onOpenPaydaysSheet,
                    label = { Text("Manage Rules") },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = payPlanColors.paydayContainer,
                        labelColor = payPlanColors.onPaydayContainer,
                    ),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TallyStatBox(
                    label = "Added",
                    value = CalendarDateUtils.formatCurrency(tally.totalAddedCents, includeSign = true),
                    valueColor = payPlanColors.payday,
                    modifier = Modifier.weight(1f),
                )
                TallyStatBox(
                    label = "Spent / Paid",
                    value = CalendarDateUtils.formatCurrency(-tally.totalSpentCents),
                    valueColor = payPlanColors.billRed,
                    modifier = Modifier.weight(1f),
                )
                TallyStatBox(
                    label = "Left",
                    value = CalendarDateUtils.formatCurrency(tally.remainingCents),
                    valueColor = if (tally.remainingCents >= 0L) payPlanColors.payday else payPlanColors.billRed,
                    modifier = Modifier.weight(1f),
                )
            }

            if (tally.billsUnpaidCents > 0L) {
                Text(
                    text = "Unpaid red bills in cycle: ${CalendarDateUtils.formatCurrency(tally.billsUnpaidCents)} • After bills: ${
                        CalendarDateUtils.formatCurrency(tally.projectedAfterUnpaidBillsCents)
                    }",
                    style = MaterialTheme.typography.bodySmall,
                    color = payPlanColors.billRed,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            Text(
                text = "Quick Add / Subtract on ${selectedDate.month}/${selectedDate.day}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AssistChip(
                    onClick = { onQuickAdjust(true, 5000L, "Added cash") },
                    label = { Text("+$50") },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = payPlanColors.paydayContainer,
                        labelColor = payPlanColors.onPaydayContainer,
                    ),
                    modifier = Modifier.testTag("quick_add_50_chip"),
                )
                AssistChip(
                    onClick = { onQuickAdjust(true, 10000L, "Added cash") },
                    label = { Text("+$100") },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = payPlanColors.paydayContainer,
                        labelColor = payPlanColors.onPaydayContainer,
                    ),
                )
                AssistChip(
                    onClick = { onQuickAdjust(false, 2000L, "Quick spend") },
                    label = { Text("-$20") },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = payPlanColors.billRedContainer,
                        labelColor = payPlanColors.onBillRedContainer,
                    ),
                    modifier = Modifier.testTag("quick_sub_20_chip"),
                )
                AssistChip(
                    onClick = { onQuickAdjust(false, 5000L, "Quick spend") },
                    label = { Text("-$50") },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = payPlanColors.billRedContainer,
                        labelColor = payPlanColors.onBillRedContainer,
                    ),
                )
                AssistChip(
                    onClick = { onSelectAddMoneyForm(true) },
                    label = { Text("+ Custom") },
                )
                AssistChip(
                    onClick = { onSelectAddMoneyForm(false) },
                    label = { Text("- Custom") },
                )
            }
        }
    }
}

@Composable
private fun TallyStatBox(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                color = valueColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun RedBillChecklistRow(
    bill: CalendarItem,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onToggleSkipped: ((Boolean) -> Unit)? = null,
    onDelete: () -> Unit,
    onTestReminder: () -> Unit,
) {
    val payPlanColors = LocalPayPlanColors.current
    val alpha = if (bill.completed) 0.58f else 1f

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = payPlanColors.billRedContainer.copy(alpha = if (bill.completed) 0.35f else 0.72f),
        border = BorderStroke(1.dp, payPlanColors.billRed.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = bill.completed,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = payPlanColors.billRed,
                    uncheckedColor = payPlanColors.billRed,
                    checkmarkColor = Color.White,
                ),
                modifier = Modifier.minimumInteractiveComponentSize(),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bill.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = payPlanColors.billRed.copy(alpha = alpha),
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (bill.completed) TextDecoration.LineThrough else TextDecoration.None,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (bill.completed) "PAID" else "DUE",
                        style = MaterialTheme.typography.labelSmall,
                        color = payPlanColors.billRed.copy(alpha = alpha),
                    )
                    if (bill.isProjectedRecurring()) {
                        Text(
                            text = "Recurring",
                            style = MaterialTheme.typography.labelSmall,
                            color = payPlanColors.onBillRedContainer.copy(alpha = 0.8f),
                        )
                    }
                    if (bill.reminderEnabled && bill.reminderTime.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable(onClick = onTestReminder),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = "Bill reminder at ${bill.reminderTime}",
                                tint = payPlanColors.billRed,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = bill.reminderTime,
                                style = MaterialTheme.typography.labelSmall,
                                color = payPlanColors.billRed,
                            )
                        }
                    }
                }
                if (bill.notes.isNotBlank()) {
                    Text(
                        text = bill.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = payPlanColors.onBillRedContainer.copy(alpha = 0.85f),
                    )
                }
            }
            if (bill.amountCents > 0L) {
                Text(
                    text = CalendarDateUtils.formatCurrency(bill.amountCents),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                    color = payPlanColors.billRed.copy(alpha = alpha),
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (bill.completed) TextDecoration.LineThrough else TextDecoration.None,
                )
            }
            if (bill.isProjectedRecurring() && onToggleSkipped != null) {
                TextButton(
                    onClick = { onToggleSkipped(true) },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text("Skip", style = MaterialTheme.typography.labelSmall, color = payPlanColors.billRed)
                }
            } else {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit ${bill.title}", tint = payPlanColors.billRed)
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.RemoveCircleOutline,
                    contentDescription = "Delete bill ${bill.title}",
                    tint = payPlanColors.billRed,
                )
            }
        }
    }
}

@Composable
fun DayChecklistItemRow(
    item: CalendarItem,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onToggleSkipped: ((Boolean) -> Unit)? = null,
    onDelete: () -> Unit,
    onTestReminder: () -> Unit,
) {
    val payPlanColors = LocalPayPlanColors.current
    val type = item.typeEnum()
    val accent = when (type) {
        CalendarItemType.INCOME -> payPlanColors.payday
        CalendarItemType.EXPENSE -> payPlanColors.billRed
        CalendarItemType.TODO -> payPlanColors.todoBlue
        CalendarItemType.SHOPPING -> payPlanColors.shoppingTeal
        CalendarItemType.APPOINTMENT, CalendarItemType.REMINDER -> payPlanColors.reminderAmber
        CalendarItemType.NOTE -> payPlanColors.notePlum
        CalendarItemType.BILL -> payPlanColors.billRed
    }
    val badgeBg = when (type) {
        CalendarItemType.INCOME -> payPlanColors.paydayContainer
        CalendarItemType.EXPENSE -> payPlanColors.billRedContainer
        CalendarItemType.TODO -> payPlanColors.todoBlueContainer
        CalendarItemType.SHOPPING -> payPlanColors.shoppingTealContainer
        CalendarItemType.APPOINTMENT, CalendarItemType.REMINDER -> payPlanColors.reminderAmberContainer
        CalendarItemType.NOTE -> payPlanColors.notePlumContainer
        CalendarItemType.BILL -> payPlanColors.billRedContainer
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (type) {
                CalendarItemType.INCOME -> {
                    Checkbox(
                        checked = item.completed,
                        onCheckedChange = { onToggle() },
                        colors = CheckboxDefaults.colors(
                            checkedColor = payPlanColors.payday,
                            uncheckedColor = payPlanColors.payday,
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    )
                }
                CalendarItemType.EXPENSE -> {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(badgeBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TrendingDown,
                            contentDescription = "Spent money",
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                }
                CalendarItemType.NOTE -> {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(badgeBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = "Quick note",
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                }
                else -> {
                    Checkbox(
                        checked = item.completed,
                        onCheckedChange = { onToggle() },
                        colors = CheckboxDefaults.colors(
                            checkedColor = accent,
                            uncheckedColor = accent,
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = when (type) {
                                    CalendarItemType.INCOME -> Icons.Rounded.TrendingUp
                                    CalendarItemType.SHOPPING -> Icons.Rounded.ShoppingCart
                                    CalendarItemType.REMINDER -> Icons.Rounded.NotificationsActive
                                    CalendarItemType.NOTE -> Icons.Rounded.EditNote
                                    CalendarItemType.BILL -> Icons.Rounded.ReceiptLong
                                    else -> Icons.Rounded.Checklist
                                },
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                text = if (type == CalendarItemType.INCOME) {
                                    if (item.completed) "Received" else "Scheduled"
                                } else {
                                    type.label
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                            )
                        }
                    }
                    if (item.reminderEnabled && item.reminderTime.isNotBlank()) {
                        Text(
                            text = "Bell ${item.reminderTime}",
                            style = MaterialTheme.typography.labelSmall,
                            color = payPlanColors.reminderAmber,
                            modifier = Modifier.clickable(onClick = onTestReminder),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (
                        item.completed &&
                        type != CalendarItemType.EXPENSE &&
                        type != CalendarItemType.INCOME &&
                        type != CalendarItemType.NOTE
                    ) {
                        TextDecoration.LineThrough
                    } else {
                        TextDecoration.None
                    },
                )
                if (item.notes.isNotBlank()) {
                    Text(
                        text = item.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (item.amountCents > 0L) {
                val signedAmount = when (type) {
                    CalendarItemType.INCOME -> CalendarDateUtils.formatCurrency(item.amountCents, includeSign = true)
                    CalendarItemType.EXPENSE -> CalendarDateUtils.formatCurrency(-item.amountCents)
                    else -> CalendarDateUtils.formatCurrency(item.amountCents)
                }
                Text(
                    text = signedAmount,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                    color = accent,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (item.isProjectedRecurring() && onToggleSkipped != null) {
                TextButton(
                    onClick = { onToggleSkipped(true) },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text("Skip", style = MaterialTheme.typography.labelSmall, color = accent)
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.RemoveCircleOutline,
                    contentDescription = "Delete ${item.title}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun SkippedOccurrencesCard(
    skippedItems: List<CalendarItem>,
    onRestore: (CalendarItem) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Skipped on this date (${skippedItems.size})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            skippedItems.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${item.typeEnum().label}: ${item.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textDecoration = TextDecoration.LineThrough,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { onRestore(item) }) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Restore")
                    }
                }
            }
        }
    }
}
