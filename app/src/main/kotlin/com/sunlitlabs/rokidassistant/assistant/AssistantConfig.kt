package com.sunlitlabs.rokidassistant.assistant

import com.sunlitlabs.rokidassistant.BuildConfig

/**
 * Which [AssistantEngine] backend to use, chosen at build time via the `ASSISTANT_PROVIDER`
 * env var (see `app/build.gradle.kts`). Adding a second real provider means adding one
 * variant here, one branch in [createAssistantEngine], and one class implementing
 * [AssistantEngine] -- no registry or plugin loading needed.
 */
sealed interface AssistantConfig {
    data class Claude(val apiKey: String, val model: String = ClaudeAssistantEngine.DEFAULT_MODEL) : AssistantConfig
    data object None : AssistantConfig
}

fun assistantConfigFromBuildConfig(): AssistantConfig = when (BuildConfig.ASSISTANT_PROVIDER) {
    "claude" -> BuildConfig.ANTHROPIC_API_KEY.takeIf { it.isNotBlank() }?.let { AssistantConfig.Claude(apiKey = it) }
        ?: AssistantConfig.None
    else -> AssistantConfig.None
}

/** Falls back to [FakeAssistantEngine] for [AssistantConfig.None] (e.g. no API key baked in). */
fun createAssistantEngine(config: AssistantConfig): AssistantEngine = when (config) {
    is AssistantConfig.Claude -> ClaudeAssistantEngine(config.apiKey, config.model)
    AssistantConfig.None -> FakeAssistantEngine()
}
