package ir.freemovie.tv.ui.player

import androidx.media3.common.PlaybackException
import ir.freemovie.tv.core.designsystem.components.PersianFormatters
import ir.freemovie.tv.core.model.Season
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PlayerResizeMode {
    FIT,
    ZOOM,
    FILL,
}

enum class PlayerErrorKind {
    NETWORK,
    SOURCE_NOT_FOUND,
    UNSUPPORTED_FORMAT,
    UNKNOWN,
}

enum class PlayerPanelType {
    NONE,
    SUBTITLES,
    AUDIO,
    QUALITY,
    SPEED,
    ASPECT,
    EPISODES,
    BOOKMARKS,
    SLEEP_TIMER,
    INFO,
    XRAY,
}

data class PlayerTrackOption(
    val id: String,
    val label: String,
    val language: String?,
    val groupIndex: Int,
    val trackIndex: Int,
    val isSelected: Boolean,
    val isOff: Boolean = false,
)

data class NextEpisodeTarget(
    val seasonNumber: Int,
    val episodeNumber: Int,
    val name: String,
    val url: String,
    val size: String?,
)

data class PlaybackTelemetry(
    val resolution: String?,
    val videoCodec: String?,
    val frameRate: Float?,
    val audioCodec: String?,
    val audioChannels: Int?,
    val bufferedAheadSeconds: Long,
)

object PlayerLogic {
    const val DEFAULT_SEEK_STEP_MS: Long = 10_000L
    const val FAST_SEEK_STEP_MS: Long = 30_000L
    const val ULTRA_SEEK_STEP_MS: Long = 60_000L
    const val RESUME_THRESHOLD_SECONDS: Long = 15L
    const val AUTO_HIDE_DELAY_MS: Long = 4_500L
    const val NEXT_EPISODE_PROMPT_SECONDS: Long = 30L
    const val SKIP_INTRO_MS: Long = 85_000L
    const val SKIP_INTRO_WINDOW_MAX_MS: Long = 300_000L
    const val MAX_AUTO_RECONNECT_ATTEMPTS: Int = 3

    val SPEED_OPTIONS: List<Float> = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    val SUBTITLE_SIZE_OPTIONS: List<Int> = listOf(18, 22, 26, 30)
    val SUBTITLE_MARGIN_OPTIONS: List<Int> = listOf(6, 12, 18, 24)
    val AUDIO_BOOST_DB_OPTIONS: List<Int> = listOf(0, 3, 6, 9)
    val SLEEP_TIMER_MINUTES: List<Int> = listOf(0, 15, 30, 60, 90)

    fun reconnectBackoffMs(attempt: Int): Long = when (attempt.coerceAtLeast(1)) {
        1 -> 2_000L
        2 -> 4_000L
        else -> 8_000L
    }

    fun calculatePercentJumpTarget(digit: Int, durationMs: Long): Long? {
        if (durationMs <= 0L || digit !in 0..9) return null
        return ((durationMs * digit) / 10L).coerceIn(0L, durationMs)
    }

    fun formatSubtitleDelayLabel(delayMs: Int): String {
        if (delayMs == 0) return "۰"
        val sign = if (delayMs > 0) "+" else "-"
        val seconds = kotlin.math.abs(delayMs) / 1000.0
        val raw = String.format(Locale.US, "%.1f", seconds).trimEnd('0').trimEnd('.')
        return "$sign${PersianFormatters.toPersianDigits(raw)}s"
    }

    fun shouldShowSkipIntro(isSeries: Boolean, positionMs: Long, durationMs: Long): Boolean {
        if (!isSeries || durationMs < SKIP_INTRO_MS * 2) return false
        return positionMs in 5_000L..SKIP_INTRO_WINDOW_MAX_MS
    }

    fun calculateAcceleratedSeekStep(repeatCount: Int): Long = when {
        repeatCount >= 8 -> ULTRA_SEEK_STEP_MS
        repeatCount >= 3 -> FAST_SEEK_STEP_MS
        else -> DEFAULT_SEEK_STEP_MS
    }

    fun calculateSeekTarget(currentMs: Long, deltaMs: Long, durationMs: Long): Long {
        val raw = currentMs + deltaMs
        if (durationMs <= 0L) return raw.coerceAtLeast(0L)
        return raw.coerceIn(0L, durationMs)
    }

    fun calculateProgressFraction(positionMs: Long, durationMs: Long): Float {
        if (durationMs <= 0L) return 0f
        return (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    fun calculateRemainingMs(positionMs: Long, durationMs: Long): Long {
        if (durationMs <= 0L) return 0L
        return (durationMs - positionMs).coerceAtLeast(0L)
    }

    fun formatClockPersian(epochMs: Long): String {
        val formatter = SimpleDateFormat("HH:mm", Locale.US)
        return PersianFormatters.toPersianDigits(formatter.format(Date(epochMs)))
    }

    fun formatFinishTimePersian(nowMs: Long, remainingMs: Long, speed: Float = 1.0f): String {
        val safeSpeed = speed.coerceAtLeast(0.25f)
        val adjustedRemainingMs = (remainingMs / safeSpeed).toLong().coerceAtLeast(0L)
        return formatClockPersian(nowMs + adjustedRemainingMs)
    }

    fun shouldShowResumePrompt(savedPositionSeconds: Long, durationSeconds: Long): Boolean {
        if (savedPositionSeconds < RESUME_THRESHOLD_SECONDS) return false
        if (durationSeconds <= 0L) return true
        return savedPositionSeconds.toFloat() / durationSeconds.toFloat() < 0.95f
    }

    fun resolveVideoQualityLabel(width: Int, height: Int): String? {
        if (width <= 0 || height <= 0) return null
        val maxDim = maxOf(width, height)
        val minDim = minOf(width, height)
        return when {
            maxDim >= 3800 || minDim >= 2000 -> "4K"
            maxDim >= 1900 || minDim >= 1000 -> "1080p"
            maxDim >= 1200 || minDim >= 700 -> "720p"
            maxDim >= 800 || minDim >= 460 -> "480p"
            else -> "${minDim}p"
        }
    }

    fun formatPlaybackSpeedLabel(speed: Float): String {
        val normalized = when {
            speed == speed.toInt().toFloat() -> speed.toInt().toString()
            else -> String.format(Locale.US, "%.2f", speed).trimEnd('0').trimEnd('.')
        }
        return "${PersianFormatters.toPersianDigits(normalized)}×"
    }

    fun formatSeekDeltaLabel(deltaMs: Long): String {
        val seconds = kotlin.math.abs(deltaMs) / 1000L
        val sign = if (deltaMs >= 0L) "+" else "-"
        return "$sign${PersianFormatters.formatNumber(seconds.toInt())}s"
    }

    fun classifyError(errorCode: Int): PlayerErrorKind = when (errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        -> PlayerErrorKind.NETWORK

        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        -> PlayerErrorKind.SOURCE_NOT_FOUND

        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        -> PlayerErrorKind.UNSUPPORTED_FORMAT

        else -> PlayerErrorKind.UNKNOWN
    }

    fun buildTrackLabel(language: String?, label: String?, fallbackIndex: Int): String {
        val cleanLabel = SubtitleSanitizer.stripForTrackLabel(label?.trim().orEmpty())
        if (cleanLabel.isNotEmpty()) return cleanLabel
        val cleanLang = language?.trim()?.lowercase(Locale.US).orEmpty()
        return when (cleanLang) {
            "fa", "fas", "per" -> "فارسی"
            "en", "eng" -> "English"
            "ar", "ara" -> "العربية"
            "tr", "tur" -> "Türkçe"
            "fr", "fre", "fra" -> "Français"
            "de", "ger", "deu" -> "Deutsch"
            "es", "spa" -> "Español"
            "ja", "jpn" -> "日本語"
            "ko", "kor" -> "한국어"
            "ru", "rus" -> "Русский"
            "" -> "مسیر ${PersianFormatters.formatNumber(fallbackIndex)}"
            else -> cleanLang.uppercase(Locale.US)
        }
    }

    fun findNextEpisode(
        seasons: List<Season>,
        currentSeason: Int?,
        currentEpisode: Int?,
        currentUrl: String? = null,
    ): NextEpisodeTarget? {
        if (seasons.isEmpty()) return null
        val flat = seasons
            .sortedBy { it.seasonNumber }
            .flatMap { season ->
                season.episodes
                    .sortedBy { it.number }
                    .filter { !it.url.isNullOrBlank() }
                    .map { ep ->
                        NextEpisodeTarget(
                            seasonNumber = season.seasonNumber,
                            episodeNumber = ep.number,
                            name = ep.name,
                            url = ep.url.orEmpty(),
                            size = ep.size,
                        )
                    }
            }
        if (flat.isEmpty()) return null

        val idxByUrl = if (!currentUrl.isNullOrBlank()) {
            flat.indexOfFirst { it.url == currentUrl }
        } else {
            -1
        }
        val currentIdx = if (idxByUrl >= 0) {
            idxByUrl
        } else if (currentSeason != null && currentEpisode != null) {
            flat.indexOfFirst { it.seasonNumber == currentSeason && it.episodeNumber == currentEpisode }
        } else {
            -1
        }
        if (currentIdx < 0 || currentIdx + 1 >= flat.size) return null
        return flat[currentIdx + 1]
    }

    fun nextResizeMode(current: PlayerResizeMode): PlayerResizeMode = when (current) {
        PlayerResizeMode.FIT -> PlayerResizeMode.ZOOM
        PlayerResizeMode.ZOOM -> PlayerResizeMode.FILL
        PlayerResizeMode.FILL -> PlayerResizeMode.FIT
    }

    fun formatCodecShortName(mimeType: String?): String? {
        if (mimeType.isNullOrBlank()) return null
        val lower = mimeType.lowercase(Locale.US)
        return when {
            "hevc" in lower || "h265" in lower -> "HEVC (H.265)"
            "avc" in lower || "h264" in lower -> "AVC (H.264)"
            "av01" in lower || "av1" in lower -> "AV1"
            "vp9" in lower -> "VP9"
            "eac3" in lower -> "Dolby Digital+"
            "ac3" in lower -> "Dolby Digital"
            "aac" in lower -> "AAC"
            "opus" in lower -> "Opus"
            "flac" in lower -> "FLAC"
            else -> mimeType.substringAfter('/').uppercase(Locale.US)
        }
    }
}
