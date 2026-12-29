package ir.freemovie.tv.core.network.directlinks

import ir.freemovie.tv.core.model.DownloadLink
import ir.freemovie.tv.core.model.Episode
import ir.freemovie.tv.core.model.Season
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.Locale

@Serializable
data class DirectSearchResponse(
    val movie: List<DirectCandidate> = emptyList(),
    val tvseries: List<DirectCandidate> = emptyList(),
)

@Serializable
data class DirectCandidate(
    @SerialName("videos_id") val videosId: String,
    val title: String? = null,
    val release: String? = null,
)

@Serializable
data class DirectDetailResponse(
    val title: String? = null,
    val imdbid: String? = null,
    val release: String? = null,
    @SerialName("download_links") val downloadLinks: List<DirectLinkDto> = emptyList(),
    val videos: List<DirectLinkDto> = emptyList(),
    val season: List<DirectSeasonDto> = emptyList(),
)

@Serializable
data class DirectLinkDto(
    val label: String? = null,
    @SerialName("download_url") val downloadUrl: String? = null,
    @SerialName("file_url") val fileUrl: String? = null,
    @SerialName("file_size") val fileSize: String? = null,
)

@Serializable
data class DirectSeasonDto(
    @SerialName("seasons_name") val seasonsName: String? = null,
    val episodes: List<DirectEpisodeDto> = emptyList(),
)

@Serializable
data class DirectEpisodeDto(
    val order: Int? = null,
    @SerialName("episodes_name") val episodesName: String? = null,
    @SerialName("file_url") val fileUrl: String? = null,
    @SerialName("download_url") val downloadUrl: String? = null,
    @SerialName("file_size") val fileSize: String? = null,
)

object DirectLinksParser {
    private val QUALITY_REGEX = Regex("(2160|1440|1080|720|480|360)\\s*p?", RegexOption.IGNORE_CASE)
    private val QUALITY_EXPLICIT_REGEX = Regex("(2160|1440|1080|720|480|360)\\s*p", RegexOption.IGNORE_CASE)
    private val SEASON_NUM_REGEX = Regex("(?:فصل|season|s)\\s*[:\\-]?\\s*(\\d{1,2})", RegexOption.IGNORE_CASE)
    private val EPISODE_NUM_REGEX = Regex("(?:قسمت|episode|ep|e)\\s*[:\\-]?\\s*(\\d{1,4})", RegexOption.IGNORE_CASE)
    private val TRAILER_REGEX = Regex("(تیزر|trailer)", RegexOption.IGNORE_CASE)
    private val NOISE_REGEX = Regex(
        "(دانلود|با\\s*کیفیت|کیفیت|لینک|مستقیم|فیلم|سریال|قسمت|نسخه|کامل|\\bdownload\\b|\\blink\\b)",
        RegexOption.IGNORE_CASE,
    )
    private val SEPARATORS_REGEX = Regex("[()\\[\\]«»|/\\\\-]+")
    private val SPACES_REGEX = Regex("\\s+")
    private val CLEAN_SYMBOL_REGEX = Regex("[*\\u25ba\\u21e9]+")

    private val PERSIAN_ORDINALS = listOf(
        "اول" to 1,
        "دوم" to 2,
        "سوم" to 3,
        "چهارم" to 4,
        "پنجم" to 5,
        "ششم" to 6,
        "هفتم" to 7,
        "هشتم" to 8,
        "نهم" to 9,
        "دهم" to 10,
    )

    fun normalizeDigits(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                in '۰'..'۹' -> append(('0' + (ch - '۰')))
                in '٠'..'٩' -> append(('0' + (ch - '٠')))
                else -> append(ch)
            }
        }
    }

    fun formatSize(raw: String?): String? {
        val cleaned = normalizeDigits(raw ?: "").replace(Regex("[^\\d.]"), "")
        if (cleaned.isBlank()) return null
        val mb = cleaned.toDoubleOrNull() ?: return null
        if (mb <= 0.0) return null
        return if (mb >= 1024.0) {
            String.format(Locale.US, "%.2f GB", mb / 1024.0)
        } else {
            "${Math.round(mb)} MB"
        }
    }

    fun extractQuality(label: String?, url: String? = null): String {
        val normalizedLabel = normalizeDigits(label ?: "")
        QUALITY_EXPLICIT_REGEX.find(normalizedLabel)?.let { return "${it.groupValues[1]}p" }
        if (normalizedLabel.contains("4k", ignoreCase = true) || normalizedLabel.contains("uhd", ignoreCase = true)) {
            return "2160p"
        }
        if (normalizedLabel.contains("fhd", ignoreCase = true)) return "1080p"
        if (Regex("\\b(1080|720|480|360|1440|2160)\\b").find(normalizedLabel) != null) {
            val m = Regex("\\b(2160|1440|1080|720|480|360)\\b").find(normalizedLabel)
            if (m != null) return "${m.groupValues[1]}p"
        }
        if (!url.isNullOrBlank()) {
            val normalizedUrl = normalizeDigits(url)
            QUALITY_EXPLICIT_REGEX.find(normalizedUrl)?.let { return "${it.groupValues[1]}p" }
            if (normalizedUrl.contains("4k", ignoreCase = true) || normalizedUrl.contains("uhd", ignoreCase = true)) {
                return "2160p"
            }
        }
        return ""
    }

    fun extractSeasonNumber(name: String?, fallback: Int): Int {
        val normalized = normalizeDigits(cleanLabel(name))
        if (normalized.isNotBlank()) {
            SEASON_NUM_REGEX.find(normalized)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }?.let {
                return it
            }
            for ((word, num) in PERSIAN_ORDINALS) {
                if (normalized.contains(word)) return num
            }
        }
        return fallback
    }

    fun extractEpisodeNumber(order: Int?, name: String?, url: String?, fallback: Int): Int {
        if (order != null && order > 0) return order
        val normalizedName = normalizeDigits(cleanLabel(name))
        EPISODE_NUM_REGEX.find(normalizedName)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }?.let {
            return it
        }
        if (!url.isNullOrBlank()) {
            val normalizedUrl = normalizeDigits(url)
            EPISODE_NUM_REGEX.find(normalizedUrl)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }?.let {
                return it
            }
        }
        return fallback
    }

    fun extractMovieLinks(detail: DirectDetailResponse): List<DownloadLink> {
        val raw = detail.downloadLinks.ifEmpty { detail.videos }
        val seen = HashSet<String>()
        return raw.mapNotNull { entry ->
            val url = safeHttpUrl(entry.downloadUrl ?: entry.fileUrl) ?: return@mapNotNull null
            if (!seen.add(url)) return@mapNotNull null
            val label = cleanLabel(entry.label)
            if (TRAILER_REGEX.containsMatchIn(label) || url.contains("/teaser/", ignoreCase = true)) {
                return@mapNotNull null
            }
            val (parsedQuality, hint) = describeLabel(label)
            val quality = parsedQuality.ifBlank { extractQuality(label, url) }
            DownloadLink(
                quality = quality,
                hint = hint.ifBlank { null },
                url = url,
                size = formatSize(entry.fileSize),
            )
        }
    }

    fun extractSeasons(detail: DirectDetailResponse): List<Season> =
        detail.season.mapIndexedNotNull { index, seasonDto ->
            val cleanedSeasonName = cleanLabel(seasonDto.seasonsName)
            val seasonNumber = extractSeasonNumber(cleanedSeasonName, fallback = index + 1)
            val episodes = seasonDto.episodes.mapIndexedNotNull { epIndex, ep ->
                val url = safeHttpUrl(ep.fileUrl ?: ep.downloadUrl) ?: return@mapIndexedNotNull null
                val number = extractEpisodeNumber(
                    order = ep.order,
                    name = ep.episodesName,
                    url = url,
                    fallback = epIndex + 1,
                )
                val cleanName = cleanLabel(ep.episodesName)
                Episode(
                    number = number,
                    name = cleanName.ifBlank { "قسمت $number" },
                    url = url,
                    size = formatSize(ep.fileSize),
                )
            }.sortedBy { it.number }
            if (episodes.isEmpty()) return@mapIndexedNotNull null
            Season(
                seasonNumber = seasonNumber,
                name = cleanedSeasonName.ifBlank { "فصل $seasonNumber" },
                episodes = episodes,
            )
        }.sortedWith(compareBy({ it.seasonNumber }, { it.name }))

    internal fun describeLabel(label: String): Pair<String, String> {
        val text = cleanLabel(label)
        val normalized = normalizeDigits(text)
        val quality = extractQuality(normalized, null)
        val hint = text
            .replace(QUALITY_EXPLICIT_REGEX, " ")
            .replace(QUALITY_REGEX, " ")
            .replace(NOISE_REGEX, " ")
            .replace(SEPARATORS_REGEX, " ")
            .replace(SPACES_REGEX, " ")
            .trim()
        return quality to hint
    }

    private fun cleanLabel(raw: String?): String =
        (raw ?: "").replace(CLEAN_SYMBOL_REGEX, "").replace(SPACES_REGEX, " ").trim()

    private fun safeHttpUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        return trimmed.takeIf { it.startsWith("http://") || it.startsWith("https://") }
    }
}

object TitleMatcher {
    private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{N}\\s]+")
    private val SPACES_REGEX = Regex("\\s+")

    fun normalize(value: String?): String =
        (value ?: "")
            .lowercase(Locale.ROOT)
            .replace(NON_ALNUM_REGEX, " ")
            .replace(SPACES_REGEX, " ")
            .trim()

    fun rankCandidates(
        items: List<DirectCandidate>,
        targetTitle: String,
        targetYear: Int?,
        limit: Int = 4,
    ): List<DirectCandidate> {
        val wantTitle = normalize(targetTitle)
        val wantYear = targetYear?.toString()
        return items.sortedByDescending { item ->
            val t = normalize(item.title)
            val y = item.release?.take(4)
            var score = 0
            if (t.isNotEmpty() && wantTitle.isNotEmpty()) {
                score += when {
                    t == wantTitle -> 10
                    t.contains(wantTitle) -> 4
                    else -> 0
                }
            }
            if (wantYear != null && y == wantYear) score += 5
            score
        }.take(limit)
    }

    fun matchesDetail(
        detail: DirectDetailResponse,
        targetTitle: String,
        targetYear: Int?,
        targetImdbId: String?,
    ): Boolean {
        val wantImdb = targetImdbId?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
        val gotImdb = detail.imdbid?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
        if (wantImdb != null && gotImdb != null) {
            return gotImdb == wantImdb
        }
        val gotYear = detail.release?.take(4)?.toIntOrNull()
        val yearOk = targetYear == null || gotYear == null || gotYear == targetYear
        return normalize(detail.title) == normalize(targetTitle) && yearOk
    }
}
