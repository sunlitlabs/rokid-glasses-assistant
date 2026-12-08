package com.sunlitlabs.rokidassistant.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.sunlitlabs.rokidassistant.RokidAssistantApp

/** Where the Claude bridge is. When set, questions go there instead of the API. */
@Composable
fun BridgeSection() {
    val store = (LocalContext.current.applicationContext as RokidAssistantApp).apiKeyStore
    var saved by remember { mutableStateOf(store.bridgeToken.isNotEmpty()) }
    var url by remember { mutableStateOf(store.bridgeUrl) }
    var token by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Claude bridge", style = MaterialTheme.typography.titleMedium)
        Text(if (saved) "Set up: questions go to ${store.bridgeUrl}" else "Not set up.")
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("Address (https://…)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = token,
            onValueChange = { token = it },
            label = { Text("Token") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                store.bridgeUrl = url
                store.bridgeToken = token
                token = ""
                saved = true
            },
            enabled = url.trim().startsWith("https://") && token.isNotBlank(),
        ) { Text("Save Bridge") }
        if (saved) {
            Button(onClick = {
                store.bridgeUrl = ""
                store.bridgeToken = ""
                url = ""
                saved = false
            }) { Text("Remove Bridge") }
        }
    }
}
