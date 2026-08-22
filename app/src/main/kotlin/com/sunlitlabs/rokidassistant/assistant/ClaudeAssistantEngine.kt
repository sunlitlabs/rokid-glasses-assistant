package com.sunlitlabs.rokidassistant.assistant

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.models.messages.MessageCreateParams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/**
 * Real assistant backend: the Anthropic API, called directly from the phone.
 *
 * The API key is baked into the app at build time from a GitHub Actions secret (never
 * committed -- see `docs/AI_HANDOFF.md`), not fetched from a server the phone talks to.
 * That's a deliberate choice for a single-user, non-distributed app: the usual reason
 * to keep a key off-device is to protect it from every stranger who installs your app,
 * which doesn't apply when you're the only installer. The actual risk this key faces is
 * phone loss/theft, which is why the key this app uses should carry a spend cap set in
 * the Anthropic Console -- that's the real mitigation, not a proxy server.
 *
 * Model defaults to Haiku 4.5: HUD replies are a sentence or two, and this project has
 * been deliberately cost-conscious throughout. Bump [MODEL] to a Sonnet/Opus tier
 * if quality matters more than per-query cost for your use case.
 */
class ClaudeAssistantEngine(private val apiKey: String) : AssistantEngine {

    private val client: AnthropicClient by lazy {
        AnthropicOkHttpClient.builder().apiKey(apiKey).build()
    }

    override fun ask(query: String): Flow<String> = flow {
        val params = MessageCreateParams.builder()
            .model(MODEL)
            .maxTokens(MAX_TOKENS)
            .system(SYSTEM_PROMPT)
            .addUserMessage(query)
            .build()

        client.messages().createStreaming(params).use { streamResponse ->
            val events = streamResponse.stream().iterator()
            val text = StringBuilder()
            while (events.hasNext()) {
                val delta = events.next().contentBlockDelta().orElse(null)
                    ?.delta()?.text()?.orElse(null)
                    ?: continue
                text.append(delta.text())
                emit(text.toString())
            }
        }
    }
        .flowOn(Dispatchers.IO)
        .catch { e -> emit("Couldn't reach the assistant: ${e.message ?: e::class.simpleName}") }

    companion object {
        private const val MODEL = "claude-haiku-4-5"
        private const val MAX_TOKENS = 400L
        private const val SYSTEM_PROMPT =
            "You are a voice/HUD assistant displayed on a small glasses HUD. Reply in " +
                "1-3 short sentences, plain text, no markdown, no headers or bullet lists " +
                "-- your entire reply needs to be glanceable on a tiny display."

        /** Returns null (caller should fall back to [FakeAssistantEngine]) if [apiKey] is blank. */
        fun createOrNull(apiKey: String): ClaudeAssistantEngine? =
            if (apiKey.isBlank()) null else ClaudeAssistantEngine(apiKey)
    }
}
