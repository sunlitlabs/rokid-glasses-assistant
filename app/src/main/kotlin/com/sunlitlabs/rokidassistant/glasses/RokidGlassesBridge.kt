package com.sunlitlabs.rokidassistant.glasses

import android.app.Activity
import android.content.Context
import com.rokid.cxr.session.AiInterceptMode
import com.rokid.cxr.session.CloseReason
import com.rokid.cxr.session.CxrSession
import com.rokid.cxr.session.CxrSessionManager
import com.rokid.cxr.session.GlassPermission
import com.rokid.cxr.session.GlassesInfo
import com.rokid.cxr.session.IAudioCallback
import com.rokid.cxr.session.IGlassesEventListener
import com.rokid.cxr.session.IImageCallback
import com.rokid.cxr.session.ISessionLifecycleCbk
import com.rokid.cxr.session.PausedReason
import com.rokid.cxr.session.SessionConfig
import com.rokid.cxr.session.SessionErrorCode
import com.rokid.cxr.session.SessionTimeouts
import com.rokid.cxr.session.SessionType
import com.rokid.cxr.session.TerminatingReason
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Real glasses, talking to the RV101 through CXR-L, which is itself mediated by the
 * Hi Rokid app (see docs/ROKID_RESEARCH.md, sections 2-3, 10-11).
 *
 * UNTESTED AGAINST HARDWARE. Everything here was derived by decompiling the actual
 * `com.rokid.cxr:client-l:1.1.1` AAR (see docs/ROKID_RESEARCH.md addendum) rather than
 * from a hardware session, since the glasses had not arrived yet when this was written.
 * The class/method signatures are real and this compiles against the real SDK, but
 * behavior, the custom view JSON (HudViewJson.kt), and `glassesPackageName` are best-effort
 * guesses. Treat every `TODO(hardware)` as a required step in docs/HARDWARE_ARRIVAL_CHECKLIST.md.
 */
class RokidGlassesBridge(private val context: Context) : GlassesBridge {

    private companion object {
        /** Just past the SDK's own 30-second connect timeout. */
        const val CONNECT_LIMIT_MS = 35_000L
    }

    private val sessionManager: CxrSessionManager by lazy { CxrSessionManager.getInstance(context) }
    private var session: CxrSession? = null
    private var authToken: String? = null

    private val _connectionState = MutableStateFlow(GlassesConnectionState.DISCONNECTED)
    override val connectionState: StateFlow<GlassesConnectionState> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<GlassesEvent>(extraBufferCapacity = 16)
    override val events: SharedFlow<GlassesEvent> = _events

    /**
     * Must be called once, from an Activity, before [connect]. Hands off to Hi Rokid for
     * user consent; there is no way around needing an Activity for this step.
     * TODO(hardware): confirm GlassPermission set actually needed for a CUSTOM_VIEW-only
     * HUD app -- MICROPHONE/CAMERA are only relevant once we use those features.
     */
    override suspend fun authorize(activity: Activity): Result<Unit> = suspendCancellableCoroutine { cont ->
        sessionManager.requestAuthorization(
            activity,
            listOf(GlassPermission.MICROPHONE, GlassPermission.CAMERA),
        ) { result ->
            val token = result.token
            if (result.isSuccess && token != null) {
                authToken = token
                cont.resume(Result.success(Unit))
            } else {
                _connectionState.value = GlassesConnectionState.UNAUTHORIZED
                cont.resume(Result.failure(IllegalStateException(result.message ?: "Authorization failed")))
            }
        }
    }

    override suspend fun connect(): Result<Unit> {
        if (!sessionManager.isRokidAppInstalled(context)) {
            _connectionState.value = GlassesConnectionState.UNAVAILABLE
            return Result.failure(IllegalStateException("Hi Rokid app is not installed"))
        }
        val token = authToken
            ?: return Result.failure(IllegalStateException("Call authorize(activity) before connect()"))

        val activeSession = try {
            closeOpenSession()
            sessionManager.create(defaultSessionConfig()).also {
                session = it
                it.addLifecycleCallback(lifecycleCallback)
                it.addGlassesEventListener(glassesEventListener)
            }
        } catch (e: IllegalStateException) {
            _connectionState.value = GlassesConnectionState.DISCONNECTED
            return Result.failure(e)
        }

        _connectionState.value = GlassesConnectionState.CONNECTING

        val result = withTimeoutOrNull(CONNECT_LIMIT_MS) {
            suspendCancellableCoroutine<Result<Unit>> { cont ->
                pendingConnect = { success, message ->
                    if (cont.isActive) {
                        if (success) {
                            _connectionState.value = GlassesConnectionState.CONNECTED
                            cont.resume(Result.success(Unit))
                        } else {
                            _connectionState.value = GlassesConnectionState.DISCONNECTED
                            cont.resume(Result.failure(IllegalStateException(message)))
                        }
                    }
                }
                activeSession.connect(token)
            }
        }
        if (result != null) return result

        // The SDK only logs a rejected view, so don't rely on it to end the wait.
        pendingConnect = null
        closeOpenSession()
        _connectionState.value = GlassesConnectionState.DISCONNECTED
        return Result.failure(IllegalStateException("No answer from the glasses after 35 seconds"))
    }

    private var pendingConnect: ((Boolean, String) -> Unit)? = null

    /** The SDK allows one session at a time, and create() throws while another is open. */
    private fun closeOpenSession() {
        sessionManager.getSession()?.close()
        session = null
    }

    /**
     * Glasses Shell feasibility spike (docs/SHELL_SPIKE_CHECKLIST.md question 1): sideload
     * and launch [apkPath] on the glasses via a `CUSTOM_APP` session, reusing the same
     * create()/connect() flow CUSTOM_VIEW uses -- see docs/ROKID_RESEARCH.md Part C for
     * why no separate install call is needed. Replaces any open session, since the SDK
     * allows only one.
     */
    suspend fun sideloadAndLaunch(
        packageName: String,
        activityName: String,
        apkPath: String,
    ): Result<Unit> {
        val token = authToken
            ?: return Result.failure(IllegalStateException("Call authorize(activity) before sideloadAndLaunch()"))

        val config = SessionConfig(
            SessionType.CUSTOM_APP,
            packageName,
            AiInterceptMode.ALLOW_WITH_PAUSE,
            5_000L,
            SessionTimeouts(),
            "",
            "",
            activityName,
            apkPath,
        )
        val spike = try {
            closeOpenSession()
            sessionManager.create(config)
        } catch (e: IllegalStateException) {
            return Result.failure(e)
        }

        return suspendCancellableCoroutine { cont ->
            spike.addLifecycleCallback(object : ISessionLifecycleCbk {
                override fun onSessionStarted() = Unit
                override fun onSessionPaused(reason: PausedReason) = Unit
                override fun onSessionResumed() = Unit
                override fun onSessionTerminating(reason: TerminatingReason, gracePeriodMs: Long) = Unit
                override fun onSessionClosed(reason: CloseReason) = Unit
                override fun onConnectResult(success: Boolean, errorCode: SessionErrorCode?) {
                    // The SDK may report again later; resuming twice would crash.
                    if (!cont.isActive) return
                    if (success) {
                        cont.resume(Result.success(Unit))
                    } else {
                        cont.resume(Result.failure(IllegalStateException(errorCode.toString())))
                    }
                }
            })
            spike.connect(token)
        }
    }

    private val lifecycleCallback = object : ISessionLifecycleCbk {
        override fun onSessionStarted() {
            _connectionState.value = GlassesConnectionState.CONNECTED
        }

        override fun onSessionPaused(reason: PausedReason) = Unit

        override fun onSessionResumed() {
            _connectionState.value = GlassesConnectionState.CONNECTED
        }

        override fun onSessionTerminating(reason: TerminatingReason, gracePeriodMs: Long) = Unit

        override fun onSessionClosed(reason: CloseReason) {
            _connectionState.value = GlassesConnectionState.DISCONNECTED
        }

        override fun onConnectResult(success: Boolean, errorCode: SessionErrorCode?) {
            pendingConnect?.invoke(success, errorCode.toString())
            pendingConnect = null
        }
    }

    private val glassesEventListener = object : IGlassesEventListener {
        // These are app-lifecycle/device events, not raw button/gesture presses -- CXR-L
        // has no documented API for the physical capture button or touch-bar gestures.
        // See docs/ROKID_RESEARCH.md section 8 and GlassesButton's kdoc.
        override fun onGlassesAppResumed() = Unit
        override fun onGlassesAppPaused() = Unit
        override fun onWearingStatusChanged(isWearing: Boolean) = Unit
        override fun onDeviceInfoChanged(info: GlassesInfo) = Unit
        override fun onScreenOff() = Unit
        override fun onScreenOn() = Unit
        override fun onLauncherResumed() = Unit
        override fun onAiWake() = Unit
        override fun onAiInterruptChanged(interrupted: Boolean) = Unit
    }

    override fun disconnect() {
        session?.close()
        session = null
        _connectionState.value = GlassesConnectionState.DISCONNECTED
    }

    override suspend fun showHud(card: HudCard): Result<Unit> = updateHud(card)

    override suspend fun updateHud(card: HudCard): Result<Unit> {
        val activeSession = session
            ?: return Result.failure(IllegalStateException("Not connected"))
        val json = card.toUpdateJson()
        val result = activeSession.customViewUpdate(json)
        return if (result.isSuccess) Result.success(Unit) else Result.failure(IllegalStateException(result.message))
    }

    override suspend fun closeHud(): Result<Unit> {
        // TODO(hardware): CxrSession has no explicit "close custom view" call distinct
        // from closing the whole session in this SDK version -- verify against real
        // Hi Rokid behavior; for now, an empty card is the best approximation.
        return updateHud(HudCard())
    }

    override fun startAudioStream(): Flow<ByteArray> = callbackFlow {
        val activeSession = session
        if (activeSession == null) {
            close(IllegalStateException("Not connected"))
            return@callbackFlow
        }
        val callback = object : IAudioCallback {
            override fun onAudioReceived(data: ByteArray) {
                trySend(data)
            }

            override fun onAudioError(code: Int, message: String?) {
                close(IllegalStateException("Audio stream error $code: $message"))
            }

            override fun onAudioStreamStateChanged(active: Boolean) = Unit
        }
        activeSession.addAudioCallback(callback)
        activeSession.startAudioStream()
        awaitClose {
            activeSession.removeAudioCallback(callback)
            activeSession.stopAudioStream()
        }
    }

    override fun stopAudioStream() {
        session?.stopAudioStream()
    }

    override suspend fun takePhoto(): Result<ByteArray> = suspendCancellableCoroutine { cont ->
        val activeSession = session
        if (activeSession == null) {
            cont.resume(Result.failure(IllegalStateException("Not connected")))
            return@suspendCancellableCoroutine
        }
        val callback = object : IImageCallback {
            override fun onImageReceived(data: ByteArray) {
                activeSession.removeImageCallback(this)
                cont.resume(Result.success(data))
            }

            override fun onImageError(code: SessionErrorCode, extra: Int, message: String?) {
                activeSession.removeImageCallback(this)
                cont.resume(Result.failure(IllegalStateException("$code: $message")))
            }
        }
        activeSession.addImageCallback(callback)
        val result = activeSession.takePhoto(1920, 1080, 80)
        if (!result.isSuccess) {
            activeSession.removeImageCallback(callback)
            cont.resume(Result.failure(IllegalStateException(result.message)))
        }
    }

    /**
     * TODO(hardware): `glassesPackageName` is required by [SessionConfig] even for a
     * CUSTOM_VIEW session, but the SDK internals don't reveal what it should be for an
     * app that has no on-glasses component. Using our own applicationId is a guess --
     * it may need to be an identifier issued by open.rokid.com when the app is
     * registered there. Correct once we can inspect real traffic or find docs.
     */
    private fun defaultSessionConfig(): SessionConfig = SessionConfig(
        SessionType.CUSTOM_VIEW,
        "com.sunlitlabs.rokidassistant",
        AiInterceptMode.ALLOW_WITH_PAUSE,
        5_000L,
        SessionTimeouts(),
        HudCard(title = "Rokid Assistant", lines = listOf("Connected")).toViewJson(),
        "",
        "",
        "",
    )
}

