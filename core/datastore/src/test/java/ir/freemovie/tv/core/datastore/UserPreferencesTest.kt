package ir.freemovie.tv.core.datastore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserPreferencesTest {
    @Test
    fun defaultsMatchSpec() {
        val prefs = UserPreferences()
        assertEquals("fa", prefs.language)
        assertEquals("1080p", prefs.preferredQuality)
        assertTrue(prefs.autoPlayNext)
        assertTrue(prefs.subtitleEnabled)
        assertEquals("fa", prefs.subtitleLanguage)
        assertEquals("", prefs.tviMcpToken)
        assertFalse(prefs.tviMcpConnected)
        assertEquals(0L, prefs.tviMcpLastSyncAtMs)
    }
}
