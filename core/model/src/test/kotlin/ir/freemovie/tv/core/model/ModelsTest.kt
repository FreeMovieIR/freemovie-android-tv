package ir.freemovie.tv.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelsTest {
    @Test(expected = IllegalArgumentException::class)
    fun titleRejectsNonPositiveId() {
        Title(tmdbId = 0, type = TitleType.MOVIE, title = "تست")
    }

    @Test
    fun watchProgressClampsPositionToDuration() {
        val progress = WatchProgress(
            titleId = "movie:693134",
            positionSeconds = 500,
            durationSeconds = 300,
            updatedAt = 1L,
        )
        assertEquals(300L, progress.clampedPositionSeconds)
    }

    @Test
    fun titleKeyUsesTypeAndTmdbId() {
        val movie = Title(tmdbId = 693134, type = TitleType.MOVIE, title = "تلماسه")
        val tv = Title(tmdbId = 95396, type = TitleType.TV, title = "جداسازی")
        assertEquals("movie:693134", movie.key)
        assertEquals("tv:95396", tv.key)
    }
}
