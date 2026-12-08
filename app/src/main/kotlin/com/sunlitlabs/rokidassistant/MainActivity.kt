package com.sunlitlabs.rokidassistant

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.sunlitlabs.rokidassistant.ui.screens.MainScreen
import com.sunlitlabs.rokidassistant.ui.theme.RokidAssistantTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // So the "linked to your glasses" notification can be shown.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
        // On every return to the app, and now and then while it stays open.
        val updates = (application as RokidAssistantApp).updates
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    updates.checkIfDue()
                    delay(60_000)
                }
            }
        }
        setContent {
            RokidAssistantTheme {
                MainScreen()
            }
        }
    }
}
