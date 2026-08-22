package com.sunlitlabs.rokidassistant

import android.app.Application
import com.sunlitlabs.rokidassistant.assistant.AssistantEngine
import com.sunlitlabs.rokidassistant.assistant.ClaudeAssistantEngine
import com.sunlitlabs.rokidassistant.assistant.FakeAssistantEngine
import com.sunlitlabs.rokidassistant.glasses.GlassesBridge
import com.sunlitlabs.rokidassistant.glasses.GlassesBridgeProvider
import com.sunlitlabs.rokidassistant.integrations.homeassistant.HomeAssistantClient
import com.sunlitlabs.rokidassistant.integrations.homeassistant.MockHomeAssistantClient

/**
 * Deliberately not using a DI framework (Hilt/Koin) -- three lazily-created singletons
 * don't need one. Revisit if/when this grows past a handful of dependencies.
 */
class RokidAssistantApp : Application() {

    val glassesBridge: GlassesBridge by lazy { GlassesBridgeProvider.get(this) }
    val assistantEngine: AssistantEngine by lazy {
        ClaudeAssistantEngine.createOrNull(BuildConfig.ANTHROPIC_API_KEY) ?: FakeAssistantEngine()
    }
    val homeAssistantClient: HomeAssistantClient by lazy { MockHomeAssistantClient() }
}
