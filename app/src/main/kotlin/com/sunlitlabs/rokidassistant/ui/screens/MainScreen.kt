package com.sunlitlabs.rokidassistant.ui.screens

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sunlitlabs.rokidassistant.RokidAssistantApp
import com.sunlitlabs.rokidassistant.glasses.LinkState
import com.sunlitlabs.rokidassistant.update.UpdateSection
import kotlinx.coroutines.launch

@Composable
fun MainScreen() {
    val activity = LocalContext.current as Activity
    val app = activity.application as RokidAssistantApp
    val lab = app.glassesLab
    val state by lab.state.collectAsStateWithLifecycle()
    val log by lab.log.collectAsStateWithLifecycle()
    val problem by lab.problem.collectAsStateWithLifecycle()
    var blockAssistant by rememberSaveable { mutableStateOf(false) }
    val connected = state == LinkState.CONNECTED

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Rokid Assistant", style = MaterialTheme.typography.titleLarge)
            UpdateSection()
            Text("Glasses: ${state.label}", style = MaterialTheme.typography.titleMedium)
            problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = {
                    if (state == LinkState.DISCONNECTED) lab.connect(activity, blockAssistant) else lab.disconnect()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (state == LinkState.DISCONNECTED) "Connect" else "Disconnect") }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Switch(
                    checked = blockAssistant,
                    onCheckedChange = { blockAssistant = it },
                    enabled = state == LinkState.DISCONNECTED,
                )
                Text("Block Rokid's assistant")
            }

            Button(onClick = lab::updateGlassesApp, enabled = connected) { Text("Update Glasses App") }

            AskSection(app)

            Text("Still testing", style = MaterialTheme.typography.titleMedium)
            Button(onClick = lab::toggleTicker, enabled = connected) { Text("Start/Stop Repeating Messages") }
            Button(onClick = { lab.send("home_role") }, enabled = connected) { Text("Home: Ask to Be Home App") }
            Button(onClick = { lab.send("home_settings") }, enabled = connected) { Text("Home: Open Home Settings") }
            Button(onClick = { lab.send("status") }, enabled = connected) { Text("Home: Show Status") }
            Button(onClick = { lab.send("device_info") }, enabled = connected) { Text("Debugging: Open About Device") }
            Button(onClick = { lab.send("developer_options") }, enabled = connected) {
                Text("Debugging: Open Developer Options")
            }
            Button(onClick = { lab.send("other_home") }, enabled = connected) { Text("Home: Go Back to Rokid's") }
            Button(onClick = { lab.send("key_watcher") }, enabled = connected) {
                Text("Buttons: Open Accessibility Settings")
            }

            BridgeSection()
            ApiKeySection()

            Text("Log", style = MaterialTheme.typography.titleMedium)
            SelectionContainer {
                Text(log.joinToString("\n"), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Ask Claude from the phone; the finished answer is also shown on the glasses. */
@Composable
private fun AskSection(app: RokidAssistantApp) {
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var answer by rememberSaveable { mutableStateOf("") }
    var asking by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text("Ask Claude") },
        modifier = Modifier.fillMaxWidth(),
    )
    Button(
        onClick = {
            scope.launch {
                asking = true
                try {
                    app.assistantEngine.ask(query).collect { answer = it }
                    if (app.glassesLab.state.value == LinkState.CONNECTED) app.glassesLab.send("say:$answer")
                } finally {
                    asking = false
                }
            }
        },
        enabled = !asking && query.isNotBlank(),
    ) { Text(if (asking) "Asking…" else "Ask") }
    if (answer.isNotEmpty()) Text(answer)
}
