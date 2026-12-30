package ir.freemovie.tv.core.network

data class NetworkConfig(
    val tmdbBaseUrl: String = TMDB_BASE_URL,
    val tmdbProxyBaseUrl: String = "",
    val tmdbApiKey: String = "",
    val tmdbLanguage: String = TMDB_DEFAULT_LANGUAGE,
    val tmdbImageBaseUrl: String = TMDB_IMAGE_BASE,
    val tmdbImageProxyBaseUrl: String = TMDB_IMAGE_PROXY_BASE,
    // TODO(v0.2): move direct-links key behind a proxy
    val directLinksBaseUrl: String = DIRECT_LINKS_BASE_URL,
    val directLinksApiKey: String = "",
    val directLinksVersion: String = DIRECT_LINKS_VERSION,
) {
    val isTmdbConfigured: Boolean
        get() = tmdbApiKey.isNotBlank()

    val isDirectLinksConfigured: Boolean
        get() = directLinksBaseUrl.isNotBlank() && directLinksApiKey.isNotBlank()

    fun posterUrl(path: String?, size: String = "w500"): String? =
        path?.takeIf { it.isNotBlank() }?.let {
            val base = tmdbImageProxyBaseUrl.ifBlank { tmdbImageBaseUrl }
            "$base$size$it"
        }

    fun posterProxyUrl(path: String?, size: String = "w500"): String? =
        path?.takeIf { it.isNotBlank() }?.let { "$tmdbImageProxyBaseUrl$size$it" }

    fun backdropUrl(path: String?, size: String = "w1280"): String? =
        path?.takeIf { it.isNotBlank() }?.let {
            val base = tmdbImageProxyBaseUrl.ifBlank { tmdbImageBaseUrl }
            "$base$size$it"
        }

    fun backdropProxyUrl(path: String?, size: String = "w1280"): String? =
        path?.takeIf { it.isNotBlank() }?.let { "$tmdbImageProxyBaseUrl$size$it" }

    companion object {
        const val TMDB_BASE_URL = "https://api.themoviedb.org/3/"
        const val TMDB_PROXY_BASE_URL = "https://odd-disk-9903.armin-apple816467.workers.dev/"
        const val TMDB_DEFAULT_LANGUAGE = "fa-IR"
        const val TMDB_IMAGE_BASE = "https://image.tmdb.org/t/p/"
        const val TMDB_IMAGE_PROXY_BASE = "https://wsrv.nl/?url=image.tmdb.org/t/p/"
        const val DIRECT_LINKS_BASE_URL = "https://winappserver.com/playstore/api/"
        const val DIRECT_LINKS_VERSION = "4.5.0"
        const val USER_AGENT = "FreeMovieTV/0.2.0 (Android TV)"
    }
}
