package com.sunlitlabs.rokidassistant.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sunlitlabs.rokidassistant.BuildConfig
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/** Shows the version, checks for a newer release on opening, and offers to install it. */
@Composable
fun UpdateSection() {
    val context = LocalContext.current.applicationContext
    val updater = remember { AppUpdater(context) }
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<Release?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            release = updater.check()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = "Couldn't check for updates: ${e.message}"
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Version ${BuildConfig.VERSION_NAME}")
        message?.let { Text(it) }
        release?.let { found ->
            Button(
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        message = "Downloading ${found.version}…"
                        message = try {
                            if (updater.install(updater.download(found))) {
                                null
                            } else {
                                "Allow installs from this app, then tap Update again."
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            "Update failed: ${e.message}"
                        }
                        busy = false
                    }
                },
            ) { Text("Update to ${found.version}") }
        }
    }
}
