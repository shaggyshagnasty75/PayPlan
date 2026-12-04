package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.PayPlanRepository
import com.example.data.local.PayPlanDatabase
import com.example.model.CalendarItemType
import com.example.util.CalendarDateUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: PayPlanDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("payplan_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(context, PayPlanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `read string from context`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("PayPlan", appName)
    }

    @Test
    fun `repository seeds sample paydays bills and daily items without login`() = runBlocking {
        val repository = PayPlanRepository(context, db.payPlanDao())

        val rules = repository.observePaydayRules().first()
        val paydayBills = repository.observePaydayBills().first()
        val items = repository.observeCalendarItems().first()

        assertTrue(rules.any { it.label == "3rd Wed Paycheck" })
        assertTrue(rules.any { it.label == "30th Fixed Benefit" })
        assertEquals(5, paydayBills.size)
        assertTrue(items.any { it.typeEnum() == CalendarItemType.BILL })
        assertTrue(items.any { it.typeEnum() == CalendarItemType.APPOINTMENT && it.reminderEnabled })
        assertTrue(items.any { it.typeEnum() == CalendarItemType.TODO })
        assertTrue(items.any { it.typeEnum() == CalendarItemType.SHOPPING })

        val addedId = repository.addCalendarItem(
            dateKey = CalendarDateUtils.today().toDateKey(),
            itemType = CalendarItemType.EXPENSE,
            title = "Lunch",
            amountCents = 1250L,
            completed = true,
        ).getOrThrow()

        val apptId = repository.addCalendarItem(
            dateKey = CalendarDateUtils.today().toDateKey(),
            itemType = CalendarItemType.APPOINTMENT,
            title = "Eye Exam",
            amountCents = 0L,
            notes = "Bring glasses",
            reminderEnabled = true,
            reminderTime = "14:15",
        ).getOrThrow()

        val updatedItems = repository.observeCalendarItems().first()
        assertTrue(updatedItems.any { it.id == addedId && it.amountCents == 1250L })
        assertTrue(
            updatedItems.any {
                it.id == apptId &&
                    it.typeEnum() == CalendarItemType.APPOINTMENT &&
                    it.reminderEnabled &&
                    it.reminderTime == "14:15"
            }
        )
    }
}
