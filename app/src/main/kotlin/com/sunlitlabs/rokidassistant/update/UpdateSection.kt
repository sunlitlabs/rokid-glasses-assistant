package com.sunlitlabs.rokidassistant.update

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sunlitlabs.rokidassistant.BuildConfig
import com.sunlitlabs.rokidassistant.ui.screens.Section

/** Shown above every tab, only when there is something to install. */
@Composable
fun UpdateBanner(updates: UpdateController) {
    val state by updates.state.collectAsStateWithLifecycle()
    val release = state.available ?: return
    val percent = state.downloading

    Button(onClick = updates::install, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
        Text(if (percent == null) "Install update ${release.version}" else "Downloading… $percent%")
    }
}

/** Everything about app updates, on the Setup tab. */
@Composable
fun UpdateCard(updates: UpdateController) {
    val state by updates.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Section("App updates") {
        Text("Installed: ${BuildConfig.VERSION_NAME}")
        Text(
            "Last checked: " + if (state.lastChecked == 0L) {
                "never"
            } else {
                DateUtils.formatDateTime(
                    context,
                    state.lastChecked,
                    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
                )
            },
        )
        state.available?.let { Text("Available: ${it.version}") }
        state.downloading?.let {
            LinearProgressIndicator(progress = { it / 100f }, modifier = Modifier.fillMaxWidth())
        }
        state.message?.let { Text(it) }

        OutlinedButton(onClick = updates::check, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
            Text(if (state.checking) "Checking…" else "Check Now")
        }
        state.available?.let {
            Button(onClick = updates::install, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                Text(state.downloading?.let { percent -> "Downloading… $percent%" } ?: "Install ${it.version}")
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Switch(checked = state.automatic, onCheckedChange = updates::setAutomatic)
            Text("Check automatically while the app is open")
        }
    }
}
