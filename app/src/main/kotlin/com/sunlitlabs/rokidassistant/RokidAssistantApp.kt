package com.sunlitlabs.rokidassistant

import android.app.Application
import com.sunlitlabs.rokidassistant.assistant.AssistantEngine
import com.sunlitlabs.rokidassistant.assistant.ApiKeyStore
import com.sunlitlabs.rokidassistant.assistant.ConfigurableAssistantEngine
import com.sunlitlabs.rokidassistant.glasses.GlassesBridge
import com.sunlitlabs.rokidassistant.glasses.GlassesBridgeProvider
import com.sunlitlabs.rokidassistant.glasses.GlassesLab
import com.sunlitlabs.rokidassistant.glasses.RokidGlassesBridge
import com.sunlitlabs.rokidassistant.integrations.homeassistant.HomeAssistantClient
import com.sunlitlabs.rokidassistant.integrations.homeassistant.MockHomeAssistantClient

/**
 * Deliberately not using a DI framework (Hilt/Koin) -- three lazily-created singletons
 * don't need one. Revisit if/when this grows past a handful of dependencies.
 */
class RokidAssistantApp : Application() {

    val glassesBridge: GlassesBridge by lazy { GlassesBridgeProvider.get(this) }
    val apiKeyStore: ApiKeyStore by lazy { ApiKeyStore(this) }
    val glassesLab: GlassesLab by lazy { GlassesLab(this) { (glassesBridge as? RokidGlassesBridge)?.authToken } }
    val assistantEngine: AssistantEngine by lazy { ConfigurableAssistantEngine { apiKeyStore.apiKey } }
    val homeAssistantClient: HomeAssistantClient by lazy { MockHomeAssistantClient() }
}
