package ir.freemovie.tv.core.network.directlinks

import ir.freemovie.tv.core.network.NetworkConfig
import retrofit2.http.GET
import retrofit2.http.Query

interface DirectLinksApi {
    @GET("search")
    suspend fun search(
        @Query("q") query: String,
        @Query("api_secret_key") apiSecretKey: String,
        @Query("version") version: String = NetworkConfig.DIRECT_LINKS_VERSION,
        @Query("sp") sp: Int = 1,
        @Query("country") country: String = "IR",
    ): DirectSearchResponse

    @GET("get_single_details")
    suspend fun details(
        @Query("type") type: String, // "movie" | "tvseries"
        @Query("id") id: String,
        @Query("api_secret_key") apiSecretKey: String,
        @Query("version") version: String = NetworkConfig.DIRECT_LINKS_VERSION,
        @Query("sp") sp: Int = 1,
        @Query("country") country: String = "IR",
    ): DirectDetailResponse
}
