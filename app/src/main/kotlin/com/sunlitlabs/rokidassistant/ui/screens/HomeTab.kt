package com.sunlitlabs.rokidassistant.ui.screens

import android.app.Activity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sunlitlabs.rokidassistant.RokidAssistantApp
import com.sunlitlabs.rokidassistant.glasses.LinkState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The question being asked; the finished answer is also shown on the glasses. */
class AskState(private val app: RokidAssistantApp, private val scope: CoroutineScope) {
    var query by mutableStateOf("")
    var answer by mutableStateOf("")
        private set
    var asking by mutableStateOf(false)
        private set

    fun ask() {
        scope.launch {
            asking = true
            answer = ""
            try {
                app.assistantEngine.ask(query).collect { answer = it }
                if (app.glassesLab.state.value == LinkState.CONNECTED) app.glassesLab.send("say:$answer")
            } finally {
                asking = false
            }
        }
    }
}

@Composable
fun HomeTab(app: RokidAssistantApp, ask: AskState, blockAssistant: Boolean) {
    val activity = LocalContext.current as Activity
    val lab = app.glassesLab
    val state by lab.state.collectAsStateWithLifecycle()
    val problem by lab.problem.collectAsStateWithLifecycle()
    val log by lab.log.collectAsStateWithLifecycle()

    Section("Glasses") {
        Text(
            state.label,
            style = MaterialTheme.typography.headlineSmall,
            color = if (state == LinkState.CONNECTED) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        // The latest step, so connecting shows what it is waiting on.
        if (state == LinkState.CONNECTING) {
            log.firstOrNull()?.let { Text(it.substringAfter("  "), style = MaterialTheme.typography.bodySmall) }
        }
        if (state == LinkState.DISCONNECTED) {
            problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        Button(
            onClick = {
                if (state == LinkState.DISCONNECTED) lab.connect(activity, blockAssistant) else lab.disconnect()
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                when (state) {
                    LinkState.DISCONNECTED -> "Connect"
                    LinkState.CONNECTING -> "Cancel"
                    LinkState.CONNECTED -> "Disconnect"
                },
            )
        }
    }

    Section("Ask Claude") {
        OutlinedTextField(
            value = ask.query,
            onValueChange = { ask.query = it },
            label = { Text("Your question") },
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = ask::ask,
            enabled = !ask.asking && ask.query.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (ask.asking) "Asking…" else "Ask") }
        if (ask.answer.isNotEmpty()) Text(ask.answer)
    }
}
