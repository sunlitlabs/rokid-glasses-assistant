package com.sunlitlabs.rokidassistant

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.sunlitlabs.rokidassistant.ui.screens.MainScreen
import com.sunlitlabs.rokidassistant.ui.theme.RokidAssistantTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // So the "linked to your glasses" notification can be shown.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
        setContent {
            RokidAssistantTheme {
                MainScreen()
            }
        }
    }
}
