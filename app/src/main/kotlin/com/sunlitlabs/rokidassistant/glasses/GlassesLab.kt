package com.sunlitlabs.rokidassistant.glasses

import android.app.Activity
import android.content.Context
import android.net.wifi.WifiManager
import com.rokid.cxr.Caps
import com.rokid.cxr.link.CXRLink
import com.rokid.cxr.link.callbacks.ICXRLinkCbk
import com.rokid.cxr.link.callbacks.ICustomCmdCbk
import com.rokid.cxr.link.callbacks.IGlassAppCbk
import com.rokid.cxr.link.utils.CxrDefs
import com.rokid.cxr.link.utils.GlassInfo
import java.io.File
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Whether our glasses app is running and reachable. */
enum class LinkState(val label: String) {
    DISCONNECTED("Not connected"),
    CONNECTING("Connecting…"),
    CONNECTED("Connected"),
}

/**
 * The link to our glasses app (the `:spike-shell` module): authorizes, installs and
 * launches it, exchanges messages, and logs what the glasses tell the phone.
 *
 * Uses the lower-level [CXRLink] rather than `CxrSession`. The session wrapper starts
 * installing as soon as the Hi Rokid service binds, and fails if the glasses' Bluetooth
 * link isn't up yet. Waiting for both is what the community installers do
 * (github.com/Anezium/RokidBrew). See docs/SHELL_SPIKE_CHECKLIST.md.
 */
class GlassesLab(
    private val context: Context,
    private val bridge: GlassesBridge,
    private val token: () -> String?,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var link: CXRLink? = null
    private var serviceUp = false
    private var glassesUp = false
    private var started = false
    private var timeout: Job? = null
    private var ticker: Job? = null

    private val _log = MutableStateFlow(emptyList<String>())

    /** Newest first. */
    val log = _log.asStateFlow()

    private val _problem = MutableStateFlow<String?>(null)

    /** Why the last connection attempt failed, in words for the screen. */
    val problem = _problem.asStateFlow()

    private val _state = MutableStateFlow(LinkState.DISCONNECTED)
    val state = _state.asStateFlow()

    fun note(line: String) {
        val time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
        _log.update { (listOf("$time  $line") + it).take(80) }
    }

    /** Authorizes if needed, then installs (first time) and launches the glasses app. */
    fun connect(activity: Activity, blockRokidAssistant: Boolean) {
        if (_state.value != LinkState.DISCONNECTED) return
        _problem.value = null
        _state.value = LinkState.CONNECTING
        scope.launch {
            try {
                if (token() == null) {
                    note("Authorizing…")
                    bridge.authorize(activity).getOrThrow()
                }
                val authToken = checkNotNull(token()) { "No authorization token" }
                val apk = withContext(Dispatchers.IO) {
                    File(context.filesDir, APK_ASSET).also { out ->
                        context.assets.open(APK_ASSET).use { input ->
                            out.outputStream().use { input.copyTo(it) }
                        }
                    }
                }
                open(authToken, apk.absolutePath, blockRokidAssistant)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail("Could not connect: ${e.message}")
            }
        }
    }

    private fun open(authToken: String, apkPath: String, block: Boolean) {
        release()
        val newLink = CXRLink(context.applicationContext)
        link = newLink
        val app = appCallback(newLink, apkPath, block)

        fun proceed() {
            if (started || !serviceUp || !glassesUp) return
            started = true
            newLink.setInterruptAiWake(block)
            note("Checking for the glasses app…")
            limit(30, "No answer when checking for the glasses app.")
            newLink.appIsInstalled(app)
        }

        newLink.setCXRLinkCbk(object : ICXRLinkCbk {
            override fun onCXRLConnected(isConnected: Boolean) = onMain(newLink) {
                serviceUp = isConnected
                note("Hi Rokid service: ${upOrDown(isConnected)}")
                proceed()
            }

            override fun onGlassBtConnected(isConnected: Boolean) = onMain(newLink) {
                glassesUp = isConnected
                note("Glasses Bluetooth: ${upOrDown(isConnected)}")
                proceed()
            }

            override fun onGlassDeviceInfo(deviceInfo: GlassInfo) = Unit
            override fun onGlassWearingStatus(wearing: Boolean) = onMain(newLink) { note("wearing=$wearing") }
            override fun onGlassAiAssistStart() = onMain(newLink) { note("event: ASSISTANT WOKE") }
            override fun onGlassAiAssistStop() = onMain(newLink) { note("event: assistant stopped") }
            override fun onGlassAiInterrupt(interruptWake: Boolean) =
                onMain(newLink) { note("event: assistant interrupted=$interruptWake") }
            override fun onGlassLauncherResume() = onMain(newLink) { note("event: Rokid launcher in front") }
        })
        newLink.setCXRCustomCmdCbk(object : ICustomCmdCbk {
            override fun onCustomCmdResult(key: String, payload: ByteArray) = onMain(newLink) {
                val text = runCatching { Caps.fromBytes(payload).at(0).string }
                    .getOrElse { "${payload.size} unreadable bytes" }
                note("glasses [$key] $text")
            }
        })
        newLink.setCXRGlassAppCbk(app)

        val session = CxrDefs.CXRSession(CxrDefs.CXRSessionType.CUSTOMAPP, SHELL_PACKAGE)
        if (!newLink.configCXRSession(session)) return fail("The SDK rejected the session setup.")
        note("Waiting for Hi Rokid and the glasses…")
        limit(30, "Gave up waiting for the glasses. Are they awake and shown as connected in Hi Rokid?")
        if (!newLink.connect(authToken)) fail("Could not reach the Hi Rokid app.")
    }

    private fun appCallback(owner: CXRLink, apkPath: String, block: Boolean) = object : IGlassAppCbk {
        override fun onQueryAppResult(installed: Boolean) = onMain(owner) {
            if (installed) {
                launchApp()
            } else {
                note("Installing the glasses app…")
                limit(120, "No answer while installing the glasses app.")
                owner.appUploadAndInstall(apkPath, this)
            }
        }

        override fun onInstallAppResult(success: Boolean) = onMain(owner) {
            if (success) {
                note("Installed.")
                launchApp()
            } else {
                val wifi = context.getSystemService(WifiManager::class.java).isWifiEnabled
                fail("The glasses app failed to install. Phone Wi-Fi is ${if (wifi) "on" else "OFF"}.")
            }
        }

        private fun launchApp() {
            limit(30, "No answer when launching the glasses app.")
            owner.appStart(SHELL_ACTIVITY, block, this)
        }

        override fun onOpenAppResult(success: Boolean) = onMain(owner) {
            if (success) connected() else fail("The glasses app is installed but would not open.")
        }

        override fun onGlassAppResume(resumed: Boolean) = onMain(owner) {
            if (resumed) connected() else note("event: glasses app left")
        }

        override fun onStopAppResult(success: Boolean) = Unit
        override fun onUnInstallAppResult(success: Boolean) = Unit
    }

    /** SDK callbacks arrive on other threads, possibly after the link was dropped. */
    private fun onMain(owner: CXRLink, block: () -> Unit) {
        scope.launch { if (link === owner) block() }
    }

    private fun upOrDown(up: Boolean) = if (up) "connected" else "not connected"

    private fun connected() {
        timeout?.cancel()
        if (_state.value != LinkState.CONNECTED) {
            _state.value = LinkState.CONNECTED
            note("connected")
        }
    }

    private fun limit(seconds: Int, message: String) {
        timeout?.cancel()
        timeout = scope.launch {
            delay(seconds * 1_000L)
            fail(message)
        }
    }

    private fun fail(message: String) {
        _problem.value = message
        note(message)
        // Last: this can be running inside the timeout job that release() cancels.
        release()
        _state.value = LinkState.DISCONNECTED
    }

    private fun release() {
        timeout?.cancel()
        timeout = null
        val old = link
        link = null
        serviceUp = false
        glassesUp = false
        started = false
        runCatching { old?.disconnect() }
    }

    fun disconnect() {
        ticker?.cancel()
        ticker = null
        release()
        _state.value = LinkState.DISCONNECTED
        note("disconnected")
    }

    fun send(text: String) {
        val active = link
        if (active == null || _state.value != LinkState.CONNECTED) return note("Not connected, not sent: $text")
        val result = active.sendCustomCmd(TO_GLASSES, Caps().apply { write(text) })
        note("sent: $text (result $result)")
    }

    /** Sends a numbered message every 15 seconds, to see whether it survives a locked phone. */
    fun toggleTicker() {
        ticker?.let {
            it.cancel()
            ticker = null
            return note("Repeating messages stopped.")
        }
        ticker = scope.launch {
            var count = 1
            while (true) {
                send("tick ${count++}")
                delay(15_000)
            }
        }
    }

    private companion object {
        const val APK_ASSET = "spike-shell-debug.apk"
        const val SHELL_PACKAGE = "com.sunlitlabs.rokidassistant.shell2"
        const val SHELL_ACTIVITY = "com.sunlitlabs.rokidassistant.shellspike.SpikeActivity"

        // Must match PhoneLink in the glasses app.
        const val TO_GLASSES = "ra_to_glasses"
    }
}
