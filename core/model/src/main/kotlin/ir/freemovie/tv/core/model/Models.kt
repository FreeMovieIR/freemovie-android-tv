package ir.freemovie.tv.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class TitleType { MOVIE, TV }

@Serializable
data class Title(
    val tmdbId: Int,
    val imdbId: String? = null,
    val type: TitleType,
    val title: String,
    val titleEn: String? = null,
    val year: Int? = null,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val overview: String? = null,
    val rating: Double? = null,
    val genres: List<String> = emptyList(),
    val runtimeMinutes: Int? = null,
    val seasonsCount: Int? = null,
) {
    init {
        require(tmdbId > 0) { "tmdbId must be positive (INV-4)" }
    }

    val key: String
        get() = "${type.name.lowercase()}:$tmdbId"
}

@Serializable
data class DownloadLink(
    val quality: String,
    val hint: String? = null,
    val url: String,
    val size: String? = null,
)

@Serializable
data class Season(
    val seasonNumber: Int,
    val name: String,
    val episodes: List<Episode> = emptyList(),
)

@Serializable
data class Episode(
    val number: Int,
    val name: String,
    val url: String? = null,
    val size: String? = null,
)

@Serializable
data class WatchProgress(
    val titleId: String,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val positionSeconds: Long,
    val durationSeconds: Long,
    val updatedAt: Long,
) {
    init {
        require(positionSeconds >= 0) { "positionSeconds must be non-negative" }
        require(durationSeconds >= 0) { "durationSeconds must be non-negative" }
    }

    val clampedPositionSeconds: Long
        get() = if (durationSeconds > 0) positionSeconds.coerceAtMost(durationSeconds) else positionSeconds
}

@Serializable
data class MyListItem(
    val titleId: String,
    val addedAt: Long,
)

@Serializable
enum class DownloadState { QUEUED, RUNNING, PAUSED, DONE, FAILED }

@Serializable
data class DownloadTask(
    val id: String,
    val titleId: String,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val quality: String,
    val url: String,
    val localPath: String? = null,
    val state: DownloadState,
    val progress: Int = 0,
    val totalBytes: Long? = null,
    val savedBytes: Long = 0,
    val createdAt: Long,
)

@Serializable
data class SearchHistory(
    val query: String,
    val usedAt: Long,
)

@Serializable
data class CastMember(
    val id: Int,
    val name: String,
    val character: String? = null,
    val profilePath: String? = null,
)

@Serializable
data class DirectorInfo(
    val id: Int,
    val name: String,
    val profilePath: String? = null,
)

@Serializable
data class CollectionSummary(
    val id: Int,
    val name: String,
    val posterPath: String? = null,
    val backdropPath: String? = null,
)

@Serializable
data class TitleExtras(
    val cast: List<CastMember> = emptyList(),
    val director: DirectorInfo? = null,
    val collection: CollectionSummary? = null,
    val collectionParts: List<Title> = emptyList(),
    val directorMovies: List<Title> = emptyList(),
)

