package com.sunlitlabs.rokidassistant.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateControllerTest {

    @Test
    fun `checks on a fresh start and then every ten minutes`() {
        val now = 1_000_000_000L
        assertTrue(checkIsDue(true, lastAttempt = 0, now = now))
        assertFalse(checkIsDue(true, lastAttempt = now - 60_000, now = now))
        assertTrue(checkIsDue(true, lastAttempt = now - CHECK_EVERY_MS, now = now))
    }

    @Test
    fun `never checks by itself when automatic checks are off`() {
        assertFalse(checkIsDue(false, lastAttempt = 0, now = 5))
    }
}
