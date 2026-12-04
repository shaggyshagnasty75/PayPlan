package com.example.widget

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState

object PayPlanWidgetUpdater {
    val KEY_REVISION = longPreferencesKey("widget_revision")
    private const val TAG = "PayPlanWidgetUpdater"

    suspend fun refreshAll(context: Context) {
        try {
            val appContext = context.applicationContext
            val manager = GlanceAppWidgetManager(appContext)
            val glanceIds = manager.getGlanceIds(PayPlanGlanceWidget::class.java)
            if (glanceIds.isEmpty()) return

            val widget = PayPlanGlanceWidget()
            val revision = System.currentTimeMillis()
            for (glanceId in glanceIds) {
                updateAppWidgetState(appContext, glanceId) { prefs ->
                    prefs[KEY_REVISION] = revision
                }
                widget.update(appContext, glanceId)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to refresh Glance widgets", e)
        }
    }
}
