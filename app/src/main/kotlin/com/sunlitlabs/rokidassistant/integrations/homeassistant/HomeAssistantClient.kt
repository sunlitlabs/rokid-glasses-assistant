package com.sunlitlabs.rokidassistant.integrations.homeassistant

import kotlinx.coroutines.flow.StateFlow

data class RoomStatus(
    val roomName: String,
    val temperatureF: Int,
    val lightsOn: Boolean,
)

/**
 * A real Home Assistant integration (REST/WebSocket API, long-lived auth token) is a
 * future task -- see docs/AI_HANDOFF.md. [MockHomeAssistantClient] is enough to build
 * and demo the HUD status-card UX today.
 */
interface HomeAssistantClient {
    val livingRoomStatus: StateFlow<RoomStatus>
    suspend fun toggleLights()
}
