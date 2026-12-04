package com.example.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.DayPopupActivity
import com.example.MainActivity
import com.example.R
import com.example.data.local.PayPlanDatabase
import com.example.data.local.PayPlanPrefs
import com.example.data.local.SampleDataSeeder
import com.example.data.local.toDomain
import com.example.model.CalendarItem
import com.example.model.CalendarItemType
import com.example.model.PaydayBillTemplate
import com.example.model.PaydayRule
import com.example.util.BudgetCalculations
import com.example.util.CalendarDate
import com.example.util.CalendarDateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

private data class WidgetSnapshot(
    val rules: List<PaydayRule>,
    val paydayBills: List<PaydayBillTemplate>,
    val rawItems: List<CalendarItem>,
)

class PayPlanGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appContext = context.applicationContext
        val dao = PayPlanDatabase.getInstance(appContext).payPlanDao()

        val initialSnapshot = withContext(Dispatchers.IO) {
            SampleDataSeeder.seedIfNeeded(appContext, dao)
            WidgetSnapshot(
                rules = dao.getAllPaydayRules().map { it.toDomain() },
                paydayBills = dao.getAllPaydayBills().map { it.toDomain() },
                rawItems = dao.getAllCalendarItems().map { it.toDomain() },
            )
        }

        val liveFlow = combine(
            dao.observePaydayRules(),
            dao.observePaydayBills(),
            dao.observeCalendarItems(),
        ) { rules, bills, items ->
            WidgetSnapshot(
                rules = rules.map { it.toDomain() },
                paydayBills = bills.map { it.toDomain() },
                rawItems = items.map { it.toDomain() },
            )
        }

        provideContent {
            val prefs = currentState<Preferences>()
            @Suppress("UNUSED_VARIABLE")
            val revision = prefs[PayPlanWidgetUpdater.KEY_REVISION] ?: 0L
            val snapshot by liveFlow.collectAsState(initial = initialSnapshot)
            val (viewedYear, viewedMonth) = PayPlanPrefs.getWidgetYearMonth(appContext)
            val includeShopping = PayPlanPrefs.getIncludeShoppingInCushion(appContext)

            GlanceTheme {
                DarkMonthlyCalendarWidgetContent(
                    context = appContext,
                    viewedYear = viewedYear,
                    viewedMonth = viewedMonth,
                    includeShopping = includeShopping,
                    snapshot = snapshot,
                )
            }
        }
    }
}

@Composable
private fun DarkMonthlyCalendarWidgetContent(
    context: Context,
    viewedYear: Int,
    viewedMonth: Int,
    includeShopping: Boolean,
    snapshot: WidgetSnapshot,
) {
    val todayDate = CalendarDateUtils.today()
    val todayKey = todayDate.toDateKey()
    val gridDates = CalendarDateUtils.buildMonthGrid(viewedYear, viewedMonth)
    val midMonthDate = CalendarDate(viewedYear, viewedMonth, 15)
    val mergedItems = BudgetCalculations.mergeTemplateBillsForWindow(
        centerDate = midMonthDate,
        extraDates = gridDates,
        rules = snapshot.rules,
        templates = snapshot.paydayBills,
        rawItems = snapshot.rawItems,
    )
    val itemsByDate = mergedItems.filter { !it.skipped }.groupBy { it.dateKey }
    val monthTally = BudgetCalculations.computeMonthTally(
        year = viewedYear,
        month = viewedMonth,
        rules = snapshot.rules,
        items = mergedItems,
        includeShoppingInCushion = includeShopping,
    )

    // Dark Mode First Slate / Emerald / Crimson Palette
    val bgDeep = ColorProvider(Color(0xFF0E1311))
    val surfaceDark = ColorProvider(Color(0xFF171E1B))
    val cellBgNormal = ColorProvider(Color(0xFF1A221F))
    val cellBgMuted = ColorProvider(Color(0xFF121715))
    val cellBgToday = ColorProvider(Color(0xFF0D4A32))
    val cellBgPayday = ColorProvider(Color(0xFF133326))
    val inkLight = ColorProvider(Color(0xFFF0F5F2))
    val inkMuted = ColorProvider(Color(0xFF9AA8A0))
    val emerald = ColorProvider(Color(0xFF4BE0A2))
    val billRed = ColorProvider(Color(0xFFFF6F6F))
    val amber = ColorProvider(Color(0xFFFFC266))
    val teal = ColorProvider(Color(0xFF5CE1E6))
    val plum = ColorProvider(Color(0xFFC8A6F5))

    val openMainIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    val weeks = gridDates.chunked(7)
    val dayHeaders = listOf("S", "M", "T", "W", "T", "F", "S")

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bgDeep)
            .cornerRadius(18.dp)
            .padding(8.dp),
    ) {
        // 1. Month Header + < > + Today + Refresh + Open
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = GlanceModifier
                    .size(30.dp)
                    .background(surfaceDark)
                    .cornerRadius(8.dp)
                    .clickable(
                        actionRunCallback<ShiftWidgetMonthAction>(
                            actionParametersOf(ShiftWidgetMonthAction.KEY_MONTH_OFFSET to -1)
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_prev),
                    contentDescription = "Previous month",
                    colorFilter = ColorFilter.tint(inkLight),
                    modifier = GlanceModifier.size(18.dp),
                )
            }

            Spacer(GlanceModifier.width(4.dp))

            Text(
                text = CalendarDateUtils.monthYearTitle(viewedYear, viewedMonth),
                style = TextStyle(
                    color = inkLight,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity(openMainIntent)),
            )

            Box(
                modifier = GlanceModifier
                    .size(30.dp)
                    .background(surfaceDark)
                    .cornerRadius(8.dp)
                    .clickable(
                        actionRunCallback<ShiftWidgetMonthAction>(
                            actionParametersOf(ShiftWidgetMonthAction.KEY_MONTH_OFFSET to 1)
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_next),
                    contentDescription = "Next month",
                    colorFilter = ColorFilter.tint(inkLight),
                    modifier = GlanceModifier.size(18.dp),
                )
            }

            Spacer(GlanceModifier.width(4.dp))

            Box(
                modifier = GlanceModifier
                    .height(30.dp)
                    .background(cellBgToday)
                    .cornerRadius(8.dp)
                    .padding(horizontal = 8.dp)
                    .clickable(
                        actionRunCallback<ShiftWidgetMonthAction>(
                            actionParametersOf(ShiftWidgetMonthAction.KEY_MONTH_OFFSET to 0)
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Today",
                    style = TextStyle(
                        color = emerald,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }

            Spacer(GlanceModifier.width(4.dp))

            Box(
                modifier = GlanceModifier
                    .size(30.dp)
                    .background(surfaceDark)
                    .cornerRadius(8.dp)
                    .clickable(actionRunCallback<RefreshWidgetAction>()),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_refresh),
                    contentDescription = "Refresh calendar",
                    colorFilter = ColorFilter.tint(emerald),
                    modifier = GlanceModifier.size(16.dp),
                )
            }
        }

        Spacer(GlanceModifier.height(5.dp))

        // 2. Monthly Financial Summary Strip
        val cushionCents = monthTally.leftoverCushionCents
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(surfaceDark)
                .cornerRadius(10.dp)
                .padding(horizontal = 8.dp, vertical = 5.dp)
                .clickable(actionStartActivity(openMainIntent)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "In ${CalendarDateUtils.formatCompactCurrency(monthTally.totalAddedCents)}",
                style = TextStyle(
                    color = emerald,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = GlanceModifier.defaultWeight(),
                maxLines = 1,
            )
            Text(
                text = "Bills ${CalendarDateUtils.formatCompactCurrency(monthTally.billsUnpaidCents)} due",
                style = TextStyle(
                    color = billRed,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = GlanceModifier.defaultWeight(),
                maxLines = 1,
            )
            Text(
                text = "Net ${CalendarDateUtils.formatCompactCurrency(cushionCents)}",
                style = TextStyle(
                    color = if (cushionCents >= 0L) emerald else billRed,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }

        Spacer(GlanceModifier.height(4.dp))

        // 3. Weekday Header Row (Sun–Sat)
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            dayHeaders.forEach { header ->
                Box(
                    modifier = GlanceModifier.defaultWeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = header,
                        style = TextStyle(
                            color = inkMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }

        Spacer(GlanceModifier.height(2.dp))

        // 4. 7-Column Monthly Grid — tapping ANY date opens floating DayPopupActivity
        Column(modifier = GlanceModifier.fillMaxSize()) {
            weeks.forEach { week ->
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                ) {
                    week.forEach { date ->
                        val key = date.toDateKey()
                        val isToday = key == todayKey
                        val isCurrentMonth = date.year == viewedYear && date.month == viewedMonth
                        val dayItems = itemsByDate[key].orEmpty()

                        val hasPayday = dayItems.any { it.typeEnum() == CalendarItemType.INCOME }
                        val bills = dayItems.filter { it.typeEnum() == CalendarItemType.BILL }
                        val unpaidBillsCount = bills.count { !it.completed }
                        val hasPaidBillsOnly = bills.isNotEmpty() && unpaidBillsCount == 0
                        val hasAppt = dayItems.any {
                            (it.typeEnum() == CalendarItemType.APPOINTMENT || it.typeEnum() == CalendarItemType.REMINDER) &&
                                !it.completed
                        }
                        val hasShopping = dayItems.any {
                            it.typeEnum() == CalendarItemType.SHOPPING && !it.completed
                        }
                        val hasNoteOrTodo = dayItems.any {
                            (it.typeEnum() == CalendarItemType.NOTE) ||
                                (it.typeEnum() == CalendarItemType.TODO && !it.completed)
                        }

                        val cellBg = when {
                            isToday -> cellBgToday
                            hasPayday -> cellBgPayday
                            isCurrentMonth -> cellBgNormal
                            else -> cellBgMuted
                        }

                        val popupIntent = Intent(context, DayPopupActivity::class.java).apply {
                            putExtra(DayPopupActivity.EXTRA_DATE_KEY, key)
                            data = Uri.parse("payplan://popup/$key")
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }

                        Box(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .padding(1.5.dp),
                        ) {
                            Column(
                                modifier = GlanceModifier
                                    .fillMaxSize()
                                    .background(cellBg)
                                    .cornerRadius(7.dp)
                                    .padding(horizontal = 3.dp, vertical = 2.dp)
                                    .clickable(actionStartActivity(popupIntent)),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = date.day.toString(),
                                    style = TextStyle(
                                        color = when {
                                            isToday -> emerald
                                            !isCurrentMonth -> inkMuted
                                            else -> inkLight
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = if (isToday || hasPayday || unpaidBillsCount > 0) {
                                            FontWeight.Bold
                                        } else {
                                            FontWeight.Medium
                                        },
                                    ),
                                    maxLines = 1,
                                )

                                // Compact color-coded badges row
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    if (hasPayday) {
                                        Text(
                                            text = "$",
                                            style = TextStyle(
                                                color = emerald,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                    }
                                    if (unpaidBillsCount > 0) {
                                        Text(
                                            text = "B$unpaidBillsCount",
                                            style = TextStyle(
                                                color = billRed,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                    } else if (hasPaidBillsOnly) {
                                        Text(
                                            text = "✓",
                                            style = TextStyle(
                                                color = emerald,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                    }
                                    if (hasAppt) {
                                        Text(
                                            text = "A",
                                            style = TextStyle(
                                                color = amber,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                    }
                                    if (hasShopping) {
                                        Text(
                                            text = "S",
                                            style = TextStyle(
                                                color = teal,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                    }
                                    if (hasNoteOrTodo) {
                                        Text(
                                            text = "•",
                                            style = TextStyle(
                                                color = plum,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Legend footer
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(top = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$ Pay  ",
                    style = TextStyle(color = emerald, fontSize = 9.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "B Bill  ",
                    style = TextStyle(color = billRed, fontSize = 9.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "A Appt  ",
                    style = TextStyle(color = amber, fontSize = 9.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "S Shop  ",
                    style = TextStyle(color = teal, fontSize = 9.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "• Note/Task",
                    style = TextStyle(color = plum, fontSize = 9.sp, fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        PayPlanWidgetUpdater.refreshAll(context.applicationContext)
    }
}

class ShiftWidgetMonthAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val appContext = context.applicationContext
        val offset = parameters[KEY_MONTH_OFFSET] ?: 0
        if (offset == 0) {
            val now = CalendarDateUtils.today()
            PayPlanPrefs.setWidgetYearMonth(appContext, now.year, now.month)
        } else {
            val (curY, curM) = PayPlanPrefs.getWidgetYearMonth(appContext)
            val shifted = CalendarDateUtils.addMonthsClamped(CalendarDate(curY, curM, 1), offset)
            PayPlanPrefs.setWidgetYearMonth(appContext, shifted.year, shifted.month)
        }
        PayPlanWidgetUpdater.refreshAll(appContext)
    }

    companion object {
        val KEY_MONTH_OFFSET = ActionParameters.Key<Int>("month_offset")
    }
}

class PayPlanWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PayPlanGlanceWidget()
}
