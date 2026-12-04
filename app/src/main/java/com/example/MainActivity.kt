package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.reminders.PinnedNotificationManager
import com.example.reminders.ReminderBroadcastReceiver
import com.example.ui.PayPlanScreen
import com.example.ui.theme.PayPlanTheme

class MainActivity : ComponentActivity() {

    private var deepLinkDateKey by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ReminderBroadcastReceiver.ensureChannel(this)
        PinnedNotificationManager.ensureChannel(this)
        deepLinkDateKey = intent?.getStringExtra(EXTRA_OPEN_DATE_KEY)
        setContent {
            PayPlanTheme {
                PayPlanScreen(
                    deepLinkDateKey = deepLinkDateKey,
                    onDeepLinkHandled = { deepLinkDateKey = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkDateKey = intent.getStringExtra(EXTRA_OPEN_DATE_KEY)
    }

    companion object {
        const val EXTRA_OPEN_DATE_KEY = "extra_open_date_key"
    }
}
