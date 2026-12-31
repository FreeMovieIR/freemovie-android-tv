package ir.freemovie.tv.stremio

import ir.freemovie.tv.BuildConfig
import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.core.model.TitleType
import ir.freemovie.tv.core.network.AppResult
import ir.freemovie.tv.data.CatalogRepository
import ir.freemovie.tv.remote.HttpResponse
import ir.freemovie.tv.remote.ParsedHttpRequest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class StremioAddonRouter(
    private val catalogRepository: CatalogRepository,
    private val isEnabled: () -> Boolean = { true },
) {
    fun canHandle(req: ParsedHttpRequest): Boolean {
        return req.method == "GET" && (req.path == "/stremio" || req.path.startsWith("/stremio/"))
    }

    suspend fun handle(req: ParsedHttpRequest): HttpResponse {
        if (!isEnabled()) {
            return HttpResponse.json(404, """{"error":"stremio_addon_disabled"}""")
        }
        val path = req.path.removePrefix("/stremio").trimEnd('/')
        return when {
            path.isEmpty() || path == "/manifest.json" -> HttpResponse.json(200, buildManifestJson())
            path.startsWith("/catalog/") && path.endsWith(".json") -> handleCatalog(path)
            path.startsWith("/meta/") && path.endsWith(".json") -> handleMeta(path)
            path.startsWith("/stream/") && path.endsWith(".json") -> handleStream(path)
            else -> HttpResponse.json(404, """{"error":"stremio_route_not_found"}""")
        }
    }

    private suspend fun handleCatalog(path: String): HttpResponse {
        val parts = path.removePrefix("/catalog/").removeSuffix(".json").split("/")
        if (parts.size < 2) return HttpResponse.json(200, """{"metas":[]}""")
        val type = parts[0].lowercase()
        val catalogId = parts[1]
        val home = (catalogRepository.loadHomeCatalog() as? AppResult.Success)?.data
            ?: return HttpResponse.json(200, """{"metas":[]}""")
        val items = when {
            type == "series" && catalogId == CATALOG_TRENDING -> home.trendingTv
            type == "movie" && catalogId == CATALOG_NOW_PLAYING -> home.nowPlaying
            type == "movie" && catalogId == CATALOG_TRENDING -> home.trendingMovies
            else -> emptyList()
        }
        val json = buildJsonObject {
            put("metas", buildJsonArray {
                items.forEach { add(it.toMetaPreview()) }
            })
        }.toString()
        return HttpResponse.json(200, json)
    }

    private suspend fun handleMeta(path: String): HttpResponse {
        val parts = path.removePrefix("/meta/").removeSuffix(".json").split("/")
        if (parts.size < 2) return HttpResponse.json(200, """{"meta":null}""")
        val type = parseType(parts[0])
        val tmdbId = parseTmdbId(parts[1]) ?: return HttpResponse.json(200, """{"meta":null}""")
        val bundle = (catalogRepository.loadTitleDetails(type, tmdbId) as? AppResult.Success)?.data
            ?: return HttpResponse.json(200, """{"meta":null}""")
        val metaObj = buildJsonObject {
            put("meta", bundle.title.toMetaDetail(bundle.seasons.map { it.seasonNumber }))
        }.toString()
        return HttpResponse.json(200, metaObj)
    }

    private suspend fun handleStream(path: String): HttpResponse {
        val parts = path.removePrefix("/stream/").removeSuffix(".json").split("/")
        if (parts.size < 2) return HttpResponse.json(200, """{"streams":[]}""")
        val type = parseType(parts[0])
        val rawId = parts[1]
        val tmdbId = parseTmdbId(rawId) ?: return HttpResponse.json(200, """{"streams":[]}""")
        val episodeSelector = parseEpisodeSelector(rawId)
        val bundle = (catalogRepository.loadTitleDetails(type, tmdbId) as? AppResult.Success)?.data
            ?: return HttpResponse.json(200, """{"streams":[]}""")

        val streams = buildJsonArray {
            if (type == TitleType.MOVIE) {
                bundle.links.forEach { link ->
                    if (isHttpUrl(link.url)) {
                        add(
                            buildJsonObject {
                                put("name", "FreeMovie ${link.quality}")
                                val detail = listOfNotNull(link.size, link.hint).joinToString(" · ")
                                put("title", detail.ifBlank { bundle.title.title })
                                put("url", link.url)
                            },
                        )
                    }
                }
            } else {
                val seasonNum = episodeSelector?.first
                val epNum = episodeSelector?.second
                bundle.seasons
                    .filter { seasonNum == null || it.seasonNumber == seasonNum }
                    .forEach { season ->
                        season.episodes
                            .filter { epNum == null || it.number == epNum }
                            .forEach { ep ->
                                val epUrl = ep.url
                                if (!epUrl.isNullOrBlank() && isHttpUrl(epUrl)) {
                                    add(
                                        buildJsonObject {
                                            put("name", "FreeMovie S${season.seasonNumber}E${ep.number}")
                                            put("title", listOfNotNull(ep.name.takeIf { it.isNotBlank() }, ep.size).joinToString(" · "))
                                            put("url", epUrl)
                                        },
                                    )
                                }
                            }
                    }
            }
        }
        return HttpResponse.json(200, buildJsonObject { put("streams", streams) }.toString())
    }

    private fun Title.toMetaPreview(): JsonObject = buildJsonObject {
        put("id", "$ID_PREFIX$tmdbId")
        put("type", if (type == TitleType.TV) "series" else "movie")
        put("name", title)
        posterPath?.let { put("poster", catalogRepository.config.posterUrl(it)) }
        backdropPath?.let { put("background", catalogRepository.config.backdropUrl(it)) }
        year?.let { put("releaseInfo", it.toString()) }
        overview?.let { put("description", it) }
        rating?.let { put("imdbRating", String.format(java.util.Locale.US, "%.1f", it)) }
    }

    private fun Title.toMetaDetail(seasonNumbers: List<Int>): JsonObject = buildJsonObject {
        put("id", "$ID_PREFIX$tmdbId")
        put("type", if (type == TitleType.TV) "series" else "movie")
        put("name", title)
        posterPath?.let { put("poster", catalogRepository.config.posterUrl(it)) }
        backdropPath?.let { put("background", catalogRepository.config.backdropUrl(it)) }
        year?.let { put("releaseInfo", it.toString()) }
        overview?.let { put("description", it) }
        runtimeMinutes?.let { put("runtime", "$it min") }
        rating?.let { put("imdbRating", String.format(java.util.Locale.US, "%.1f", it)) }
        if (genres.isNotEmpty()) {
            put("genres", JsonArray(genres.map { JsonPrimitive(it) }))
        }
        if (type == TitleType.TV && seasonNumbers.isNotEmpty()) {
            put("videos", buildJsonArray {})
        }
    }

    private fun buildManifestJson(): String = buildJsonObject {
        put("id", ADDON_ID)
        put("version", BuildConfig.VERSION_NAME)
        put("name", "FreeMovie TV")
        put("description", "کاتالوگ و لینک‌های مستقیم FreeMovie برای Stremio (محلی، بدون تبلیغات و رایگان)")
        put("resources", buildJsonArray {
            add(JsonPrimitive("catalog"))
            add(JsonPrimitive("meta"))
            add(JsonPrimitive("stream"))
        })
        put("types", buildJsonArray {
            add(JsonPrimitive("movie"))
            add(JsonPrimitive("series"))
        })
        put("idPrefixes", buildJsonArray {
            add(JsonPrimitive(ID_PREFIX))
        })
        put("catalogs", buildJsonArray {
            add(buildJsonObject {
                put("type", "movie")
                put("id", CATALOG_TRENDING)
                put("name", "فیری مووی — فیلم‌های ترند")
            })
            add(buildJsonObject {
                put("type", "movie")
                put("id", CATALOG_NOW_PLAYING)
                put("name", "فیری مووی — در حال اکران")
            })
            add(buildJsonObject {
                put("type", "series")
                put("id", CATALOG_TRENDING)
                put("name", "فیری مووی — سریال‌های ترند")
            })
        })
    }.toString()

    companion object {
        const val ADDON_ID = "ir.freemovie.tv.stremio.addon"
        const val ID_PREFIX = "fm:"
        const val CATALOG_TRENDING = "freemovie-trending"
        const val CATALOG_NOW_PLAYING = "freemovie-now-playing"

        internal fun parseType(raw: String): TitleType =
            if (raw.equals("series", ignoreCase = true) || raw.equals("tv", ignoreCase = true)) {
                TitleType.TV
            } else {
                TitleType.MOVIE
            }

        internal fun parseTmdbId(rawId: String): Int? {
            val cleaned = rawId.removePrefix(ID_PREFIX)
            val idPart = cleaned.substringBefore(":")
            return idPart.toIntOrNull()?.takeIf { it > 0 }
        }

        internal fun parseEpisodeSelector(rawId: String): Pair<Int, Int>? {
            val cleaned = rawId.removePrefix(ID_PREFIX)
            val segments = cleaned.split(":")
            if (segments.size < 3) return null
            val s = segments[1].toIntOrNull() ?: return null
            val e = segments[2].toIntOrNull() ?: return null
            return s to e
        }

        private fun isHttpUrl(url: String): Boolean =
            url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
    }
}
