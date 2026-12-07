package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.navigation.LoyalChatApp
import com.example.notifications.LoyalChatNotificationManager
import com.example.notifications.NotificationIntentBus

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        LoyalChatNotificationManager.ensureChannels(this)
        NotificationIntentBus.handleIntent(intent)
        setContent {
            LoyalChatApp()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        NotificationIntentBus.handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        LoyalChatNotificationManager.isAppInForeground = true
    }

    override fun onStop() {
        LoyalChatNotificationManager.isAppInForeground = false
        super.onStop()
    }
}
