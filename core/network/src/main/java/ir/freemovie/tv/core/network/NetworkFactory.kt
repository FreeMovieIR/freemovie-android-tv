package ir.freemovie.tv.core.network

import ir.freemovie.tv.core.network.directlinks.DirectLinksApi
import ir.freemovie.tv.core.network.tmdb.TmdbApi
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

object NetworkFactory {
    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun createOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", NetworkConfig.USER_AGENT)
                .header("Accept", "application/json")
                .build()
            chain.proceed(request)
        }
        .build()

    fun createTmdbApi(
        config: NetworkConfig = NetworkConfig(),
        client: OkHttpClient = createOkHttpClient(),
    ): TmdbApi {
        val proxyBase = config.tmdbProxyBaseUrl.trim().takeIf { it.isNotEmpty() }
            ?.let { if (it.endsWith("/")) it else "$it/" }
            ?.toHttpUrlOrNull()

        val tmdbClient = if (proxyBase != null) {
            client.newBuilder()
                .addInterceptor { chain ->
                    val original = chain.request()
                    val proxiedUrl = proxyBase.newBuilder()
                        .addQueryParameter("url", original.url.toString())
                        .build()
                    val proxiedRequest = original.newBuilder().url(proxiedUrl).build()
                    chain.proceed(proxiedRequest)
                }
                .build()
        } else {
            client
        }
        return tmdbApi(baseUrl = config.tmdbBaseUrl, client = tmdbClient)
    }

    fun createDirectLinksApi(
        config: NetworkConfig = NetworkConfig(),
        client: OkHttpClient = createOkHttpClient(),
    ): DirectLinksApi {
        val base = config.directLinksBaseUrl.let { if (it.endsWith("/")) it else "$it/" }
        return Retrofit.Builder()
            .baseUrl(base)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(DirectLinksApi::class.java)
    }

    fun tmdbApi(
        baseUrl: String = NetworkConfig.TMDB_BASE_URL,
        client: OkHttpClient = createOkHttpClient(),
    ): TmdbApi {
        val base = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return Retrofit.Builder()
            .baseUrl(base)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(TmdbApi::class.java)
    }
}
