package com.sunlitlabs.rokidassistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.sunlitlabs.rokidassistant.ui.screens.MainScreen
import com.sunlitlabs.rokidassistant.ui.theme.RokidAssistantTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            RokidAssistantTheme {
                MainScreen()
            }
        }
    }
}
