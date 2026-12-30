package ir.freemovie.tv.remote

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteSyncAndClientTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun `mergeProgress applies last write wins and tie breaks on position`() {
        val local = listOf(
            RemoteSyncProgressDto(titleId = "movie:1", positionSeconds = 120, durationSeconds = 600, updatedAt = 1000L),
            RemoteSyncProgressDto(titleId = "movie:2", positionSeconds = 50, durationSeconds = 500, updatedAt = 2000L),
            RemoteSyncProgressDto(titleId = "tv:3", seasonNumber = 1, episodeNumber = 2, positionSeconds = 300, durationSeconds = 1200, updatedAt = 1500L),
        )
        val remote = listOf(
            RemoteSyncProgressDto(titleId = "movie:1", positionSeconds = 400, durationSeconds = 600, updatedAt = 3000L), // newer -> wins
            RemoteSyncProgressDto(titleId = "movie:2", positionSeconds = 10, durationSeconds = 500, updatedAt = 1000L),  // older -> ignored
            RemoteSyncProgressDto(titleId = "tv:3", seasonNumber = 1, episodeNumber = 2, positionSeconds = 350, durationSeconds = 1200, updatedAt = 1500L), // tie -> higher pos wins
            RemoteSyncProgressDto(titleId = "movie:4", positionSeconds = 60, durationSeconds = 600, updatedAt = 500L),
            RemoteSyncProgressDto(titleId = "", positionSeconds = 10, durationSeconds = 100, updatedAt = 9999L), // blank -> ignored
        )

        val merged = RemoteSyncMerger.mergeProgress(local, remote)
        assertEquals(4, merged.size)
        assertEquals("movie:1", merged[0].titleId)
        assertEquals(400L, merged[0].positionSeconds)
        assertEquals("movie:2", merged[1].titleId)
        assertEquals(50L, merged[1].positionSeconds)
        assertEquals("tv:3", merged[2].titleId)
        assertEquals(350L, merged[2].positionSeconds)
        assertEquals("movie:4", merged[3].titleId)
    }

    @Test
    fun `mergeMyList deduplicates using latest addedAt`() {
        val local = listOf(
            RemoteSyncMyListDto(titleId = "movie:10", addedAt = 100L),
            RemoteSyncMyListDto(titleId = "tv:20", addedAt = 300L),
        )
        val remote = listOf(
            RemoteSyncMyListDto(titleId = "movie:10", addedAt = 500L),
            RemoteSyncMyListDto(titleId = "movie:30", addedAt = 200L),
            RemoteSyncMyListDto(titleId = " ", addedAt = 999L),
        )

        val merged = RemoteSyncMerger.mergeMyList(local, remote)
        assertEquals(3, merged.size)
        assertEquals("movie:10", merged[0].titleId)
        assertEquals(500L, merged[0].addedAt)
        assertEquals("tv:20", merged[1].titleId)
        assertEquals("movie:30", merged[2].titleId)
    }

    @Test
    fun `mergeTitles keeps latest metadata and skips invalid ids`() {
        val local = listOf(
            RemoteSyncTitleDto(tmdbId = 1, title = "قدیمی", updatedAt = 10L),
        )
        val remote = listOf(
            RemoteSyncTitleDto(tmdbId = 1, title = "جدید", updatedAt = 50L),
            RemoteSyncTitleDto(tmdbId = 0, title = "نامعتبر", updatedAt = 99L),
            RemoteSyncTitleDto(tmdbId = 2, title = "دوم", updatedAt = 20L),
        )
        val merged = RemoteSyncMerger.mergeTitles(local, remote)
        assertEquals(2, merged.size)
        assertEquals("جدید", merged[0].title)
        assertEquals(2, merged[1].tmdbId)
    }

    @Test
    fun `RemoteCastRequest startPositionMs is backward compatible`() {
        val legacyJson = """{"type":"movie","tmdbId":42,"title":"Test","url":"https://example.com/v.mp4"}"""
        val decoded = json.decodeFromString<RemoteCastRequest>(legacyJson)
        assertEquals(0L, decoded.startPositionMs)

        val handoff = RemoteCastRequest(
            type = "tv",
            tmdbId = 99,
            title = "Series",
            url = "https://example.com/ep.mp4",
            season = 2,
            episode = 4,
            startPositionMs = 123_456L,
        )
        val reEncoded = json.decodeFromString<RemoteCastRequest>(json.encodeToString(handoff))
        assertEquals(123_456L, reEncoded.startPositionMs)
        assertEquals(2, reEncoded.season)
        assertEquals(4, reEncoded.episode)
    }

    @Test
    fun `TvConnectClient normalizes urls and parses host port safely`() {
        assertEquals("http://192.168.1.15:8765", TvConnectClient.normalizeBaseUrl("http://192.168.1.15:8765/foo", 8765))
        assertEquals("http://192.168.1.15:9000", TvConnectClient.normalizeBaseUrl("192.168.1.15", 9000))
        assertEquals("http://192.168.1.15:8765", TvConnectClient.normalizeBaseUrl("192.168.1.15", -1))

        assertEquals("192.168.1.20" to 8765, TvConnectClient.parseHostAndPort("192.168.1.20"))
        assertEquals("192.168.1.20" to 9123, TvConnectClient.parseHostAndPort("http://192.168.1.20:9123/"))
        assertNull(TvConnectClient.parseHostAndPort("   "))
        assertTrue(TvConnectClient.parseHostAndPort("10.0.0.5:99999")?.second == RemoteServer.DEFAULT_PORT)
    }

    @Test
    fun `RemoteQrHelper parses valid pair URIs and rejects invalid ones`() {
        val parsed = RemoteQrHelper.parsePairUri(
            "freemovie://pair?host=192.168.1.42&port=8765&pin=482910&name=FreeMovie+TV",
        )
        assertEquals("192.168.1.42", parsed?.host)
        assertEquals(8765, parsed?.port)
        assertEquals("482910", parsed?.pin)
        assertEquals("FreeMovie TV", parsed?.tvName)

        assertNull(RemoteQrHelper.parsePairUri("https://example.com/?host=1.2.3.4&pin=123456"))
        assertNull(RemoteQrHelper.parsePairUri("freemovie://pair?host=192.168.1.42&pin=123")) // too short
        assertNull(RemoteQrHelper.parsePairUri("freemovie://pair?pin=123456")) // missing host
        assertEquals(
            RemoteServer.DEFAULT_PORT,
            RemoteQrHelper.parsePairUri("freemovie://pair?host=10.0.0.2&port=invalid&pin=654321")?.port,
        )
    }
}
