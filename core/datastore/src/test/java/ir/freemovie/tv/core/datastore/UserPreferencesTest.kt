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

    @Test
    fun preferredQualityIncludes480pAndNormalizes() {
        assertEquals(listOf("1080p", "720p", "480p", "auto"), PreferredQuality.OPTIONS)
        assertEquals("480p", PreferredQuality.normalize("480p"))
        assertEquals("480p", PreferredQuality.normalize(" 480P "))
        assertEquals("720p", PreferredQuality.normalize("720p"))
        assertEquals("auto", PreferredQuality.normalize("AUTO"))
        assertEquals("1080p", PreferredQuality.normalize(null))
        assertEquals("1080p", PreferredQuality.normalize("unknown"))
    }
}
