package com.sunlitlabs.rokidassistant.assistant

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeAssistantEngineTest {

    @Test
    fun `streams an increasing number of words ending in the full response`() = runTest {
        val emissions = FakeAssistantEngine().ask("what's the weather").toList()

        assertTrue(emissions.isNotEmpty())
        for (i in 1 until emissions.size) {
            assertTrue(emissions[i].length >= emissions[i - 1].length)
        }
        assertEquals(emissions.last(), emissions.last().trim())
    }

    @Test
    fun `blank query gets a fallback response`() = runTest {
        val emissions = FakeAssistantEngine().ask("").toList()
        assertEquals("I didn't catch a question there.", emissions.last())
    }
}
