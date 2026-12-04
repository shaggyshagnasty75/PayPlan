package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PaydayTallySummary
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalPayPlanColors
import com.example.util.CalendarDate
import com.example.util.CalendarDateUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarHeaderBar(
    viewedYear: Int,
    viewedMonth: Int,
    monthTally: PaydayTallySummary,
    activeAlarmsCount: Int,
    isCalendarExpanded: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onGoToday: () -> Unit,
    onToggleExpanded: () -> Unit,
    onToggleIncludeShoppingInCushion: (Boolean) -> Unit,
    onOpenPaydaysSheet: () -> Unit,
    onOpenAlarmsOrAppointments: () -> Unit,
    onOpenToolsSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val payPlanColors = LocalPayPlanColors.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Top brand + Saved Locally + Small Alarms/Appts Badge + Paydays button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FlowRow(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = "PayPlan",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
                Surface(
                    color = payPlanColors.paydayContainer,
                    shape = RoundedCornerShape(50),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Saved locally on device",
                            tint = payPlanColors.payday,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "Local",
                            style = MaterialTheme.typography.labelSmall,
                            color = payPlanColors.onPaydayContainer,
                        )
                    }
                }
                // Small Appointments & Alarms badge/icon right on top
                Surface(
                    color = if (activeAlarmsCount > 0) {
                        payPlanColors.reminderAmberContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenAlarmsOrAppointments)
                        .testTag("top_alarms_badge"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = "Appointments and alarms",
                            tint = if (activeAlarmsCount > 0) {
                                payPlanColors.reminderAmber
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = if (activeAlarmsCount > 0) {
                                "$activeAlarmsCount Appts/Alarms"
                            } else {
                                "Appts"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeAlarmsCount > 0) {
                                payPlanColors.reminderAmber
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                // SMS, Backup & Widget quick pill
                Surface(
                    color = payPlanColors.todoBlueContainer,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenToolsSheet)
                        .testTag("open_tools_sheet_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sms,
                            contentDescription = "Text to Google Messages and Backup & Restore",
                            tint = payPlanColors.todoBlue,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "SMS & Backup",
                            style = MaterialTheme.typography.labelSmall,
                            color = payPlanColors.todoBlue,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Spacer(Modifier.width(6.dp))

            OutlinedButton(
                onClick = onOpenPaydaysSheet,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("open_paydays_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.EventRepeat,
                    contentDescription = null,
                    tint = payPlanColors.payday,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Paydays",
                    color = payPlanColors.payday,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Month Navigation + Month Net Leftover Cushion Summary Bar
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onPreviousMonth,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("prev_month_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Previous month",
                            )
                        }
                        Text(
                            text = CalendarDateUtils.monthYearTitle(viewedYear, viewedMonth),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        IconButton(
                            onClick = onNextMonth,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("next_month_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Next month",
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        IconButton(
                            onClick = onGoToday,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Today,
                                contentDescription = "Jump to today",
                                tint = payPlanColors.payday,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = onToggleExpanded,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("toggle_calendar_zoom_button"),
                        ) {
                            Icon(
                                imageVector = if (isCalendarExpanded) {
                                    Icons.Rounded.UnfoldLess
                                } else {
                                    Icons.Rounded.UnfoldMore
                                },
                                contentDescription = if (isCalendarExpanded) {
                                    "Fit calendar on one page"
                                } else {
                                    "Expand cell details"
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                // Monthly Cashflow Strip: Total Pay/Income | Total Bills (Paid vs Rem) | Spend/Shop Est | Leftover Cushion
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    MonthPill(
                        label = "Pay/Income",
                        value = CalendarDateUtils.formatCompactCurrency(monthTally.totalAddedCents),
                        bg = payPlanColors.paydayContainer.copy(alpha = 0.78f),
                        fg = payPlanColors.payday,
                        modifier = Modifier.weight(1f),
                    )
                    MonthPill(
                        label = "Bills(${CalendarDateUtils.formatCompactCurrency(monthTally.billsUnpaidCents)} rem)",
                        value = CalendarDateUtils.formatCompactCurrency(monthTally.allBillsCents),
                        bg = payPlanColors.billRedContainer.copy(alpha = 0.82f),
                        fg = payPlanColors.billRed,
                        modifier = Modifier.weight(1.1f),
                    )
                    MonthPill(
                        label = if (monthTally.includeShoppingInCushion) "Spend+Shop" else "Extra Spend",
                        value = CalendarDateUtils.formatCompactCurrency(monthTally.extraAndShoppingCents),
                        bg = MaterialTheme.colorScheme.surfaceVariant,
                        fg = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    MonthPill(
                        label = "Cushion",
                        value = CalendarDateUtils.formatCompactCurrency(monthTally.leftoverCushionCents),
                        bg = if (monthTally.leftoverCushionCents >= 0L) {
                            payPlanColors.paydayContainer
                        } else {
                            payPlanColors.billRedContainer
                        },
                        fg = if (monthTally.leftoverCushionCents >= 0L) {
                            payPlanColors.payday
                        } else {
                            payPlanColors.billRed
                        },
                        borderColor = if (monthTally.leftoverCushionCents >= 0L) {
                            payPlanColors.payday.copy(alpha = 0.55f)
                        } else {
                            payPlanColors.billRed.copy(alpha = 0.55f)
                        },
                        modifier = Modifier
                            .weight(1.05f)
                            .testTag("month_net_pill"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${CalendarDateUtils.formatCompactCurrency(monthTally.billsPaidCents)} paid • ${
                            CalendarDateUtils.formatCompactCurrency(monthTally.billsUnpaidCents)
                        } left • Shop Est ${CalendarDateUtils.formatCompactCurrency(monthTally.shoppingTotalCents)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        color = if (monthTally.includeShoppingInCushion) {
                            payPlanColors.shoppingTealContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                onToggleIncludeShoppingInCushion(!monthTally.includeShoppingInCushion)
                            }
                            .testTag("toggle_shopping_cushion_chip"),
                    ) {
                        Text(
                            text = if (monthTally.includeShoppingInCushion) "Shop in Net: ON" else "Shop in Net: OFF",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = if (monthTally.includeShoppingInCushion) {
                                payPlanColors.shoppingTeal
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthPill(
    label: String,
    value: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = borderColor?.let { BorderStroke(1.dp, it) },
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = fg.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = JetBrainsMono,
                    fontSize = 13.sp,
                ),
                color = fg,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun BigCalendarGrid(
    monthCells: List<CalendarDayCellUi>,
    isExpanded: Boolean,
    fillAvailableHeight: Boolean = false,
    onSelectDate: (CalendarDate) -> Unit,
    onQuickAddOnDate: (CalendarDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val payPlanColors = LocalPayPlanColors.current
    val dayHeaders = listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")
    val weeks = monthCells.chunked(7)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("big_calendar_widget"),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
        ) {
            val weekCount = weeks.size.coerceAtLeast(5)
            val dynamicCellHeight: Dp = if (fillAvailableHeight && maxHeight.value.isFinite()) {
                val availableForRows = maxHeight - 28.dp - (3.dp * (weekCount - 1))
                (availableForRows / weekCount).coerceIn(58.dp, 128.dp)
            } else {
                if (isExpanded) 104.dp else 72.dp
            }
            val showExpandedDetails = isExpanded || dynamicCellHeight >= 86.dp

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                // Weekday headers
                Row(modifier = Modifier.fillMaxWidth()) {
                    dayHeaders.forEach { header ->
                        Text(
                            text = header,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 2.dp),
                        )
                    }
                }

                weeks.forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        week.forEach { cell ->
                            val hasPayday = cell.matchingPaydays.isNotEmpty()
                            val hasUnpaidBills = cell.unpaidBillsCount > 0
                            val hasAppointments = cell.appointmentsCount > 0 || cell.activeAlarmsCount > 0
                            val borderColor = when {
                                cell.isSelected -> payPlanColors.payday
                                hasPayday -> payPlanColors.payday.copy(alpha = 0.5f)
                                hasUnpaidBills -> payPlanColors.billRed.copy(alpha = 0.45f)
                                hasAppointments -> payPlanColors.reminderAmber.copy(alpha = 0.5f)
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            }
                            val cellBg = when {
                                cell.isSelected -> payPlanColors.paydayContainer.copy(alpha = 0.35f)
                                hasPayday -> payPlanColors.paydayContainer.copy(alpha = 0.22f)
                                !cell.isCurrentMonth -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                else -> MaterialTheme.colorScheme.surface
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = dynamicCellHeight)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(cellBg)
                                    .border(
                                        width = if (cell.isSelected) 2.dp else 1.dp,
                                        color = borderColor,
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                    .clickable {
                                        if (cell.isSelected) {
                                            onQuickAddOnDate(cell.date)
                                        } else {
                                            onSelectDate(cell.date)
                                        }
                                    }
                                    .padding(horizontal = 3.dp, vertical = 3.dp)
                                    .testTag("calendar_day_${cell.dateKey}"),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    // Top row: Day number + small Appointment/Alarm badge on top + PAY/Add icon
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(19.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        cell.isToday -> payPlanColors.payday
                                                        cell.isSelected -> payPlanColors.paydayContainer
                                                        else -> Color.Transparent
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = cell.date.day.toString(),
                                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                                                fontWeight = if (cell.isToday || cell.isSelected || hasPayday) {
                                                    FontWeight.Bold
                                                } else {
                                                    FontWeight.Medium
                                                },
                                                color = when {
                                                    cell.isToday -> Color(0xFF002416)
                                                    cell.isSelected -> payPlanColors.onPaydayContainer
                                                    !cell.isCurrentMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                },
                                            )
                                        }

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (hasAppointments) {
                                                val badgeCount = maxOf(cell.appointmentsCount, cell.activeAlarmsCount)
                                                Surface(
                                                    color = payPlanColors.reminderAmberContainer,
                                                    shape = RoundedCornerShape(4.dp),
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(1.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Alarm,
                                                            contentDescription = "$badgeCount appointment or alarm",
                                                            tint = payPlanColors.reminderAmber,
                                                            modifier = Modifier.size(9.dp),
                                                        )
                                                        if (badgeCount > 1) {
                                                            Text(
                                                                text = badgeCount.toString(),
                                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                                                                color = payPlanColors.reminderAmber,
                                                                fontWeight = FontWeight.Bold,
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            if (cell.isSelected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(17.dp)
                                                        .clip(CircleShape)
                                                        .background(payPlanColors.payday)
                                                        .clickable { onQuickAddOnDate(cell.date) }
                                                        .testTag("cell_quick_add_${cell.dateKey}"),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Add,
                                                        contentDescription = "Open day ${cell.dateKey}",
                                                        tint = Color(0xFF002416),
                                                        modifier = Modifier.size(12.dp),
                                                    )
                                                }
                                            } else if (hasPayday) {
                                                Surface(
                                                    color = payPlanColors.payday,
                                                    shape = RoundedCornerShape(4.dp),
                                                ) {
                                                    Text(
                                                        text = "PAY",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                                                        color = Color(0xFF002416),
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Payday Amount when payday lands on this cell
                                    if (hasPayday) {
                                        val paySum = cell.matchingPaydays.sumOf { it.amountCents }
                                        val payLabel = if (paySum > 0L) {
                                            "+${CalendarDateUtils.formatCompactCurrency(paySum)}"
                                        } else {
                                            cell.matchingPaydays.first().label.take(7)
                                        }
                                        Text(
                                            text = payLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.5.sp,
                                                fontFamily = JetBrainsMono,
                                            ),
                                            color = payPlanColors.payday,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Clip,
                                        )
                                    }

                                    // Red Bills rendered directly on the calendar cell
                                    val visibleBills = cell.bills.take(if (showExpandedDetails) 2 else 1)
                                    visibleBills.forEach { bill ->
                                        Surface(
                                            color = payPlanColors.billRedContainer.copy(alpha = if (bill.completed) 0.45f else 0.9f),
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = if (bill.amountCents > 0L) {
                                                    "${bill.title.take(4)} ${CalendarDateUtils.formatCompactCurrency(bill.amountCents)}"
                                                } else {
                                                    bill.title.take(8)
                                                },
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                                color = payPlanColors.billRed,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Clip,
                                                textDecoration = if (bill.completed) {
                                                    TextDecoration.LineThrough
                                                } else {
                                                    TextDecoration.None
                                                },
                                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                    if (cell.bills.size > visibleBills.size) {
                                        Text(
                                            text = "+${cell.bills.size - visibleBills.size} bills",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                                            color = payPlanColors.billRed,
                                            maxLines = 1,
                                        )
                                    }

                                    // Appointment preview on larger cells
                                    val firstAppt = cell.appointmentsAndReminders.firstOrNull { !it.completed }
                                    if (showExpandedDetails && firstAppt != null) {
                                        Surface(
                                            color = payPlanColors.reminderAmberContainer.copy(alpha = 0.85f),
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = if (firstAppt.reminderTime.isNotBlank()) {
                                                    "${firstAppt.reminderTime} ${firstAppt.title.take(5)}"
                                                } else {
                                                    firstAppt.title.take(8)
                                                },
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                                                color = payPlanColors.reminderAmber,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Clip,
                                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp),
                                            )
                                        }
                                    }

                                    // Indicator dots for Todos, Shopping, Notes, Paid Bills, Cash adjust
                                    val allBillsPaid = cell.bills.isNotEmpty() && cell.unpaidBillsCount == 0
                                    val hasAnyExtras = cell.todosCount > 0 ||
                                        cell.shoppingCount > 0 ||
                                        cell.notesCount > 0 ||
                                        allBillsPaid ||
                                        (showExpandedDetails && cell.spentMoneyCents > 0L)

                                    if (hasAnyExtras) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (allBillsPaid) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = payPlanColors.payday,
                                                    modifier = Modifier.size(8.dp),
                                                )
                                            }
                                            if (cell.todosCount > 0) {
                                                CellDot(color = payPlanColors.todoBlue)
                                            }
                                            if (cell.shoppingCount > 0) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ShoppingCart,
                                                    contentDescription = null,
                                                    tint = payPlanColors.shoppingTeal,
                                                    modifier = Modifier.size(8.dp),
                                                )
                                            }
                                            if (cell.notesCount > 0) {
                                                CellDot(color = payPlanColors.notePlum)
                                            }
                                            if (showExpandedDetails && cell.spentMoneyCents > 0L) {
                                                Text(
                                                    text = "-${CalendarDateUtils.formatCompactCurrency(cell.spentMoneyCents)}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                                                    color = payPlanColors.billRed,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CellDot(color: Color) {
    Box(
        modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(color)
    )
}
