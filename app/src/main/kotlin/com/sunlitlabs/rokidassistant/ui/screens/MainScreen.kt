package com.sunlitlabs.rokidassistant.ui.screens

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sunlitlabs.rokidassistant.glasses.GlassesConnectionState
import com.sunlitlabs.rokidassistant.ui.hud.HudSimulator
import com.sunlitlabs.rokidassistant.update.UpdateSection

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val activity = LocalContext.current as Activity
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val hudCard by viewModel.hudCard.collectAsStateWithLifecycle()
    val haStatus by viewModel.haStatus.collectAsStateWithLifecycle()
    val isAsking by viewModel.isAsking.collectAsStateWithLifecycle()
    val authStatus by viewModel.authStatus.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    Scaffold { padding: PaddingValues ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Rokid Assistant", style = MaterialTheme.typography.titleLarge)
            Text("Glasses: ${connectionState.label()}", style = MaterialTheme.typography.bodyMedium)
            authStatus?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            UpdateSection()

            HudSimulator(card = hudCard, modifier = Modifier.fillMaxWidth())

            Button(onClick = { viewModel.authorize(activity) }) {
                Text("Authorize Glasses")
            }
            Button(onClick = { viewModel.sideloadSpikeShell(activity) }) {
                Text("Sideload Spike Shell")
            }
            Button(onClick = viewModel::connect, enabled = connectionState != GlassesConnectionState.CONNECTED) {
                Text("Connect Glasses")
            }
            Button(onClick = viewModel::showGreeting) {
                Text("Show HUD Message")
            }
            Button(onClick = viewModel::updateGreeting) {
                Text("Update Message In Place")
            }
            Button(onClick = viewModel::closeHud) {
                Text("Close HUD")
            }

            Text("Assistant", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Ask something (try \"weather\" or \"lights\")") },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { viewModel.askAssistant(query) },
                enabled = !isAsking && query.isNotBlank(),
            ) {
                Text(if (isAsking) "Streaming..." else "Ask Assistant")
            }

            ApiKeySection()

            Text("Home Assistant (mock)", style = MaterialTheme.typography.titleMedium)
            Text("${haStatus.roomName} — ${haStatus.temperatureF}°F — Lights: ${if (haStatus.lightsOn) "On" else "Off"}")
            Button(onClick = viewModel::showHomeStatus) {
                Text("Show Home Status on HUD")
            }
            Button(onClick = viewModel::toggleHomeLights) {
                Text("Toggle Lights")
            }
        }
    }
}

private fun GlassesConnectionState.label(): String = when (this) {
    GlassesConnectionState.DISCONNECTED -> "Disconnected"
    GlassesConnectionState.CONNECTING -> "Connecting…"
    GlassesConnectionState.CONNECTED -> "Connected"
    GlassesConnectionState.UNAUTHORIZED -> "Unauthorized"
    GlassesConnectionState.UNAVAILABLE -> "Unavailable"
}
