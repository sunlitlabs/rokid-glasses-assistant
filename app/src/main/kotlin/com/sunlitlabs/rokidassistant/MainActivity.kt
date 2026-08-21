package com.sunlitlabs.rokidassistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.sunlitlabs.rokidassistant.ui.screens.MainScreen
import com.sunlitlabs.rokidassistant.ui.screens.MainViewModel
import com.sunlitlabs.rokidassistant.ui.theme.RokidAssistantTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val app = application as RokidAssistantApp
        MainViewModel.Factory(app.glassesBridge, app.assistantEngine, app.homeAssistantClient)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            RokidAssistantTheme {
                MainScreen(viewModel)
            }
        }
    }
}
