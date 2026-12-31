package ir.freemovie.tv.core.network.stremio

import ir.freemovie.tv.core.model.StremioAddon
import ir.freemovie.tv.core.model.StremioLibraryItem
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class StremioClientsTest {
    private lateinit var server: MockWebServer
    private lateinit var client: OkHttpClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = OkHttpClient()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun normalizeManifestUrl_handlesStremioAndPlainSchemes() {
        assertEquals(
            "https://example.com/manifest.json",
            StremioAddonClient.normalizeManifestUrl("stremio://example.com/manifest.json"),
        )
        assertEquals(
            "https://example.com/addon/manifest.json",
            StremioAddonClient.normalizeManifestUrl("https://example.com/addon"),
        )
        assertEquals(
            "http://192.168.1.5:8765/stremio/manifest.json",
            StremioAddonClient.normalizeManifestUrl("http://192.168.1.5:8765/stremio/manifest.json"),
        )
        assertNull(StremioAddonClient.normalizeManifestUrl("ftp://bad.example/manifest.json"))
        assertNull(StremioAddonClient.normalizeManifestUrl(""))
    }

    @Test
    fun fetchManifestAndStreamsAndSubtitles_parseSuccessfully() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "id": "org.example.demo",
                  "name": "Demo Addon",
                  "version": "1.2.3",
                  "description": "Test addon",
                  "resources": ["catalog", {"name": "stream", "types": ["movie"]}, "subtitles"],
                  "types": ["movie", "series"]
                }
                """.trimIndent(),
            ),
        )
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "streams": [
                    {"name": "1080p", "title": "Direct MP4", "url": "https://cdn.example/movie.mp4"},
                    {"name": "Torrent", "infoHash": "abcdef123456"}
                  ]
                }
                """.trimIndent(),
            ),
        )
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "subtitles": [
                    {"id": "1", "lang": "fas", "url": "https://subs.example/fa.srt"},
                    {"id": "2", "lang": "eng", "url": "javascript:alert(1)"}
                  ]
                }
                """.trimIndent(),
            ),
        )

        val addonClient = StremioAddonClient(client)
        val manifestUrl = server.url("/manifest.json").toString()
        val addonRes = addonClient.fetchManifest(manifestUrl)
        assertTrue(addonRes is StremioResult.Success)
        val addon = (addonRes as StremioResult.Success).data
        assertEquals("org.example.demo", addon.id)
        assertEquals(listOf("catalog", "stream", "subtitles"), addon.resources)

        val streamsRes = addonClient.fetchStreams(addon, "movie", "tt0133093")
        assertTrue(streamsRes is StremioResult.Success)
        val streams = (streamsRes as StremioResult.Success).data
        assertEquals(2, streams.size)
        assertTrue(streams[0].isDirectPlayable)
        assertFalse(streams[1].isDirectPlayable)

        val subsRes = addonClient.fetchSubtitles(addon, "movie", "tt0133093")
        assertTrue(subsRes is StremioResult.Success)
        val subs = (subsRes as StremioResult.Success).data
        assertEquals(1, subs.size)
        assertEquals("fas", subs[0].lang)
    }

    @Test
    fun apiClient_loginAndLibraryRoundTrip() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "result": {
                    "authKey": "key_abc123",
                    "user": {"email": "user@example.com"}
                  }
                }
                """.trimIndent(),
            ),
        )
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "result": [
                    {"_id": "tt0133093", "name": "The Matrix", "type": "movie", "removed": false},
                    {"_id": "tt9999999", "name": "Removed", "type": "movie", "removed": true}
                  ]
                }
                """.trimIndent(),
            ),
        )
        server.enqueue(MockResponse().setBody("""{"result": {"success": true}}"""))

        val apiClient = StremioApiClient(client, baseUrl = server.url("/api").toString())
        val loginRes = apiClient.login("user@example.com", "secret")
        assertTrue(loginRes is StremioResult.Success)
        val session = (loginRes as StremioResult.Success).data
        assertEquals("key_abc123", session.authKey)

        val libRes = apiClient.getLibrary(session.authKey)
        assertTrue(libRes is StremioResult.Success)
        val items = (libRes as StremioResult.Success).data
        assertEquals(1, items.size)
        assertEquals("tt0133093", items[0].id)

        val putRes = apiClient.putLibraryItem(
            session.authKey,
            StremioLibraryItem(id = "tt1375666", name = "Inception", type = "movie"),
        )
        assertTrue(putRes is StremioResult.Success)
    }

    @Test
    fun deepLink_buildsExpectedUris() {
        assertEquals("stremio:///detail/movie/tt0133093", StremioDeepLink.detailUri("movie", "tt0133093"))
        assertEquals("stremio:///detail/series/tt0903747", StremioDeepLink.detailUri("tv", "tt0903747"))
        assertEquals("https://web.stremio.com/#/detail/movie/tt0133093", StremioDeepLink.webDetailUrl("movie", "tt0133093"))
        assertEquals("stremio://192.168.1.5:8765/stremio/manifest.json", StremioDeepLink.addonInstallUri("http://192.168.1.5:8765/stremio/manifest.json"))
        assertEquals("stremio:///search?search=The%20Matrix", StremioDeepLink.searchUri("The Matrix"))
    }
}
