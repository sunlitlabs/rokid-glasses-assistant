package com.sunlitlabs.rokidassistant

import android.app.Application
import com.sunlitlabs.rokidassistant.assistant.ApiKeyStore
import com.sunlitlabs.rokidassistant.assistant.AssistantEngine
import com.sunlitlabs.rokidassistant.assistant.ConfigurableAssistantEngine
import com.sunlitlabs.rokidassistant.assistant.assistantConfig
import com.sunlitlabs.rokidassistant.glasses.GlassesBridge
import com.sunlitlabs.rokidassistant.glasses.GlassesBridgeProvider
import com.sunlitlabs.rokidassistant.glasses.GlassesLab
import com.sunlitlabs.rokidassistant.glasses.RokidGlassesBridge
import com.sunlitlabs.rokidassistant.update.UpdateController

/**
 * Deliberately not using a DI framework (Hilt/Koin) -- a few lazily-created singletons
 * don't need one. Revisit if/when this grows past a handful of dependencies.
 */
class RokidAssistantApp : Application() {

    val glassesBridge: GlassesBridge by lazy { GlassesBridgeProvider.get(this) }
    val updates: UpdateController by lazy { UpdateController(this) }
    val apiKeyStore: ApiKeyStore by lazy { ApiKeyStore(this) }
    val assistantEngine: AssistantEngine by lazy {
        ConfigurableAssistantEngine {
            assistantConfig(
                apiKeyStore.apiKey,
                bridgeUrl = apiKeyStore.bridgeUrl,
                bridgeToken = apiKeyStore.bridgeToken,
            )
        }
    }
    val glassesLab: GlassesLab by lazy {
        GlassesLab(this, glassesBridge) { (glassesBridge as? RokidGlassesBridge)?.authToken }
    }
}
