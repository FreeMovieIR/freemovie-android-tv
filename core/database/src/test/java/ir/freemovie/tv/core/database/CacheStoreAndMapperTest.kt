package ir.freemovie.tv.core.database

import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.core.model.TitleType
import ir.freemovie.tv.core.model.WatchProgress
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CacheStoreAndMapperTest {
    private class FakeCacheDao : CacheDao {
        val map = mutableMapOf<String, CacheEntity>()
        override suspend fun get(key: String): CacheEntity? = map[key]
        override suspend fun put(entry: CacheEntity) {
            map[entry.key] = entry
        }
        override suspend fun purgeExpired(now: Long) {
            map.entries.removeAll { it.value.expiresAt <= now }
        }
        override suspend fun delete(key: String) {
            map.remove(key)
        }
    }

    @Test
    fun cacheStoreRespectsTtlAndAllowsStaleFallback() = runTest {
        var now = 1_000L
        val dao = FakeCacheDao()
        val store = CacheStore(dao, nowProvider = { now })

        store.put("home:trending", """{"ok":true}""", ttlMs = 5_000L)
        assertEquals("""{"ok":true}""", store.getFresh("home:trending"))

        now = 7_000L
        assertNull(store.getFresh("home:trending"))
        assertEquals("""{"ok":true}""", store.getAllowStale("home:trending"))

        store.purgeExpired()
        assertNull(store.getAllowStale("home:trending"))
    }

    @Test
    fun titleAndProgressEntityRoundTrip() {
        val title = Title(
            tmdbId = 693134,
            imdbId = "tt15239678",
            type = TitleType.MOVIE,
            title = "تلماسه",
            titleEn = "Dune: Part Two",
            year = 2024,
            genres = listOf("علمی-تخیلی", "ماجراجویی"),
            rating = 8.2,
            runtimeMinutes = 166,
        )
        assertEquals(title, TitleEntity.fromDomain(title, updatedAt = 1L).toDomain())

        val progress = WatchProgress(
            titleId = "movie:693134",
            positionSeconds = 900,
            durationSeconds = 300,
            updatedAt = 2L,
        )
        val roundTripped = WatchProgressEntity.fromDomain(progress).toDomain()
        assertEquals(300L, roundTripped.positionSeconds)
    }
}
