package com.sunlitlabs.rokidassistant.assistant

import com.sunlitlabs.rokidassistant.BuildConfig
import kotlinx.coroutines.flow.Flow

/**
 * Which [AssistantEngine] backend to use. The provider is chosen at build time via the
 * `ASSISTANT_PROVIDER` env var (see `app/build.gradle.kts`); the API key is entered in
 * the app and kept on the phone. Adding a second real provider means adding one variant
 * here, one branch in [createAssistantEngine], and one class implementing
 * [AssistantEngine] -- no registry or plugin loading needed.
 */
sealed interface AssistantConfig {
    data class Bridge(val url: String, val token: String) : AssistantConfig
    data class Claude(val apiKey: String, val model: String = ClaudeAssistantEngine.DEFAULT_MODEL) : AssistantConfig
    data object None : AssistantConfig
}

fun assistantConfig(
    apiKey: String,
    provider: String = BuildConfig.ASSISTANT_PROVIDER,
    bridgeUrl: String = "",
    bridgeToken: String = "",
): AssistantConfig = when {
    // A configured bridge wins over an API key. HTTPS only: the token travels with it.
    bridgeUrl.trim().startsWith("https://") && bridgeToken.isNotBlank() ->
        AssistantConfig.Bridge(bridgeUrl.trim(), bridgeToken.trim())
    provider == "claude" && apiKey.isNotBlank() -> AssistantConfig.Claude(apiKey.trim())
    else -> AssistantConfig.None
}

/** Falls back to [FakeAssistantEngine] for [AssistantConfig.None] (e.g. no API key saved). */
fun createAssistantEngine(config: AssistantConfig): AssistantEngine = when (config) {
    is AssistantConfig.Bridge -> BridgeAssistantEngine(config.url, config.token)
    is AssistantConfig.Claude -> ClaudeAssistantEngine(config.apiKey, config.model)
    AssistantConfig.None -> FakeAssistantEngine()
}

/** Follows the saved settings, so adding or removing one applies without restarting the app. */
class ConfigurableAssistantEngine(private val config: () -> AssistantConfig) : AssistantEngine {
    private var cached: Pair<AssistantConfig, AssistantEngine>? = null

    override fun ask(query: String): Flow<String> {
        val config = config()
        val engine = cached?.takeIf { it.first == config }?.second
            ?: createAssistantEngine(config).also { cached = config to it }
        return engine.ask(query)
    }
}
