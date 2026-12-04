package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.PayPlanRepository
import com.example.model.CalendarItem
import com.example.model.CalendarItemType
import com.example.reminders.ReminderBroadcastReceiver
import com.example.reminders.ReminderScheduler
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalPayPlanColors
import com.example.util.CalendarDateUtils
import com.example.util.MessagesLaunchOutcome
import com.example.util.MessagesTextFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayPlanScreen(
    deepLinkDateKey: String? = null,
    onDeepLinkHandled: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val payPlanColors = LocalPayPlanColors.current

    val viewModel: PayPlanViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                PayPlanViewModel(PayPlanRepository(app))
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showPaydaysSheet by remember { mutableStateOf(false) }
    var showDaySheet by remember { mutableStateOf(false) }
    var showToolsSheet by remember { mutableStateOf(false) }
    var quickAddFocusType by remember { mutableStateOf<CalendarItemType?>(null) }
    var editorTarget by remember { mutableStateOf<Pair<CalendarItem?, CalendarItemType>?>(null) }
    var carryDialogFilter by remember { mutableStateOf<CarryCategoryFilter?>(null) }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    var pendingImportReplaceAll by remember { mutableStateOf(true) }

    val exportDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri ->
            val json = pendingExportJson
            pendingExportJson = null
            if (uri != null && json != null) {
                scope.launch {
                    val writeResult = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openOutputStream(uri)?.use { stream ->
                                stream.write(json.toByteArray(Charsets.UTF_8))
                            } ?: error("Unable to open backup destination.")
                        }
                    }
                    viewModel.showMessage(
                        writeResult.fold(
                            onSuccess = { "Backup saved to your device." },
                            onFailure = { e -> e.localizedMessage ?: "Failed to save backup file." },
                        )
                    )
                }
            }
        },
    )

    val importDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                scope.launch {
                    val readResult = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                                it.readText()
                            } ?: error("Unable to read selected backup file.")
                        }
                    }
                    readResult.onSuccess { jsonText ->
                        viewModel.restoreBackup(
                            jsonText = jsonText,
                            replaceAll = pendingImportReplaceAll,
                        ) {
                            showToolsSheet = false
                        }
                    }.onFailure { e ->
                        viewModel.showMessage(e.localizedMessage ?: "Could not open backup file.")
                    }
                }
            }
        },
    )

    LaunchedEffect(deepLinkDateKey) {
        if (!deepLinkDateKey.isNullOrBlank()) {
            val targetDate = CalendarDateUtils.parseDateKey(deepLinkDateKey)
            if (targetDate != null) {
                viewModel.selectDate(targetDate)
                quickAddFocusType = CalendarItemType.BILL
                showDaySheet = true
            }
            onDeepLinkHandled()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (!granted) {
                scope.launch {
                    snackbarHostState.showSnackbar("Enable notifications in Settings for alarms and pinned lists.")
                }
            }
        }
    )

    val requestNotificationPermissionIfNeeded: () -> Unit = {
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

    LaunchedEffect(uiState.allItemsWithReminders) {
        ReminderScheduler.syncReminders(context, uiState.allItemsWithReminders)
    }

    LaunchedEffect(uiState.pendingSnackbar) {
        val sb = uiState.pendingSnackbar
        if (sb != null) {
            viewModel.clearActionMessage()
            val result = snackbarHostState.showSnackbar(
                message = sb.message,
                actionLabel = if (sb.canUndo) "Undo" else null,
                duration = if (sb.canUndo) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed && sb.canUndo) {
                viewModel.undoLastDelete { restored ->
                    ReminderScheduler.scheduleForItem(context, restored)
                }
            }
        }
    }

    val sendTestReminder: (CalendarItem) -> Unit = { item ->
        requestNotificationPermissionIfNeeded()
        val timeDisplay = if (item.reminderTime.isNotBlank()) {
            CalendarDateUtils.formatTime12Hour(item.reminderTime)
        } else {
            "now"
        }
        ReminderBroadcastReceiver.showReminderNotification(
            context = context,
            notificationId = item.id.hashCode(),
            title = "${item.typeEnum().label} Alarm: ${item.title}",
            body = buildString {
                if (item.amountCents > 0L) {
                    append(CalendarDateUtils.formatCurrency(item.amountCents))
                    append(" • ")
                }
                append("${item.dateKey} at $timeDisplay")
                if (item.notes.isNotBlank()) {
                    append(" — ${item.notes}")
                }
            },
        )
        viewModel.showMessage("Alarm ring sent for ${item.title}")
    }

    val openAlarmsOrAppointments: () -> Unit = {
        val nextItem = uiState.nextUpcomingAlarmItem
        val targetDate = nextItem?.let { CalendarDateUtils.parseDateKey(it.dateKey) }
        if (targetDate != null) {
            viewModel.selectDate(targetDate)
        }
        quickAddFocusType = CalendarItemType.APPOINTMENT
        showDaySheet = true
    }

    val handleTextDaySms: (Boolean) -> Unit = { onlyShopping ->
        val body = MessagesTextFormatter.buildDayMessage(
            date = uiState.selectedDate,
            dayItems = uiState.selectedDayItems,
            monthTally = uiState.monthTally,
            onlyShopping = onlyShopping,
        )
        val outcome = MessagesTextFormatter.launchGoogleMessages(
            context = context,
            phoneNumber = uiState.savedPhoneNumber,
            messageBody = body,
        )
        if (outcome == MessagesLaunchOutcome.COPIED_AND_SHARED_FALLBACK) {
            viewModel.showMessage("Copied text summary to clipboard.")
        }
    }

    val handleShareDayText: (Boolean) -> Unit = { onlyShopping ->
        val body = MessagesTextFormatter.buildDayMessage(
            date = uiState.selectedDate,
            dayItems = uiState.selectedDayItems,
            monthTally = uiState.monthTally,
            onlyShopping = onlyShopping,
        )
        val outcome = MessagesTextFormatter.shareTextAnywhere(context, body)
        if (outcome == MessagesLaunchOutcome.COPIED_AND_SHARED_FALLBACK) {
            viewModel.showMessage("Copied text summary to clipboard.")
        }
    }

    val handleTogglePinToShade: () -> Unit = {
        requestNotificationPermissionIfNeeded()
        viewModel.togglePinDateToShade(uiState.selectedDate.toDateKey())
    }

    val renderDayPanel: @Composable () -> Unit = {
        DayChecklistPanel(
            selectedDate = uiState.selectedDate,
            selectedDayPaydays = uiState.selectedDayPaydays,
            selectedDayItems = uiState.selectedDayItems,
            activePaydayTally = uiState.activePaydayTally,
            includeShoppingInCushion = uiState.includeShoppingInCushion,
            isSelectedDatePinned = uiState.isSelectedDatePinned,
            isMutating = uiState.isMutating,
            initialQuickType = quickAddFocusType,
            onOpenNewEntryEditor = { defaultType ->
                editorTarget = null to defaultType
            },
            onOpenEditEntry = { item ->
                editorTarget = item to item.typeEnum()
            },
            onAdjustShoppingQty = viewModel::adjustShoppingQuantity,
            onToggleIncludeShoppingInCushion = viewModel::toggleIncludeShoppingInCushion,
            onQuickAdjustMoney = { isAdd, cents, label ->
                viewModel.quickAdjustPaydayMoney(
                    dateKey = uiState.selectedDate.toDateKey(),
                    isAddition = isAdd,
                    amountCents = cents,
                    label = label,
                )
            },
            onAddItem = { type, title, cents, qty, unitCents, notes, remEnabled, remTime, repeatMonths ->
                viewModel.addCalendarItem(
                    dateKey = uiState.selectedDate.toDateKey(),
                    itemType = type,
                    title = title,
                    amountCents = cents,
                    quantity = qty,
                    unitCostCents = unitCents,
                    notes = notes,
                    reminderEnabled = remEnabled,
                    reminderTime = remTime,
                    repeatMonthlyCount = repeatMonths,
                    onSavedWithId = { saved ->
                        ReminderScheduler.scheduleForItem(context, saved)
                    },
                )
            },
            onAddBillToPaydayRule = { ruleId, title, cents, notes ->
                viewModel.addPaydayBill(ruleId, title, cents, notes)
            },
            onToggleItem = { item ->
                viewModel.toggleItemCompleted(item) { updated ->
                    ReminderScheduler.scheduleForItem(context, updated)
                }
            },
            onToggleSkipped = viewModel::toggleOccurrenceSkipped,
            onToggleItemAlarm = { item ->
                viewModel.toggleItemAlarm(item) { updated ->
                    ReminderScheduler.scheduleForItem(context, updated)
                }
            },
            onDeleteItem = { item ->
                ReminderScheduler.cancelForItemId(context, item.id)
                viewModel.deleteCalendarItem(item)
            },
            onOpenCarryDialog = { filter -> carryDialogFilter = filter },
            onTextSms = handleTextDaySms,
            onShareText = handleShareDayText,
            onTogglePinToShade = handleTogglePinToShade,
            onOpenPaydaysSheet = {
                showDaySheet = false
                showPaydaysSheet = true
            },
            onRequestNotificationPermission = requestNotificationPermissionIfNeeded,
            onSendTestReminder = sendTestReminder,
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val isWideLayout = maxWidth >= 720.dp

            if (uiState.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(color = payPlanColors.payday)
                        Text(
                            text = "Loading your budget calendar...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else if (isWideLayout) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.35f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        uiState.streamError?.let { err -> StreamErrorBanner(err) }
                        CalendarHeaderBar(
                            viewedYear = uiState.viewedYear,
                            viewedMonth = uiState.viewedMonth,
                            monthTally = uiState.monthTally,
                            activeAlarmsCount = uiState.activeAlarmsCount,
                            isCalendarExpanded = uiState.isCalendarExpanded,
                            onPreviousMonth = viewModel::previousMonth,
                            onNextMonth = viewModel::nextMonth,
                            onGoToday = viewModel::goToToday,
                            onToggleExpanded = viewModel::toggleCalendarExpanded,
                            onToggleIncludeShoppingInCushion = viewModel::toggleIncludeShoppingInCushion,
                            onOpenPaydaysSheet = { showPaydaysSheet = true },
                            onOpenAlarmsOrAppointments = {
                                val nextItem = uiState.nextUpcomingAlarmItem
                                val targetDate = nextItem?.let { CalendarDateUtils.parseDateKey(it.dateKey) }
                                if (targetDate != null) {
                                    viewModel.selectDate(targetDate)
                                }
                                quickAddFocusType = CalendarItemType.APPOINTMENT
                            },
                            onOpenToolsSheet = { showToolsSheet = true },
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        ) {
                            BigCalendarGrid(
                                monthCells = uiState.monthCells,
                                isExpanded = uiState.isCalendarExpanded,
                                fillAvailableHeight = true,
                                onSelectDate = viewModel::selectDate,
                                onQuickAddOnDate = { date ->
                                    viewModel.selectDate(date)
                                    quickAddFocusType = CalendarItemType.BILL
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        renderDayPanel()
                    }
                }
            } else if (uiState.isCalendarExpanded) {
                val verticalScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(verticalScroll)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    uiState.streamError?.let { err -> StreamErrorBanner(err) }
                    CalendarHeaderBar(
                        viewedYear = uiState.viewedYear,
                        viewedMonth = uiState.viewedMonth,
                        monthTally = uiState.monthTally,
                        activeAlarmsCount = uiState.activeAlarmsCount,
                        isCalendarExpanded = uiState.isCalendarExpanded,
                        onPreviousMonth = viewModel::previousMonth,
                        onNextMonth = viewModel::nextMonth,
                        onGoToday = viewModel::goToToday,
                        onToggleExpanded = viewModel::toggleCalendarExpanded,
                        onToggleIncludeShoppingInCushion = viewModel::toggleIncludeShoppingInCushion,
                        onOpenPaydaysSheet = { showPaydaysSheet = true },
                        onOpenAlarmsOrAppointments = openAlarmsOrAppointments,
                        onOpenToolsSheet = { showToolsSheet = true },
                    )
                    BigCalendarGrid(
                        monthCells = uiState.monthCells,
                        isExpanded = true,
                        fillAvailableHeight = false,
                        onSelectDate = viewModel::selectDate,
                        onQuickAddOnDate = { date ->
                            viewModel.selectDate(date)
                            quickAddFocusType = CalendarItemType.BILL
                            scope.launch {
                                verticalScroll.animateScrollTo(verticalScroll.maxValue / 2)
                            }
                        },
                    )
                    renderDayPanel()
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    uiState.streamError?.let { err -> StreamErrorBanner(err) }
                    CalendarHeaderBar(
                        viewedYear = uiState.viewedYear,
                        viewedMonth = uiState.viewedMonth,
                        monthTally = uiState.monthTally,
                        activeAlarmsCount = uiState.activeAlarmsCount,
                        isCalendarExpanded = uiState.isCalendarExpanded,
                        onPreviousMonth = viewModel::previousMonth,
                        onNextMonth = viewModel::nextMonth,
                        onGoToday = viewModel::goToToday,
                        onToggleExpanded = viewModel::toggleCalendarExpanded,
                        onToggleIncludeShoppingInCushion = viewModel::toggleIncludeShoppingInCushion,
                        onOpenPaydaysSheet = { showPaydaysSheet = true },
                        onOpenAlarmsOrAppointments = openAlarmsOrAppointments,
                        onOpenToolsSheet = { showToolsSheet = true },
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        BigCalendarGrid(
                            monthCells = uiState.monthCells,
                            isExpanded = false,
                            fillAvailableHeight = true,
                            onSelectDate = viewModel::selectDate,
                            onQuickAddOnDate = { date ->
                                viewModel.selectDate(date)
                                quickAddFocusType = CalendarItemType.BILL
                                showDaySheet = true
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    SelectedDayQuickDock(
                        uiState = uiState,
                        onQuickAdjustMoney = { isAdd, cents, label ->
                            viewModel.quickAdjustPaydayMoney(
                                dateKey = uiState.selectedDate.toDateKey(),
                                isAddition = isAdd,
                                amountCents = cents,
                                label = label,
                            )
                        },
                        onOpenDayForType = { focusType ->
                            quickAddFocusType = focusType
                            showDaySheet = true
                        },
                    )
                }
            }
        }
    }

    if (showDaySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showDaySheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 28.dp),
            ) {
                renderDayPanel()
            }
        }
    }

    editorTarget?.let { (existingItem, initialType) ->
        EntryEditorDialog(
            initialDateKey = existingItem?.dateKey ?: uiState.selectedDate.toDateKey(),
            existingItem = existingItem,
            initialType = initialType,
            matchingPaydays = uiState.selectedDayPaydays,
            onRequestNotificationPermission = requestNotificationPermissionIfNeeded,
            onSave = { payload ->
                viewModel.saveEntry(payload) { saved ->
                    ReminderScheduler.scheduleForItem(context, saved)
                }
            },
            onDelete = { item ->
                ReminderScheduler.cancelForItemId(context, item.id)
                viewModel.deleteCalendarItem(item)
            },
            onToggleSkipped = viewModel::toggleOccurrenceSkipped,
            onOpenPaydaysSheet = {
                showDaySheet = false
                showPaydaysSheet = true
            },
            onDismiss = { editorTarget = null },
        )
    }

    carryDialogFilter?.let { filter ->
        CarryListDialog(
            sourceDate = uiState.selectedDate,
            dayItems = uiState.selectedDayItems,
            initialCategory = filter,
            onConfirmCarry = { items, targetDateKey, move ->
                viewModel.carryItemsToNextMonth(items, targetDateKey, move)
            },
            onDismiss = { carryDialogFilter = null },
        )
    }

    if (showPaydaysSheet) {
        PaydayRulesSheet(
            selectedDate = uiState.selectedDate,
            rules = uiState.allPaydayRules,
            paydayBills = uiState.allPaydayBills,
            isMutating = uiState.isMutating,
            onAddRule = viewModel::addPaydayRule,
            onUpdateRule = viewModel::updatePaydayRule,
            onToggleActive = viewModel::togglePaydayRuleActive,
            onDeleteRule = viewModel::deletePaydayRule,
            onAddPaydayBill = { ruleId, title, cents ->
                viewModel.addPaydayBill(ruleId, title, cents)
            },
            onDeletePaydayBill = viewModel::deletePaydayBill,
            onDismiss = { showPaydaysSheet = false },
        )
    }

    if (showToolsSheet) {
        ToolsAndBackupSheet(
            uiState = uiState,
            onPhoneNumberChange = viewModel::updateSavedPhoneNumber,
            onLaunchMessagesFeedback = { outcome ->
                when (outcome) {
                    MessagesLaunchOutcome.OPENED_GOOGLE_MESSAGES,
                    MessagesLaunchOutcome.OPENED_SHARE_SHEET -> showToolsSheet = false
                    MessagesLaunchOutcome.OPENED_DEFAULT_SMS -> {
                        showToolsSheet = false
                        viewModel.showMessage("Opened default SMS app with PayPlan summary.")
                    }
                    MessagesLaunchOutcome.COPIED_AND_SHARED_FALLBACK -> {
                        viewModel.showMessage("No SMS app found; copied summary text to clipboard.")
                    }
                }
            },
            onExportBackup = {
                scope.launch {
                    val result = viewModel.prepareBackupExport()
                    result.onSuccess { json ->
                        pendingExportJson = json
                        val fileName = "payplan_backup_${CalendarDateUtils.today().toDateKey()}.json"
                        exportDocumentLauncher.launch(fileName)
                    }.onFailure { e ->
                        viewModel.showMessage(e.localizedMessage ?: "Failed to prepare backup.")
                    }
                }
            },
            onImportBackup = { replaceAll ->
                pendingImportReplaceAll = replaceAll
                importDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onWidgetPinFeedback = { msg -> viewModel.showMessage(msg) },
            onDismiss = { showToolsSheet = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedDayQuickDock(
    uiState: PayPlanUiState,
    onQuickAdjustMoney: (isAddition: Boolean, amountCents: Long, label: String) -> Unit,
    onOpenDayForType: (CalendarItemType) -> Unit,
) {
    val payPlanColors = LocalPayPlanColors.current
    val activeDayItems = uiState.selectedDayItems.filter { !it.skipped }
    val dayBills = activeDayItems.filter { it.typeEnum() == CalendarItemType.BILL }
    val unpaidBillsCount = dayBills.count { !it.completed }
    val shoppingItems = activeDayItems.filter { it.typeEnum() == CalendarItemType.SHOPPING }
    val shoppingEstCents = shoppingItems.sumOf { it.effectiveTotalCents() }
    val apptsCount = activeDayItems.count {
        (it.typeEnum() == CalendarItemType.APPOINTMENT || it.typeEnum() == CalendarItemType.REMINDER) &&
            !it.completed
    }
    val nextDayAppt = activeDayItems.firstOrNull {
        (it.typeEnum() == CalendarItemType.APPOINTMENT || it.typeEnum() == CalendarItemType.REMINDER) &&
            !it.completed
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenDayForType(CalendarItemType.BILL) }
            .testTag("selected_day_dock"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = CalendarDateUtils.friendlyDateLabel(uiState.selectedDate),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val summaryLine = buildString {
                        if (uiState.selectedDayPaydays.isNotEmpty()) append("Payday • ")
                        append(if (unpaidBillsCount > 0) "$unpaidBillsCount due" else "${dayBills.size} bills")
                        if (shoppingItems.isNotEmpty()) {
                            append(" • Shop ${CalendarDateUtils.formatCompactCurrency(shoppingEstCents)}")
                        }
                        append(" • ")
                        if (nextDayAppt != null) {
                            val timeStr = if (nextDayAppt.reminderTime.isNotBlank()) {
                                "${CalendarDateUtils.formatTime12Hour(nextDayAppt.reminderTime)} "
                            } else {
                                ""
                            }
                            append("$timeStr${nextDayAppt.title}")
                        } else {
                            append("$apptsCount appts")
                        }
                    }
                    Text(
                        text = summaryLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (unpaidBillsCount > 0) payPlanColors.billRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.width(8.dp))

                Button(
                    onClick = { onOpenDayForType(CalendarItemType.BILL) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = payPlanColors.payday,
                        contentColor = Color(0xFF003824),
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("open_selected_day_button"),
                ) {
                    Icon(Icons.Rounded.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Open Day (${activeDayItems.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AssistChip(
                    onClick = { onOpenDayForType(CalendarItemType.SHOPPING) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.ShoppingCart,
                            contentDescription = null,
                            tint = payPlanColors.shoppingTeal,
                            modifier = Modifier.size(15.dp),
                        )
                    },
                    label = { Text("+ Shopping") },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = payPlanColors.shoppingTealContainer,
                        labelColor = payPlanColors.shoppingTeal,
                    ),
                )
                AssistChip(
                    onClick = { onOpenDayForType(CalendarItemType.APPOINTMENT) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = payPlanColors.reminderAmber,
                            modifier = Modifier.size(15.dp),
                        )
                    },
                    label = { Text("+ Appt / Alarm") },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = payPlanColors.reminderAmberContainer,
                        labelColor = payPlanColors.reminderAmber,
                    ),
                    modifier = Modifier.testTag("dock_add_appt_chip"),
                )
                AssistChip(
                    onClick = { onOpenDayForType(CalendarItemType.BILL) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = payPlanColors.billRed,
                            modifier = Modifier.size(15.dp),
                        )
                    },
                    label = { Text("+ Red Bill") },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = payPlanColors.billRedContainer,
                        labelColor = payPlanColors.billRed,
                    ),
                    modifier = Modifier.testTag("dock_add_bill_chip"),
                )
                AssistChip(
                    onClick = { onQuickAdjustMoney(true, 5000L, "Added cash") },
                    label = { Text("+$50", fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = payPlanColors.paydayContainer,
                        labelColor = payPlanColors.payday,
                    ),
                )
                AssistChip(
                    onClick = { onQuickAdjustMoney(false, 2000L, "Quick spend") },
                    label = { Text("-$20", fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = payPlanColors.billRedContainer,
                        labelColor = payPlanColors.billRed,
                    ),
                )
            }
        }
    }
}

@Composable
private fun StreamErrorBanner(message: String) {
    val payPlanColors = LocalPayPlanColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = payPlanColors.billRedContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            color = payPlanColors.onBillRedContainer,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(12.dp),
        )
    }
}
