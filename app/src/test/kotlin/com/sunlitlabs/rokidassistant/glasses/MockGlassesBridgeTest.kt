package com.sunlitlabs.rokidassistant.glasses

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MockGlassesBridgeTest {

    @Test
    fun `starts disconnected with no hud content`() = runTest {
        val bridge = MockGlassesBridge()
        assertEquals(GlassesConnectionState.DISCONNECTED, bridge.connectionState.value)
        assertNull(bridge.hudState.value)
    }

    @Test
    fun `connect transitions to connected`() = runTest {
        val bridge = MockGlassesBridge()
        val result = bridge.connect()
        assertTrue(result.isSuccess)
        assertEquals(GlassesConnectionState.CONNECTED, bridge.connectionState.value)
    }

    @Test
    fun `showHud fails before connecting`() = runTest {
        val bridge = MockGlassesBridge()
        val result = bridge.showHud(HudCard(title = "Hi"))
        assertTrue(result.isFailure)
    }

    @Test
    fun `showHud then updateHud replaces content without closing first`() = runTest {
        val bridge = MockGlassesBridge()
        bridge.connect()

        bridge.showHud(HudCard(title = "Hello", lines = listOf("first")))
        assertEquals("Hello", bridge.hudState.value?.title)

        bridge.updateHud(HudCard(title = "Hello", lines = listOf("second")))
        assertEquals(listOf("second"), bridge.hudState.value?.lines)
    }

    @Test
    fun `closeHud clears content`() = runTest {
        val bridge = MockGlassesBridge()
        bridge.connect()
        bridge.showHud(HudCard(title = "Hello"))

        bridge.closeHud()

        assertNull(bridge.hudState.value)
    }

    @Test
    fun `disconnect resets state and hud`() = runTest {
        val bridge = MockGlassesBridge()
        bridge.connect()
        bridge.showHud(HudCard(title = "Hello"))

        bridge.disconnect()

        assertEquals(GlassesConnectionState.DISCONNECTED, bridge.connectionState.value)
        assertNull(bridge.hudState.value)
    }
}
