package com.sunlitlabs.rokidassistant.glasses

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Rokid "custom view" JSON: a tree of Android-like views with string props to open, and a
 * list of per-id changes to update. The format comes from community CXR-M examples (see
 * docs/ROKID_RESEARCH.md); it has not been confirmed for CXR-L.
 */
private const val TITLE = "title"
private const val BODY = "body"
private const val FOOTER = "footer"
private const val GREEN = "#FF00FF00"

private fun HudCard.texts() = listOf(
    TITLE to title.orEmpty(),
    BODY to lines.joinToString("\n"),
    FOOTER to footer.orEmpty(),
)

internal fun HudCard.toViewJson(): String = buildJsonObject {
    put("type", "LinearLayout")
    putJsonObject("props") {
        put("layout_width", "match_parent")
        put("layout_height", "match_parent")
        put("orientation", "vertical")
        put("gravity", "center")
        put("backgroundColor", "#FF000000")
    }
    putJsonArray("children") {
        texts().forEach { (id, text) -> add(textView(id, text)) }
    }
}.toString()

internal fun HudCard.toUpdateJson(): String = buildJsonArray {
    texts().forEach { (id, text) ->
        addJsonObject {
            put("action", "update")
            put("id", id)
            putJsonObject("props") { put("text", text) }
        }
    }
}.toString()

private fun textView(id: String, text: String): JsonObject = buildJsonObject {
    put("type", "TextView")
    putJsonObject("props") { textProps(id, text) }
}

private fun JsonObjectBuilder.textProps(id: String, text: String) {
    put("id", id)
    put("layout_width", "wrap_content")
    put("layout_height", "wrap_content")
    put("text", text)
    put("textSize", if (id == TITLE) "20sp" else "16sp")
    put("textColor", GREEN)
}
