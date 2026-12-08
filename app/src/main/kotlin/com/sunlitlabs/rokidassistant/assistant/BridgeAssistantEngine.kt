package com.sunlitlabs.rokidassistant.assistant

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

/**
 * Asks the bridge (see `bridge/README.md`), which runs Claude Code with the user's
 * connectors. The answer arrives all at once.
 */
class BridgeAssistantEngine(
    private val url: String,
    private val token: String,
) : AssistantEngine {

    override fun ask(query: String): Flow<String> = flow { emit(post(query)) }
        .flowOn(Dispatchers.IO)
        .catch { e -> emit("Couldn't reach the bridge: ${e.message ?: e::class.simpleName}") }

    private fun post(query: String): String {
        val connection = URL(url.trimEnd('/') + "/ask").openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 10_000
            connection.readTimeout = 100_000
            connection.instanceFollowRedirects = false
            connection.doOutput = true
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Content-Type", "application/json")
            val body = JsonObject(mapOf("text" to JsonPrimitive(query))).toString()
            connection.outputStream.use { it.write(body.toByteArray()) }

            val status = connection.responseCode
            val stream = if (status < 400) connection.inputStream else connection.errorStream
            bridgeReply(status, stream?.bufferedReader()?.use { it.readText() }.orEmpty())
        } finally {
            connection.disconnect()
        }
    }
}

/** The text to show for a bridge response: the answer, or what went wrong. */
fun bridgeReply(status: Int, body: String): String {
    val json = runCatching { Json.parseToJsonElement(body).jsonObject }.getOrNull()
    fun field(name: String) = runCatching { json?.get(name)?.jsonPrimitive?.content }.getOrNull()
    return field("answer").takeIf { status == 200 }
        ?: "Bridge error: ${field("error") ?: "HTTP $status"}"
}
