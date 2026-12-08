package com.sunlitlabs.rokidassistant.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sunlitlabs.rokidassistant.RokidAssistantApp
import com.sunlitlabs.rokidassistant.glasses.LinkState
import com.sunlitlabs.rokidassistant.update.UpdateCard

@Composable
fun SetupTab(app: RokidAssistantApp, blockAssistant: Boolean, onBlockAssistant: (Boolean) -> Unit) {
    val lab = app.glassesLab
    val state by lab.state.collectAsStateWithLifecycle()
    val update by lab.update.collectAsStateWithLifecycle()
    val running = update?.running == true

    Section("Glasses app") {
        Text(
            if (lab.isCurrent()) {
                "This phone has installed the matching version."
            } else {
                "The glasses may have an older version."
            },
        )
        Button(
            onClick = lab::updateGlassesApp,
            enabled = state == LinkState.CONNECTED && !running,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (running) "Updating…" else "Update Glasses App") }
        if (state != LinkState.CONNECTED) Text("Connect on the Home tab first.")
        if (running) LinearProgressIndicator(Modifier.fillMaxWidth())
        update?.let { Text(it.message) }
    }

    Section("Rokid's assistant") {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Switch(
                checked = blockAssistant,
                onCheckedChange = onBlockAssistant,
                enabled = state == LinkState.DISCONNECTED,
            )
            Text("Block it while connected")
        }
        if (state != LinkState.DISCONNECTED) Text("Disconnect to change this.")
    }

    UpdateCard(app.updates)

    BridgeSection()
    ApiKeySection()
}
