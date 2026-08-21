package com.sunlitlabs.rokidassistant.assistant

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * A real LLM backend is a future task (see docs/AI_HANDOFF.md) -- this exists so the
 * HUD streaming UX can be built and demoed today. [FakeAssistantEngine] is the only
 * implementation for now; when a real backend lands, it should implement this same
 * interface so nothing above it (the UI, the HUD-streaming logic) has to change.
 */
interface AssistantEngine {
    fun ask(query: String): Flow<String>
}

/**
 * Streams a canned response word-by-word, standing in for a real LLM's token stream.
 */
class FakeAssistantEngine : AssistantEngine {

    override fun ask(query: String): Flow<String> = flow {
        val response = canned(query)
        val words = response.split(" ")
        val builder = StringBuilder()
        for ((index, word) in words.withIndex()) {
            if (index > 0) builder.append(' ')
            builder.append(word)
            emit(builder.toString())
            delay(120)
        }
    }

    private fun canned(query: String): String = when {
        query.isBlank() -> "I didn't catch a question there."
        query.contains("weather", ignoreCase = true) ->
            "It's 72 degrees and clear in the living room area right now, with light winds expected later today."
        query.contains("light", ignoreCase = true) ->
            "The living room lights are currently on. Say the word if you'd like me to turn them off."
        else ->
            "That's a placeholder answer for \"$query\" -- a real assistant backend isn't wired up yet, " +
                "but this is exactly where its streamed response would appear."
    }
}
