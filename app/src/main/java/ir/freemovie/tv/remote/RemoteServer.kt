package ir.freemovie.tv.remote

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import ir.freemovie.tv.core.database.MyListDao
import ir.freemovie.tv.core.database.TitleDao
import ir.freemovie.tv.core.database.WatchProgressDao
import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.core.model.TitleType
import ir.freemovie.tv.core.network.AppResult
import ir.freemovie.tv.data.CatalogRepository
import ir.freemovie.tv.remote.RemoteSyncMerger.toEntity
import ir.freemovie.tv.remote.RemoteSyncMerger.toSyncDto
import ir.freemovie.tv.stremio.StremioAddonRouter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap

class RemoteServer(
    private val context: Context,
    private val auth: RemoteAuth,
    private val catalogRepository: CatalogRepository,
    private val watchProgressDao: WatchProgressDao? = null,
    private val myListDao: MyListDao? = null,
    private val titleDao: TitleDao? = null,
    private val tvName: String = "FreeMovie TV",
    private val stremioAddonEnabled: () -> Boolean = { true },
) {
    private val stremioRouter = StremioAddonRouter(catalogRepository, stremioAddonEnabled)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fontCache = ConcurrentHashMap<Int, ByteArray>()

    @Volatile
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    @Volatile
    var port: Int = DEFAULT_PORT
        private set

    val isRunning: Boolean
        get() = serverSocket?.let { !it.isClosed } == true

    fun start(preferredPort: Int = DEFAULT_PORT): Int {
        if (isRunning) return port
        val socket = bindSocket(preferredPort)
        serverSocket = socket
        port = socket.localPort

        acceptJob = scope.launch {
            while (isActive && !socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                launch { handleClient(client) }
            }
        }
        return port
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private fun bindSocket(preferredPort: Int): ServerSocket {
        return runCatching {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(preferredPort))
            }
        }.getOrElse {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(0))
            }
        }
    }

    private suspend fun handleClient(socket: Socket) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 10_000
                val input = BufferedInputStream(s.getInputStream())
                val req = try {
                    RemoteHttpParser.readRequest(input)
                } catch (e: IllegalArgumentException) {
                    val isInvalidLength = e.message == "invalid_content_length"
                    val status = if (isInvalidLength) 400 else 413
                    val errorCode = if (isInvalidLength) "invalid_content_length" else "payload_too_large"
                    writeResponse(s, HttpResponse.json(status, json.encodeToString(RemoteErrorResponse(error = errorCode))))
                    return
                } ?: return

                val response = route(req)
                writeResponse(s, response)
            }
        }
    }

    private suspend fun route(req: ParsedHttpRequest): HttpResponse {
        if (req.method == "OPTIONS") return HttpResponse.noContent()

        if (req.method == "GET" && (req.path == "/" || req.path == "/index.html")) {
            return HttpResponse.html(RemoteWebFallback.buildHtml(tvName))
        }

        if (req.method == "GET" && req.path.startsWith("/fonts/")) {
            val fontResId = when (req.path) {
                "/fonts/vazirmatn-regular.ttf" -> ir.freemovie.tv.core.designsystem.R.font.vazirmatn_regular
                "/fonts/vazirmatn-medium.ttf" -> ir.freemovie.tv.core.designsystem.R.font.vazirmatn_medium
                "/fonts/vazirmatn-semibold.ttf" -> ir.freemovie.tv.core.designsystem.R.font.vazirmatn_semibold
                "/fonts/vazirmatn-bold.ttf" -> ir.freemovie.tv.core.designsystem.R.font.vazirmatn_bold
                else -> null
            }
            if (fontResId != null) {
                val bytes = fontCache[fontResId] ?: runCatching {
                    context.resources.openRawResource(fontResId).use { it.readBytes() }
                }.getOrNull()?.also { fontCache[fontResId] = it }
                if (bytes != null) {
                    return HttpResponse.binary(
                        contentType = "font/ttf",
                        bytes = bytes,
                        extraHeaders = mapOf("Cache-Control" to "public, max-age=31536000, immutable"),
                    )
                }
            }
            return HttpResponse.json(404, json.encodeToString(RemoteErrorResponse(error = "font_not_found")))
        }

        if (req.method == "GET" && req.path == "/api/v1/health") {
            return HttpResponse.json(200, json.encodeToString(RemoteHealthResponse(name = tvName)))
        }

        // Public read-only Stremio Addon Protocol v3 routes (CORS * enabled, no pairing token required)
        if (stremioRouter.canHandle(req)) {
            return stremioRouter.handle(req)
        }

        if (req.method == "POST" && req.path == "/api/v1/pair") {
            if (auth.isLockedOut()) {
                return HttpResponse.json(429, json.encodeToString(RemotePairResponse(ok = false, error = "too_many_attempts")))
            }
            val body = runCatching { json.decodeFromString<RemotePairRequest>(req.body) }.getOrNull()
                ?: return HttpResponse.json(400, json.encodeToString(RemoteErrorResponse(error = "invalid_json")))
            val token = auth.pair(body.pin, body.deviceName)
                ?: return HttpResponse.json(
                    if (auth.isLockedOut()) 429 else 401,
                    json.encodeToString(RemotePairResponse(ok = false, error = if (auth.isLockedOut()) "too_many_attempts" else "invalid_pin")),
                )
            RemoteCommandBus.updateStatus(
                RemoteCommandBus.status.value.copy(pairedCount = auth.pairedCount),
            )
            return HttpResponse.json(200, json.encodeToString(RemotePairResponse(ok = true, token = token, tvName = tvName)))
        }

        // Everything below requires pairing token via header only (never query string)
        val token = req.header("X-FM-Token")
        if (!auth.isAuthorized(token)) {
            return HttpResponse.json(401, json.encodeToString(RemoteErrorResponse(error = "unauthorized")))
        }

        return when {
            req.method == "GET" && req.path == "/api/v1/state" -> handleGetState()
            req.method == "POST" && req.path == "/api/v1/dpad" -> handleDpad(req)
            req.method == "POST" && req.path == "/api/v1/navigate" -> handleNavigate(req)
            req.method == "POST" && req.path == "/api/v1/text" -> handleText(req)
            req.method == "POST" && req.path == "/api/v1/subtitle" -> handleSubtitleUpload(req)
            req.method == "POST" && req.path == "/api/v1/playback" -> handlePlayback(req)
            req.method == "POST" && req.path == "/api/v1/cast" -> handleCast(req)
            req.method == "GET" && req.path == "/api/v1/queue" -> HttpResponse.json(200, json.encodeToString(RemoteQueueResponse(ok = true, items = RemoteCommandBus.queue.value)))
            req.method == "POST" && req.path == "/api/v1/queue" -> handleQueueModify(req)
            req.method == "GET" && req.path == "/api/v1/catalog/trending" -> handleTrending()
            req.method == "GET" && req.path == "/api/v1/catalog/search" -> handleSearch(req)
            req.method == "GET" && req.path == "/api/v1/catalog/links" -> handleLinks(req)
            req.method == "GET" && req.path == "/api/v1/sync/snapshot" -> handleSyncSnapshot()
            req.method == "POST" && req.path == "/api/v1/sync/merge" -> handleSyncMerge(req)
            req.method == "GET" && req.path == "/api/v1/apps" -> handleGetApps()
            req.method == "POST" && req.path == "/api/v1/apps/launch" -> handleLaunchApp(req)
            else -> HttpResponse.json(404, json.encodeToString(RemoteErrorResponse(error = "not_found")))
        }
    }

    private fun handleGetState(): HttpResponse {
        val vol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
        val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
        val muted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            audioManager?.isStreamMute(AudioManager.STREAM_MUSIC) ?: (vol == 0)
        } else {
            vol == 0
        }
        val state = RemoteStateResponse(
            ok = true,
            tvName = tvName,
            route = RemoteCommandBus.currentRoute.value,
            volume = vol,
            maxVolume = maxVol,
            isMuted = muted,
            nowPlaying = RemoteCommandBus.nowPlaying.value,
            queue = RemoteCommandBus.queue.value,
            appVersion = ir.freemovie.tv.BuildConfig.VERSION_NAME,
        )
        return HttpResponse.json(200, json.encodeToString(state))
    }

    private fun handleDpad(req: ParsedHttpRequest): HttpResponse {
        val body = runCatching { json.decodeFromString<RemoteDpadRequest>(req.body) }.getOrNull()
            ?: return HttpResponse.json(400, json.encodeToString(RemoteErrorResponse(error = "invalid_json")))
        val key = body.key.trim().lowercase()
        if (key !in VALID_DPAD_KEYS) {
            return HttpResponse.json(400, json.encodeToString(RemoteErrorResponse(error = "invalid_key")))
        }
        RemoteCommandBus.emit(RemoteUiEvent.Dpad(key))
        return HttpResponse.json(200, json.encodeToString(RemoteOkResponse()))
    }

    private fun handleNavigate(req: ParsedHttpRequest): HttpResponse {
        val body = runCatching { json.decodeFromString<RemoteNavigateRequest>(req.body) }.getOrNull()
            ?: return HttpResponse.json(400, json.encodeToString(RemoteErrorResponse(error = "invalid_json")))
        val route = body.route.trim().lowercase()
        if (route !in VALID_ROUTES) {
            return HttpResponse.json(400, json.encodeToString(RemoteErrorResponse(error = "invalid_route")))
        }
        RemoteCommandBus.emit(RemoteUiEvent.Navigate(route))
        return HttpResponse.json(200, json.encodeToString(RemoteOkResponse()))
    }

    private fun handleText(req: ParsedHttpRequest): HttpResponse {
        val body = runCatching { json.decodeFromString<RemoteTextRequest>(req.body) }.getOrNull()
            ?: return HttpResponse.json(400, json.encodeToString(RemoteErrorResponse(error = "invalid_json")))
        RemoteCommandBus.emit(RemoteUiEvent.TextInput(body.text.take(200), body.submit, body.keyAction?.lowercase()))
        return HttpResponse.json(200, json.encodeToString(RemoteOkResponse()))
    }

    private fun handleSubtitleUpload(req: ParsedHttpRequest): HttpResponse {
        val body = runCatching { json.decodeFromString<RemoteSubtitleUploadRequest>(req.body) }.getOrNull()
            ?: return HttpResponse.json(400, json.encodeToString(RemoteErrorResponse(error = "invalid_json")))
        if (body.content.isBlank()) {
            return HttpResponse.json(400, json.encodeToString(RemoteErrorResponse(error = "empty_subtitle")))
        }
        val safeName = body.name.trim().ifBlank { "remote.srt" }.take(80)
        val safeSlot = if (body.slot.equals("secondary", ignoreCase = true)) "secondary" else "primary"
        RemoteCommandBus.emit(RemoteUiEvent.SubtitleUpload(safeName, body.content, safeSlot))
        return HttpResponse.json(200, json.encodeToString(RemoteOkResponse(message = safeName)))
    }

    private fun handleQueueModify(req: ParsedHttpRequest): HttpResponse {
        val body = runCatching { json.decodeFromString<RemoteQueueModifyRequest>(req.body) }.getOrNull()
            ?: return HttpResponse.json(400, json.encodeToString(RemoteErrorResponse(error = "invalid_json")))
        when (body.action.lowercase()) {
            "add" -> body.item?.let { RemoteCommandBus.addToQueue(it) }
            "remove" -> if (body.id.isNotBlank()) RemoteCommandBus.removeFromQueue(body.id)
            "clear" -> RemoteCommandBus.clearQueue()
            "play_next" -> {
                val next = RemoteCommandBus.popNextQueueItem()
                if (next != null) {
                    RemoteCommandBus.emit(
                        RemoteUiEvent.Cast(
                            RemoteCastRequest(
                                type = next.type,
                                tmdbId = next.tmdbId,
                                title = next.title,
                                url = next.url,
                                season = next.season,
                                episode = next.episode,
                            ),
                        ),
                    )
                }
            }
        }
        return HttpResponse.json(200, json.encodeToString(RemoteQueueResponse(ok = true, items = RemoteCommandBus.queue.value)))
    }

    private fun handlePlayback(req: ParsedHttpRequest): HttpResponse {
        val body = runCatching { json.decodeFromString<RemotePlaybackRequest>(req.body) }.getOrNull()
            ?: return HttpResponse.json(400, json.encodeToString(RemoteErrorResponse(error = "invalid_json")))
        val action = body.action.trim().lowercase()
        when (action) {
            "volume_up" -> audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            "volume_down" -> audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            "mute_toggle" -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI)
                } else {
                    audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI)
                }
            }
            "volume_set" -> {
                val targetPct = body.valueInt?.coerceIn(0, 100)
                    ?: return HttpResponse.json(400, json.encodeToString(RemoteErrorResponse(error = "missing_volume")))
                val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15
                val target = kotlin.math.round((targetPct / 100f) * maxVol).toInt().coerceIn(0, maxVol)
                audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
            }
            else -> RemoteCommandBus.emit(RemoteUiEvent.Playback(body.copy(action = action)))
        }
        return HttpResponse.json(200, json.encodeToString(RemoteOkResponse()))
    }

    private fun handleCast(req: ParsedHttpRequest): HttpResponse {
        val body = runCatching { json.decodeFromString<RemoteCastRequest>(req.body) }.getOrNull()
            ?: return HttpResponse.json(400, json.encodeToString(RemoteErrorResponse(error = "invalid_json")))
        val hasUrl = body.url.isNotBlank() && (body.url.startsWith("http://") || body.url.startsWith("https://"))
        val hasTitle = body.tmdbId > 0
        if (!hasUrl && !hasTitle) {
            return HttpResponse.json(400, json.encodeToString(RemoteErrorResponse(error = "invalid_cast_target")))
        }
        RemoteCommandBus.emit(RemoteUiEvent.Cast(body))
        return HttpResponse.json(200, json.encodeToString(RemoteOkResponse()))
    }

    private suspend fun handleTrending(): HttpResponse {
        return when (val res = catalogRepository.loadHomeCatalog(forceRefresh = false)) {
            is AppResult.Success -> {
                val items = (res.data.trendingMovies + res.data.trendingTv + res.data.nowPlaying)
                    .distinctBy { it.key }
                    .take(40)
                    .map { it.toRemoteDto() }
                HttpResponse.json(200, json.encodeToString(RemoteCatalogResponse(ok = true, items = items)))
            }
            is AppResult.Failure -> {
                val fallback = catalogRepository.getRecentCachedTitles(40).map { it.toRemoteDto() }
                HttpResponse.json(
                    200,
                    json.encodeToString(RemoteCatalogResponse(ok = fallback.isNotEmpty(), items = fallback, error = if (fallback.isEmpty()) "unavailable" else "")),
                )
            }
        }
    }

    private suspend fun handleSearch(req: ParsedHttpRequest): HttpResponse {
        val q = req.queryParams["q"].orEmpty().trim()
        if (q.length < 2) {
            return HttpResponse.json(200, json.encodeToString(RemoteCatalogResponse(ok = true, items = emptyList())))
        }
        return when (val res = catalogRepository.search(q)) {
            is AppResult.Success -> {
                HttpResponse.json(200, json.encodeToString(RemoteCatalogResponse(ok = true, items = res.data.map { it.toRemoteDto() })))
            }
            is AppResult.Failure -> {
                HttpResponse.json(200, json.encodeToString(RemoteCatalogResponse(ok = false, error = "search_failed")))
            }
        }
    }

    private suspend fun handleLinks(req: ParsedHttpRequest): HttpResponse {
        val typeRaw = req.queryParams["type"].orEmpty().lowercase()
        val type = if (typeRaw == "tv") TitleType.TV else TitleType.MOVIE
        val tmdbId = req.queryParams["tmdbId"]?.toIntOrNull()?.takeIf { it > 0 }
            ?: return HttpResponse.json(400, json.encodeToString(RemoteErrorResponse(error = "invalid_tmdb_id")))

        return when (val res = catalogRepository.loadTitleDetails(type, tmdbId, forceRefreshLinks = false)) {
            is AppResult.Success -> {
                val bundle = res.data
                val links = bundle.links.map {
                    RemoteLinkDto(quality = it.quality, hint = it.hint.orEmpty(), size = it.size, url = it.url)
                }
                val seasons = bundle.seasons.map { s ->
                    RemoteSeasonDto(
                        number = s.seasonNumber,
                        episodes = s.episodes.map { ep ->
                            RemoteEpisodeDto(
                                number = ep.number,
                                title = ep.name,
                                links = ep.url?.takeIf { it.isNotBlank() }?.let { epUrl ->
                                    listOf(
                                        RemoteLinkDto(
                                            quality = "auto",
                                            hint = "",
                                            size = ep.size,
                                            url = epUrl,
                                        ),
                                    )
                                }.orEmpty(),
                            )
                        },
                    )
                }
                HttpResponse.json(
                    200,
                    json.encodeToString(
                        RemoteLinksResponse(
                            ok = true,
                            tmdbId = tmdbId,
                            type = type.name.lowercase(),
                            title = bundle.title.title,
                            links = links,
                            seasons = seasons,
                        ),
                    ),
                )
            }
            is AppResult.Failure -> {
                HttpResponse.json(
                    200,
                    json.encodeToString(RemoteLinksResponse(ok = false, tmdbId = tmdbId, type = type.name.lowercase(), error = "links_unavailable")),
                )
            }
        }
    }

    private suspend fun buildSyncSnapshot(): RemoteSyncSnapshotResponse {
        val progress = watchProgressDao?.observeAll()?.first()?.map { it.toSyncDto() }.orEmpty()
        val myList = myListDao?.observeAll()?.first()?.map { it.toSyncDto() }.orEmpty()
        val titleIds = (progress.map { it.titleId } + myList.map { it.titleId })
            .mapNotNull { it.split(":").getOrNull(1)?.toIntOrNull() }
            .distinct()
        val titles = titleIds.mapNotNull { tmdbId ->
            titleDao?.getById(tmdbId)?.toSyncDto()
        }
        return RemoteSyncSnapshotResponse(
            ok = true,
            progress = progress,
            myList = myList,
            titles = titles,
            syncedAtMs = System.currentTimeMillis(),
        )
    }

    private suspend fun handleSyncSnapshot(): HttpResponse {
        val snapshot = runCatching { buildSyncSnapshot() }.getOrElse {
            return HttpResponse.json(500, json.encodeToString(RemoteSyncSnapshotResponse(ok = false, error = "sync_failed")))
        }
        return HttpResponse.json(200, json.encodeToString(snapshot))
    }

    private suspend fun handleSyncMerge(req: ParsedHttpRequest): HttpResponse {
        val body = runCatching { json.decodeFromString<RemoteSyncMergeRequest>(req.body) }.getOrNull()
            ?: return HttpResponse.json(400, json.encodeToString(RemoteErrorResponse(error = "invalid_json")))
        return runCatching {
            val localProgress = watchProgressDao?.observeAll()?.first()?.map { it.toSyncDto() }.orEmpty()
            val localMyList = myListDao?.observeAll()?.first()?.map { it.toSyncDto() }.orEmpty()
            val mergedProgress = RemoteSyncMerger.mergeProgress(localProgress, body.progress)
            val mergedMyList = RemoteSyncMerger.mergeMyList(localMyList, body.myList)

            if (body.titles.isNotEmpty() && titleDao != null) {
                val safeTitles = body.titles.filter { it.tmdbId > 0 && it.title.isNotBlank() }.take(300)
                if (safeTitles.isNotEmpty()) {
                    titleDao.upsertAll(safeTitles.map { it.toEntity() })
                }
            }
            watchProgressDao?.let { dao ->
                for (item in mergedProgress.take(300)) {
                    dao.upsert(item.toEntity())
                }
            }
            myListDao?.let { dao ->
                for (item in mergedMyList.take(300)) {
                    dao.add(item.toEntity())
                }
            }
            val response = buildSyncSnapshot()
            HttpResponse.json(200, json.encodeToString(response))
        }.getOrElse {
            HttpResponse.json(500, json.encodeToString(RemoteSyncSnapshotResponse(ok = false, error = "merge_failed")))
        }
    }

    private fun Title.toRemoteDto(): RemoteTitleDto = RemoteTitleDto(
        tmdbId = tmdbId,
        type = type.name.lowercase(),
        title = title,
        titleEn = titleEn,
        year = year,
        rating = rating,
        overview = overview,
        posterUrl = posterPath?.let { catalogRepository.config.posterUrl(it) },
        backdropUrl = backdropPath?.let { catalogRepository.config.backdropUrl(it) },
    )

    private fun writeResponse(socket: Socket, response: HttpResponse) {
        val out = socket.getOutputStream()
        out.write(response.toByteArray())
        out.flush()
    }

    private fun handleGetApps(): HttpResponse {
        val pm = context.packageManager
        val leanbackIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        val leanbackInfos = runCatching {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(leanbackIntent, PackageManager.MATCH_ALL)
        }.getOrDefault(emptyList())

        val userLauncherInfos = runCatching {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
        }.getOrDefault(emptyList()).filter { info ->
            val flags = info.activityInfo?.applicationInfo?.flags ?: 0
            (flags and ApplicationInfo.FLAG_SYSTEM) == 0 || info.activityInfo?.packageName in KNOWN_MEDIA_PACKAGES
        }

        val apps = (leanbackInfos + userLauncherInfos)
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg).ifBlank { pkg }
                val cat = if (pkg in KNOWN_MEDIA_PACKAGES || looksLikeMediaApp(pkg, label)) "media" else "other"
                RemoteTvAppDto(packageName = pkg, label = label, category = cat)
            }
            .distinctBy { it.packageName }
            .sortedWith(compareByDescending<RemoteTvAppDto> { it.category == "media" }.thenBy { it.label.lowercase() })

        return HttpResponse.json(200, json.encodeToString(RemoteAppsResponse(ok = true, apps = apps)))
    }

    private fun handleLaunchApp(req: ParsedHttpRequest): HttpResponse {
        val body = runCatching { json.decodeFromString<RemoteAppLaunchRequest>(req.body) }.getOrNull()
            ?: return HttpResponse.json(400, json.encodeToString(RemoteErrorResponse(error = "invalid_json")))

        val pkg = body.packageName.trim()
        val deepLink = body.deepLink.trim()
        val pm = context.packageManager

        val launchIntent: Intent? = when {
            deepLink.isNotEmpty() -> {
                val uri = runCatching { Uri.parse(deepLink) }.getOrNull()
                val scheme = uri?.scheme?.lowercase()
                if (uri == null || scheme == null || scheme !in ALLOWED_DEEP_LINK_SCHEMES) {
                    return HttpResponse.json(400, json.encodeToString(RemoteErrorResponse(error = "invalid_deep_link")))
                }
                Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (pkg.isNotEmpty()) setPackage(pkg)
                }
            }
            pkg.isNotEmpty() -> {
                val resolved = pm.getLeanbackLaunchIntentForPackage(pkg)
                    ?: pm.getLaunchIntentForPackage(pkg)
                resolved?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            else -> return HttpResponse.json(400, json.encodeToString(RemoteErrorResponse(error = "missing_target")))
        }

        if (launchIntent == null) {
            return HttpResponse.json(404, json.encodeToString(RemoteErrorResponse(error = "app_not_found")))
        }

        val launched = runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)

        return if (launched) {
            HttpResponse.json(200, json.encodeToString(RemoteOkResponse(ok = true, message = "launched")))
        } else {
            HttpResponse.json(404, json.encodeToString(RemoteErrorResponse(error = "launch_failed")))
        }
    }

    private fun looksLikeMediaApp(pkg: String, label: String): Boolean {
        val hay = "$pkg $label".lowercase()
        return MEDIA_KEYWORDS.any { hay.contains(it) }
    }

    companion object {
        const val DEFAULT_PORT = 8765
        private val VALID_DPAD_KEYS = setOf("up", "down", "left", "right", "ok", "back", "home", "menu")
        private val VALID_ROUTES = setOf("home", "search", "library", "downloads", "settings", "roulette", "passport")
        private val ALLOWED_DEEP_LINK_SCHEMES = setOf("http", "https", "aparat", "filimo", "namava", "app", "lenz", "vnd.youtube")
        private val KNOWN_MEDIA_PACKAGES = setOf(
            "ir.freemovie.tv",
            "com.sabaidea.aparat.tv",
            "com.sabaidea.filimo.tv",
            "com.shatelland.namava.tv",
            "ir.filmnet.android.tv",
            "com.gapfilm.app.tv",
            "com.lenz.tv",
            "com.aslmoviez.tv",
            "tv.telewebion",
            "com.google.android.youtube.tv",
            "com.google.android.youtube.tvmusic",
            "com.google.android.videos",
            "org.videolan.vlc",
            "com.mitv.videoplayer",
        )
        private val MEDIA_KEYWORDS = listOf(
            "aparat", "filimo", "namava", "filmnet", "gapfilm", "telewebion",
            "youtube", "netflix", "plex", "kodi", "vlc", "mpv", "video", "movie", "cinema", "film", "player", "tv",
        )
    }
}
