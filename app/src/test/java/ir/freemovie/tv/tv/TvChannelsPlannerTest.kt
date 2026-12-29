package ir.freemovie.tv.tv

import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.core.model.TitleType
import ir.freemovie.tv.core.network.NetworkConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TvChannelsPlannerTest {

    private fun movie(id: Int, name: String) = Title(
        tmdbId = id,
        type = TitleType.MOVIE,
        title = name,
    )

    private fun tv(id: Int, name: String) = Title(
        tmdbId = id,
        type = TitleType.TV,
        title = name,
    )

    @Test
    fun priorityFeedInterleavesAndDeduplicates() {
        val nowPlaying = listOf(movie(1, "Newest 1"), movie(2, "Newest 2"))
        val trendingMovies = listOf(movie(1, "Newest 1"), movie(3, "Trend Movie"))
        val trendingTv = listOf(tv(10, "Trend Series 1"), tv(11, "Trend Series 2"))

        val feed = TvChannelsPlanner.buildPriorityFeed(nowPlaying, trendingMovies, trendingTv, maxItems = 5)
        assertEquals(listOf("movie:1", "tv:10", "movie:2", "movie:3", "tv:11"), feed.map { it.key })
    }

    @Test
    fun weightsAreStrictlyDescendingAndPositive() {
        val total = 10
        val weights = (0 until total).map { TvChannelsPlanner.priorityWeight(it, total) }
        assertTrue(weights.all { it > 0 })
        for (i in 0 until weights.lastIndex) {
            assertTrue(weights[i] > weights[i + 1])
        }
    }

    @Test
    fun deepLinkMatchesMainActivityContract() {
        assertEquals("freemovie://detail/movie/42", TvChannelsPlanner.buildDetailDeepLink(movie(42, "Test")))
        assertEquals("freemovie://detail/tv/99", TvChannelsPlanner.buildDetailDeepLink(tv(99, "Show")))
    }

    @Test
    fun resolveArtworkUrlPrefersLandscapeBackdropOverPoster() {
        val config = NetworkConfig(
            tmdbImageBaseUrl = "https://image.tmdb.org/t/p/",
            tmdbImageProxyBaseUrl = "",
        )
        val withBoth = movie(1, "Both").copy(
            backdropPath = "/backdrop.jpg",
            posterPath = "/poster.jpg",
        )
        assertEquals(
            "https://image.tmdb.org/t/p/w780/backdrop.jpg",
            TvChannelsPlanner.resolveArtworkUrl(withBoth, config),
        )
    }

    @Test
    fun resolveArtworkUrlFallsBackToPosterOrNull() {
        val config = NetworkConfig(
            tmdbImageBaseUrl = "https://image.tmdb.org/t/p/",
            tmdbImageProxyBaseUrl = "",
        )
        val posterOnly = movie(2, "Poster Only").copy(
            backdropPath = "   ",
            posterPath = "/poster.jpg",
        )
        assertEquals(
            "https://image.tmdb.org/t/p/w500/poster.jpg",
            TvChannelsPlanner.resolveArtworkUrl(posterOnly, config),
        )

        val neither = movie(3, "Neither")
        assertNull(TvChannelsPlanner.resolveArtworkUrl(neither, config))
    }
}
