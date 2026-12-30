package ir.freemovie.tv.remote

import ir.freemovie.tv.core.database.MyListEntity
import ir.freemovie.tv.core.database.TitleEntity
import ir.freemovie.tv.core.database.WatchProgressEntity

object RemoteSyncMerger {
    fun mergeProgress(
        local: List<RemoteSyncProgressDto>,
        remote: List<RemoteSyncProgressDto>,
    ): List<RemoteSyncProgressDto> {
        val map = LinkedHashMap<String, RemoteSyncProgressDto>()
        for (item in local) {
            if (item.titleId.isNotBlank()) {
                map[item.titleId] = item
            }
        }
        for (item in remote) {
            if (item.titleId.isBlank()) continue
            val existing = map[item.titleId]
            if (existing == null || item.updatedAt > existing.updatedAt) {
                map[item.titleId] = item
            } else if (item.updatedAt == existing.updatedAt && item.positionSeconds > existing.positionSeconds) {
                map[item.titleId] = item
            }
        }
        return map.values.sortedByDescending { it.updatedAt }
    }

    fun mergeMyList(
        local: List<RemoteSyncMyListDto>,
        remote: List<RemoteSyncMyListDto>,
    ): List<RemoteSyncMyListDto> {
        val map = LinkedHashMap<String, RemoteSyncMyListDto>()
        for (item in local) {
            if (item.titleId.isNotBlank()) {
                map[item.titleId] = item
            }
        }
        for (item in remote) {
            if (item.titleId.isBlank()) continue
            val existing = map[item.titleId]
            if (existing == null || item.addedAt > existing.addedAt) {
                map[item.titleId] = item
            }
        }
        return map.values.sortedByDescending { it.addedAt }
    }

    fun mergeTitles(
        local: List<RemoteSyncTitleDto>,
        remote: List<RemoteSyncTitleDto>,
    ): List<RemoteSyncTitleDto> {
        val map = LinkedHashMap<Int, RemoteSyncTitleDto>()
        for (item in local) {
            if (item.tmdbId > 0) map[item.tmdbId] = item
        }
        for (item in remote) {
            if (item.tmdbId <= 0) continue
            val existing = map[item.tmdbId]
            if (existing == null || item.updatedAt > existing.updatedAt) {
                map[item.tmdbId] = item
            }
        }
        return map.values.sortedByDescending { it.updatedAt }
    }

    fun WatchProgressEntity.toSyncDto() = RemoteSyncProgressDto(
        titleId = titleId,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        positionSeconds = positionSeconds,
        durationSeconds = durationSeconds,
        updatedAt = updatedAt,
    )

    fun RemoteSyncProgressDto.toEntity() = WatchProgressEntity(
        titleId = titleId,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        positionSeconds = positionSeconds.coerceAtLeast(0L),
        durationSeconds = durationSeconds.coerceAtLeast(0L),
        updatedAt = updatedAt,
    )

    fun MyListEntity.toSyncDto() = RemoteSyncMyListDto(
        titleId = titleId,
        addedAt = addedAt,
    )

    fun RemoteSyncMyListDto.toEntity() = MyListEntity(
        titleId = titleId,
        addedAt = addedAt,
    )

    fun TitleEntity.toSyncDto() = RemoteSyncTitleDto(
        tmdbId = tmdbId,
        type = type,
        title = title,
        titleEn = titleEn,
        year = year,
        posterPath = posterPath,
        backdropPath = backdropPath,
        overview = overview,
        rating = rating,
        genresCsv = genresCsv,
        updatedAt = updatedAt,
    )

    fun RemoteSyncTitleDto.toEntity() = TitleEntity(
        tmdbId = tmdbId,
        type = type,
        title = title,
        titleEn = titleEn,
        year = year,
        posterPath = posterPath,
        backdropPath = backdropPath,
        overview = overview,
        rating = rating,
        genresCsv = genresCsv,
        updatedAt = updatedAt,
    )
}
