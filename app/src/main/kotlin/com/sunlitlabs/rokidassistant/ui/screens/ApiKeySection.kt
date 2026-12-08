package com.sunlitlabs.rokidassistant.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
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
import com.sunlitlabs.rokidassistant.RokidAssistantApp

@Composable
fun ApiKeySection() {
    val store = (LocalContext.current.applicationContext as RokidAssistantApp).apiKeyStore
    var saved by remember { mutableStateOf(store.apiKey.isNotEmpty()) }
    var entry by remember { mutableStateOf("") }

    Section("Claude API key") {
        Text(if (saved) "Saved on this phone." else "None saved, so replies are canned.")
        OutlinedTextField(
            value = entry,
            onValueChange = { entry = it },
            label = { Text(if (saved) "Replace key" else "Paste key") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                store.apiKey = entry
                entry = ""
                saved = true
            },
            enabled = entry.isNotBlank(),
        ) { Text("Save Key") }
        if (saved) {
            Button(onClick = {
                store.apiKey = ""
                saved = false
            }) { Text("Remove Key") }
        }
    }
}
