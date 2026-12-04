package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Sms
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PayPlanRepository
import com.example.model.CalendarItem
import com.example.model.CalendarItemType
import com.example.model.PaydayRule
import com.example.reminders.ReminderScheduler
import com.example.ui.CarryListDialog
import com.example.ui.EntryEditorDialog
import com.example.ui.EntrySavePayload
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalPayPlanColors
import com.example.ui.theme.PayPlanTheme
import com.example.util.BudgetCalculations
import com.example.util.CalendarDate
import com.example.util.CalendarDateUtils
import com.example.util.MessagesTextFormatter
import kotlinx.coroutines.launch

class DayPopupActivity : ComponentActivity() {

    private var activeDateKey by mutableStateOf(CalendarDateUtils.today().toDateKey())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        activeDateKey = intent?.getStringExtra(EXTRA_DATE_KEY)
            ?.takeIf { CalendarDateUtils.parseDateKey(it) != null }
            ?: CalendarDateUtils.today().toDateKey()

        setContent {
            PayPlanTheme(darkTheme = true) {
                DayFloatingPopupScreen(
                    dateKey = activeDateKey,
                    onDateKeyChanged = { newKey -> activeDateKey = newKey },
                    onOpenFullApp = { openKey ->
                        val openIntent = Intent(this, MainActivity::class.java).apply {
                            putExtra(MainActivity.EXTRA_OPEN_DATE_KEY, openKey)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        startActivity(openIntent)
                        finish()
                    },
                    onDismiss = { finish() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val newKey = intent.getStringExtra(EXTRA_DATE_KEY)
        if (!newKey.isNullOrBlank() && CalendarDateUtils.parseDateKey(newKey) != null) {
            activeDateKey = newKey
        }
    }

    companion object {
        const val EXTRA_DATE_KEY = "extra_date_key"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayFloatingPopupScreen(
    dateKey: String,
    onDateKeyChanged: (String) -> Unit,
    onOpenFullApp: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val payPlanColors = LocalPayPlanColors.current
    val repository = remember(context) { PayPlanRepository(context.applicationContext) }
    val snackbarHostState = remember { SnackbarHostState() }

    val rules by repository.observePaydayRules().collectAsStateWithLifecycle(initialValue = emptyList())
    val paydayBills by repository.observePaydayBills().collectAsStateWithLifecycle(initialValue = emptyList())
    val rawItems by repository.observeCalendarItems().collectAsStateWithLifecycle(initialValue = emptyList())

    var includeShoppingInCushion by remember { mutableStateOf(repository.getIncludeShoppingInCushion()) }
    var isDatePinned by remember(dateKey) { mutableStateOf(repository.isDatePinned(dateKey)) }
    var showEditorFor by remember { mutableStateOf<Pair<CalendarItem?, CalendarItemType>?>(null) }
    var showCarryDialog by remember { mutableStateOf(false) }
    var showShareMenu by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (!granted) {
                scope.launch {
                    snackbarHostState.showSnackbar("Notification permission needed to pin lists or ring alarms.")
                }
            }
        },
    )

    val requestNotifPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val selectedDate = CalendarDateUtils.parseDateKey(dateKey) ?: CalendarDateUtils.today()
    val gridDates = CalendarDateUtils.buildMonthGrid(selectedDate.year, selectedDate.month)
    val mergedItems = remember(selectedDate, rules, paydayBills, rawItems) {
        BudgetCalculations.mergeTemplateBillsForWindow(
            centerDate = selectedDate,
            extraDates = gridDates,
            rules = rules,
            templates = paydayBills,
            rawItems = rawItems,
        )
    }
    val dayItems = remember(mergedItems, dateKey) {
        BudgetCalculations.sortDayItems(mergedItems.filter { it.dateKey == dateKey })
    }
    val matchingPaydays = remember(rules, selectedDate) {
        rules.filter { CalendarDateUtils.matchesPaydayRule(selectedDate, it) }
    }
    val monthTally = remember(selectedDate, rules, mergedItems, includeShoppingInCushion) {
        BudgetCalculations.computeMonthTally(
            year = selectedDate.year,
            month = selectedDate.month,
            rules = rules,
            items = mergedItems,
            includeShoppingInCushion = includeShoppingInCushion,
        )
    }

    val shoppingItems = dayItems.filter { it.typeEnum() == CalendarItemType.SHOPPING && !it.skipped }
    val shoppingTotalCents = shoppingItems.sumOf { it.effectiveTotalCents() }
    val shoppingRemainingCents = shoppingItems.filter { !it.completed }.sumOf { it.effectiveTotalCents() }

    val handleSavePayload: (EntrySavePayload) -> Unit = { payload ->
        scope.launch {
            if (payload.existingId != null) {
                val existing = dayItems.firstOrNull { it.id == payload.existingId }
                if (existing?.isProjectedRecurring() == true) {
                    repository.upsertRecurringOccurrence(
                        docId = existing.id,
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
                    ).onSuccess {
                        ReminderScheduler.scheduleForItem(
                            context,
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
                            ),
                        )
                    }
                }
                snackbarHostState.showSnackbar("Saved changes")
            } else if (payload.linkToPaydayRuleId != null) {
                repository.addPaydayBill(
                    paydayRuleId = payload.linkToPaydayRuleId,
                    title = payload.title,
                    amountCents = payload.amountCents,
                    notes = payload.notes,
                )
                snackbarHostState.showSnackbar("Added recurring payday bill")
            } else if (payload.createRecurringRuleKind != null) {
                repository.addPaydayRule(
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
                snackbarHostState.showSnackbar("Recurring schedule created")
            } else {
                repository.addCalendarItem(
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
                ).onSuccess { newId ->
                    ReminderScheduler.scheduleForItem(
                        context,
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
                        ),
                    )
                }
                snackbarHostState.showSnackbar("${payload.itemType.label} added")
            }
        }
    }

    val handleDeleteItem: (CalendarItem) -> Unit = { item ->
        scope.launch {
            if (item.isProjectedRecurring()) {
                repository.toggleOccurrenceSkipped(item, true)
                val res = snackbarHostState.showSnackbar(
                    message = "Skipped ${item.title} for this date",
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Short,
                )
                if (res == SnackbarResult.ActionPerformed) {
                    repository.toggleOccurrenceSkipped(item, false)
                }
            } else {
                ReminderScheduler.cancelForItemId(context, item.id)
                val deleted = repository.deleteCalendarItem(item.id).getOrNull()
                val res = snackbarHostState.showSnackbar(
                    message = "Deleted ${item.title}",
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Short,
                )
                if (res == SnackbarResult.ActionPerformed && deleted != null) {
                    repository.restoreCalendarItem(deleted)
                    ReminderScheduler.scheduleForItem(context, deleted)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
                ),
                border = BorderStroke(1.5.dp, payPlanColors.payday.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .heightIn(max = maxHeight * 0.9f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Top Header: Prev / Date / Next / Full App / Close
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = {
                                    onDateKeyChanged(CalendarDateUtils.addDays(selectedDate, -1).toDateKey())
                                },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous day")
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = CalendarDateUtils.friendlyDateLabel(selectedDate),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Month Net Cushion: ${CalendarDateUtils.formatCurrency(monthTally.leftoverCushionCents)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                                    color = if (monthTally.leftoverCushionCents >= 0L) payPlanColors.payday else payPlanColors.billRed,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            IconButton(
                                onClick = {
                                    onDateKeyChanged(CalendarDateUtils.addDays(selectedDate, 1).toDateKey())
                                },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next day")
                            }

                            IconButton(
                                onClick = { onOpenFullApp(dateKey) },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.OpenInNew,
                                    contentDescription = "Open date in PayPlan",
                                    tint = payPlanColors.payday,
                                )
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close popup")
                            }
                        }

                        // Direct 1-tap Action Chips: + Add, Carry Next Mo, Text/Share, Pin Shade
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Button(
                                onClick = { showEditorFor = null to CalendarItemType.BILL },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = payPlanColors.payday,
                                    contentColor = Color(0xFF003824),
                                ),
                                modifier = Modifier.height(44.dp),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add", fontWeight = FontWeight.Bold)
                            }

                            AssistChip(
                                onClick = { showCarryDialog = true },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DriveFileMove,
                                        contentDescription = null,
                                        tint = payPlanColors.shoppingTeal,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text("Carry Next Mo") },
                                modifier = Modifier.height(44.dp),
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
                                    modifier = Modifier.height(44.dp),
                                )
                                DropdownMenu(
                                    expanded = showShareMenu,
                                    onDismissRequest = { showShareMenu = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Text via SMS (Full Day)") },
                                        leadingIcon = { Icon(Icons.Rounded.Sms, contentDescription = null) },
                                        onClick = {
                                            showShareMenu = false
                                            val text = MessagesTextFormatter.buildDayMessage(selectedDate, dayItems, monthTally)
                                            MessagesTextFormatter.launchGoogleMessages(
                                                context,
                                                repository.getSavedPhoneNumber(),
                                                text,
                                            )
                                        },
                                    )
                                    if (shoppingItems.isNotEmpty()) {
                                        DropdownMenuItem(
                                            text = { Text("Text Shopping List Only") },
                                            leadingIcon = { Icon(Icons.Rounded.ShoppingCart, contentDescription = null) },
                                            onClick = {
                                                showShareMenu = false
                                                val text = MessagesTextFormatter.buildDayMessage(
                                                    selectedDate,
                                                    dayItems,
                                                    monthTally,
                                                    onlyShopping = true,
                                                )
                                                MessagesTextFormatter.launchGoogleMessages(
                                                    context,
                                                    repository.getSavedPhoneNumber(),
                                                    text,
                                                )
                                            },
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Share Anywhere...") },
                                        leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                        onClick = {
                                            showShareMenu = false
                                            val text = MessagesTextFormatter.buildDayMessage(selectedDate, dayItems, monthTally)
                                            MessagesTextFormatter.shareTextAnywhere(context, text)
                                        },
                                    )
                                }
                            }

                            AssistChip(
                                onClick = {
                                    requestNotifPermission()
                                    scope.launch {
                                        val pinnedNow = repository.togglePinDateToShade(dateKey)
                                        isDatePinned = repository.isDatePinned(dateKey)
                                        snackbarHostState.showSnackbar(
                                            if (pinnedNow) "Pinned list to notification shade"
                                            else "Unpinned from notification shade"
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.PushPin,
                                        contentDescription = null,
                                        tint = if (isDatePinned) payPlanColors.reminderAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text(if (isDatePinned) "Pinned" else "Pin Shade") },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = if (isDatePinned) payPlanColors.reminderAmberContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    labelColor = if (isDatePinned) payPlanColors.reminderAmber else MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier.height(44.dp),
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                        // Scrollable Checklist Content
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (dayItems.isEmpty()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "No entries on ${CalendarDateUtils.friendlyDateLabel(selectedDate)}",
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Text(
                                            text = "Tap + Add above to add a Bill, Payday, Shopping item, To-Do, Appointment, or Note.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            } else {
                                dayItems.forEach { item ->
                                    PopupDayItemRow(
                                        item = item,
                                        onToggleChecked = {
                                            scope.launch {
                                                val next = !item.completed
                                                if (item.isProjectedRecurring()) {
                                                    repository.upsertRecurringOccurrence(
                                                        docId = item.id,
                                                        dateKey = item.dateKey,
                                                        itemType = item.typeEnum(),
                                                        title = item.title,
                                                        amountCents = item.amountCents,
                                                        notes = item.notes,
                                                        completed = next,
                                                        skipped = item.skipped,
                                                    )
                                                } else {
                                                    repository.toggleItemCompleted(item.id, next)
                                                }
                                            }
                                        },
                                        onEdit = {
                                            showEditorFor = item to item.typeEnum()
                                        },
                                    )
                                }

                                // Shopping Rough Estimate Footer Card if shopping items exist
                                if (shoppingItems.isNotEmpty()) {
                                    Surface(
                                        color = payPlanColors.shoppingTealContainer,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, payPlanColors.shoppingTeal.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "Shopping Rough Estimate Total",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = payPlanColors.shoppingTeal,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = CalendarDateUtils.formatCurrency(shoppingTotalCents),
                                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                                                    color = payPlanColors.shoppingTeal,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "Remaining unchecked: ${CalendarDateUtils.formatCurrency(shoppingRemainingCents)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = payPlanColors.shoppingTeal,
                                                )
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = "In Cushion",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = payPlanColors.shoppingTeal,
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Switch(
                                                        checked = includeShoppingInCushion,
                                                        onCheckedChange = { checked ->
                                                            includeShoppingInCushion = checked
                                                            scope.launch {
                                                                repository.setIncludeShoppingInCushion(checked)
                                                            }
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Quick bottom button to jump into Full Calendar View
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Tap any item to edit or delete",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(onClick = { onOpenFullApp(dateKey) }) {
                                Text("Open in Full PayPlan")
                            }
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(8.dp),
                    )
                }
            }
        }
    }

    showEditorFor?.let { (editingItem, initType) ->
        EntryEditorDialog(
            initialDateKey = dateKey,
            existingItem = editingItem,
            initialType = initType,
            matchingPaydays = matchingPaydays,
            onRequestNotificationPermission = requestNotifPermission,
            onSave = handleSavePayload,
            onDelete = handleDeleteItem,
            onToggleSkipped = { item, skip ->
                scope.launch {
                    repository.toggleOccurrenceSkipped(item, skip)
                    snackbarHostState.showSnackbar(
                        if (skip) "Skipped for this date" else "Restored occurrence"
                    )
                }
            },
            onOpenPaydaysSheet = { onOpenFullApp(dateKey) },
            onDismiss = { showEditorFor = null },
        )
    }

    if (showCarryDialog) {
        CarryListDialog(
            sourceDate = selectedDate,
            dayItems = dayItems,
            onConfirmCarry = { itemsToCarry, targetKey, moveItems ->
                scope.launch {
                    val count = repository.carryItemsToDate(itemsToCarry, targetKey, moveItems).getOrNull() ?: 0
                    snackbarHostState.showSnackbar("Carried $count item(s) to $targetKey")
                }
            },
            onDismiss = { showCarryDialog = false },
        )
    }
}

@Composable
private fun PopupDayItemRow(
    item: CalendarItem,
    onToggleChecked: () -> Unit,
    onEdit: () -> Unit,
) {
    val payPlanColors = LocalPayPlanColors.current
    val type = item.typeEnum()
    val accent = when (type) {
        CalendarItemType.BILL, CalendarItemType.EXPENSE -> payPlanColors.billRed
        CalendarItemType.INCOME -> payPlanColors.payday
        CalendarItemType.SHOPPING -> payPlanColors.shoppingTeal
        CalendarItemType.APPOINTMENT, CalendarItemType.REMINDER -> payPlanColors.reminderAmber
        CalendarItemType.TODO -> payPlanColors.todoBlue
        CalendarItemType.NOTE -> payPlanColors.notePlum
    }
    val rowBg = when {
        item.skipped -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        type == CalendarItemType.BILL -> payPlanColors.billRedContainer.copy(alpha = 0.65f)
        type == CalendarItemType.INCOME -> payPlanColors.paydayContainer.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = rowBg,
        border = BorderStroke(1.dp, accent.copy(alpha = if (item.skipped) 0.2f else 0.45f)),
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
            if (type != CalendarItemType.NOTE && type != CalendarItemType.EXPENSE) {
                Checkbox(
                    checked = item.completed,
                    onCheckedChange = { onToggleChecked() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = accent,
                        uncheckedColor = accent,
                        checkmarkColor = Color.Black,
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accent)
                        .padding(horizontal = 12.dp),
                )
                Spacer(Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (item.skipped) "SKIPPED • ${type.label}" else type.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                    )
                    if (item.reminderEnabled && item.reminderTime.isNotBlank()) {
                        Icon(
                            Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = payPlanColors.reminderAmber,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = CalendarDateUtils.formatTime12Hour(item.reminderTime),
                            style = MaterialTheme.typography.labelSmall,
                            color = payPlanColors.reminderAmber,
                        )
                    }
                }

                val titlePrefix = if (type == CalendarItemType.SHOPPING) {
                    "${CalendarDateUtils.formatQuantity(item.quantity)}× "
                } else {
                    ""
                }
                Text(
                    text = "$titlePrefix${item.title}",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (item.skipped) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (item.completed || item.skipped) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (type == CalendarItemType.SHOPPING && item.effectiveUnitCostCents() > 0L) {
                    Text(
                        text = "@ ${CalendarDateUtils.formatCurrency(item.effectiveUnitCostCents())} each",
                        style = MaterialTheme.typography.bodySmall,
                        color = payPlanColors.shoppingTeal,
                    )
                } else if (item.notes.isNotBlank()) {
                    Text(
                        text = item.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val displayCents = item.effectiveTotalCents()
            if (displayCents > 0L) {
                val signedText = when (type) {
                    CalendarItemType.INCOME -> "+${CalendarDateUtils.formatCurrency(displayCents)}"
                    CalendarItemType.EXPENSE -> "-${CalendarDateUtils.formatCurrency(displayCents)}"
                    else -> CalendarDateUtils.formatCurrency(displayCents)
                }
                Text(
                    text = signedText,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (item.completed || item.skipped) TextDecoration.LineThrough else TextDecoration.None,
                )
            }

            IconButton(
                onClick = onEdit,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit ${item.title}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
