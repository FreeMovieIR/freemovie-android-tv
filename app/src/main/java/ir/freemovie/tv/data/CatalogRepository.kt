package ir.freemovie.tv.data

import ir.freemovie.tv.core.database.CacheStore
import ir.freemovie.tv.core.database.CacheTtl
import ir.freemovie.tv.core.database.DownloadLinkDao
import ir.freemovie.tv.core.database.DownloadLinkEntity
import ir.freemovie.tv.core.database.TitleDao
import ir.freemovie.tv.core.database.TitleEntity
import ir.freemovie.tv.core.model.DownloadLink
import ir.freemovie.tv.core.model.Season
import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.core.model.TitleExtras
import ir.freemovie.tv.core.model.TitleType
import ir.freemovie.tv.core.network.AppError
import ir.freemovie.tv.core.network.AppResult
import ir.freemovie.tv.core.network.NetworkConfig
import ir.freemovie.tv.core.network.NetworkFactory
import ir.freemovie.tv.core.network.directlinks.DirectLinksApi
import ir.freemovie.tv.core.network.directlinks.DirectLinksParser
import ir.freemovie.tv.core.network.directlinks.TitleMatcher
import ir.freemovie.tv.core.datastore.UserPreferencesRepository
import ir.freemovie.tv.core.network.tmdb.TmdbApi
import kotlinx.coroutines.flow.first
import ir.freemovie.tv.core.network.tmdb.TmdbPageDto
import ir.freemovie.tv.core.network.withRetry
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.builtins.ListSerializer

data class HomeCatalog(
    val trendingMovies: List<Title>,
    val trendingTv: List<Title>,
    val nowPlaying: List<Title>,
    val fromCache: Boolean = false,
) {
    val isOffline: Boolean get() = fromCache
    val isEmpty: Boolean get() = trendingMovies.isEmpty() && trendingTv.isEmpty() && nowPlaying.isEmpty()
    val heroItems: List<Title> get() = (trendingMovies + trendingTv + nowPlaying).distinctBy { it.key }.take(6)
}

data class TitleDetailsBundle(
    val title: Title,
    val links: List<DownloadLink> = emptyList(),
    val seasons: List<Season> = emptyList(),
    val linksError: AppError? = null,
    val fromCache: Boolean = false,
)

class CatalogRepository(
    val config: NetworkConfig,
    private val tmdbApi: TmdbApi,
    private val directLinksApi: DirectLinksApi,
    private val cacheStore: CacheStore,
    private val titleDao: TitleDao,
    private val downloadLinkDao: DownloadLinkDao,
    private val prefsRepository: UserPreferencesRepository? = null,
) {
    private val titleListSerializer = ListSerializer(Title.serializer())
    private val linkListSerializer = ListSerializer(DownloadLink.serializer())
    private val seasonListSerializer = ListSerializer(Season.serializer())
    private val json = NetworkFactory.json

    private suspend fun tmdbLanguage(): String =
        prefsRepository?.preferences?.first()?.metadataLanguage ?: config.tmdbLanguage

    suspend fun loadHomeCatalog(forceRefresh: Boolean = false): AppResult<HomeCatalog> = coroutineScope {
        if (!config.isTmdbConfigured) {
            val cached = loadCachedHome()
            return@coroutineScope if (cached != null) {
                AppResult.Success(cached)
            } else {
                AppResult.Failure(AppError.NotConfigured)
            }
        }

        val lang = tmdbLanguage()
        val moviesDeferred = async { fetchRow("home:trending_movies:$lang", TitleType.MOVIE) { tmdbApi.trendingMovies(config.tmdbApiKey, language = lang) } }
        val tvDeferred = async { fetchRow("home:trending_tv:$lang", TitleType.TV) { tmdbApi.trendingTv(config.tmdbApiKey, language = lang) } }
        val nowPlayingDeferred = async { fetchRow("home:now_playing:$lang", TitleType.MOVIE) { tmdbApi.nowPlayingMovies(config.tmdbApiKey, language = lang) } }

        val movies = moviesDeferred.await()
        val tv = tvDeferred.await()
        val nowPlaying = nowPlayingDeferred.await()

        val allMovies = (movies as? AppResult.Success)?.data.orEmpty()
        val allTv = (tv as? AppResult.Success)?.data.orEmpty()
        val allNowPlaying = (nowPlaying as? AppResult.Success)?.data.orEmpty()

        val hasAny = allMovies.isNotEmpty() || allTv.isNotEmpty() || allNowPlaying.isNotEmpty()
        if (hasAny) {
            val toSave = (allMovies + allTv + allNowPlaying).distinctBy { it.tmdbId }
            titleDao.upsertAll(toSave.map { TitleEntity.fromDomain(it) })
            AppResult.Success(
                HomeCatalog(
                    trendingMovies = allMovies,
                    trendingTv = allTv,
                    nowPlaying = allNowPlaying,
                    fromCache = false,
                ),
            )
        } else {
            val stale = loadCachedHome()
            if (stale != null) {
                AppResult.Success(stale)
            } else {
                val firstError = listOf(movies, tv, nowPlaying)
                    .filterIsInstance<AppResult.Failure>()
                    .firstOrNull()?.error ?: AppError.Network
                AppResult.Failure(firstError)
            }
        }
    }

    private suspend fun fetchRow(
        cacheKey: String,
        defaultType: TitleType,
        call: suspend () -> TmdbPageDto,
    ): AppResult<List<Title>> {
        cacheStore.getFresh(cacheKey)?.let { cachedJson ->
            runCatching { json.decodeFromString(titleListSerializer, cachedJson) }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?.let { return AppResult.Success(it) }
        }
        return when (val res = withRetry { call() }) {
            is AppResult.Success -> {
                val mapped = res.data.results.map { it.toDomain(defaultType) }.filter { it.title.isNotBlank() }
                cacheStore.put(cacheKey, json.encodeToString(titleListSerializer, mapped), CacheTtl.CATALOG_MS)
                AppResult.Success(mapped)
            }
            is AppResult.Failure -> {
                val stale = cacheStore.getAllowStale(cacheKey)?.let {
                    runCatching { json.decodeFromString(titleListSerializer, it) }.getOrNull()
                }
                if (!stale.isNullOrEmpty()) AppResult.Success(stale) else res
            }
        }
    }

    private suspend fun loadCachedHome(): HomeCatalog? {
        val m = cacheStore.getAllowStale("home:trending_movies")?.let {
            runCatching { json.decodeFromString(titleListSerializer, it) }.getOrNull()
        }.orEmpty()
        val tv = cacheStore.getAllowStale("home:trending_tv")?.let {
            runCatching { json.decodeFromString(titleListSerializer, it) }.getOrNull()
        }.orEmpty()
        val np = cacheStore.getAllowStale("home:now_playing")?.let {
            runCatching { json.decodeFromString(titleListSerializer, it) }.getOrNull()
        }.orEmpty()
        if (m.isEmpty() && tv.isEmpty() && np.isEmpty()) return null
        return HomeCatalog(m, tv, np, fromCache = true)
    }

    suspend fun loadTitleDetails(
        type: TitleType,
        tmdbId: Int,
        forceRefreshLinks: Boolean = false,
    ): AppResult<TitleDetailsBundle> {
        val cachedEntity = titleDao.getById(tmdbId)?.toDomain()
        if (!config.isTmdbConfigured) {
            return if (cachedEntity != null) {
                val links = downloadLinkDao.getForTitle(tmdbId, type.name.lowercase()).map { it.toDomain() }
                AppResult.Success(TitleDetailsBundle(cachedEntity, links = links, fromCache = true))
            } else {
                AppResult.Failure(AppError.NotConfigured)
            }
        }

        val detailResult = withRetry {
            val dto = if (type == TitleType.MOVIE) {
                tmdbApi.movieDetail(id = tmdbId, apiKey = config.tmdbApiKey, language = tmdbLanguage())
            } else {
                tmdbApi.tvDetail(id = tmdbId, apiKey = config.tmdbApiKey, language = tmdbLanguage())
            }
            dto.toDomain(type)
        }

        val title = when (detailResult) {
            is AppResult.Success -> {
                titleDao.upsert(TitleEntity.fromDomain(detailResult.data))
                detailResult.data
            }
            is AppResult.Failure -> {
                cachedEntity ?: return AppResult.Failure(detailResult.error)
            }
        }

        val linkResult = fetchDirectLinks(title, forceRefreshLinks)
        return when (linkResult) {
            is AppResult.Success -> AppResult.Success(
                TitleDetailsBundle(
                    title = title,
                    links = linkResult.data.first,
                    seasons = linkResult.data.second,
                    fromCache = detailResult is AppResult.Failure,
                ),
            )
            is AppResult.Failure -> {
                val cachedLinks = downloadLinkDao.getForTitle(tmdbId, type.name.lowercase()).map { it.toDomain() }
                AppResult.Success(
                    TitleDetailsBundle(
                        title = title,
                        links = cachedLinks,
                        linksError = linkResult.error,
                        fromCache = detailResult is AppResult.Failure,
                    ),
                )
            }
        }
    }

    private suspend fun fetchDirectLinks(
        title: Title,
        forceRefresh: Boolean,
    ): AppResult<Pair<List<DownloadLink>, List<Season>>> {
        if (!config.isDirectLinksConfigured) {
            return AppResult.Failure(AppError.NotConfigured)
        }
        val cacheKey = if (title.type == TitleType.MOVIE) "links:${title.key}" else "seasons:${title.key}"
        if (!forceRefresh) {
            if (title.type == TitleType.MOVIE) {
                cacheStore.getFresh(cacheKey)?.let { cachedJson ->
                    runCatching { json.decodeFromString(linkListSerializer, cachedJson) }
                        .getOrNull()
                        ?.let { return AppResult.Success(it to emptyList()) }
                }
            } else {
                cacheStore.getFresh(cacheKey)?.let { cachedJson ->
                    runCatching { json.decodeFromString(seasonListSerializer, cachedJson) }
                        .getOrNull()
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { return AppResult.Success(emptyList<DownloadLink>() to it) }
                }
            }
        }

        val query = (title.titleEn ?: title.title).trim()
        return withRetry {
            val searchResp = directLinksApi.search(
                query = query,
                apiSecretKey = config.directLinksApiKey,
                version = config.directLinksVersion,
            )
            val candidates = if (title.type == TitleType.MOVIE) searchResp.movie else searchResp.tvseries
            val ranked = TitleMatcher.rankCandidates(candidates, query, title.year, limit = 4)
            val apiType = if (title.type == TitleType.MOVIE) "movie" else "tvseries"

            for (candidate in ranked) {
                val detail = directLinksApi.details(
                    type = apiType,
                    id = candidate.videosId,
                    apiSecretKey = config.directLinksApiKey,
                    version = config.directLinksVersion,
                )
                if (TitleMatcher.matchesDetail(detail, query, title.year, title.imdbId)) {
                    if (title.type == TitleType.MOVIE) {
                        val links = DirectLinksParser.extractMovieLinks(detail)
                        cacheStore.put(cacheKey, json.encodeToString(linkListSerializer, links), CacheTtl.DETAIL_MS)
                        downloadLinkDao.deleteForTitle(title.tmdbId, apiType)
                        downloadLinkDao.upsertAll(
                            links.mapIndexed { idx, l ->
                                DownloadLinkEntity(
                                    id = "${title.key}:$idx:${l.quality}",
                                    tmdbId = title.tmdbId,
                                    type = "movie",
                                    quality = l.quality,
                                    hint = l.hint,
                                    url = l.url,
                                    size = l.size,
                                    fetchedAt = System.currentTimeMillis(),
                                )
                            },
                        )
                        return@withRetry links to emptyList()
                    } else {
                        val seasons = DirectLinksParser.extractSeasons(detail)
                        if (seasons.isNotEmpty()) {
                            cacheStore.put(cacheKey, json.encodeToString(seasonListSerializer, seasons), CacheTtl.DETAIL_MS)
                        }
                        return@withRetry emptyList<DownloadLink>() to seasons
                    }
                }
            }
            emptyList<DownloadLink>() to emptyList()
        }
    }

    suspend fun search(query: String): AppResult<List<Title>> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return AppResult.Success(emptyList())
        if (!config.isTmdbConfigured) return AppResult.Failure(AppError.NotConfigured)

        val cacheKey = "search:${trimmed.lowercase()}"
        cacheStore.getFresh(cacheKey)?.let { cached ->
            runCatching { json.decodeFromString(titleListSerializer, cached) }
                .getOrNull()
                ?.let { return AppResult.Success(it) }
        }

        val lang = tmdbLanguage()
        return when (val res = withRetry { tmdbApi.searchMulti(query = trimmed, apiKey = config.tmdbApiKey, language = lang) }) {
            is AppResult.Success -> {
                val mapped = res.data.results
                    .filter { it.mediaType == "movie" || it.mediaType == "tv" }
                    .map { it.toDomain(TitleType.MOVIE) }
                    .filter { it.title.isNotBlank() }
                if (mapped.isNotEmpty()) {
                    titleDao.upsertAll(mapped.map { TitleEntity.fromDomain(it) })
                    cacheStore.put(cacheKey, json.encodeToString(titleListSerializer, mapped), CacheTtl.SEARCH_MS)
                }
                AppResult.Success(mapped)
            }
            is AppResult.Failure -> {
                val stale = cacheStore.getAllowStale(cacheKey)?.let {
                    runCatching { json.decodeFromString(titleListSerializer, it) }.getOrNull()
                }
                if (stale != null) AppResult.Success(stale) else res
            }
        }
    }

    suspend fun getCachedTitleByKey(titleKey: String): Title? {
        val id = titleKey.split(":").getOrNull(1)?.toIntOrNull() ?: return null
        return titleDao.getById(id)?.toDomain()
    }

    suspend fun getRecentCachedTitles(limit: Int = 120): List<Title> =
        titleDao.getRecent(limit).map { it.toDomain() }

    suspend fun loadTitleExtras(type: TitleType, tmdbId: Int): AppResult<TitleExtras> {
        val cacheKey = "extras:${type.name.lowercase()}:$tmdbId"
        cacheStore.getFresh(cacheKey)?.let { cached ->
            runCatching { json.decodeFromString(TitleExtras.serializer(), cached) }
                .getOrNull()
                ?.let { return AppResult.Success(it) }
        }
        if (!config.isTmdbConfigured) {
            return AppResult.Failure(AppError.NotConfigured)
        }
        return withRetry {
            val detail = if (type == TitleType.MOVIE) {
                tmdbApi.movieDetail(id = tmdbId, apiKey = config.tmdbApiKey, language = tmdbLanguage())
            } else {
                tmdbApi.tvDetail(id = tmdbId, apiKey = config.tmdbApiKey, language = tmdbLanguage())
            }
            val cast = detail.credits?.cast
                ?.sortedBy { it.order }
                ?.mapNotNull { it.toDomain() }
                ?.take(12)
                .orEmpty()
            val director = detail.credits?.crew?.firstNotNullOfOrNull { it.toDirector() }
            val collectionSummary = if (type == TitleType.MOVIE) detail.belongsToCollection?.toDomain() else null

            val collectionParts = if (collectionSummary != null) {
                runCatching {
                    tmdbApi.collection(id = collectionSummary.id, apiKey = config.tmdbApiKey, language = tmdbLanguage())
                        .parts
                        .map { it.toDomain(TitleType.MOVIE) }
                        .filter { it.title.isNotBlank() }
                        .sortedBy { it.year ?: Int.MAX_VALUE }
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }

            val directorMovies = if (director != null) {
                runCatching {
                    tmdbApi.personMovieCredits(id = director.id, apiKey = config.tmdbApiKey, language = tmdbLanguage())
                        .crew
                        .mapNotNull { dto -> dto.toDomain()?.let { it to dto.popularity } }
                        .filter { (t, _) -> t.tmdbId != tmdbId && t.posterPath != null }
                        .distinctBy { (t, _) -> t.tmdbId }
                        .sortedByDescending { (_, pop) -> pop }
                        .map { (t, _) -> t }
                        .take(10)
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }

            val extras = TitleExtras(
                cast = cast,
                director = director,
                collection = collectionSummary,
                collectionParts = collectionParts,
                directorMovies = directorMovies,
            )
            val toCache = (collectionParts + directorMovies).distinctBy { it.tmdbId }
            if (toCache.isNotEmpty()) {
                titleDao.upsertAll(toCache.map { TitleEntity.fromDomain(it) })
            }
            cacheStore.put(cacheKey, json.encodeToString(TitleExtras.serializer(), extras), CacheTtl.DETAIL_MS)
            extras
        }
    }

    suspend fun discoverMoviesForRoulette(
        withGenres: String?,
        runtimeLte: Int?,
        runtimeGte: Int?,
        voteAverageGte: Double?,
        page: Int = 1,
    ): AppResult<List<Title>> {
        if (!config.isTmdbConfigured) {
            return AppResult.Failure(AppError.NotConfigured)
        }
        val lang = tmdbLanguage()
        return when (
            val res = withRetry {
                tmdbApi.discoverMovies(
                    apiKey = config.tmdbApiKey,
                    language = lang,
                    withGenres = withGenres,
                    runtimeLte = runtimeLte,
                    runtimeGte = runtimeGte,
                    voteAverageGte = voteAverageGte,
                    page = page,
                )
            }
        ) {
            is AppResult.Success -> {
                val mapped = res.data.results
                    .map { it.toDomain(TitleType.MOVIE) }
                    .filter { it.title.isNotBlank() && it.posterPath != null }
                if (mapped.isNotEmpty()) {
                    titleDao.upsertAll(mapped.map { TitleEntity.fromDomain(it) })
                }
                AppResult.Success(mapped)
            }
            is AppResult.Failure -> res
        }
    }
}
