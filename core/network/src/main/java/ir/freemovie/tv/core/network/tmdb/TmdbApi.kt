package ir.freemovie.tv.core.network.tmdb

import ir.freemovie.tv.core.network.NetworkConfig
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbApi {
    @GET("trending/movie/week")
    suspend fun trendingMovies(
        @Query("api_key") apiKey: String,
        @Query("language") language: String = NetworkConfig.TMDB_DEFAULT_LANGUAGE,
        @Query("page") page: Int = 1,
    ): TmdbPageDto

    @GET("trending/tv/week")
    suspend fun trendingTv(
        @Query("api_key") apiKey: String,
        @Query("language") language: String = NetworkConfig.TMDB_DEFAULT_LANGUAGE,
        @Query("page") page: Int = 1,
    ): TmdbPageDto

    @GET("movie/now_playing")
    suspend fun nowPlayingMovies(
        @Query("api_key") apiKey: String,
        @Query("language") language: String = NetworkConfig.TMDB_DEFAULT_LANGUAGE,
        @Query("page") page: Int = 1,
    ): TmdbPageDto

    @GET("movie/{id}")
    suspend fun movieDetail(
        @Path("id") id: Int,
        @Query("api_key") apiKey: String,
        @Query("language") language: String = NetworkConfig.TMDB_DEFAULT_LANGUAGE,
        @Query("append_to_response") append: String = "external_ids,credits,videos",
    ): TmdbDetailDto

    @GET("tv/{id}")
    suspend fun tvDetail(
        @Path("id") id: Int,
        @Query("api_key") apiKey: String,
        @Query("language") language: String = NetworkConfig.TMDB_DEFAULT_LANGUAGE,
        @Query("append_to_response") append: String = "external_ids,credits,videos",
    ): TmdbDetailDto

    @GET("search/multi")
    suspend fun searchMulti(
        @Query("query") query: String,
        @Query("api_key") apiKey: String,
        @Query("language") language: String = NetworkConfig.TMDB_DEFAULT_LANGUAGE,
        @Query("page") page: Int = 1,
    ): TmdbPageDto

    @GET("collection/{id}")
    suspend fun collection(
        @Path("id") id: Int,
        @Query("api_key") apiKey: String,
        @Query("language") language: String = NetworkConfig.TMDB_DEFAULT_LANGUAGE,
    ): TmdbCollectionDto

    @GET("person/{id}/movie_credits")
    suspend fun personMovieCredits(
        @Path("id") id: Int,
        @Query("api_key") apiKey: String,
        @Query("language") language: String = NetworkConfig.TMDB_DEFAULT_LANGUAGE,
    ): TmdbPersonMovieCreditsDto

    @GET("discover/movie")
    suspend fun discoverMovies(
        @Query("api_key") apiKey: String,
        @Query("language") language: String = NetworkConfig.TMDB_DEFAULT_LANGUAGE,
        @Query("sort_by") sortBy: String = "vote_average.desc",
        @Query("with_genres") withGenres: String? = null,
        @Query("with_runtime.lte") runtimeLte: Int? = null,
        @Query("with_runtime.gte") runtimeGte: Int? = null,
        @Query("vote_average.gte") voteAverageGte: Double? = null,
        @Query("vote_count.gte") voteCountGte: Int = 250,
        @Query("page") page: Int = 1,
    ): TmdbPageDto
}
