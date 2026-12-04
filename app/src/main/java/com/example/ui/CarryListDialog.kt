package com.example.ui

import android.app.DatePickerDialog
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.CalendarItem
import com.example.model.CalendarItemType
import com.example.ui.theme.LocalPayPlanColors
import com.example.util.CalendarDate
import com.example.util.CalendarDateUtils

enum class CarryCategoryFilter(val label: String) {
    CHECKLIST_ALL("All Lists"),
    SHOPPING("Shopping Only"),
    TODO("To-Do Only"),
    BILLS("Bills Only"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CarryListDialog(
    sourceDate: CalendarDate,
    dayItems: List<CalendarItem>,
    initialCategory: CarryCategoryFilter = CarryCategoryFilter.CHECKLIST_ALL,
    onConfirmCarry: (items: List<CalendarItem>, targetDateKey: String, moveItems: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val payPlanColors = LocalPayPlanColors.current
    val defaultNextMonthDate = remember(sourceDate) {
        CalendarDateUtils.addMonthsClamped(sourceDate, 1)
    }
    var targetDate by remember(sourceDate) { mutableStateOf(defaultNextMonthDate) }
    var category by remember(initialCategory) { mutableStateOf(initialCategory) }
    var uncheckedOnly by remember { mutableStateOf(true) }
    var moveInsteadOfCopy by remember { mutableStateOf(false) }

    val activeItems = remember(dayItems) { dayItems.filter { !it.skipped } }
    val matchingItems = remember(activeItems, category, uncheckedOnly) {
        activeItems.filter { item ->
            val t = item.typeEnum()
            val catMatch = when (category) {
                CarryCategoryFilter.CHECKLIST_ALL ->
                    t == CalendarItemType.SHOPPING ||
                        t == CalendarItemType.TODO ||
                        t == CalendarItemType.BILL ||
                        t == CalendarItemType.APPOINTMENT ||
                        t == CalendarItemType.REMINDER ||
                        t == CalendarItemType.NOTE
                CarryCategoryFilter.SHOPPING -> t == CalendarItemType.SHOPPING
                CarryCategoryFilter.TODO -> t == CalendarItemType.TODO
                CarryCategoryFilter.BILLS -> t == CalendarItemType.BILL
            }
            val statusMatch = if (uncheckedOnly && t != CalendarItemType.NOTE) !item.completed else true
            catMatch && statusMatch
        }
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
                .fillMaxWidth(0.92f)
                .testTag("carry_list_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DriveFileMove,
                        contentDescription = null,
                        tint = payPlanColors.shoppingTeal,
                    )
                    Column {
                        Text(
                            text = "Carry to Next Month",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Preserves item names, quantities, and unit costs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Text(
                    text = "Which items to carry?",
                    style = MaterialTheme.typography.labelLarge,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CarryCategoryFilter.entries.forEach { f ->
                        FilterChip(
                            selected = category == f,
                            onClick = { category = f },
                            label = { Text(f.label) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (uncheckedOnly) "Unchecked items only" else "Entire list (checked & unchecked)",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Switch(
                        checked = uncheckedOnly,
                        onCheckedChange = { uncheckedOnly = it },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (moveInsteadOfCopy) "Move (remove from ${sourceDate.month}/${sourceDate.day})" else "Copy (keep on ${sourceDate.month}/${sourceDate.day})",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Switch(
                        checked = moveInsteadOfCopy,
                        onCheckedChange = { moveInsteadOfCopy = it },
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Text(
                    text = "Target Date Next Month",
                    style = MaterialTheme.typography.labelLarge,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        onClick = { targetDate = CalendarDateUtils.addDays(targetDate, -1) },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowLeft, contentDescription = "Previous day")
                    }
                    OutlinedButton(
                        onClick = {
                            DatePickerDialog(
                                context,
                                { _, y, m0, d -> targetDate = CalendarDate(y, m0 + 1, d) },
                                targetDate.year,
                                targetDate.month - 1,
                                targetDate.day,
                            ).show()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(CalendarDateUtils.friendlyDateLabel(targetDate))
                    }
                    IconButton(
                        onClick = { targetDate = CalendarDateUtils.addDays(targetDate, 1) },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowRight, contentDescription = "Next day")
                    }
                }

                Surface(
                    color = payPlanColors.shoppingTealContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val shopTotal = matchingItems
                        .filter { it.typeEnum() == CalendarItemType.SHOPPING }
                        .sumOf { it.effectiveTotalCents() }
                    val summaryMsg = buildString {
                        append(if (moveInsteadOfCopy) "Move " else "Copy ")
                        append("${matchingItems.size} item(s) to ${CalendarDateUtils.friendlyDateLabel(targetDate)}")
                        if (shopTotal > 0L) {
                            append(" • Shop Est ${CalendarDateUtils.formatCurrency(shopTotal)}")
                        }
                    }
                    Text(
                        text = summaryMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = payPlanColors.shoppingTeal,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(12.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onConfirmCarry(matchingItems, targetDate.toDateKey(), moveInsteadOfCopy)
                            onDismiss()
                        },
                        enabled = matchingItems.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = payPlanColors.payday,
                            contentColor = Color(0xFF003824),
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("confirm_carry_button"),
                    ) {
                        Text(
                            text = if (moveInsteadOfCopy) "Move Items" else "Copy Items",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
