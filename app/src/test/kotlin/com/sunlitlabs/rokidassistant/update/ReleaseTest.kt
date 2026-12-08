package com.sunlitlabs.rokidassistant.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseTest {
    @Test
    fun `compares versions numerically`() {
        assertTrue(isNewer("0.1.10", "0.1.9"))
        assertTrue(isNewer("0.2.1", "0.1.40"))
        assertFalse(isNewer("0.1.4", "0.1.4"))
        assertFalse(isNewer("0.1.3", "0.1.4"))
        assertFalse(isNewer("spike-test-2", "0.1.4"))
    }

    @Test
    fun `reads the apk from a release`() {
        val body = """{"tag_name":"v0.1.5","extra":1,"assets":[
            {"name":"notes.txt","browser_download_url":"https://x/notes.txt"},
            {"name":"app.apk","browser_download_url":"https://x/app.apk"}]}"""

        assertEquals(Release("0.1.5", "https://x/app.apk"), parseRelease(body))
        assertNull(parseRelease("""{"tag_name":"v0.1.5","assets":[]}"""))
    }
}
