package com.sunlitlabs.glint

import android.app.Application
import com.sunlitlabs.glint.assistant.ApiKeyStore
import com.sunlitlabs.glint.assistant.AssistantEngine
import com.sunlitlabs.glint.assistant.ConfigurableAssistantEngine
import com.sunlitlabs.glint.assistant.assistantConfig
import com.sunlitlabs.glint.glasses.GlassesBridge
import com.sunlitlabs.glint.glasses.GlassesBridgeProvider
import com.sunlitlabs.glint.glasses.GlassesLink
import com.sunlitlabs.glint.glasses.RokidGlassesBridge
import com.sunlitlabs.glint.update.UpdateController

/**
 * Deliberately not using a DI framework (Hilt/Koin) -- a few lazily-created singletons
 * don't need one. Revisit if/when this grows past a handful of dependencies.
 */
class GlintApp : Application() {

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
    val glassesLink: GlassesLink by lazy {
        GlassesLink(this, glassesBridge) { (glassesBridge as? RokidGlassesBridge)?.authToken }
    }
}
