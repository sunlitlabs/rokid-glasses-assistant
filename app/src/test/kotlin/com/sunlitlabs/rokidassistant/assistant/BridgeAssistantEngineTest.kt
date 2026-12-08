package com.sunlitlabs.rokidassistant.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class BridgeAssistantEngineTest {

    @Test
    fun `shows the answer or the reason it failed`() {
        assertEquals("Two events.", bridgeReply(200, """{"answer":"Two events."}"""))
        assertEquals("Bridge error: Wrong token.", bridgeReply(401, """{"error":"Wrong token."}"""))
        assertEquals("Bridge error: HTTP 502", bridgeReply(502, "<html>Bad gateway</html>"))
    }

    @Test
    fun `the bridge is used only with an https address and a token`() {
        val bridge = AssistantConfig.Bridge("https://bridge.example", "t")
        assertEquals(bridge, assistantConfig("key", "claude", " https://bridge.example ", "t"))
        assertEquals(AssistantConfig.Claude("key"), assistantConfig("key", "claude", "http://bridge.example", "t"))
        assertEquals(AssistantConfig.None, assistantConfig("", "claude", "https://bridge.example", ""))
    }
}
