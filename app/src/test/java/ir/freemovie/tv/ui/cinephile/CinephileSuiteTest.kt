package ir.freemovie.tv.ui.cinephile

import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.core.model.TitleType
import ir.freemovie.tv.core.model.WatchProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CinephileSuiteTest {
    private val sampleMovies = listOf(
        Title(tmdbId = 1, type = TitleType.MOVIE, title = "فیلم اول", year = 1999, rating = 8.6, genres = listOf("اکشن", "هیجان"), runtimeMinutes = 110),
        Title(tmdbId = 2, type = TitleType.MOVIE, title = "فیلم دوم", year = 1994, rating = 8.9, genres = listOf("درام"), runtimeMinutes = 142),
        Title(tmdbId = 3, type = TitleType.MOVIE, title = "فیلم سوم", year = 2021, rating = 7.2, genres = listOf("کمدی"), runtimeMinutes = 88),
        Title(tmdbId = 4, type = TitleType.MOVIE, title = "فیلم چهارم", year = 2019, rating = 6.5, genres = listOf("اکشن"), runtimeMinutes = 100),
    )

    @Test
    fun rouletteExcludesWatchedAndReturnsTopThree() {
        val watched = setOf("movie:1")
        val picks = RouletteEngine.pickTopThree(
            candidates = sampleMovies,
            watchedTitleKeys = watched,
            mood = MoodFilter.THRILL,
            runtime = RuntimeFilter.ANY,
            rating = RatingFilter.GOOD,
            seed = 42L,
        )
        assertTrue(picks.isNotEmpty())
        assertTrue(picks.size <= 3)
        assertFalse(picks.any { it.title.key == "movie:1" })
        assertTrue(picks.all { it.rationale.isNotBlank() })
    }

    @Test
    fun passportCalculatesHoursGenresAndArchetype() {
        val titlesByKey = sampleMovies.associateBy { it.key }
        val progress = listOf(
            WatchProgress(
                titleId = "movie:1",
                positionSeconds = 6000,
                durationSeconds = 6600,
                updatedAt = 1000L,
            ),
            WatchProgress(
                titleId = "movie:2",
                positionSeconds = 3600,
                durationSeconds = 8520,
                updatedAt = 2000L,
            ),
        )
        val stats = PassportStatsCalculator.calculate(
            progressList = progress,
            titleByKey = titlesByKey,
            myListCount = 5,
        )
        assertEquals(2, stats.totalHoursWatched)
        assertEquals(1, stats.completedCount)
        assertEquals(1, stats.inProgressCount)
        assertEquals(5, stats.myListCount)
        assertEquals("1990s", stats.topDecades.first().label)
        assertEquals("شیدای دهه ۹۰", stats.archetypeTitle)
    }

    @Test
    fun passportEmptyStateGivesFreshViewerArchetype() {
        val stats = PassportStatsCalculator.calculate(
            progressList = emptyList(),
            titleByKey = emptyMap(),
            myListCount = 0,
        )
        assertFalse(stats.hasActivity)
        assertEquals(0, stats.totalHoursWatched)
        assertEquals("تماشاگر تازه‌نفس", stats.archetypeTitle)
    }
}
