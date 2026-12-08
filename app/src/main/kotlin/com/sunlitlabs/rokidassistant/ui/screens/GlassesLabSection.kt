package com.sunlitlabs.rokidassistant.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sunlitlabs.rokidassistant.RokidAssistantApp

@Composable
fun GlassesLabSection() {
    val lab = (LocalContext.current.applicationContext as RokidAssistantApp).glassesLab
    val log by lab.log.collectAsStateWithLifecycle()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Glasses tests", style = MaterialTheme.typography.titleMedium)
        Button(onClick = { lab.start(blockRokidAssistant = false) }) { Text("1. Start Glasses App") }
        Button(onClick = { lab.start(blockRokidAssistant = true) }) { Text("Start, Blocking Rokid Assistant") }
        Button(onClick = { lab.send("hello from the phone") }) { Text("2. Send Hello") }
        Button(onClick = lab::toggleTicker) { Text("3. Start/Stop Repeating Messages") }
        Button(onClick = { lab.send("status") }) { Text("Home: Show Status") }
        Button(onClick = { lab.send("home_role") }) { Text("Home: Ask to Be Home App") }
        Button(onClick = { lab.send("home_settings") }) { Text("Home: Open Home Settings") }
        Button(onClick = { lab.send("other_home") }) { Text("Home: Go Back to Rokid's") }
        Button(onClick = { lab.send("key_watcher") }) { Text("Buttons: Open Accessibility Settings") }
        SelectionContainer {
            Text(log.joinToString("\n"), style = MaterialTheme.typography.bodySmall)
        }
    }
}
