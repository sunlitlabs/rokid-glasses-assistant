package com.sunlitlabs.rokidassistant.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sunlitlabs.rokidassistant.glasses.GlassesLab
import com.sunlitlabs.rokidassistant.glasses.LinkState

/** Button label to the command the glasses app understands. */
private val GLASSES_SCREENS = listOf(
    "About device (Build number)" to "device_info",
    "Developer options" to "developer_options",
    "Accessibility settings" to "key_watcher",
    "Home app settings" to "home_settings",
    "Rokid's home screen" to "other_home",
    "Report status to the log" to "status",
)

@Composable
fun DeveloperTab(lab: GlassesLab) {
    val state by lab.state.collectAsStateWithLifecycle()
    val log by lab.log.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    Section("Open on the glasses") {
        if (state != LinkState.CONNECTED) Text("Connect on the Home tab first.")
        GLASSES_SCREENS.forEach { (label, command) ->
            OutlinedButton(
                onClick = { lab.send(command) },
                enabled = state == LinkState.CONNECTED,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(label) }
        }
    }

    Section("Log") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { clipboard.setText(AnnotatedString(log.joinToString("\n"))) }) {
                Text("Copy")
            }
            OutlinedButton(onClick = lab::clearLog) { Text("Clear") }
        }
        SelectionContainer {
            Text(log.joinToString("\n"), style = MaterialTheme.typography.bodySmall)
        }
    }
}
