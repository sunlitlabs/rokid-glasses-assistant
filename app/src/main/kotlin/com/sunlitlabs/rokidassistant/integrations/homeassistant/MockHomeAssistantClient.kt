package com.sunlitlabs.rokidassistant.integrations.homeassistant

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MockHomeAssistantClient : HomeAssistantClient {

    private val _livingRoomStatus = MutableStateFlow(
        RoomStatus(roomName = "Living Room", temperatureF = 72, lightsOn = true)
    )
    override val livingRoomStatus: StateFlow<RoomStatus> = _livingRoomStatus.asStateFlow()

    override suspend fun toggleLights() {
        _livingRoomStatus.value = _livingRoomStatus.value.let { it.copy(lightsOn = !it.lightsOn) }
    }
}
