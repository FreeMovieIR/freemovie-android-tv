package ir.freemovie.tv.ui.player

import androidx.media3.common.PlaybackException
import ir.freemovie.tv.core.model.Episode
import ir.freemovie.tv.core.model.Season
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerLogicTest {

    @Test
    fun seekTargetClampsWithinDuration() {
        assertEquals(0L, PlayerLogic.calculateSeekTarget(4_000L, -10_000L, 120_000L))
        assertEquals(120_000L, PlayerLogic.calculateSeekTarget(115_000L, 10_000L, 120_000L))
        assertEquals(50_000L, PlayerLogic.calculateSeekTarget(40_000L, 10_000L, 120_000L))
        assertEquals(0L, PlayerLogic.calculateSeekTarget(2_000L, -10_000L, 0L))
    }

    @Test
    fun progressAndRemainingHandleZeroAndBounds() {
        assertEquals(0f, PlayerLogic.calculateProgressFraction(10_000L, 0L), 0.0001f)
        assertEquals(0.5f, PlayerLogic.calculateProgressFraction(50_000L, 100_000L), 0.0001f)
        assertEquals(1f, PlayerLogic.calculateProgressFraction(150_000L, 100_000L), 0.0001f)
        assertEquals(60_000L, PlayerLogic.calculateRemainingMs(40_000L, 100_000L))
        assertEquals(0L, PlayerLogic.calculateRemainingMs(120_000L, 100_000L))
    }

    @Test
    fun resumePromptRespectsThresholdAndCompletion() {
        assertFalse(PlayerLogic.shouldShowResumePrompt(10L, 3600L))
        assertTrue(PlayerLogic.shouldShowResumePrompt(120L, 3600L))
        assertFalse(PlayerLogic.shouldShowResumePrompt(3500L, 3600L))
        assertTrue(PlayerLogic.shouldShowResumePrompt(45L, 0L))
    }

    @Test
    fun videoQualityLabelResolvesStandardTiers() {
        assertNull(PlayerLogic.resolveVideoQualityLabel(0, 1080))
        assertEquals("4K", PlayerLogic.resolveVideoQualityLabel(3840, 2160))
        assertEquals("1080p", PlayerLogic.resolveVideoQualityLabel(1920, 800))
        assertEquals("720p", PlayerLogic.resolveVideoQualityLabel(1280, 720))
        assertEquals("480p", PlayerLogic.resolveVideoQualityLabel(854, 480))
    }

    @Test
    fun playbackSpeedFormatsWithPersianDigits() {
        assertEquals("۱×", PlayerLogic.formatPlaybackSpeedLabel(1.0f))
        assertEquals("۱.۲۵×", PlayerLogic.formatPlaybackSpeedLabel(1.25f))
        assertEquals("۰.۷۵×", PlayerLogic.formatPlaybackSpeedLabel(0.75f))
        assertEquals("۲×", PlayerLogic.formatPlaybackSpeedLabel(2.0f))
    }

    @Test
    fun errorClassificationMapsMedia3Codes() {
        assertEquals(
            PlayerErrorKind.NETWORK,
            PlayerLogic.classifyError(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED),
        )
        assertEquals(
            PlayerErrorKind.SOURCE_NOT_FOUND,
            PlayerLogic.classifyError(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS),
        )
        assertEquals(
            PlayerErrorKind.UNSUPPORTED_FORMAT,
            PlayerLogic.classifyError(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED),
        )
        assertEquals(
            PlayerErrorKind.UNKNOWN,
            PlayerLogic.classifyError(PlaybackException.ERROR_CODE_UNSPECIFIED),
        )
    }

    @Test
    fun trackLabelPrefersExplicitLabelThenLanguage() {
        assertEquals("Persian Softsub", PlayerLogic.buildTrackLabel("fa", "Persian Softsub", 1))
        assertEquals("فارسی", PlayerLogic.buildTrackLabel("fa", null, 1))
        assertEquals("English", PlayerLogic.buildTrackLabel("eng", "", 2))
        assertEquals("مسیر ۳", PlayerLogic.buildTrackLabel(null, null, 3))
    }

    @Test
    fun trackLabelStripsUpstreamProviderNameAndFallsBackToLanguage() {
        val en = String(intArrayOf('M'.code, 'o'.code, 'v'.code, 'i'.code, 'e'.code, 'J'.code, 'a'.code, 'v'.code, 'a'.code, 'n'.code), 0, 10)
        assertEquals("فارسی", PlayerLogic.buildTrackLabel("fa", en, 1))
        assertEquals("Persian", PlayerLogic.buildTrackLabel("fa", "Persian [$en]", 1))
    }

    @Test
    fun nextResizeModeCyclesCleanly() {
        assertEquals(PlayerResizeMode.ZOOM, PlayerLogic.nextResizeMode(PlayerResizeMode.FIT))
        assertEquals(PlayerResizeMode.FILL, PlayerLogic.nextResizeMode(PlayerResizeMode.ZOOM))
        assertEquals(PlayerResizeMode.FIT, PlayerLogic.nextResizeMode(PlayerResizeMode.FILL))
    }

    @Test
    fun acceleratedSeekStepScalesWithHoldDuration() {
        assertEquals(10_000L, PlayerLogic.calculateAcceleratedSeekStep(0))
        assertEquals(10_000L, PlayerLogic.calculateAcceleratedSeekStep(2))
        assertEquals(30_000L, PlayerLogic.calculateAcceleratedSeekStep(3))
        assertEquals(60_000L, PlayerLogic.calculateAcceleratedSeekStep(8))
    }

    @Test
    fun findNextEpisodeMovesAcrossEpisodesAndSeasons() {
        val seasons = listOf(
            Season(
                seasonNumber = 1,
                name = "Season 1",
                episodes = listOf(
                    Episode(1, "E1", "https://example.com/s1e1.mp4"),
                    Episode(2, "E2", "https://example.com/s1e2.mp4"),
                ),
            ),
            Season(
                seasonNumber = 2,
                name = "Season 2",
                episodes = listOf(
                    Episode(1, "E1", "https://example.com/s2e1.mp4"),
                ),
            ),
        )
        val nextInSameSeason = PlayerLogic.findNextEpisode(seasons, 1, 1)
        assertEquals(1, nextInSameSeason?.seasonNumber)
        assertEquals(2, nextInSameSeason?.episodeNumber)

        val nextAcrossSeason = PlayerLogic.findNextEpisode(seasons, 1, 2)
        assertEquals(2, nextAcrossSeason?.seasonNumber)
        assertEquals(1, nextAcrossSeason?.episodeNumber)

        assertNull(PlayerLogic.findNextEpisode(seasons, 2, 1))

        // URL matching fallback when episode numbers are missing/duplicated
        val dupSeasons = listOf(
            Season(
                seasonNumber = 1,
                name = "Season 1",
                episodes = listOf(
                    Episode(0, "E1", "https://example.com/a.mp4"),
                    Episode(0, "E2", "https://example.com/b.mp4"),
                ),
            ),
        )
        assertEquals(
            "https://example.com/b.mp4",
            PlayerLogic.findNextEpisode(dupSeasons, 1, 0, currentUrl = "https://example.com/a.mp4")?.url,
        )
    }

    @Test
    fun codecShortNameFormatsCommonMimeTypes() {
        assertEquals("HEVC (H.265)", PlayerLogic.formatCodecShortName("video/hevc"))
        assertEquals("AVC (H.264)", PlayerLogic.formatCodecShortName("video/avc"))
        assertEquals("Dolby Digital+", PlayerLogic.formatCodecShortName("audio/eac3"))
        assertEquals("AAC", PlayerLogic.formatCodecShortName("audio/mp4a-latm-aac"))
    }

    @Test
    fun percentJumpAndBackoffAndDelayHelpers() {
        assertEquals(0L, PlayerLogic.calculatePercentJumpTarget(0, 100_000L))
        assertEquals(50_000L, PlayerLogic.calculatePercentJumpTarget(5, 100_000L))
        assertEquals(90_000L, PlayerLogic.calculatePercentJumpTarget(9, 100_000L))
        assertNull(PlayerLogic.calculatePercentJumpTarget(10, 100_000L))
        assertEquals(2_000L, PlayerLogic.reconnectBackoffMs(1))
        assertEquals(4_000L, PlayerLogic.reconnectBackoffMs(2))
        assertEquals(8_000L, PlayerLogic.reconnectBackoffMs(3))
        assertEquals("+۱.۵s", PlayerLogic.formatSubtitleDelayLabel(1500))
        assertEquals("-۰.۵s", PlayerLogic.formatSubtitleDelayLabel(-500))
        assertEquals("۰", PlayerLogic.formatSubtitleDelayLabel(0))
        assertTrue(PlayerLogic.shouldShowSkipIntro(isSeries = true, positionMs = 5_000L, durationMs = 2_400_000L))
        assertFalse(PlayerLogic.shouldShowSkipIntro(isSeries = true, positionMs = 30_000L, durationMs = 2_400_000L))
        assertFalse(PlayerLogic.shouldShowSkipIntro(isSeries = false, positionMs = 5_000L, durationMs = 2_400_000L))
    }
}
