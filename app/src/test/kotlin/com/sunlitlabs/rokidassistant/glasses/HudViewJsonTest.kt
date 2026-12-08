package com.sunlitlabs.rokidassistant.glasses

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class HudViewJsonTest {
    private val card = HudCard(title = "Hi", lines = listOf("one", "two"))

    @Test
    fun `updates change the views the layout declared`() {
        val layout = Json.parseToJsonElement(card.toViewJson()).jsonObject
        val declared = layout.getValue("children").jsonArray.map {
            it.jsonObject.getValue("props").jsonObject.getValue("id").jsonPrimitive.content
        }
        val updates = Json.parseToJsonElement(card.toUpdateJson()).jsonArray.map { it.jsonObject }

        assertEquals(declared, updates.map { it.getValue("id").jsonPrimitive.content })
        assertEquals(
            "one\ntwo",
            updates[1].getValue("props").jsonObject.getValue("text").jsonPrimitive.content,
        )
    }
}
