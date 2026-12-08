package com.sunlitlabs.rokidassistant.glasses

import android.app.Activity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Everything the rest of the app knows about talking to the glasses.
 *
 * No other package should import [RokidGlassesBridge] directly, and nothing outside
 * `glasses/` should assume BLE, CXR-L, or Hi Rokid exist at all. That keeps the app
 * fully runnable — HUD cards, assistant streaming, Home Assistant demo, everything —
 * against [MockGlassesBridge] with zero hardware, which matters a lot while the RV101
 * itself is still in transit. See glasses/README.md and docs/ROKID_RESEARCH.md.
 */
interface GlassesBridge {

    val connectionState: StateFlow<GlassesConnectionState>

    /** Physical button/gesture events, mic audio callbacks, etc. See [GlassesEvent]. */
    val events: Flow<GlassesEvent>

    /**
     * One-time user consent hand-off to Hi Rokid; must succeed before [connect]. No-op
     * success on [MockGlassesBridge], which has no real consent flow to simulate.
     */
    suspend fun authorize(activity: Activity): Result<Unit>

    suspend fun connect(): Result<Unit>

    fun disconnect()

    /** Opens (or replaces) the HUD overlay with [card]. Roughly CXR-L's openCustomView. */
    suspend fun showHud(card: HudCard): Result<Unit>

    /**
     * Updates the currently-open HUD overlay in place, without a full re-open. Roughly
     * CXR-L's updateCustomView — this is what makes incremental/streaming text possible.
     */
    suspend fun updateHud(card: HudCard): Result<Unit>

    suspend fun closeHud(): Result<Unit>

    /** Starts streaming mic audio from the glasses. Empty flow if unsupported. */
    fun startAudioStream(): Flow<ByteArray>

    fun stopAudioStream()

    /** Snapshot only — the RV101's CXR-L surface has no continuous video API. */
    suspend fun takePhoto(): Result<ByteArray>
}

enum class GlassesConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    /** Hi Rokid (or the glasses) is present but hasn't authorized this app yet. */
    UNAUTHORIZED,
    /** e.g. Hi Rokid isn't installed, or the glasses aren't paired to this phone at all. */
    UNAVAILABLE,
}

sealed interface GlassesEvent {
    data class ButtonPressed(val button: GlassesButton) : GlassesEvent
    data class ConnectionChanged(val state: GlassesConnectionState) : GlassesEvent
    data class Error(val message: String, val cause: Throwable? = null) : GlassesEvent
}

/**
 * RV101 has a capture button on the right temple and a touch-bar for tap/swipe.
 * No 3rd-party event API for these was found during research (docs/ROKID_RESEARCH.md,
 * section 8) — this enum is a best guess to be corrected once hardware arrives.
 */
enum class GlassesButton {
    CAPTURE,
    TOUCH_TAP,
    TOUCH_SWIPE_FORWARD,
    TOUCH_SWIPE_BACK,
}

/**
 * Content pushed to the HUD. CUSTOMVIEW takes a JSON payload with no published schema
 * (docs/ROKID_RESEARCH.md, section 7) — this is our own content model, independent of
 * whatever wire format RokidGlassesBridge eventually serializes it to.
 */
data class HudCard(
    val title: String? = null,
    val lines: List<String> = emptyList(),
    val footer: String? = null,
)
