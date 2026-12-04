package com.example.data.local

import android.content.Context
import com.example.util.CalendarDate
import com.example.util.CalendarDateUtils

object PayPlanPrefs {
    private const val PREFS_NAME = "payplan_prefs"
    private const val KEY_SEEDED = "sample_seeded_v1"
    private const val KEY_SELECTED_DATE = "selected_date_key"
    private const val KEY_SAVED_PHONE = "messages_phone_number"
    private const val KEY_INCLUDE_SHOPPING_CUSHION = "include_shopping_in_cushion"
    private const val KEY_WIDGET_YEAR = "widget_year"
    private const val KEY_WIDGET_MONTH = "widget_month"
    private const val KEY_PINNED_DATES = "pinned_notification_dates"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isSampleSeeded(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SEEDED, false)

    fun markSampleSeeded(context: Context) {
        prefs(context).edit().putBoolean(KEY_SEEDED, true).apply()
    }

    fun getSelectedDate(context: Context): CalendarDate {
        val raw = prefs(context).getString(KEY_SELECTED_DATE, null).orEmpty()
        return CalendarDateUtils.parseDateKey(raw) ?: CalendarDateUtils.today()
    }

    fun setSelectedDateKey(context: Context, dateKey: String) {
        if (CalendarDateUtils.parseDateKey(dateKey) != null) {
            prefs(context).edit().putString(KEY_SELECTED_DATE, dateKey).apply()
        }
    }

    fun getSavedPhoneNumber(context: Context): String =
        prefs(context).getString(KEY_SAVED_PHONE, "") ?: ""

    fun setSavedPhoneNumber(context: Context, phone: String) {
        val cleaned = phone.trim().take(32)
        prefs(context).edit().putString(KEY_SAVED_PHONE, cleaned).apply()
    }

    fun getIncludeShoppingInCushion(context: Context): Boolean =
        prefs(context).getBoolean(KEY_INCLUDE_SHOPPING_CUSHION, true)

    fun setIncludeShoppingInCushion(context: Context, include: Boolean) {
        prefs(context).edit().putBoolean(KEY_INCLUDE_SHOPPING_CUSHION, include).apply()
    }

    fun getWidgetYearMonth(context: Context): Pair<Int, Int> {
        val p = prefs(context)
        val today = CalendarDateUtils.today()
        val year = p.getInt(KEY_WIDGET_YEAR, today.year)
        val month = p.getInt(KEY_WIDGET_MONTH, today.month)
        return if (month in 1..12 && year in 1970..2100) year to month else today.year to today.month
    }

    fun setWidgetYearMonth(context: Context, year: Int, month: Int) {
        if (month in 1..12 && year in 1970..2100) {
            prefs(context).edit()
                .putInt(KEY_WIDGET_YEAR, year)
                .putInt(KEY_WIDGET_MONTH, month)
                .apply()
        }
    }

    fun getPinnedDateKeys(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_PINNED_DATES, emptySet())?.toSet() ?: emptySet()

    fun isDatePinned(context: Context, dateKey: String): Boolean =
        getPinnedDateKeys(context).contains(dateKey)

    fun addPinnedDateKey(context: Context, dateKey: String) {
        val next = getPinnedDateKeys(context).toMutableSet().apply { add(dateKey) }
        prefs(context).edit().putStringSet(KEY_PINNED_DATES, next).apply()
    }

    fun removePinnedDateKey(context: Context, dateKey: String) {
        val next = getPinnedDateKeys(context).toMutableSet().apply { remove(dateKey) }
        prefs(context).edit().putStringSet(KEY_PINNED_DATES, next).apply()
    }
}
