package ir.freemovie.tv.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import ir.freemovie.tv.core.model.DownloadLink
import ir.freemovie.tv.core.model.DownloadState
import ir.freemovie.tv.core.model.DownloadTask
import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.core.model.TitleType
import ir.freemovie.tv.core.model.WatchProgress

@Entity(
    tableName = "cache",
    indices = [Index(value = ["expires_at"], name = "idx_cache_expires")],
)
data class CacheEntity(
    @PrimaryKey val key: String,
    val json: String,
    @ColumnInfo(name = "expires_at") val expiresAt: Long,
)

@Entity(tableName = "title")
data class TitleEntity(
    @PrimaryKey @ColumnInfo(name = "tmdb_id") val tmdbId: Int,
    val type: String,
    @ColumnInfo(name = "imdb_id") val imdbId: String? = null,
    val title: String,
    @ColumnInfo(name = "title_en") val titleEn: String? = null,
    val year: Int? = null,
    @ColumnInfo(name = "poster_path") val posterPath: String? = null,
    @ColumnInfo(name = "backdrop_path") val backdropPath: String? = null,
    val overview: String? = null,
    val rating: Double? = null,
    @ColumnInfo(name = "genres_csv") val genresCsv: String = "",
    @ColumnInfo(name = "runtime_minutes") val runtimeMinutes: Int? = null,
    @ColumnInfo(name = "seasons_count") val seasonsCount: Int? = null,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
) {
    fun toDomain(): Title = Title(
        tmdbId = tmdbId,
        imdbId = imdbId,
        type = if (type.equals("tv", ignoreCase = true)) TitleType.TV else TitleType.MOVIE,
        title = title,
        titleEn = titleEn,
        year = year,
        posterPath = posterPath,
        backdropPath = backdropPath,
        overview = overview,
        rating = rating,
        genres = genresCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        runtimeMinutes = runtimeMinutes,
        seasonsCount = seasonsCount,
    )

    companion object {
        fun fromDomain(title: Title, updatedAt: Long = System.currentTimeMillis()): TitleEntity =
            TitleEntity(
                tmdbId = title.tmdbId,
                type = title.type.name.lowercase(),
                imdbId = title.imdbId,
                title = title.title,
                titleEn = title.titleEn,
                year = title.year,
                posterPath = title.posterPath,
                backdropPath = title.backdropPath,
                overview = title.overview,
                rating = title.rating,
                genresCsv = title.genres.joinToString(","),
                runtimeMinutes = title.runtimeMinutes,
                seasonsCount = title.seasonsCount,
                updatedAt = updatedAt,
            )
    }
}

@Entity(
    tableName = "download_link",
    indices = [Index(value = ["tmdb_id", "type"], name = "idx_download_link_title")],
)
data class DownloadLinkEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "tmdb_id") val tmdbId: Int,
    val type: String,
    @ColumnInfo(name = "season_number") val seasonNumber: Int? = null,
    @ColumnInfo(name = "episode_number") val episodeNumber: Int? = null,
    val quality: String,
    val hint: String? = null,
    val url: String,
    val size: String? = null,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
) {
    fun toDomain(): DownloadLink = DownloadLink(
        quality = quality,
        hint = hint,
        url = url,
        size = size,
    )
}

@Entity(
    tableName = "watch_progress",
    indices = [Index(value = ["updated_at"], name = "idx_progress_updated")],
)
data class WatchProgressEntity(
    @PrimaryKey @ColumnInfo(name = "title_id") val titleId: String,
    @ColumnInfo(name = "season_number") val seasonNumber: Int? = null,
    @ColumnInfo(name = "episode_number") val episodeNumber: Int? = null,
    @ColumnInfo(name = "position_seconds") val positionSeconds: Long,
    @ColumnInfo(name = "duration_seconds") val durationSeconds: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
) {
    fun toDomain(): WatchProgress {
        val clampedPos = if (durationSeconds > 0L) positionSeconds.coerceAtMost(durationSeconds) else positionSeconds
        return WatchProgress(
            titleId = titleId,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            positionSeconds = clampedPos.coerceAtLeast(0L),
            durationSeconds = durationSeconds.coerceAtLeast(0L),
            updatedAt = updatedAt,
        )
    }

    companion object {
        fun fromDomain(progress: WatchProgress): WatchProgressEntity = WatchProgressEntity(
            titleId = progress.titleId,
            seasonNumber = progress.seasonNumber,
            episodeNumber = progress.episodeNumber,
            positionSeconds = progress.clampedPositionSeconds,
            durationSeconds = progress.durationSeconds,
            updatedAt = progress.updatedAt,
        )
    }
}

@Entity(tableName = "my_list")
data class MyListEntity(
    @PrimaryKey @ColumnInfo(name = "title_id") val titleId: String,
    @ColumnInfo(name = "added_at") val addedAt: Long,
)

@Entity(tableName = "download_task")
data class DownloadTaskEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "title_id") val titleId: String,
    @ColumnInfo(name = "season_number") val seasonNumber: Int? = null,
    @ColumnInfo(name = "episode_number") val episodeNumber: Int? = null,
    val quality: String,
    val url: String,
    @ColumnInfo(name = "local_path") val localPath: String? = null,
    val state: String,
    val progress: Int = 0,
    @ColumnInfo(name = "total_bytes") val totalBytes: Long? = null,
    @ColumnInfo(name = "saved_bytes") val savedBytes: Long = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long,
) {
    fun toDomain(): DownloadTask = DownloadTask(
        id = id,
        titleId = titleId,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        quality = quality,
        url = url,
        localPath = localPath,
        state = runCatching { DownloadState.valueOf(state) }.getOrDefault(DownloadState.QUEUED),
        progress = progress,
        totalBytes = totalBytes,
        savedBytes = savedBytes,
        createdAt = createdAt,
    )
}

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    @ColumnInfo(name = "used_at") val usedAt: Long,
)
