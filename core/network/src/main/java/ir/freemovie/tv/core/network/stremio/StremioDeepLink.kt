package ir.freemovie.tv.core.network.stremio

import java.net.URLEncoder

object StremioDeepLink {
    fun detailUri(type: String, imdbId: String): String {
        val stremioType = StremioAddonClient.normalizeType(type)
        val cleanId = imdbId.trim()
        return "stremio:///detail/$stremioType/$cleanId"
    }

    fun webDetailUrl(type: String, imdbId: String): String {
        val stremioType = StremioAddonClient.normalizeType(type)
        val cleanId = imdbId.trim()
        return "https://web.stremio.com/#/detail/$stremioType/$cleanId"
    }

    fun searchUri(query: String): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8").replace("+", "%20")
        return "stremio:///search?search=$encoded"
    }

    fun webSearchUrl(query: String): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8").replace("+", "%20")
        return "https://web.stremio.com/#/search?search=$encoded"
    }

    fun addonInstallUri(manifestUrl: String): String {
        val clean = manifestUrl.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("stremio://")
        return "stremio://$clean"
    }
}
