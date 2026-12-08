package com.sunlitlabs.rokidassistant.glasses

import android.content.Context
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

/**
 * Hardware tests for the glasses app (the `:spike-shell` module): installs and launches
 * it, exchanges messages with it, and logs what the glasses tell the phone. See
 * docs/SHELL_SPIKE_CHECKLIST.md.
 */
class GlassesLab(private val context: Context, private val token: () -> String?) {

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

    fun start(blockRokidAssistant: Boolean) {
        val authToken = token() ?: return note("Tap Authorize Glasses first.")
        scope.launch {
            try {
                val apk = withContext(Dispatchers.IO) {
                    File(context.filesDir, APK_ASSET).also { out ->
                        context.assets.open(APK_ASSET).use { input ->
                            out.outputStream().use { input.copyTo(it) }
                        }
                    }
                }
                manager.getSession()?.close()
                val mode = if (blockRokidAssistant) AiInterceptMode.BLOCK_AI else AiInterceptMode.ALLOW_WITH_PAUSE
                note("Starting glasses app ($mode)…")
                session = manager.create(
                    SessionConfig(
                        SessionType.CUSTOM_APP, SHELL_PACKAGE, mode, 5_000L, SessionTimeouts(),
                        "", "", SHELL_ACTIVITY, apk.absolutePath,
                    ),
                ).also {
                    it.addLifecycleCallback(lifecycle)
                    it.addGlassesEventListener(events)
                    it.addCustomCmdCallback(messages)
                    it.connect(authToken)
                }
            } catch (e: Exception) {
                note("Could not start: ${e.message}")
            }
        }
    }

    fun send(text: String) {
        val active = session ?: return note("Start the glasses app first.")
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
        override fun onSessionStarted() = note("session started")
        override fun onSessionPaused(reason: PausedReason) = note("session paused: $reason")
        override fun onSessionResumed() = note("session resumed")
        override fun onSessionTerminating(reason: TerminatingReason, gracePeriodMs: Long) =
            note("session ending: $reason")
        override fun onSessionClosed(reason: CloseReason) = note("session closed: $reason")
        override fun onConnectResult(success: Boolean, errorCode: SessionErrorCode?) =
            note(if (success) "glasses app launched" else "launch failed: $errorCode")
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
        const val SHELL_PACKAGE = "com.sunlitlabs.rokidassistant.shell"
        const val SHELL_ACTIVITY = "com.sunlitlabs.rokidassistant.shellspike.SpikeActivity"

        // Must match PhoneLink in the glasses app.
        const val TO_GLASSES = "ra_to_glasses"
    }
}
