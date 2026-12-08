package com.sunlitlabs.rokidassistant.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sunlitlabs.rokidassistant.RokidAssistantApp
import com.sunlitlabs.rokidassistant.update.UpdateSection

private val TABS = listOf("Home", "Setup", "Developer")

/** Everyday things on Home, one-time things under Setup, testing under Developer. */
@Composable
fun MainScreen() {
    val app = LocalContext.current.applicationContext as RokidAssistantApp
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var blockAssistant by rememberSaveable { mutableStateOf(false) }
    // Held here so a question keeps going while another tab is showing.
    val scope = rememberCoroutineScope()
    val ask = remember { AskState(app, scope) }

    Scaffold { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Rokid Assistant", style = MaterialTheme.typography.titleLarge)
                // Outside the tabs so a download isn't cancelled by switching.
                UpdateSection()
            }
            TabRow(selectedTabIndex = tab) {
                TABS.forEachIndexed { index, title ->
                    Tab(selected = tab == index, onClick = { tab = index }, text = { Text(title) })
                }
            }
            // key: each tab starts with its own scroll position.
            key(tab) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (tab) {
                        0 -> HomeTab(app, ask, blockAssistant)
                        1 -> SetupTab(app, blockAssistant) { blockAssistant = it }
                        else -> DeveloperTab(app.glassesLab)
                    }
                }
            }
        }
    }
}

/** A titled card, the building block of every tab. */
@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
