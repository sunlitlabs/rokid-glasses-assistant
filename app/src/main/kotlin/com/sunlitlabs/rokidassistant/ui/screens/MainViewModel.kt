package com.sunlitlabs.rokidassistant.ui.screens

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sunlitlabs.rokidassistant.assistant.AssistantEngine
import com.sunlitlabs.rokidassistant.glasses.GlassesBridge
import com.sunlitlabs.rokidassistant.glasses.GlassesConnectionState
import com.sunlitlabs.rokidassistant.glasses.HudCard
import com.sunlitlabs.rokidassistant.glasses.RokidGlassesBridge
import com.sunlitlabs.rokidassistant.integrations.homeassistant.HomeAssistantClient
import com.sunlitlabs.rokidassistant.integrations.homeassistant.RoomStatus
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(
    private val glassesBridge: GlassesBridge,
    private val assistantEngine: AssistantEngine,
    private val homeAssistantClient: HomeAssistantClient,
) : ViewModel() {

    val connectionState: StateFlow<GlassesConnectionState> = glassesBridge.connectionState

    private val _hudCard = MutableStateFlow<HudCard?>(null)
    val hudCard: StateFlow<HudCard?> = _hudCard.asStateFlow()

    val haStatus: StateFlow<RoomStatus> = homeAssistantClient.livingRoomStatus

    private val _isAsking = MutableStateFlow(false)
    val isAsking: StateFlow<Boolean> = _isAsking.asStateFlow()

    private val _authStatus = MutableStateFlow<String?>(null)
    val authStatus: StateFlow<String?> = _authStatus.asStateFlow()

    fun authorize(activity: Activity) {
        viewModelScope.launch {
            _authStatus.value = "Requesting authorization…"
            val result = glassesBridge.authorize(activity)
            _authStatus.value = result.fold(
                onSuccess = { "Authorized." },
                onFailure = { "Authorization failed: ${it.message}" },
            )
        }
    }

    fun connect() {
        viewModelScope.launch {
            _authStatus.value = "Connecting… (gives up after 35 seconds)"
            _authStatus.value = glassesBridge.connect().fold(
                onSuccess = { "Connected." },
                onFailure = { "Connect failed: ${it.message}" },
            )
        }
    }

    /**
     * Glasses Shell feasibility spike (docs/SHELL_SPIKE_CHECKLIST.md) -- sideloads the
     * throwaway spike-shell APK (bundled into this app's assets at build time, see
     * app/build.gradle.kts's copySpikeShellApk task) onto the glasses via CXR-L
     * CUSTOM_APP. Requires [authorize] to have succeeded first. Only works against
     * [RokidGlassesBridge] -- there's nothing for [MockGlassesBridge] to simulate here.
     */
    fun sideloadSpikeShell(context: Context) {
        viewModelScope.launch {
            val bridge = glassesBridge as? RokidGlassesBridge
            if (bridge == null) {
                _authStatus.value = "Sideload spike requires the real Rokid bridge (useRealGlasses=true)."
                return@launch
            }
            _authStatus.value = "Copying spike shell APK…"
            val apkFile = withContext(Dispatchers.IO) {
                File(context.filesDir, SPIKE_SHELL_APK_ASSET).also { out ->
                    context.assets.open(SPIKE_SHELL_APK_ASSET).use { input ->
                        out.outputStream().use { output -> input.copyTo(output) }
                    }
                }
            }
            _authStatus.value = "Sideloading spike shell…"
            val result = bridge.sideloadAndLaunch(
                packageName = SPIKE_SHELL_PACKAGE,
                activityName = "$SPIKE_SHELL_PACKAGE.SpikeActivity",
                apkPath = apkFile.absolutePath,
            )
            _authStatus.value = result.fold(
                onSuccess = { "Spike shell sideload+launch succeeded." },
                onFailure = { "Spike shell sideload failed: ${it.message}" },
            )
        }
    }

    fun showGreeting() {
        viewModelScope.launch {
            val card = HudCard(title = "Rokid Assistant", lines = listOf("Ready."))
            _hudCard.value = card
            glassesBridge.showHud(card)
        }
    }

    fun updateGreeting() {
        viewModelScope.launch {
            val card = HudCard(title = "Rokid Assistant", lines = listOf("Still here.", "Updated in place."))
            _hudCard.value = card
            glassesBridge.updateHud(card)
        }
    }

    fun askAssistant(query: String) {
        if (query.isBlank() || _isAsking.value) return
        viewModelScope.launch {
            _isAsking.value = true
            assistantEngine.ask(query).collect { partial ->
                val card = HudCard(title = "Assistant", lines = wrap(partial))
                _hudCard.value = card
                glassesBridge.updateHud(card)
            }
            _isAsking.value = false
        }
    }

    fun showHomeStatus() {
        viewModelScope.launch {
            val status = haStatus.value
            val card = HudCard(
                title = status.roomName,
                lines = listOf(
                    "${status.temperatureF}°F",
                    "Lights: ${if (status.lightsOn) "On" else "Off"}",
                ),
            )
            _hudCard.value = card
            glassesBridge.updateHud(card)
        }
    }

    fun toggleHomeLights() {
        viewModelScope.launch {
            homeAssistantClient.toggleLights()
            showHomeStatus()
        }
    }

    fun closeHud() {
        viewModelScope.launch {
            _hudCard.value = null
            glassesBridge.closeHud()
        }
    }

    /** Roughly matches how much fits on one HUD line at this font size/width. */
    private fun wrap(text: String, lineLength: Int = 28): List<String> {
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            if (current.isNotEmpty() && current.length + 1 + word.length > lineLength) {
                lines += current.toString()
                current = StringBuilder()
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(word)
        }
        if (current.isNotEmpty()) lines += current.toString()
        return lines
    }

    companion object {
        private const val SPIKE_SHELL_APK_ASSET = "spike-shell-debug.apk"
        private const val SPIKE_SHELL_PACKAGE = "com.sunlitlabs.rokidassistant.shellspike"
    }

    class Factory(
        private val glassesBridge: GlassesBridge,
        private val assistantEngine: AssistantEngine,
        private val homeAssistantClient: HomeAssistantClient,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MainViewModel(glassesBridge, assistantEngine, homeAssistantClient) as T
    }
}
