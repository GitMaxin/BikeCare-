package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.example.ai.configureAppCheck
import com.example.notifications.BikeCareNotifier
import com.example.ui.BikeCareApp
import com.example.ui.theme.BikeCareTheme

class MainActivity : ComponentActivity() {
    private val targetBikeIdFromNotification = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        BikeCareNotifier.ensureChannels(this)
        targetBikeIdFromNotification.value =
            intent?.getStringExtra(BikeCareNotifier.EXTRA_TARGET_BIKE_ID)?.takeIf { it.isNotBlank() }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            BikeCareTheme {
                BikeCareApp(
                    targetBikeIdFromNotification = targetBikeIdFromNotification.value,
                    onConsumedNotificationTarget = { targetBikeIdFromNotification.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val bikeId = intent.getStringExtra(BikeCareNotifier.EXTRA_TARGET_BIKE_ID)?.takeIf { it.isNotBlank() }
        if (bikeId != null) {
            targetBikeIdFromNotification.value = bikeId
        }
    }
}
