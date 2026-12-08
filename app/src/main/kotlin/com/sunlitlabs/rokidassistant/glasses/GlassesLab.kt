package com.sunlitlabs.rokidassistant.glasses

import android.app.Activity
import android.content.Context
import android.net.wifi.WifiManager
import com.rokid.cxr.Caps
import com.rokid.cxr.session.AiInterceptMode
import com.rokid.cxr.session.CloseReason
import com.rokid.cxr.session.CxrSession
import com.rokid.cxr.session.CxrSessionManager
import com.rokid.cxr.session.GlassesInfo
import com.rokid.cxr.session.ICustomCmdSessionCallback
import com.rokid.cxr.session.IGlassesEventListener
import com.rokid.cxr.session.ISessionLifecycleCbk
import com.rokid.cxr.session.PausedReason
import com.rokid.cxr.session.SessionConfig
import com.rokid.cxr.session.SessionErrorCode
import com.rokid.cxr.session.SessionTimeouts
import com.rokid.cxr.session.SessionType
import com.rokid.cxr.session.TerminatingReason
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

/** Whether a session with the glasses app is open. */
enum class LinkState(val label: String) {
    DISCONNECTED("Not connected"),
    CONNECTING("Connecting…"),
    CONNECTED("Connected"),
}

/**
 * The link to our glasses app (the `:spike-shell` module): authorizes, launches it (which
 * also wakes the glasses), exchanges messages, and logs what the glasses tell the phone.
 * The SDK ends the session when the glasses app leaves the front. See
 * docs/SHELL_SPIKE_CHECKLIST.md.
 */
class GlassesLab(
    private val context: Context,
    private val bridge: GlassesBridge,
    private val token: () -> String?,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val manager by lazy { CxrSessionManager.getInstance(context) }
    private var session: CxrSession? = null
    private var ticker: Job? = null

    private val _log = MutableStateFlow(emptyList<String>())

    /** Newest first. */
    val log = _log.asStateFlow()

    fun note(line: String) {
        val time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
        _log.update { (listOf("$time  $line") + it).take(80) }
    }

    private val _problem = MutableStateFlow<String?>(null)

    /** Why the last connection attempt failed, in words for the screen. */
    val problem = _problem.asStateFlow()

    private val _state = MutableStateFlow(LinkState.DISCONNECTED)
    val state = _state.asStateFlow()

    /** Authorizes if needed, then opens a session, which wakes the glasses. */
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
                // Reopening at once makes the glasses report the old app exiting, which
                // kills the new session.
                manager.getSession()?.let {
                    it.close()
                    delay(2_000)
                }
                val mode = if (blockRokidAssistant) AiInterceptMode.BLOCK_AI else AiInterceptMode.ALLOW_WITH_PAUSE
                open(SHELL_PACKAGE, mode, apk.absolutePath, authToken)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = LinkState.DISCONNECTED
                fail("Could not connect: ${e.message}")
            }
        }
    }

    /** Set while [open] runs for the current package, to retry with the earlier one. */
    private var fallback: (() -> Unit)? = null

    private fun open(shellPackage: String, mode: AiInterceptMode, apkPath: String, authToken: String) {
        // The SDK only launches an app that is already installed, so if installing the
        // current one fails, the previous one can still be started.
        fallback = if (shellPackage != SHELL_PACKAGE) {
            null
        } else {
            {
                note("Install failed; opening the previous glasses app instead…")
                scope.launch {
                    delay(2_000)
                    try {
                        open(PREVIOUS_SHELL_PACKAGE, mode, apkPath, authToken)
                    } catch (e: IllegalStateException) {
                        _state.value = LinkState.DISCONNECTED
                        fail("Could not connect: ${e.message}")
                    }
                }
            }
        }
        _state.value = LinkState.CONNECTING
        note("Starting $shellPackage ($mode)…")
        session = manager.create(
            SessionConfig(
                SessionType.CUSTOM_APP, shellPackage, mode, 5_000L, SessionTimeouts(),
                "", "", SHELL_ACTIVITY, apkPath,
            ),
        ).also {
            it.addLifecycleCallback(lifecycle)
            it.addGlassesEventListener(events)
            it.addCustomCmdCallback(messages)
            it.connect(authToken)
        }
    }

    private fun fail(message: String) {
        _problem.value = message
        note(message)
    }

    private fun launchProblem(error: SessionErrorCode?): String {
        val wifiOn = context.getSystemService(WifiManager::class.java).isWifiEnabled
        val hint = if (error != SessionErrorCode.GLASSES_APP_INSTALL_FAILED) {
            ""
        } else if (!wifiOn) {
            " Phone Wi-Fi is off; turn it on and try again."
        } else {
            " Phone Wi-Fi is on. Try restarting the glasses and checking Hi Rokid shows them connected."
        }
        return "Launch failed: $error.$hint"
    }

    fun disconnect() {
        ticker?.cancel()
        ticker = null
        manager.getSession()?.close()
        session = null
        _state.value = LinkState.DISCONNECTED
    }

    fun send(text: String) {
        val active = session
        if (active == null || _state.value != LinkState.CONNECTED) return note("Not connected, not sent: $text")
        val result = active.sendCustomCmd(TO_GLASSES, Caps().apply { write(text) }, ByteArray(0))
        note(if (result.isSuccess) "sent: $text" else "send failed: ${result.message}")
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

    private val messages = object : ICustomCmdSessionCallback {
        override fun onCustomCmdResult(key: String, payload: ByteArray?) {
            if (payload == null) return note("glasses [$key] empty message")
            val text = runCatching { Caps.fromBytes(payload).at(0).string }
                .getOrElse { "${payload.size} unreadable bytes" }
            note("glasses [$key] $text")
        }
    }

    private val lifecycle = object : ISessionLifecycleCbk {
        override fun onSessionStarted() {
            _state.value = LinkState.CONNECTED
            note("connected")
        }
        override fun onSessionPaused(reason: PausedReason) = note("session paused: $reason")
        override fun onSessionResumed() = note("session resumed")
        override fun onSessionTerminating(reason: TerminatingReason, gracePeriodMs: Long) =
            note("session ending: $reason")
        override fun onSessionClosed(reason: CloseReason) {
            _state.value = LinkState.DISCONNECTED
            note("disconnected: $reason")
        }
        override fun onConnectResult(success: Boolean, errorCode: SessionErrorCode?) {
            val retry = fallback.takeIf { errorCode == SessionErrorCode.GLASSES_APP_INSTALL_FAILED }
            fallback = null
            if (!success && retry != null) return retry()
            if (!success) _state.value = LinkState.DISCONNECTED
            if (success) note("glasses app launched") else fail(launchProblem(errorCode))
        }
    }

    private val events = object : IGlassesEventListener {
        override fun onGlassesAppResumed() = note("event: glasses app in front")
        override fun onGlassesAppPaused() = note("event: glasses app left")
        override fun onWearingStatusChanged(isWearing: Boolean) = note("event: wearing=$isWearing")
        override fun onDeviceInfoChanged(info: GlassesInfo) = Unit
        override fun onScreenOff() = note("event: screen off")
        override fun onScreenOn() = note("event: screen on")
        override fun onLauncherResumed() = note("event: Rokid launcher in front")
        override fun onAiWake() = note("event: ASSISTANT WOKE")
        override fun onAiInterruptChanged(interrupted: Boolean) = note("event: assistant interrupted=$interrupted")
    }

    private companion object {
        const val APK_ASSET = "spike-shell-debug.apk"
        const val SHELL_PACKAGE = "com.sunlitlabs.rokidassistant.shell2"
        const val PREVIOUS_SHELL_PACKAGE = "com.sunlitlabs.rokidassistant.shell"
        const val SHELL_ACTIVITY = "com.sunlitlabs.rokidassistant.shellspike.SpikeActivity"

        // Must match PhoneLink in the glasses app.
        const val TO_GLASSES = "ra_to_glasses"
    }
}
