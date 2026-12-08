package com.sunlitlabs.glint.ui.screens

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
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sunlitlabs.glint.GlintApp
import com.sunlitlabs.glint.glasses.LinkState
import com.sunlitlabs.glint.update.UpdateBanner

private val TABS = listOf("Home", "Setup", "Developer")

/** Everyday things on Home, one-time things under Setup, testing under Developer. */
@Composable
fun MainScreen() {
    val app = LocalContext.current.applicationContext as GlintApp
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var blockAssistant by rememberSaveable { mutableStateOf(false) }
    // Held here so a question keeps going while another tab is showing.
    val scope = rememberCoroutineScope()
    val ask = remember { AskState(app, scope) }

    // Connecting and installing take a while; don't let the phone sleep through them.
    val link by app.glassesLink.state.collectAsStateWithLifecycle()
    val update by app.glassesLink.update.collectAsStateWithLifecycle()
    val view = LocalView.current
    SideEffect { view.keepScreenOn = link == LinkState.CONNECTING || update?.running == true }

    Scaffold { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Glint", style = MaterialTheme.typography.titleLarge)
                UpdateBanner(app.updates)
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
                        else -> DeveloperTab(app.glassesLink)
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
