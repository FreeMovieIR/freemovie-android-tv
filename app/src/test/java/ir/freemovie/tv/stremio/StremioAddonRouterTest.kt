package ir.freemovie.tv.stremio

import ir.freemovie.tv.core.model.TitleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StremioAddonRouterTest {
    @Test
    fun parseType_mapsSeriesAndMovieCorrectly() {
        assertEquals(TitleType.TV, StremioAddonRouter.parseType("series"))
        assertEquals(TitleType.TV, StremioAddonRouter.parseType("tv"))
        assertEquals(TitleType.MOVIE, StremioAddonRouter.parseType("movie"))
    }

    @Test
    fun parseTmdbId_extractsNumericIdFromPrefixedValues() {
        assertEquals(603, StremioAddonRouter.parseTmdbId("fm:603"))
        assertEquals(1396, StremioAddonRouter.parseTmdbId("fm:1396:1:2"))
        assertNull(StremioAddonRouter.parseTmdbId("fm:abc"))
        assertNull(StremioAddonRouter.parseTmdbId("fm:0"))
    }

    @Test
    fun parseEpisodeSelector_extractsSeasonAndEpisode() {
        assertEquals(1 to 2, StremioAddonRouter.parseEpisodeSelector("fm:1396:1:2"))
        assertNull(StremioAddonRouter.parseEpisodeSelector("fm:603"))
    }
}
