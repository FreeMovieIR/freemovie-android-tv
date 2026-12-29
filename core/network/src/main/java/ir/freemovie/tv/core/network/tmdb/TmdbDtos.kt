package ir.freemovie.tv.core.network.tmdb

import ir.freemovie.tv.core.model.CastMember
import ir.freemovie.tv.core.model.CollectionSummary
import ir.freemovie.tv.core.model.DirectorInfo
import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.core.model.TitleType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TmdbPageDto(
    val page: Int = 1,
    val results: List<TmdbItemDto> = emptyList(),
    @SerialName("total_pages") val totalPages: Int = 1,
)

@Serializable
data class TmdbItemDto(
    val id: Int,
    @SerialName("media_type") val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    val overview: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
) {
    fun toDomain(fallbackType: TitleType): Title {
        val resolvedType = when (mediaType) {
            "tv" -> TitleType.TV
            "movie" -> TitleType.MOVIE
            else -> fallbackType
        }
        val dateStr = if (resolvedType == TitleType.TV) firstAirDate else releaseDate
        val year = dateStr?.take(4)?.toIntOrNull()
        val displayTitle = (if (resolvedType == TitleType.TV) name else title)
            ?.takeIf { it.isNotBlank() }
            ?: (if (resolvedType == TitleType.TV) originalName else originalTitle)
            ?: ""
        val enTitle = (if (resolvedType == TitleType.TV) originalName else originalTitle)
            ?.takeIf { it.isNotBlank() }
        return Title(
            tmdbId = id,
            type = resolvedType,
            title = displayTitle,
            titleEn = enTitle,
            year = year,
            posterPath = posterPath,
            backdropPath = backdropPath,
            overview = overview?.takeIf { it.isNotBlank() },
            rating = voteAverage?.takeIf { it > 0.0 },
        )
    }
}

@Serializable
data class TmdbGenreDto(val id: Int, val name: String)

@Serializable
data class TmdbExternalIdsDto(@SerialName("imdb_id") val imdbId: String? = null)

@Serializable
data class TmdbCastDto(
    val id: Int,
    val name: String = "",
    val character: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
    val order: Int = 999,
) {
    fun toDomain(): CastMember? =
        name.takeIf { it.isNotBlank() && id > 0 }?.let {
            CastMember(
                id = id,
                name = it,
                character = character?.takeIf { c -> c.isNotBlank() },
                profilePath = profilePath,
            )
        }
}

@Serializable
data class TmdbCrewDto(
    val id: Int,
    val name: String = "",
    val job: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
) {
    fun toDirector(): DirectorInfo? =
        if (job.equals("Director", ignoreCase = true) && id > 0 && name.isNotBlank()) {
            DirectorInfo(id = id, name = name, profilePath = profilePath)
        } else {
            null
        }
}

@Serializable
data class TmdbCreditsDto(
    val cast: List<TmdbCastDto> = emptyList(),
    val crew: List<TmdbCrewDto> = emptyList(),
)

@Serializable
data class TmdbBelongsToCollectionDto(
    val id: Int,
    val name: String = "",
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
) {
    fun toDomain(): CollectionSummary? =
        if (id > 0 && name.isNotBlank()) {
            CollectionSummary(id = id, name = name, posterPath = posterPath, backdropPath = backdropPath)
        } else {
            null
        }
}

@Serializable
data class TmdbCollectionDto(
    val id: Int,
    val name: String = "",
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    val parts: List<TmdbItemDto> = emptyList(),
)

@Serializable
data class TmdbPersonCrewCreditDto(
    val id: Int,
    val title: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    val overview: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    val job: String? = null,
    val popularity: Double = 0.0,
) {
    fun toDomain(): Title? {
        if (id <= 0 || !job.equals("Director", ignoreCase = true)) return null
        val displayTitle = title?.takeIf { it.isNotBlank() } ?: originalTitle?.takeIf { it.isNotBlank() } ?: return null
        return Title(
            tmdbId = id,
            type = TitleType.MOVIE,
            title = displayTitle,
            titleEn = originalTitle?.takeIf { it.isNotBlank() },
            year = releaseDate?.take(4)?.toIntOrNull(),
            posterPath = posterPath,
            backdropPath = backdropPath,
            overview = overview?.takeIf { it.isNotBlank() },
            rating = voteAverage?.takeIf { it > 0.0 },
        )
    }
}

@Serializable
data class TmdbPersonMovieCreditsDto(
    val crew: List<TmdbPersonCrewCreditDto> = emptyList(),
)

@Serializable
data class TmdbDetailDto(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    val overview: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    val genres: List<TmdbGenreDto> = emptyList(),
    val runtime: Int? = null,
    @SerialName("number_of_seasons") val numberOfSeasons: Int? = null,
    @SerialName("external_ids") val externalIds: TmdbExternalIdsDto? = null,
    val credits: TmdbCreditsDto? = null,
    @SerialName("belongs_to_collection") val belongsToCollection: TmdbBelongsToCollectionDto? = null,
) {
    fun toDomain(type: TitleType): Title {
        val dateStr = if (type == TitleType.TV) firstAirDate else releaseDate
        val displayTitle = (if (type == TitleType.TV) name else title)
            ?.takeIf { it.isNotBlank() }
            ?: (if (type == TitleType.TV) originalName else originalTitle)
            ?: ""
        val enTitle = (if (type == TitleType.TV) originalName else originalTitle)
            ?.takeIf { it.isNotBlank() }
        return Title(
            tmdbId = id,
            imdbId = externalIds?.imdbId?.takeIf { it.isNotBlank() },
            type = type,
            title = displayTitle,
            titleEn = enTitle,
            year = dateStr?.take(4)?.toIntOrNull(),
            posterPath = posterPath,
            backdropPath = backdropPath,
            overview = overview?.takeIf { it.isNotBlank() },
            rating = voteAverage?.takeIf { it > 0.0 },
            genres = genres.map { it.name },
            runtimeMinutes = runtime,
            seasonsCount = numberOfSeasons,
        )
    }
}
