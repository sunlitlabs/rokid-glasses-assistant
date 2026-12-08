package com.sunlitlabs.rokidassistant.glasses

import android.app.Activity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Simulated glasses for development without hardware. Mirrors [RokidGlassesBridge]'s
 * behavior closely enough (connect delay, HUD state, events) that swapping the two is
 * a one-line change. The Compose HUD simulator in ui/hud reads [hudState] directly to
 * render whatever this bridge currently believes is on the "display".
 */
class MockGlassesBridge : GlassesBridge {

    private val _connectionState = MutableStateFlow(GlassesConnectionState.DISCONNECTED)
    override val connectionState: StateFlow<GlassesConnectionState> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<GlassesEvent>(extraBufferCapacity = 16)
    override val events: SharedFlow<GlassesEvent> = _events

    private val _hudState = MutableStateFlow<HudCard?>(null)
    /** The card currently "on screen", for the HUD simulator UI to render. */
    val hudState: StateFlow<HudCard?> = _hudState.asStateFlow()

    override suspend fun authorize(activity: Activity): Result<Unit> = Result.success(Unit)

    override suspend fun connect(): Result<Unit> {
        _connectionState.value = GlassesConnectionState.CONNECTING
        delay(400) // simulate BLE handshake + Hi Rokid authorization round-trip
        _connectionState.value = GlassesConnectionState.CONNECTED
        _events.emit(GlassesEvent.ConnectionChanged(GlassesConnectionState.CONNECTED))
        return Result.success(Unit)
    }

    override fun disconnect() {
        _connectionState.value = GlassesConnectionState.DISCONNECTED
        _hudState.value = null
    }

    override suspend fun showHud(card: HudCard): Result<Unit> {
        if (_connectionState.value != GlassesConnectionState.CONNECTED) {
            return Result.failure(IllegalStateException("Glasses not connected"))
        }
        _hudState.value = card
        return Result.success(Unit)
    }

    override suspend fun updateHud(card: HudCard): Result<Unit> {
        if (_hudState.value == null) return showHud(card)
        _hudState.value = card
        return Result.success(Unit)
    }

    override suspend fun closeHud(): Result<Unit> {
        _hudState.value = null
        return Result.success(Unit)
    }

    /** No mic hardware to simulate meaningfully; real audio bytes aren't the point of the mock. */
    override fun startAudioStream() = emptyFlow<ByteArray>()

    override fun stopAudioStream() = Unit

    override suspend fun takePhoto(): Result<ByteArray> =
        Result.failure(UnsupportedOperationException("MockGlassesBridge has no camera"))

    /** Lets the HUD simulator's on-screen buttons stand in for physical glasses controls. */
    suspend fun simulateButtonPress(button: GlassesButton) {
        _events.emit(GlassesEvent.ButtonPressed(button))
    }
}
