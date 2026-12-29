package ir.freemovie.tv.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {
    @Test
    fun `isNewerVersion handles prefixes and segment lengths`() {
        assertTrue(AppUpdateChecker.isNewerVersion("0.1.0", "v0.2.0"))
        assertTrue(AppUpdateChecker.isNewerVersion("0.1.9", "0.2"))
        assertTrue(AppUpdateChecker.isNewerVersion("0.1.0", "V1.0.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("0.2.0", "v0.2.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.2.0", "v1.1.9"))
        assertFalse(AppUpdateChecker.isNewerVersion("0.1.0", ""))
    }

    @Test
    fun `shouldCheckNow enforces 7 day cadence`() {
        val now = 1_700_000_000_000L
        assertTrue(AppUpdateChecker.shouldCheckNow(lastCheckAtMs = 0L, nowMs = now))
        assertFalse(AppUpdateChecker.shouldCheckNow(lastCheckAtMs = now - 1_000L, nowMs = now))
        assertFalse(AppUpdateChecker.shouldCheckNow(lastCheckAtMs = now - (AppUpdateChecker.WEEK_MS - 1L), nowMs = now))
        assertTrue(AppUpdateChecker.shouldCheckNow(lastCheckAtMs = now - AppUpdateChecker.WEEK_MS, nowMs = now))
        assertTrue(AppUpdateChecker.shouldCheckNow(lastCheckAtMs = now - 1_000L, nowMs = now, force = true))
    }

    @Test
    fun `shouldShowPrompt respects 7 day snooze`() {
        val now = 1_700_000_000_000L
        assertTrue(AppUpdateChecker.shouldShowPrompt("0.1.0", "v0.2.0", dismissedAtMs = 0L, nowMs = now))
        assertFalse(AppUpdateChecker.shouldShowPrompt("0.2.0", "v0.2.0", dismissedAtMs = 0L, nowMs = now))
        assertFalse(AppUpdateChecker.shouldShowPrompt("0.1.0", "v0.2.0", dismissedAtMs = now - 60_000L, nowMs = now))
        assertFalse(AppUpdateChecker.shouldShowPrompt("0.1.0", "v0.2.0", dismissedAtMs = now - (AppUpdateChecker.WEEK_MS - 1L), nowMs = now))
        assertTrue(AppUpdateChecker.shouldShowPrompt("0.1.0", "v0.2.0", dismissedAtMs = now - AppUpdateChecker.WEEK_MS, nowMs = now))
    }

    @Test
    fun `parseReleaseJson prefers apk asset and ignores drafts and prereleases`() {
        val json = """
            {
              "tag_name": "v0.2.0",
              "html_url": "https://github.com/FreeMovieIR/freemovie-tv/releases/tag/v0.2.0",
              "body": "Bug fixes",
              "prerelease": false,
              "draft": false,
              "assets": [
                {"name": "notes.txt", "browser_download_url": "https://example.com/notes.txt"},
                {"name": "freemovie-tv-0.2.0.apk", "browser_download_url": "https://example.com/freemovie-tv.apk"}
              ]
            }
        """.trimIndent()
        val parsed = AppUpdateChecker.parseReleaseJson(json, currentVersion = "0.1.0")
        assertNotNull(parsed)
        assertEquals("v0.2.0", parsed?.tagName)
        assertEquals("https://example.com/freemovie-tv.apk", parsed?.downloadUrl)

        val draftJson = json.replace("\"draft\": false", "\"draft\": true")
        assertNull(AppUpdateChecker.parseReleaseJson(draftJson, currentVersion = "0.1.0"))

        val preJson = json.replace("\"prerelease\": false", "\"prerelease\": true")
        assertNull(AppUpdateChecker.parseReleaseJson(preJson, currentVersion = "0.1.0"))

        assertNull(AppUpdateChecker.parseReleaseJson(json, currentVersion = "0.2.0"))
    }
}
