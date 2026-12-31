package ir.freemovie.tv.ui.player

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.media.MediaMetadata
import android.media.audiofx.LoudnessEnhancer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.provider.OpenableColumns
import android.util.TypedValue
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ir.freemovie.tv.BuildConfig
import ir.freemovie.tv.R
import ir.freemovie.tv.core.database.WatchProgressDao
import ir.freemovie.tv.core.database.WatchProgressEntity
import ir.freemovie.tv.core.datastore.UserPreferencesRepository
import ir.freemovie.tv.core.designsystem.components.FmActionButton
import ir.freemovie.tv.core.designsystem.components.FmQualityBadge
import ir.freemovie.tv.core.designsystem.components.FmSpacing
import ir.freemovie.tv.core.designsystem.components.PersianFormatters
import ir.freemovie.tv.core.designsystem.theme.FmColors
import ir.freemovie.tv.core.designsystem.theme.VazirmatnFontFamily
import ir.freemovie.tv.core.model.DownloadLink
import ir.freemovie.tv.core.model.Season
import ir.freemovie.tv.core.model.TitleType
import ir.freemovie.tv.core.model.WatchProgress
import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.core.model.TitleExtras
import ir.freemovie.tv.core.network.AppResult
import ir.freemovie.tv.data.CatalogRepository
import ir.freemovie.tv.ui.player.interactive.BandersnatchChoice
import ir.freemovie.tv.ui.player.interactive.BandersnatchEngine
import ir.freemovie.tv.ui.player.interactive.BandersnatchMoment
import ir.freemovie.tv.ui.player.interactive.ChoiceLanguage
import ir.freemovie.tv.ui.player.interactive.InteractiveChoiceOverlay
import ir.freemovie.tv.ui.player.interactive.InteractiveControlBar
import ir.freemovie.tv.remote.RemoteBookmarkDto
import ir.freemovie.tv.remote.RemoteCommandBus
import ir.freemovie.tv.remote.RemoteNowPlaying
import ir.freemovie.tv.remote.RemoteQualityDto
import ir.freemovie.tv.remote.RemoteSubStyleDto
import ir.freemovie.tv.remote.RemoteTrackDto
import ir.freemovie.tv.remote.RemoteUiEvent
import ir.freemovie.tv.remote.RemoteXrayDto
import ir.freemovie.tv.remote.TvConnectManager
import ir.freemovie.tv.tv.TvChannelsPlanner
import ir.freemovie.tv.tv.WatchNextHelper
import ir.freemovie.tv.ui.mobile.MobilePlayerGestureLayer
import ir.freemovie.tv.ui.mobile.MobilePlayerOrientationEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    titleId: String,
    title: String,
    url: String,
    seasonNumber: Int?,
    episodeNumber: Int?,
    startPositionMs: Long = 0L,
    onBack: () -> Unit = {},
    watchProgressDao: WatchProgressDao = koinInject(),
    catalogRepository: CatalogRepository = koinInject(),
    prefsRepository: UserPreferencesRepository = koinInject(),
    tvConnectManager: TvConnectManager = koinInject(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bookmarkStore = remember(context) { BookmarkStore(context) }
    val tvConnState by tvConnectManager.state.collectAsState()

    if (BuildConfig.IS_MOBILE) {
        MobilePlayerOrientationEffect()
    }

    // Active playback target (supports in-place episode & quality switching)
    var activeUrl by remember(url) { mutableStateOf(url) }
    var activeSeason by remember(seasonNumber) { mutableStateOf(seasonNumber) }
    var activeEpisode by remember(episodeNumber) { mutableStateOf(episodeNumber) }
    var seasons by remember(titleId) { mutableStateOf<List<Season>>(emptyList()) }
    var availableLinks by remember(titleId) { mutableStateOf<List<DownloadLink>>(emptyList()) }
    var autoPlayNextEnabled by remember { mutableStateOf(true) }
    var nextCountdownDismissed by remember(activeUrl) { mutableStateOf(false) }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var isEnded by remember { mutableStateOf(false) }
    var errorKind by remember { mutableStateOf<PlayerErrorKind?>(null) }

    // Auto-reconnect state
    var reconnectAttempt by remember { mutableIntStateOf(0) }
    var lastGoodPositionMs by remember { mutableLongStateOf(0L) }

    // Subtitle & styling preferences
    var subtitlesEnabled by remember { mutableStateOf(true) }
    var preferredSubLang by remember { mutableStateOf("fa") }
    var preferredAudioLang by remember { mutableStateOf("fa") }
    var subtitleSizeSp by remember { mutableIntStateOf(22) }
    var subtitleBackground by remember { mutableStateOf("semi") }
    var subtitleColor by remember { mutableStateOf("white") }
    var subtitleBottomMarginPercent by remember { mutableIntStateOf(8) }
    var subtitleDelayMs by remember { mutableIntStateOf(0) }
    var autoLangAppliedForUrl by remember { mutableStateOf("") }

    // External SRT/VTT state
    var externalSubCues by remember { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var externalSubName by remember { mutableStateOf<String?>(null) }
    var secondarySubCues by remember { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var secondarySubName by remember { mutableStateOf<String?>(null) }
    var xrayTitle by remember(titleId) { mutableStateOf<Title?>(null) }
    var xrayExtras by remember(titleId) { mutableStateOf<TitleExtras?>(null) }

    LaunchedEffect(titleId) {
        val parts = titleId.split(":")
        val type = if (parts.getOrNull(0).equals("tv", ignoreCase = true)) TitleType.TV else TitleType.MOVIE
        val tmdbId = parts.getOrNull(1)?.toIntOrNull()
        if (tmdbId != null && tmdbId > 0) {
            xrayTitle = catalogRepository.getCachedTitleByKey(titleId)
            val res = catalogRepository.loadTitleExtras(type, tmdbId)
            if (res is AppResult.Success) {
                xrayExtras = res.data
            }
        }
    }

    // Audio boost (LoudnessEnhancer)
    var audioBoostDb by remember { mutableIntStateOf(0) }
    var audioSessionId by remember { mutableIntStateOf(C.AUDIO_SESSION_ID_UNSET) }

    // Playback tuning
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var resizeMode by remember { mutableStateOf(PlayerResizeMode.FIT) }
    var videoQualityBadge by remember { mutableStateOf<String?>(null) }

    // Sleep timer state
    var sleepEndEpochMs by remember { mutableLongStateOf(0L) }
    var sleepTriggeredNotice by remember { mutableStateOf(false) }

    // Time & progress state
    var positionMs by remember { mutableLongStateOf(0L) }

    // Interactive branching engine (Black Mirror: Bandersnatch, tmdbId 569547)
    val isBandersnatch = remember(titleId) {
        val id = titleId.substringAfter(":").toIntOrNull() ?: 0
        titleId.startsWith("movie:") && BandersnatchEngine.isBandersnatch(id)
    }
    val interactiveEngine = remember(isBandersnatch) {
        if (!isBandersnatch) null
        else runCatching {
            val raw = context.assets.open(BandersnatchEngine.ASSET_FILE_NAME)
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            BandersnatchEngine.fromJson(raw)
        }.getOrNull()
    }
    var interactiveEnabled by remember(isBandersnatch) { mutableStateOf(isBandersnatch) }
    var interactiveChoiceLang by remember { mutableStateOf(ChoiceLanguage.PERSIAN) }
    var activeSegmentId by remember { mutableStateOf<String?>(null) }
    var lastInteractiveSegmentId by remember { mutableStateOf<String?>(null) }
    var lastInteractiveTickMs by remember { mutableLongStateOf(0L) }
    var activeInteractiveMoment by remember { mutableStateOf<BandersnatchMoment?>(null) }
    var pendingInteractiveChoice by remember { mutableStateOf<BandersnatchChoice?>(null) }
    var interactiveProgress by remember { mutableFloatStateOf(1f) }
    var interactivePhoneDigits by remember { mutableStateOf("") }
    var bufferedPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Bookmarks state
    val bookmarkKey = remember(titleId, activeSeason, activeEpisode) {
        bookmarkStore.keyFor(titleId, activeSeason, activeEpisode)
    }
    var bookmarks by remember(bookmarkKey) { mutableStateOf(bookmarkStore.getAll(bookmarkKey)) }
    var transientNotice by remember { mutableStateOf<String?>(null) }
    var transientNoticeAt by remember { mutableLongStateOf(0L) }

    // UI visibility state
    var controlsVisible by remember { mutableStateOf(true) }
    var screenLocked by remember { mutableStateOf(false) }
    var showUnlockPill by remember { mutableStateOf(false) }
    var activePanel by remember { mutableStateOf(PlayerPanelType.NONE) }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Tracks & telemetry
    var subtitleTracks by remember { mutableStateOf<List<PlayerTrackOption>>(emptyList()) }
    var audioTracks by remember { mutableStateOf<List<PlayerTrackOption>>(emptyList()) }
    var sanitizedEmbeddedCues by remember { mutableStateOf<List<Cue>>(emptyList()) }
    var telemetry by remember {
        mutableStateOf(PlaybackTelemetry(null, null, null, null, null, 0L))
    }

    // Resume prompt state
    var resumePositionMs by remember { mutableLongStateOf(0L) }
    var showResumePrompt by remember { mutableStateOf(false) }

    // Floating seek HUD state
    var seekHudDeltaMs by remember { mutableLongStateOf(0L) }
    var seekHudTargetMs by remember { mutableLongStateOf(0L) }
    var seekHudVisible by remember { mutableStateOf(false) }
    var seekHudTimestamp by remember { mutableLongStateOf(0L) }

    // Center play/pause pulse state
    var pulseIsPlaying by remember { mutableStateOf(true) }
    var pulseVisible by remember { mutableStateOf(false) }
    var pulseTimestamp by remember { mutableLongStateOf(0L) }

    val playPauseFocusRequester = remember { FocusRequester() }
    val rootFocusRequester = remember { FocusRequester() }
    val resumeFocusRequester = remember { FocusRequester() }
    val retryFocusRequester = remember { FocusRequester() }
    val replayFocusRequester = remember { FocusRequester() }

    val isSeries = titleId.startsWith("tv:")
    val nextEpisode = remember(seasons, activeSeason, activeEpisode, activeUrl) {
        PlayerLogic.findNextEpisode(seasons, activeSeason, activeEpisode, activeUrl)
    }

    val remainingMs = PlayerLogic.calculateRemainingMs(positionMs, durationMs)
    val remainingSec = remainingMs / 1000L
    val showNextEpisodePrompt = nextEpisode != null &&
        autoPlayNextEnabled &&
        !nextCountdownDismissed &&
        errorKind == null &&
        ((durationMs > 60_000L && remainingSec in 1L..PlayerLogic.NEXT_EPISODE_PROMPT_SECONDS) || isEnded)

    val showSkipIntroButton = PlayerLogic.shouldShowSkipIntro(isSeries, positionMs, durationMs) &&
        !showNextEpisodePrompt &&
        errorKind == null &&
        !isEnded &&
        activePanel == PlayerPanelType.NONE

    val activeExternalCueText = remember(externalSubCues, positionMs, subtitleDelayMs, subtitlesEnabled) {
        if (subtitlesEnabled && externalSubCues.isNotEmpty()) {
            ExternalSubtitleEngine.findActiveCue(externalSubCues, positionMs, subtitleDelayMs)
        } else {
            null
        }
    }

    val activeSecondaryCueText = remember(secondarySubCues, positionMs, subtitleDelayMs, subtitlesEnabled) {
        if (subtitlesEnabled && secondarySubCues.isNotEmpty()) {
            ExternalSubtitleEngine.findActiveCue(secondarySubCues, positionMs, subtitleDelayMs)
        } else {
            null
        }
    }

    val subtitleLabel = when {
        activeSeason != null && activeEpisode != null ->
            "${stringResource(R.string.detail_season_label, PersianFormatters.formatNumber(activeSeason!!))}، ${stringResource(R.string.detail_episode_label, PersianFormatters.formatNumber(activeEpisode!!))}"
        activeSeason != null ->
            stringResource(R.string.detail_season_label, PersianFormatters.formatNumber(activeSeason!!))
        activeEpisode != null ->
            stringResource(R.string.detail_episode_label, PersianFormatters.formatNumber(activeEpisode!!))
        else -> null
    }

    // ExoPlayer with decoder fallback enabled for older Android TV boxes (API 23-28)
    val exoPlayer = remember {
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
        ExoPlayer.Builder(context, renderersFactory)
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(activeUrl)))
                if (startPositionMs > 0L) {
                    seekTo(startPositionMs)
                }
                prepare()
                playWhenReady = true
            }
    }

    // External SRT / WebVTT document picker
    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val parsed = withContext(Dispatchers.IO) {
                    runCatching {
                        val content = context.contentResolver.openInputStream(uri)
                            ?.bufferedReader(Charsets.UTF_8)
                            ?.use { it.readText() }
                            .orEmpty()
                        val displayName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                            ?: uri.lastPathSegment
                            ?: "subtitle.srt"
                        SubtitleSanitizer.stripForTrackLabel(displayName).ifBlank { "subtitle.srt" } to ExternalSubtitleEngine.parse(content)
                    }.getOrNull()
                }
                if (parsed != null && parsed.second.isNotEmpty()) {
                    externalSubName = parsed.first
                    externalSubCues = parsed.second
                    subtitlesEnabled = true
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                    transientNotice = parsed.first
                    transientNoticeAt = System.currentTimeMillis()
                }
            }
        }
    }

    val secondarySubtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val parsed = withContext(Dispatchers.IO) {
                    runCatching {
                        val content = context.contentResolver.openInputStream(uri)
                            ?.bufferedReader(Charsets.UTF_8)
                            ?.use { it.readText() }
                            .orEmpty()
                        val displayName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                            ?: uri.lastPathSegment
                            ?: "secondary.srt"
                        SubtitleSanitizer.stripForTrackLabel(displayName).ifBlank { "secondary.srt" } to ExternalSubtitleEngine.parse(content)
                    }.getOrNull()
                }
                if (parsed != null && parsed.second.isNotEmpty()) {
                    secondarySubName = parsed.first
                    secondarySubCues = parsed.second
                    subtitlesEnabled = true
                    transientNotice = parsed.first
                    transientNoticeAt = System.currentTimeMillis()
                }
            }
        }
    }

    fun showNotice(message: String) {
        transientNotice = message
        transientNoticeAt = System.currentTimeMillis()
    }

    fun saveProgressNow() {
        val posSec = (exoPlayer.currentPosition / 1000L).coerceAtLeast(0L)
        val durSec = (exoPlayer.duration / 1000L).coerceAtLeast(0L)
        val now = System.currentTimeMillis()
        val clampedPos = posSec.coerceAtMost(if (durSec > 0) durSec else posSec)
        scope.launch {
            watchProgressDao.upsert(
                WatchProgressEntity(
                    titleId = titleId,
                    seasonNumber = activeSeason,
                    episodeNumber = activeEpisode,
                    positionSeconds = clampedPos,
                    durationSeconds = durSec,
                    updatedAt = now,
                ),
            )
            if (!BuildConfig.IS_MOBILE) {
                catalogRepository.getCachedTitleByKey(titleId)?.let { cachedTitle ->
                    WatchNextHelper.publish(
                        context = context,
                        title = cachedTitle,
                        progress = WatchProgress(
                            titleId = titleId,
                            seasonNumber = activeSeason,
                            episodeNumber = activeEpisode,
                            positionSeconds = clampedPos,
                            durationSeconds = durSec,
                            updatedAt = now,
                        ),
                        posterUrl = TvChannelsPlanner.resolveArtworkUrl(cachedTitle, catalogRepository.config),
                    )
                }
            }
        }
    }

    fun switchQualityStream(targetUrl: String) {
        if (targetUrl.isBlank() || targetUrl == activeUrl) {
            activePanel = PlayerPanelType.NONE
            return
        }
        val keepPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        activeUrl = targetUrl
        errorKind = null
        reconnectAttempt = 0
        isBuffering = true
        activePanel = PlayerPanelType.NONE
        exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(targetUrl)))
        exoPlayer.seekTo(keepPos)
        exoPlayer.prepare()
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
        exoPlayer.playWhenReady = true
        lastInteractionMs = System.currentTimeMillis()
    }

    fun switchToEpisode(targetSeason: Int, targetEpisode: Int, targetUrl: String) {
        if (targetUrl.isBlank()) return
        saveProgressNow()
        activeSeason = targetSeason
        activeEpisode = targetEpisode
        activeUrl = targetUrl
        isEnded = false
        isBuffering = true
        errorKind = null
        reconnectAttempt = 0
        showResumePrompt = false
        nextCountdownDismissed = false
        externalSubCues = emptyList()
        externalSubName = null
        activePanel = PlayerPanelType.NONE
        positionMs = 0L
        durationMs = 0L
        exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(targetUrl)))
        exoPlayer.prepare()
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
        exoPlayer.playWhenReady = true
        lastInteractionMs = System.currentTimeMillis()
    }

    LaunchedEffect(
        titleId,
        title,
        activeUrl,
        isPlaying,
        isBuffering,
        positionMs,
        durationMs,
        playbackSpeed,
        subtitlesEnabled,
        subtitleDelayMs,
        resizeMode,
        activeSeason,
        activeEpisode,
        seasons,
        bookmarks,
        audioTracks,
        availableLinks,
        subtitleSizeSp,
        subtitleColor,
        subtitleBackground,
        subtitleBottomMarginPercent,
        xrayTitle,
        xrayExtras,
        externalSubName,
    ) {
        val flatEps = seasons.flatMap { s -> s.episodes.mapNotNull { ep -> ep.url?.takeIf { it.isNotBlank() }?.let { Triple(s.seasonNumber, ep.number, it) } } }
        val idx = flatEps.indexOfFirst { it.first == activeSeason && it.second == activeEpisode }
        RemoteCommandBus.updateNowPlaying(
            RemoteNowPlaying(
                active = true,
                titleId = titleId,
                title = title,
                url = activeUrl,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                positionMs = positionMs,
                durationMs = durationMs,
                speed = playbackSpeed,
                subtitlesEnabled = subtitlesEnabled,
                subtitleDelayMs = subtitleDelayMs.toLong(),
                aspectMode = resizeMode.name.lowercase(),
                season = activeSeason,
                episode = activeEpisode,
                hasPrevEpisode = idx > 0,
                hasNextEpisode = idx >= 0 && idx < flatEps.lastIndex,
                bookmarks = bookmarks.map { RemoteBookmarkDto(it.id, it.positionMs, it.label) },
                audioTracks = audioTracks.map { RemoteTrackDto(it.id, it.label, it.language, it.isSelected) },
                qualities = availableLinks.map { RemoteQualityDto(it.quality, it.url, it.url == activeUrl) },
                subStyle = RemoteSubStyleDto(subtitleSizeSp, subtitleColor, subtitleBackground, subtitleBottomMarginPercent),
                xray = RemoteXrayDto(
                    overview = xrayTitle?.overview.orEmpty(),
                    director = xrayExtras?.director?.name.orEmpty(),
                    cast = xrayExtras?.cast?.take(8)?.map { it.name }.orEmpty(),
                    year = xrayTitle?.year,
                    rating = xrayTitle?.rating,
                ),
                externalSubName = externalSubName,
            ),
        )
    }

    LaunchedEffect(exoPlayer, bookmarkKey) {
        RemoteCommandBus.events.collect { event ->
            if (event is RemoteUiEvent.SubtitleUpload) {
                val safeName = SubtitleSanitizer.stripForTrackLabel(event.name)
                    .ifBlank { if (event.slot == "secondary") "secondary.srt" else "subtitle.srt" }
                val parsed = withContext(Dispatchers.Default) {
                    ExternalSubtitleEngine.parse(event.content)
                }
                if (parsed.isNotEmpty()) {
                    if (event.slot == "secondary") {
                        secondarySubName = safeName
                        secondarySubCues = parsed
                    } else {
                        externalSubName = safeName
                        externalSubCues = parsed
                        subtitlesEnabled = true
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            .build()
                    }
                    showNotice(safeName)
                }
                return@collect
            }
            if (event !is RemoteUiEvent.Playback) return@collect
            val req = event.request
            lastInteractionMs = System.currentTimeMillis()
            when (req.action) {
                "play" -> {
                    exoPlayer.playWhenReady = true
                    pulseIsPlaying = true
                    pulseVisible = true
                    pulseTimestamp = System.currentTimeMillis()
                }
                "pause" -> {
                    exoPlayer.playWhenReady = false
                    pulseIsPlaying = false
                    pulseVisible = true
                    pulseTimestamp = System.currentTimeMillis()
                }
                "toggle" -> {
                    val next = !exoPlayer.playWhenReady
                    exoPlayer.playWhenReady = next
                    pulseIsPlaying = next
                    pulseVisible = true
                    pulseTimestamp = System.currentTimeMillis()
                }
                "stop" -> {
                    saveProgressNow()
                    onBack()
                }
                "seek_by" -> {
                    val delta = req.valueMs ?: 10_000L
                    val dur = exoPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                    val target = (exoPlayer.currentPosition + delta).coerceIn(0L, dur)
                    exoPlayer.seekTo(target)
                    positionMs = target
                    seekHudDeltaMs = delta
                    seekHudTargetMs = target
                    seekHudVisible = true
                    seekHudTimestamp = System.currentTimeMillis()
                }
                "seek_to" -> {
                    val dur = exoPlayer.duration.takeIf { it > 0L } ?: return@collect
                    val target = (req.valueMs ?: 0L).coerceIn(0L, dur)
                    exoPlayer.seekTo(target)
                    positionMs = target
                }
                "skip_intro" -> {
                    val delta = 85_000L
                    val dur = exoPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                    val target = (exoPlayer.currentPosition + delta).coerceIn(0L, dur)
                    exoPlayer.seekTo(target)
                    positionMs = target
                    showNotice(context.getString(R.string.player_skip_intro))
                }
                "speed" -> {
                    val next = (req.valueFloat ?: 1.0f).coerceIn(0.5f, 2.0f)
                    playbackSpeed = next
                    exoPlayer.playbackParameters = PlaybackParameters(next)
                    showNotice("${next}x")
                }
                "subtitle_toggle" -> {
                    subtitlesEnabled = !subtitlesEnabled
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesEnabled || externalSubCues.isNotEmpty())
                        .build()
                }
                "subtitle_delay" -> {
                    val delta = req.valueInt ?: req.valueMs?.toInt() ?: 0
                    subtitleDelayMs = (subtitleDelayMs + delta).coerceIn(-10_000, 10_000)
                }
                "sub_style" -> {
                    req.subSizeSp?.let { subtitleSizeSp = it.coerceIn(14, 38) }
                    req.subColor?.takeIf { it in setOf("white", "amber") }?.let { subtitleColor = it }
                    req.subBg?.takeIf { it in setOf("none", "semi", "solid") }?.let { subtitleBackground = it }
                    req.subMargin?.let { subtitleBottomMarginPercent = it.coerceIn(2, 24) }
                }
                "audio_track" -> {
                    val idx = req.valueInt ?: return@collect
                    val option = audioTracks.getOrNull(idx) ?: return@collect
                    exoPlayer.currentTracks.groups.getOrNull(option.groupIndex)?.let { group ->
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                            .buildUpon()
                            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
                            .build()
                        showNotice(option.label)
                    }
                }
                "quality_select" -> {
                    val targetUrl = req.valueStr?.takeIf { it.isNotBlank() } ?: return@collect
                    switchQualityStream(targetUrl)
                }
                "aspect_next" -> {
                    resizeMode = when (resizeMode) {
                        PlayerResizeMode.FIT -> PlayerResizeMode.ZOOM
                        PlayerResizeMode.ZOOM -> PlayerResizeMode.FILL
                        PlayerResizeMode.FILL -> PlayerResizeMode.FIT
                    }
                }
                "bookmark_add" -> {
                    val cur = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val formatted = PersianFormatters.formatDuration(cur)
                    bookmarks = bookmarkStore.add(bookmarkKey, cur, formatted)
                    showNotice(context.getString(R.string.player_bookmark_saved, formatted))
                }
                "bookmark_jump" -> {
                    val target = (req.valueMs ?: 0L).coerceAtLeast(0L)
                    exoPlayer.seekTo(target)
                    positionMs = target
                }
                "bookmark_delete" -> {
                    val id = req.valueStr?.takeIf { it.isNotBlank() } ?: return@collect
                    bookmarks = bookmarkStore.remove(bookmarkKey, id)
                }
                "xray_toggle" -> {
                    activePanel = if (activePanel == PlayerPanelType.XRAY) PlayerPanelType.NONE else PlayerPanelType.XRAY
                    controlsVisible = true
                }
                "next_episode" -> {
                    val flatEps = seasons.flatMap { s -> s.episodes.mapNotNull { ep -> ep.url?.takeIf { it.isNotBlank() }?.let { Triple(s.seasonNumber, ep.number, it) } } }
                    val idx = flatEps.indexOfFirst { it.first == activeSeason && it.second == activeEpisode }
                    if (idx >= 0 && idx < flatEps.lastIndex) {
                        val (ns, ne, nu) = flatEps[idx + 1]
                        switchToEpisode(ns, ne, nu)
                    }
                }
                "prev_episode" -> {
                    val flatEps = seasons.flatMap { s -> s.episodes.mapNotNull { ep -> ep.url?.takeIf { it.isNotBlank() }?.let { Triple(s.seasonNumber, ep.number, it) } } }
                    val idx = flatEps.indexOfFirst { it.first == activeSeason && it.second == activeEpisode }
                    if (idx > 0) {
                        val (ps, pe, pu) = flatEps[idx - 1]
                        switchToEpisode(ps, pe, pu)
                    }
                }
            }
        }
    }

    fun triggerSeek(deltaMs: Long, wakeControls: Boolean = false) {
        val dur = exoPlayer.duration.coerceAtLeast(0L)
        val target = PlayerLogic.calculateSeekTarget(exoPlayer.currentPosition, deltaMs, dur)
        exoPlayer.seekTo(target)
        positionMs = target
        isEnded = false
        val now = System.currentTimeMillis()
        seekHudDeltaMs = if (seekHudVisible && now - seekHudTimestamp < 1_200L) {
            seekHudDeltaMs + deltaMs
        } else {
            deltaMs
        }
        seekHudTargetMs = target
        seekHudTimestamp = now
        seekHudVisible = true
        lastInteractionMs = now
        if (wakeControls) controlsVisible = true
    }

    fun triggerSeekTo(targetMs: Long) {
        val dur = exoPlayer.duration.coerceAtLeast(0L)
        val safeTarget = if (dur > 0L) targetMs.coerceIn(0L, dur) else targetMs.coerceAtLeast(0L)
        val delta = safeTarget - exoPlayer.currentPosition
        exoPlayer.seekTo(safeTarget)
        positionMs = safeTarget
        isEnded = false
        val now = System.currentTimeMillis()
        seekHudDeltaMs = delta
        seekHudTargetMs = safeTarget
        seekHudTimestamp = now
        seekHudVisible = true
        lastInteractionMs = now
    }

    fun triggerPulse(playing: Boolean) {
        pulseIsPlaying = playing
        pulseVisible = true
        pulseTimestamp = System.currentTimeMillis()
    }

    fun togglePlayPause() {
        sleepTriggeredNotice = false
        if (isEnded) {
            exoPlayer.seekTo(0L)
            exoPlayer.play()
            isEnded = false
            triggerPulse(true)
        } else if (exoPlayer.isPlaying) {
            exoPlayer.pause()
            triggerPulse(false)
        } else {
            exoPlayer.play()
            triggerPulse(true)
        }
        lastInteractionMs = System.currentTimeMillis()
    }

    fun openExternalPlayer() {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(activeUrl), "video/*")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun refreshTracks(tracks: Tracks) {
        val subs = mutableListOf<PlayerTrackOption>()
        val auds = mutableListOf<PlayerTrackOption>()
        var subIdx = 1
        var audIdx = 1
        tracks.groups.forEachIndexed { groupIndex, group ->
            when (group.type) {
                C.TRACK_TYPE_TEXT -> {
                    for (trackIndex in 0 until group.length) {
                        if (!group.isTrackSupported(trackIndex)) continue
                        val format = group.getTrackFormat(trackIndex)
                        val label = PlayerLogic.buildTrackLabel(format.language, format.label, subIdx++)
                        subs.add(
                            PlayerTrackOption(
                                id = "sub_${groupIndex}_$trackIndex",
                                label = label,
                                language = format.language,
                                groupIndex = groupIndex,
                                trackIndex = trackIndex,
                                isSelected = subtitlesEnabled && externalSubCues.isEmpty() && group.isTrackSelected(trackIndex),
                            ),
                        )
                    }
                }
                C.TRACK_TYPE_AUDIO -> {
                    for (trackIndex in 0 until group.length) {
                        if (!group.isTrackSupported(trackIndex)) continue
                        val format = group.getTrackFormat(trackIndex)
                        val label = PlayerLogic.buildTrackLabel(format.language, format.label, audIdx++)
                        auds.add(
                            PlayerTrackOption(
                                id = "aud_${groupIndex}_$trackIndex",
                                label = label,
                                language = format.language,
                                groupIndex = groupIndex,
                                trackIndex = trackIndex,
                                isSelected = group.isTrackSelected(trackIndex),
                            ),
                        )
                    }
                }
            }
        }
        subtitleTracks = subs
        audioTracks = auds

        // Auto-apply remembered audio/subtitle language once per episode URL
        if (autoLangAppliedForUrl != activeUrl && (subs.isNotEmpty() || auds.isNotEmpty())) {
            autoLangAppliedForUrl = activeUrl
            val builder = exoPlayer.trackSelectionParameters.buildUpon()
            var changed = false
            if (preferredAudioLang.isNotBlank()) {
                val matchAud = auds.firstOrNull { it.language?.lowercase()?.startsWith(preferredAudioLang.lowercase()) == true }
                if (matchAud != null) {
                    tracks.groups.getOrNull(matchAud.groupIndex)?.let { group ->
                        builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, matchAud.trackIndex))
                        changed = true
                    }
                }
            }
            if (subtitlesEnabled && externalSubCues.isEmpty() && preferredSubLang.isNotBlank()) {
                val matchSub = subs.firstOrNull { it.language?.lowercase()?.startsWith(preferredSubLang.lowercase()) == true }
                if (matchSub != null) {
                    tracks.groups.getOrNull(matchSub.groupIndex)?.let { group ->
                        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, matchSub.trackIndex))
                        changed = true
                    }
                }
            }
            if (changed) {
                exoPlayer.trackSelectionParameters = builder.build()
            }
        }
    }

    // Apply LoudnessEnhancer audio boost whenever sessionId or boost changes
    DisposableEffect(audioSessionId, audioBoostDb) {
        val enhancer = if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioBoostDb > 0) {
            runCatching {
                LoudnessEnhancer(audioSessionId).apply {
                    setTargetGain(audioBoostDb * 100) // mB (1 dB = 100 mB)
                    enabled = true
                }
            }.getOrNull()
        } else {
            null
        }
        onDispose {
            runCatching { enhancer?.release() }
        }
    }

    // Framework MediaSession for Android TV system controls / HDMI-CEC / Bluetooth remotes
    val mediaSession = remember {
        runCatching {
            MediaSession(context, "FreeMovieTVPlayer").apply {
                setCallback(
                    object : MediaSession.Callback() {
                        override fun onPlay() {
                            exoPlayer.play()
                            triggerPulse(true)
                        }

                        override fun onPause() {
                            exoPlayer.pause()
                            triggerPulse(false)
                        }

                        override fun onFastForward() {
                            triggerSeek(PlayerLogic.DEFAULT_SEEK_STEP_MS)
                        }

                        override fun onRewind() {
                            triggerSeek(-PlayerLogic.DEFAULT_SEEK_STEP_MS)
                        }

                        override fun onSeekTo(pos: Long) {
                            triggerSeekTo(pos)
                        }
                    },
                )
                isActive = true
            }
        }.getOrNull()
    }

    DisposableEffect(mediaSession) {
        onDispose {
            runCatching {
                mediaSession?.isActive = false
                mediaSession?.release()
            }
        }
    }

    LaunchedEffect(mediaSession, title, durationMs, isPlaying, isBuffering, positionMs, playbackSpeed) {
        mediaSession?.let { session ->
            val metadata = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, durationMs.coerceAtLeast(0L))
                .build()
            session.setMetadata(metadata)
            val stateCode = when {
                isBuffering -> PlaybackState.STATE_BUFFERING
                isPlaying -> PlaybackState.STATE_PLAYING
                else -> PlaybackState.STATE_PAUSED
            }
            val actions = PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_FAST_FORWARD or
                PlaybackState.ACTION_REWIND or
                PlaybackState.ACTION_SEEK_TO
            val playbackState = PlaybackState.Builder()
                .setActions(actions)
                .setState(stateCode, positionMs, playbackSpeed)
                .build()
            session.setPlaybackState(playbackState)
        }
    }

    // Load user preferences & resume progress
    LaunchedEffect(titleId, exoPlayer) {
        val prefs = runCatching { prefsRepository.preferences.first() }.getOrNull()
        if (prefs != null) {
            subtitlesEnabled = prefs.subtitleEnabled
            preferredSubLang = prefs.subtitleLanguage
            preferredAudioLang = prefs.audioLanguage
            subtitleSizeSp = prefs.subtitleSizeSp
            subtitleBackground = prefs.subtitleBackground
            subtitleColor = prefs.subtitleColor
            subtitleBottomMarginPercent = prefs.subtitleBottomMarginPercent
            subtitleDelayMs = prefs.subtitleDelayMs
            audioBoostDb = prefs.audioBoostDb
            autoPlayNextEnabled = prefs.autoPlayNext
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !prefs.subtitleEnabled)
                .build()
        }
        if (startPositionMs <= 0L) {
            val saved = watchProgressDao.get(titleId)
            val sameEpisode = saved != null &&
                saved.seasonNumber == seasonNumber &&
                saved.episodeNumber == episodeNumber
            if (sameEpisode && PlayerLogic.shouldShowResumePrompt(saved.positionSeconds, saved.durationSeconds)) {
                resumePositionMs = saved.positionSeconds * 1000L
                showResumePrompt = true
            }
        }
    }

    // Load series seasons or movie alternate quality links in background
    LaunchedEffect(titleId) {
        val parts = titleId.split(":")
        val type = if (parts.firstOrNull() == "tv") TitleType.TV else TitleType.MOVIE
        val tmdbId = parts.getOrNull(1)?.toIntOrNull() ?: return@LaunchedEffect
        when (val res = catalogRepository.loadTitleDetails(type, tmdbId, forceRefreshLinks = false)) {
            is AppResult.Success -> {
                if (type == TitleType.TV) {
                    seasons = res.data.seasons
                } else {
                    availableLinks = res.data.links
                }
            }
            is AppResult.Failure -> Unit
        }
    }

    // Auto-reconnect on transient network errors with exponential backoff
    LaunchedEffect(reconnectAttempt, errorKind) {
        if (errorKind == PlayerErrorKind.NETWORK && reconnectAttempt in 1..PlayerLogic.MAX_AUTO_RECONNECT_ATTEMPTS) {
            delay(PlayerLogic.reconnectBackoffMs(reconnectAttempt))
            isBuffering = true
            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(activeUrl)))
            if (lastGoodPositionMs > 0L) {
                exoPlayer.seekTo(lastGoodPositionMs)
            }
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }
    }

    // Auto-advance to next episode
    LaunchedEffect(isEnded, nextEpisode, autoPlayNextEnabled, nextCountdownDismissed) {
        if (isEnded && nextEpisode != null && autoPlayNextEnabled && !nextCountdownDismissed) {
            delay(5_000L)
            if (isEnded && !nextCountdownDismissed) {
                switchToEpisode(nextEpisode.seasonNumber, nextEpisode.episodeNumber, nextEpisode.url)
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) {
                    reconnectAttempt = 0
                    errorKind = null
                }
                if (!playing && !isEnded && errorKind == null) {
                    controlsVisible = true
                }
                lastInteractionMs = System.currentTimeMillis()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                isEnded = playbackState == Player.STATE_ENDED
                if (playbackState == Player.STATE_READY) {
                    reconnectAttempt = 0
                    errorKind = null
                    audioSessionId = exoPlayer.audioSessionId
                }
                if (isEnded) {
                    controlsVisible = true
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                val classified = PlayerLogic.classifyError(error.errorCode)
                if (classified == PlayerErrorKind.NETWORK && reconnectAttempt < PlayerLogic.MAX_AUTO_RECONNECT_ATTEMPTS) {
                    lastGoodPositionMs = exoPlayer.currentPosition.coerceAtLeast(lastGoodPositionMs)
                    reconnectAttempt++
                    errorKind = PlayerErrorKind.NETWORK
                } else {
                    errorKind = classified
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                videoQualityBadge = PlayerLogic.resolveVideoQualityLabel(videoSize.width, videoSize.height)
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshTracks(tracks)
            }

            override fun onCues(cueGroup: CueGroup) {
                sanitizedEmbeddedCues = cueGroup.cues.map { cue ->
                    val raw = cue.text?.toString().orEmpty()
                    val cleaned = SubtitleSanitizer.sanitize(raw)
                    if (cleaned == raw) cue else cue.buildUpon().setText(cleaned).build()
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            saveProgressNow()
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Periodic UI updates
    LaunchedEffect(exoPlayer) {
        var tick = 0
        while (true) {
            val now = System.currentTimeMillis()
            nowEpochMs = now
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (positionMs > 0L && errorKind == null) {
                lastGoodPositionMs = positionMs
            }
            if (interactiveEngine != null && interactiveEnabled && errorKind == null && !isEnded) {
                val segId = interactiveEngine.getSegmentId(positionMs)
                val delta = positionMs - lastInteractiveTickMs
                val seeked = delta < 0L || delta >= 2_500L
                lastInteractiveTickMs = positionMs

                if (lastInteractiveSegmentId != segId) {
                    val prevSeg = lastInteractiveSegmentId
                    lastInteractiveSegmentId = segId
                    activeSegmentId = segId
                    if (!seeked && prevSeg != null) {
                        val nextSeg = interactiveEngine.resolveNextSegment(prevSeg, pendingInteractiveChoice)
                        pendingInteractiveChoice = null
                        if (nextSeg != null && nextSeg != segId) {
                            val targetMs = interactiveEngine.getSegmentStartMs(nextSeg)
                            exoPlayer.seekTo(targetMs)
                            positionMs = targetMs
                            lastInteractiveSegmentId = nextSeg
                            activeSegmentId = nextSeg
                            lastInteractiveTickMs = targetMs
                            interactiveEngine.recordVisit(nextSeg)
                            activeInteractiveMoment = null
                            interactivePhoneDigits = ""
                        } else {
                            interactiveEngine.recordVisit(segId)
                        }
                    } else {
                        interactiveEngine.recordVisit(segId)
                    }
                }

                val moment = interactiveEngine.getActiveMoment(activeSegmentId, positionMs)
                if (moment?.momentKey != activeInteractiveMoment?.momentKey) {
                    activeInteractiveMoment = moment
                    interactivePhoneDigits = ""
                    if (moment != null) {
                        pendingInteractiveChoice = moment.choices.getOrNull(moment.defaultChoiceIndex)
                        if (!seeked) interactiveEngine.applyMomentImpression(moment)
                        controlsVisible = false
                    }
                }
                if (moment != null) {
                    val span = (moment.endMs - moment.startMs).coerceAtLeast(1L)
                    interactiveProgress = (1f - (positionMs - moment.startMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                } else {
                    interactiveProgress = 1f
                }
            } else if (activeInteractiveMoment != null) {
                activeInteractiveMoment = null
            }
            bufferedPositionMs = exoPlayer.bufferedPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)

            if (sleepEndEpochMs > 0L && now >= sleepEndEpochMs) {
                sleepEndEpochMs = 0L
                exoPlayer.pause()
                sleepTriggeredNotice = true
                controlsVisible = true
            }

            if (seekHudVisible && now - seekHudTimestamp > 1_300L) {
                seekHudVisible = false
            }
            if (pulseVisible && now - pulseTimestamp > 550L) {
                pulseVisible = false
            }
            if (transientNotice != null && now - transientNoticeAt > 2_600L) {
                transientNotice = null
            }
            if (isPlaying &&
                controlsVisible &&
                activePanel == PlayerPanelType.NONE &&
                !showResumePrompt &&
                !showNextEpisodePrompt &&
                errorKind == null &&
                !isEnded &&
                now - lastInteractionMs > PlayerLogic.AUTO_HIDE_DELAY_MS
            ) {
                controlsVisible = false
            }

            if (tick % 3 == 0) {
                val vf = exoPlayer.videoFormat
                val af = exoPlayer.audioFormat
                val res = if (vf != null && vf.width > 0 && vf.height > 0) "${vf.width}×${vf.height}" else null
                val bufAhead = ((bufferedPositionMs - positionMs) / 1000L).coerceAtLeast(0L)
                telemetry = PlaybackTelemetry(
                    resolution = res,
                    videoCodec = PlayerLogic.formatCodecShortName(vf?.sampleMimeType),
                    frameRate = vf?.frameRate?.takeIf { it > 0f },
                    audioCodec = PlayerLogic.formatCodecShortName(af?.sampleMimeType),
                    audioChannels = af?.channelCount?.takeIf { it > 0 },
                    bufferedAheadSeconds = bufAhead,
                )
            }

            if (tick % 20 == 0 && durationMs > 0L && errorKind == null) {
                val posSec = positionMs / 1000L
                val durSec = durationMs / 1000L
                watchProgressDao.upsert(
                    WatchProgressEntity(
                        titleId = titleId,
                        seasonNumber = activeSeason,
                        episodeNumber = activeEpisode,
                        positionSeconds = posSec.coerceAtMost(durSec),
                        durationSeconds = durSec,
                        updatedAt = now,
                    ),
                )
            }
            tick++
            delay(400L)
        }
    }

    val isReconnecting = errorKind == PlayerErrorKind.NETWORK &&
        reconnectAttempt in 1..PlayerLogic.MAX_AUTO_RECONNECT_ATTEMPTS
    val showBlockingError = errorKind != null && !isReconnecting

    // Deterministic focus restoration
    LaunchedEffect(controlsVisible, showBlockingError, isEnded, showResumePrompt) {
        when {
            showBlockingError -> runCatching { retryFocusRequester.requestFocus() }
            isEnded -> runCatching { replayFocusRequester.requestFocus() }
            showResumePrompt -> runCatching { resumeFocusRequester.requestFocus() }
            controlsVisible && activePanel == PlayerPanelType.NONE -> {
                delay(60L)
                runCatching { playPauseFocusRequester.requestFocus() }
            }
            !controlsVisible -> runCatching { rootFocusRequester.requestFocus() }
        }
    }

    BackHandler {
        when {
            activePanel != PlayerPanelType.NONE -> {
                activePanel = PlayerPanelType.NONE
                lastInteractionMs = System.currentTimeMillis()
            }
            showResumePrompt -> {
                showResumePrompt = false
                lastInteractionMs = System.currentTimeMillis()
            }
            controlsVisible && isPlaying && !showBlockingError && !isEnded -> {
                controlsVisible = false
            }
            else -> onBack()
        }
    }

    val mediaResizeMode = when (resizeMode) {
        PlayerResizeMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        PlayerResizeMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        PlayerResizeMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    }

    val vazirmatnTypeface = remember(context) {
        runCatching {
            ResourcesCompat.getFont(context, ir.freemovie.tv.core.designsystem.R.font.vazirmatn_medium)
        }.getOrNull()
    }

    val captionStyle = remember(subtitleBackground, subtitleColor, vazirmatnTypeface) {
        val fg = if (subtitleColor == "amber") AndroidColor.parseColor("#FBBF24") else AndroidColor.WHITE
        val bg = when (subtitleBackground) {
            "none" -> AndroidColor.TRANSPARENT
            "solid" -> AndroidColor.BLACK
            else -> AndroidColor.argb(170, 2, 6, 23)
        }
        val edgeType = if (subtitleBackground == "none") {
            CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
        } else {
            CaptionStyleCompat.EDGE_TYPE_NONE
        }
        CaptionStyleCompat(fg, bg, AndroidColor.TRANSPARENT, edgeType, AndroidColor.BLACK, vazirmatnTypeface)
    }

    val sleepRemainingMin = if (sleepEndEpochMs > nowEpochMs) {
        (((sleepEndEpochMs - nowEpochMs) + 59_999L) / 60_000L).toInt()
    } else {
        0
    }

    val bookmarkSavedTemplate = stringResource(
        R.string.player_bookmark_saved,
        PersianFormatters.formatDuration(positionMs / 1000L),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                lastInteractionMs = System.currentTimeMillis()
                val keyCode = event.nativeKeyEvent.keyCode

                // Number keys 0-9 jump to 0%-90% of video duration (classic TV power-user shortcut)
                if (keyCode in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 && activePanel == PlayerPanelType.NONE) {
                    val digit = keyCode - KeyEvent.KEYCODE_0
                    PlayerLogic.calculatePercentJumpTarget(digit, exoPlayer.duration)?.let { target ->
                        triggerSeekTo(target)
                        return@onPreviewKeyEvent true
                    }
                }

                when (keyCode) {
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        togglePlayPause()
                        controlsVisible = true
                        return@onPreviewKeyEvent true
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY -> {
                        exoPlayer.play()
                        triggerPulse(true)
                        controlsVisible = true
                        return@onPreviewKeyEvent true
                    }
                    KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        exoPlayer.pause()
                        triggerPulse(false)
                        controlsVisible = true
                        return@onPreviewKeyEvent true
                    }
                    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        triggerSeek(PlayerLogic.calculateAcceleratedSeekStep(event.nativeKeyEvent.repeatCount))
                        return@onPreviewKeyEvent true
                    }
                    KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        triggerSeek(-PlayerLogic.calculateAcceleratedSeekStep(event.nativeKeyEvent.repeatCount))
                        return@onPreviewKeyEvent true
                    }
                }

                if (!controlsVisible && activePanel == PlayerPanelType.NONE && !showBlockingError && !isEnded) {
                    val step = PlayerLogic.calculateAcceleratedSeekStep(event.nativeKeyEvent.repeatCount)
                    when (keyCode) {
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            triggerSeek(step)
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            triggerSeek(-step)
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_DPAD_CENTER,
                        KeyEvent.KEYCODE_ENTER,
                        KeyEvent.KEYCODE_DPAD_UP,
                        KeyEvent.KEYCODE_DPAD_DOWN,
                        -> {
                            controlsVisible = true
                            return@onPreviewKeyEvent true
                        }
                    }
                }
                false
            },
    ) {
        // Video Surface (built-in SubtitleView hidden so raw unsanitized cues can never render)
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    keepScreenOn = true
                    this.resizeMode = mediaResizeMode
                    subtitleView?.apply {
                        visibility = android.view.View.GONE
                        setCues(emptyList())
                    }
                    player = exoPlayer
                }
            },
            update = { view ->
                view.keepScreenOn = true
                if (view.resizeMode != mediaResizeMode) {
                    view.resizeMode = mediaResizeMode
                }
                view.subtitleView?.apply {
                    visibility = android.view.View.GONE
                    setCues(emptyList())
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Mobile touch & gesture surface (tap toggle, double-tap seek, brightness/volume drag, screen lock)
        if (BuildConfig.IS_MOBILE) {
            MobilePlayerGestureLayer(
                locked = screenLocked,
                onLockedTap = { showUnlockPill = !showUnlockPill },
                onToggleControls = {
                    controlsVisible = !controlsVisible
                    if (controlsVisible) lastInteractionMs = System.currentTimeMillis()
                },
                onSeekByMs = { deltaMs ->
                    val maxDur = exoPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                    val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, maxDur)
                    exoPlayer.seekTo(target)
                    positionMs = target
                    lastInteractionMs = System.currentTimeMillis()
                },
                modifier = Modifier.fillMaxSize(),
            )
            if (screenLocked && showUnlockPill) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 20.dp, end = 20.dp),
                ) {
                    FmActionButton(
                        label = "باز کردن قفل",
                        primary = true,
                        onClick = {
                            screenLocked = false
                            showUnlockPill = false
                            controlsVisible = true
                            lastInteractionMs = System.currentTimeMillis()
                        },
                    )
                }
            }
        }

        // Dedicated SubtitleView that only ever renders sanitized embedded cues
        AndroidView(
            factory = { ctx ->
                SubtitleView(ctx).apply {
                    setStyle(captionStyle)
                    setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleSizeSp.toFloat())
                    setBottomPaddingFraction(subtitleBottomMarginPercent / 100f)
                    setApplyEmbeddedStyles(false)
                    setApplyEmbeddedFontSizes(false)
                    setCues(if (subtitlesEnabled && externalSubCues.isEmpty()) sanitizedEmbeddedCues else emptyList())
                }
            },
            update = { view ->
                view.setStyle(captionStyle)
                view.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleSizeSp.toFloat())
                view.setBottomPaddingFraction(subtitleBottomMarginPercent / 100f)
                view.setApplyEmbeddedStyles(false)
                view.setApplyEmbeddedFontSizes(false)
                view.setCues(if (subtitlesEnabled && externalSubCues.isEmpty()) sanitizedEmbeddedCues else emptyList())
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Custom RTL External SRT/VTT & Dual-Subtitle Overlay with live delay & margin control
        if (!activeExternalCueText.isNullOrBlank() || !activeSecondaryCueText.isNullOrBlank()) {
            val fg = if (subtitleColor == "amber") FmColors.Accent2 else Color.White
            val bg = when (subtitleBackground) {
                "none" -> Color.Transparent
                "solid" -> Color.Black
                else -> Color(0xB3020617)
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        start = 64.dp,
                        end = 64.dp,
                        bottom = (subtitleBottomMarginPercent * 5).dp + if (controlsVisible) 130.dp else 0.dp,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (!activeExternalCueText.isNullOrBlank()) {
                    Text(
                        text = activeExternalCueText,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = VazirmatnFontFamily,
                            fontSize = subtitleSizeSp.sp,
                            lineHeight = (subtitleSizeSp * 1.4f).sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.sp,
                        ),
                        color = fg,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(bg)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
                if (!activeSecondaryCueText.isNullOrBlank()) {
                    val secondarySize = (subtitleSizeSp * 0.78f).coerceAtLeast(13f)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = activeSecondaryCueText,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = VazirmatnFontFamily,
                                fontSize = secondarySize.sp,
                                lineHeight = (secondarySize * 1.35f).sp,
                                fontWeight = FontWeight.Normal,
                                letterSpacing = 0.sp,
                            ),
                            color = Color(0xE0E2E8F0),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(bg)
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // Subtle cinema vignette when paused
        AnimatedVisibility(
            visible = !isPlaying && !isBuffering && !showBlockingError && !isEnded,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x52020617)),
            )
        }

        // Center Play/Pause Pulse
        AnimatedVisibility(
            visible = pulseVisible && !isBuffering && !showBlockingError && !isEnded,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(280)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC020617))
                    .border(1.5.dp, FmColors.Accent.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (pulseIsPlaying) {
                    PlayIcon(color = FmColors.Accent2, size = 30.dp)
                } else {
                    PauseIcon(color = FmColors.Accent2, size = 30.dp)
                }
            }
        }

        // Buffering / Auto-Reconnecting Pill
        AnimatedVisibility(
            visible = (isBuffering || isReconnecting) && !showBlockingError,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xD9020617))
                    .border(1.dp, if (isReconnecting) FmColors.Accent.copy(alpha = 0.6f) else FmColors.Hairline, RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                BufferingSpinner(color = FmColors.Accent, size = 24.dp, strokeWidth = 3.dp)
                Text(
                    text = if (isReconnecting) {
                        stringResource(
                            R.string.player_reconnecting,
                            PersianFormatters.formatNumber(reconnectAttempt),
                            PersianFormatters.formatNumber(PlayerLogic.MAX_AUTO_RECONNECT_ATTEMPTS),
                        )
                    } else {
                        stringResource(R.string.player_buffering)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isReconnecting) FmColors.Accent2 else FmColors.TextPrimary,
                )
            }
        }

        // Floating Seek HUD
        AnimatedVisibility(
            visible = seekHudVisible && !showBlockingError && !isEnded,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(260)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 86.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xE60F172A))
                    .border(1.dp, FmColors.Accent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (seekHudDeltaMs >= 0L) {
                    SeekForwardIcon(color = FmColors.Accent2, size = 18.dp)
                } else {
                    SeekBackIcon(color = FmColors.Accent2, size = 18.dp)
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = PlayerLogic.formatSeekDeltaLabel(seekHudDeltaMs),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = FmColors.Accent2,
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(14.dp)
                            .background(FmColors.Border),
                    )
                    Text(
                        text = PersianFormatters.formatDuration(seekHudTargetMs / 1000L),
                        style = MaterialTheme.typography.titleMedium,
                        color = FmColors.TextPrimary,
                    )
                }
            }
        }

        // Skip Intro Floating Button (for TV series in first 10 seconds)
        AnimatedVisibility(
            visible = showSkipIntroButton,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = FmSpacing.SafeHorizontal, bottom = if (controlsVisible) 186.dp else 44.dp),
        ) {
            FmActionButton(
                label = stringResource(R.string.player_skip_intro),
                primary = true,
                onClick = { triggerSeek(PlayerLogic.SKIP_INTRO_MS) },
            )
        }

        // Next Episode Countdown Card
        AnimatedVisibility(
            visible = showNextEpisodePrompt && !isEnded && activePanel == PlayerPanelType.NONE,
            enter = fadeIn(tween(200)) + slideInHorizontally(initialOffsetX = { -it }),
            exit = fadeOut(tween(180)) + slideOutHorizontally(targetOffsetX = { -it }),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = FmSpacing.SafeHorizontal, bottom = if (controlsVisible) 186.dp else 44.dp),
        ) {
            nextEpisode?.let { next ->
                Column(
                    modifier = Modifier
                        .width(310.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xF00F172A))
                        .border(1.dp, FmColors.Accent.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(
                            R.string.player_next_countdown,
                            PersianFormatters.formatNumber(remainingSec.coerceAtLeast(1L).toInt()),
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = FmColors.Accent2,
                    )
                    Text(
                        text = "${stringResource(R.string.detail_season_label, PersianFormatters.formatNumber(next.seasonNumber))}، ${stringResource(R.string.detail_episode_label, PersianFormatters.formatNumber(next.episodeNumber))}",
                        style = MaterialTheme.typography.titleMedium,
                        color = FmColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FmActionButton(
                            label = stringResource(R.string.player_play_now),
                            primary = true,
                            onClick = { switchToEpisode(next.seasonNumber, next.episodeNumber, next.url) },
                        )
                        FmActionButton(
                            label = stringResource(R.string.player_cancel),
                            onClick = { nextCountdownDismissed = true },
                        )
                    }
                }
            }
        }

        // Main OSD (Top & Bottom Cinema Gradient Scrims)
        AnimatedVisibility(
            visible = controlsVisible && !showBlockingError && !isEnded,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(240)),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Subtle Cinema Ambient Edge Glow (matches Stitch Cinema Player HUD)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    FmColors.Accent.copy(alpha = 0.55f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )

                // Top Bar
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xEB020617), Color(0x99020617), Color.Transparent),
                            ),
                        )
                        .padding(
                            start = FmSpacing.SafeHorizontal,
                            end = FmSpacing.SafeHorizontal,
                            top = FmSpacing.SafeVertical,
                            bottom = 44.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        PlayerIconPill(
                            onClick = onBack,
                            contentDescription = stringResource(R.string.player_back),
                        ) { iconColor ->
                            BackArrowRtlIcon(color = iconColor, size = 20.dp)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.sp,
                                ),
                                color = FmColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!subtitleLabel.isNullOrBlank()) {
                                Text(
                                    text = subtitleLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FmColors.Accent2,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        transientNotice?.let { notice ->
                            StatusChip(text = notice, accent = true)
                        }
                        if (sleepTriggeredNotice) {
                            StatusChip(text = stringResource(R.string.player_sleep_triggered), accent = true)
                        } else if (sleepRemainingMin > 0) {
                            StatusChip(
                                text = stringResource(R.string.player_sleep_badge, PersianFormatters.formatNumber(sleepRemainingMin)),
                                accent = true,
                            )
                        }
                        if (!isPlaying && !isBuffering) {
                            StatusChip(text = stringResource(R.string.player_paused_badge))
                        }
                        if (audioBoostDb > 0) {
                            StatusChip(text = stringResource(R.string.player_audio_boost_db, PersianFormatters.formatNumber(audioBoostDb)), accent = true)
                        }
                        if (BuildConfig.IS_MOBILE) {
                            FmActionButton(
                                label = "قفل صفحه",
                                primary = false,
                                onClick = {
                                    screenLocked = true
                                    showUnlockPill = true
                                    controlsVisible = false
                                    activePanel = PlayerPanelType.NONE
                                },
                            )
                        }
                        if (BuildConfig.IS_MOBILE && tvConnState.isConnected && activeUrl.startsWith("http")) {
                            FmActionButton(
                                label = "انتقال به TV",
                                primary = false,
                                onClick = {
                                    val posMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                    exoPlayer.pause()
                                    saveProgressNow()
                                    val parts = titleId.split(":")
                                    val safeType = if (parts.firstOrNull().equals("tv", ignoreCase = true)) "tv" else "movie"
                                    val safeTmdbId = parts.getOrNull(1)?.toIntOrNull() ?: 0
                                    tvConnectManager.castToTv(
                                        type = safeType,
                                        tmdbId = safeTmdbId,
                                        title = title,
                                        url = activeUrl,
                                        season = activeSeason,
                                        episode = activeEpisode,
                                        startPositionMs = posMs,
                                    )
                                    transientNotice = "در حال انتقال به تلویزیون…"
                                },
                            )
                        }
                        if (playbackSpeed != 1.0f) {
                            StatusChip(text = PlayerLogic.formatPlaybackSpeedLabel(playbackSpeed), accent = true)
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                            modifier = Modifier.padding(horizontal = 4.dp),
                        ) {
                            Text(
                                text = PlayerLogic.formatClockPersian(nowEpochMs),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = FmColors.TextPrimary,
                            )
                            if (durationMs > 0L) {
                                Text(
                                    text = stringResource(
                                        R.string.player_finish_at,
                                        PlayerLogic.formatFinishTimePersian(nowEpochMs, remainingMs, playbackSpeed),
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FmColors.TextMuted,
                                )
                            }
                        }

                        videoQualityBadge?.let { q -> FmQualityBadge(quality = q) }
                    }
                }

                // Bottom Controls Dock
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xA6020617), Color(0xF5020617)),
                            ),
                        )
                        .padding(
                            start = FmSpacing.SafeHorizontal,
                            end = FmSpacing.SafeHorizontal,
                            top = 56.dp,
                            bottom = FmSpacing.SafeVertical,
                        ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Resume Prompt
                    AnimatedVisibility(visible = showResumePrompt) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xE60F172A))
                                .border(1.dp, FmColors.Accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.player_resume_prompt,
                                    PersianFormatters.formatDuration(resumePositionMs / 1000L),
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = FmColors.TextPrimary,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                FmActionButton(
                                    label = stringResource(R.string.player_resume_action),
                                    primary = true,
                                    modifier = Modifier.focusRequester(resumeFocusRequester),
                                    onClick = {
                                        exoPlayer.seekTo(resumePositionMs)
                                        positionMs = resumePositionMs
                                        showResumePrompt = false
                                        exoPlayer.play()
                                        lastInteractionMs = System.currentTimeMillis()
                                    },
                                )
                                FmActionButton(
                                    label = stringResource(R.string.player_start_over),
                                    onClick = {
                                        exoPlayer.seekTo(0L)
                                        positionMs = 0L
                                        showResumePrompt = false
                                        exoPlayer.play()
                                        lastInteractionMs = System.currentTimeMillis()
                                    },
                                )
                            }
                        }
                    }

                    // Interactive LTR Timeline Scrubber with Bookmark Tick Marks + Live Scrub Bubble
                    PlayerTimeline(
                        positionMs = positionMs,
                        bufferedPositionMs = bufferedPositionMs,
                        durationMs = durationMs,
                        bookmarks = bookmarks,
                        onSeekDelta = { delta -> triggerSeek(delta, wakeControls = true) },
                    )

                    // Transport & Utility Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PlayerControlButton(
                                label = stringResource(if (isPlaying) R.string.player_pause else R.string.player_play),
                                primary = true,
                                modifier = Modifier.focusRequester(playPauseFocusRequester),
                                onClick = ::togglePlayPause,
                            ) { color ->
                                if (isPlaying) PauseIcon(color = color, size = 20.dp) else PlayIcon(color = color, size = 20.dp)
                            }
                            PlayerControlButton(
                                label = PersianFormatters.formatNumber(10) + "−",
                                onClick = { triggerSeek(-PlayerLogic.DEFAULT_SEEK_STEP_MS, wakeControls = true) },
                            ) { color -> SeekBackIcon(color = color, size = 18.dp) }
                            PlayerControlButton(
                                label = PersianFormatters.formatNumber(10) + "+",
                                onClick = { triggerSeek(PlayerLogic.DEFAULT_SEEK_STEP_MS, wakeControls = true) },
                            ) { color -> SeekForwardIcon(color = color, size = 18.dp) }
                            nextEpisode?.let { next ->
                                PlayerControlButton(
                                    label = stringResource(R.string.player_next_episode),
                                    onClick = { switchToEpisode(next.seasonNumber, next.episodeNumber, next.url) },
                                ) { color -> NextEpisodeIcon(color = color, size = 18.dp) }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (availableLinks.size > 1) {
                                PlayerControlButton(
                                    label = stringResource(R.string.player_quality_title),
                                    highlighted = activePanel == PlayerPanelType.QUALITY,
                                    onClick = {
                                        activePanel = togglePanel(activePanel, PlayerPanelType.QUALITY)
                                        lastInteractionMs = System.currentTimeMillis()
                                    },
                                ) { color -> QualityIcon(color = color, size = 17.dp) }
                            }
                            if (seasons.isNotEmpty()) {
                                PlayerControlButton(
                                    label = stringResource(R.string.player_episodes_title),
                                    highlighted = activePanel == PlayerPanelType.EPISODES,
                                    onClick = {
                                        activePanel = togglePanel(activePanel, PlayerPanelType.EPISODES)
                                        lastInteractionMs = System.currentTimeMillis()
                                    },
                                ) { color -> EpisodesIcon(color = color, size = 17.dp) }
                            }
                            PlayerControlButton(
                                label = stringResource(R.string.player_subtitles_title),
                                highlighted = subtitlesEnabled && (subtitleTracks.isNotEmpty() || externalSubCues.isNotEmpty()),
                                onClick = {
                                    activePanel = togglePanel(activePanel, PlayerPanelType.SUBTITLES)
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                            ) { color -> SubtitlesIcon(color = color, size = 17.dp) }
                            PlayerIconPill(
                                onClick = {
                                    activePanel = togglePanel(activePanel, PlayerPanelType.AUDIO)
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                                contentDescription = stringResource(R.string.player_audio_title),
                                highlighted = audioBoostDb > 0 || activePanel == PlayerPanelType.AUDIO,
                            ) { color -> AudioTrackIcon(color = color, size = 18.dp) }
                            PlayerControlButton(
                                label = PlayerLogic.formatPlaybackSpeedLabel(playbackSpeed),
                                highlighted = playbackSpeed != 1.0f,
                                onClick = {
                                    activePanel = togglePanel(activePanel, PlayerPanelType.SPEED)
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                            ) { color -> SpeedIcon(color = color, size = 17.dp) }
                            PlayerIconPill(
                                onClick = {
                                    activePanel = togglePanel(activePanel, PlayerPanelType.ASPECT)
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                                contentDescription = stringResource(R.string.player_aspect_title),
                                highlighted = resizeMode != PlayerResizeMode.FIT || activePanel == PlayerPanelType.ASPECT,
                            ) { color -> AspectRatioIcon(color = color, size = 18.dp) }
                            PlayerIconPill(
                                onClick = {
                                    activePanel = togglePanel(activePanel, PlayerPanelType.BOOKMARKS)
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                                contentDescription = stringResource(R.string.player_bookmarks_title),
                                highlighted = bookmarks.isNotEmpty() || activePanel == PlayerPanelType.BOOKMARKS,
                            ) { color -> BookmarkIcon(color = color, size = 18.dp) }
                            PlayerIconPill(
                                onClick = {
                                    activePanel = togglePanel(activePanel, PlayerPanelType.SLEEP_TIMER)
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                                contentDescription = stringResource(R.string.player_sleep_title),
                                highlighted = sleepRemainingMin > 0,
                            ) { color -> SleepMoonIcon(color = color, size = 18.dp) }
                            PlayerControlButton(
                                label = stringResource(R.string.player_xray_button),
                                highlighted = activePanel == PlayerPanelType.XRAY,
                                onClick = {
                                    activePanel = togglePanel(activePanel, PlayerPanelType.XRAY)
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                            ) { color -> InfoIcon(color = color, size = 17.dp) }
                            PlayerIconPill(
                                onClick = {
                                    activePanel = togglePanel(activePanel, PlayerPanelType.INFO)
                                    lastInteractionMs = System.currentTimeMillis()
                                },
                                contentDescription = stringResource(R.string.player_info_title),
                                highlighted = activePanel == PlayerPanelType.INFO,
                            ) { color -> InfoIcon(color = color, size = 18.dp) }
                            PlayerIconPill(
                                onClick = ::openExternalPlayer,
                                contentDescription = stringResource(R.string.player_external),
                            ) { color -> ExternalPlayerIcon(color = color, size = 18.dp) }
                        }
                    }
                }
            }
        }

        // Interactive Playback Overlay (Bandersnatch)
        if (interactiveEngine != null) {
            if (interactiveEnabled) {
                InteractiveChoiceOverlay(
                    moment = activeInteractiveMoment,
                    progressFraction = interactiveProgress,
                    choiceLanguage = interactiveChoiceLang,
                    phoneDigits = interactivePhoneDigits,
                    onSelectChoice = { selected ->
                        val moment = activeInteractiveMoment ?: return@InteractiveChoiceOverlay
                        pendingInteractiveChoice = selected
                        activeInteractiveMoment = null
                        interactivePhoneDigits = ""
                        if (!moment.disableImmediateTransition) {
                            val nextSeg = interactiveEngine.resolveNextSegment(activeSegmentId, selected)
                            pendingInteractiveChoice = null
                            if (nextSeg != null) {
                                val targetMs = interactiveEngine.getSegmentStartMs(nextSeg)
                                exoPlayer.seekTo(targetMs)
                                positionMs = targetMs
                                lastInteractiveSegmentId = nextSeg
                                activeSegmentId = nextSeg
                                lastInteractiveTickMs = targetMs
                                interactiveEngine.recordVisit(nextSeg)
                            }
                        } else {
                            interactiveEngine.applyChoice(selected)
                        }
                    },
                    onPhoneDigit = { digit ->
                        val moment = activeInteractiveMoment ?: return@InteractiveChoiceOverlay
                        if (interactivePhoneDigits.length < 5) {
                            val updated = interactivePhoneDigits + digit.toString()
                            interactivePhoneDigits = updated
                            if (updated.length == 5) {
                                val resolved = interactiveEngine.resolvePhoneChoice(moment, updated)
                                if (resolved != null) {
                                    pendingInteractiveChoice = resolved
                                    activeInteractiveMoment = null
                                    interactivePhoneDigits = ""
                                    val nextSeg = interactiveEngine.resolveNextSegment(activeSegmentId, resolved)
                                    pendingInteractiveChoice = null
                                    if (nextSeg != null) {
                                        val targetMs = interactiveEngine.getSegmentStartMs(nextSeg)
                                        exoPlayer.seekTo(targetMs)
                                        positionMs = targetMs
                                        lastInteractiveSegmentId = nextSeg
                                        activeSegmentId = nextSeg
                                        lastInteractiveTickMs = targetMs
                                        interactiveEngine.recordVisit(nextSeg)
                                    }
                                }
                            }
                        }
                    },
                    onPhoneBackspace = {
                        if (interactivePhoneDigits.isNotEmpty()) {
                            interactivePhoneDigits = interactivePhoneDigits.dropLast(1)
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            AnimatedVisibility(
                visible = controlsVisible && !showBlockingError && !isEnded,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 24.dp, vertical = 18.dp),
            ) {
                InteractiveControlBar(
                    enabled = interactiveEnabled,
                    segmentId = activeSegmentId,
                    choiceLanguage = interactiveChoiceLang,
                    onToggleEnabled = { interactiveEnabled = !interactiveEnabled },
                    onToggleLanguage = {
                        interactiveChoiceLang = if (interactiveChoiceLang == ChoiceLanguage.PERSIAN) {
                            ChoiceLanguage.ENGLISH
                        } else {
                            ChoiceLanguage.PERSIAN
                        }
                    },
                    onResetBranches = {
                        interactiveEngine.reset()
                        pendingInteractiveChoice = null
                        activeInteractiveMoment = null
                        interactivePhoneDigits = ""
                        val startMs = interactiveEngine.getSegmentStartMs(interactiveEngine.initialSegment)
                        exoPlayer.seekTo(startMs)
                        positionMs = startMs
                        lastInteractiveSegmentId = interactiveEngine.initialSegment
                        activeSegmentId = interactiveEngine.initialSegment
                        lastInteractiveTickMs = startMs
                        transientNotice = context.getString(R.string.interactive_reset_done)
                        transientNoticeAt = System.currentTimeMillis()
                    },
                )
            }
        }

        // Slide-in Side Panel
        AnimatedVisibility(
            visible = activePanel != PlayerPanelType.NONE && !showBlockingError && !isEnded,
            enter = slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(200)) + fadeIn(tween(180)),
            exit = slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(180)) + fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            PlayerSidePanel(
                panelType = activePanel,
                subtitlesEnabled = subtitlesEnabled,
                subtitleTracks = subtitleTracks,
                externalSubName = externalSubName,
                secondarySubName = secondarySubName,
                xrayTitle = xrayTitle,
                xrayExtras = xrayExtras,
                subtitleSizeSp = subtitleSizeSp,
                subtitleBackground = subtitleBackground,
                subtitleColor = subtitleColor,
                subtitleBottomMarginPercent = subtitleBottomMarginPercent,
                subtitleDelayMs = subtitleDelayMs,
                audioTracks = audioTracks,
                audioBoostDb = audioBoostDb,
                availableLinks = availableLinks,
                activeUrl = activeUrl,
                playbackSpeed = playbackSpeed,
                resizeMode = resizeMode,
                seasons = seasons,
                activeSeason = activeSeason,
                activeEpisode = activeEpisode,
                bookmarks = bookmarks,
                sleepRemainingMin = sleepRemainingMin,
                telemetry = telemetry,
                onSelectSubtitleOff = {
                    subtitlesEnabled = false
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                    refreshTracks(exoPlayer.currentTracks)
                },
                onSelectSubtitleTrack = { option ->
                    externalSubCues = emptyList()
                    externalSubName = null
                    val group = exoPlayer.currentTracks.groups.getOrNull(option.groupIndex)
                    if (group != null) {
                        subtitlesEnabled = true
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
                            .build()
                        option.language?.let { lang ->
                            preferredSubLang = lang
                            scope.launch { prefsRepository.setSubtitleLanguage(lang) }
                        }
                        refreshTracks(exoPlayer.currentTracks)
                    }
                },
                onPickExternalSubtitle = {
                    subtitlePicker.launch(arrayOf("text/*", "application/x-subrip", "*/*"))
                },
                onClearExternalSubtitle = {
                    externalSubCues = emptyList()
                    externalSubName = null
                },
                onPickSecondarySubtitle = {
                    secondarySubtitlePicker.launch(arrayOf("text/*", "application/x-subrip", "*/*"))
                },
                onClearSecondarySubtitle = {
                    secondarySubCues = emptyList()
                    secondarySubName = null
                },
                onSelectSubtitleSize = { size ->
                    subtitleSizeSp = size
                    scope.launch { prefsRepository.setSubtitleSizeSp(size) }
                },
                onSelectSubtitleBg = { bg ->
                    subtitleBackground = bg
                    scope.launch { prefsRepository.setSubtitleBackground(bg) }
                },
                onSelectSubtitleColor = { color ->
                    subtitleColor = color
                    scope.launch { prefsRepository.setSubtitleColor(color) }
                },
                onSelectSubtitleMargin = { margin ->
                    subtitleBottomMarginPercent = margin
                    scope.launch { prefsRepository.setSubtitleBottomMarginPercent(margin) }
                },
                onAdjustSubtitleDelay = { delta ->
                    val next = (subtitleDelayMs + delta).coerceIn(-10_000, 10_000)
                    subtitleDelayMs = next
                    scope.launch { prefsRepository.setSubtitleDelayMs(next) }
                },
                onSelectAudioTrack = { option ->
                    val group = exoPlayer.currentTracks.groups.getOrNull(option.groupIndex)
                    if (group != null) {
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                            .buildUpon()
                            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
                            .build()
                        option.language?.let { lang ->
                            preferredAudioLang = lang
                            scope.launch { prefsRepository.setAudioLanguage(lang) }
                        }
                        refreshTracks(exoPlayer.currentTracks)
                    }
                },
                onSelectAudioBoost = { db ->
                    audioBoostDb = db
                    scope.launch { prefsRepository.setAudioBoostDb(db) }
                },
                onSelectQuality = ::switchQualityStream,
                onSelectSpeed = { speed ->
                    playbackSpeed = speed
                    exoPlayer.playbackParameters = PlaybackParameters(speed)
                    activePanel = PlayerPanelType.NONE
                },
                onSelectResizeMode = { mode ->
                    resizeMode = mode
                    activePanel = PlayerPanelType.NONE
                },
                onSelectEpisode = ::switchToEpisode,
                onAddBookmark = {
                    val label = PersianFormatters.formatDuration(positionMs / 1000L)
                    bookmarks = bookmarkStore.add(bookmarkKey, positionMs, label)
                    showNotice(bookmarkSavedTemplate)
                },
                onJumpBookmark = { bm ->
                    triggerSeekTo(bm.positionMs)
                    activePanel = PlayerPanelType.NONE
                },
                onDeleteBookmark = { bm ->
                    bookmarks = bookmarkStore.remove(bookmarkKey, bm.id)
                },
                onSelectSleepMinutes = { minutes ->
                    sleepTriggeredNotice = false
                    sleepEndEpochMs = if (minutes <= 0) 0L else System.currentTimeMillis() + minutes * 60_000L
                    activePanel = PlayerPanelType.NONE
                },
                onClose = { activePanel = PlayerPanelType.NONE },
            )
        }

        // Playback Ended Overlay
        if (isEnded && !showBlockingError) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xCC020617)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(FmColors.Surface)
                        .border(1.dp, FmColors.Hairline, RoundedCornerShape(18.dp))
                        .padding(horizontal = 40.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(text = title, style = MaterialTheme.typography.titleLarge, color = FmColors.TextMuted)
                    Text(
                        text = stringResource(R.string.player_ended_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = FmColors.TextPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        nextEpisode?.let { next ->
                            PlayerControlButton(
                                label = stringResource(R.string.player_next_episode),
                                primary = true,
                                modifier = Modifier.focusRequester(replayFocusRequester),
                                onClick = { switchToEpisode(next.seasonNumber, next.episodeNumber, next.url) },
                            ) { color -> NextEpisodeIcon(color = color, size = 18.dp) }
                        }
                        PlayerControlButton(
                            label = stringResource(R.string.player_replay),
                            primary = nextEpisode == null,
                            modifier = if (nextEpisode == null) Modifier.focusRequester(replayFocusRequester) else Modifier,
                            onClick = {
                                isEnded = false
                                exoPlayer.seekTo(0L)
                                exoPlayer.play()
                            },
                        ) { color -> ReplayIcon(color = color, size = 18.dp) }
                        PlayerControlButton(
                            label = stringResource(R.string.player_back),
                            onClick = onBack,
                        ) { color -> BackArrowRtlIcon(color = color, size = 18.dp) }
                    }
                }
            }
        }

        // Blocking Error Overlay (only after auto-reconnect retries are exhausted)
        if (showBlockingError) {
            val detailRes = when (errorKind) {
                PlayerErrorKind.NETWORK -> R.string.player_error_network
                PlayerErrorKind.SOURCE_NOT_FOUND -> R.string.player_error_not_found
                PlayerErrorKind.UNSUPPORTED_FORMAT -> R.string.player_error_format
                else -> R.string.player_error
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xE6020617)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(FmColors.Surface)
                        .border(1.dp, FmColors.Error.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 40.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.player_error),
                        style = MaterialTheme.typography.headlineMedium,
                        color = FmColors.Error,
                    )
                    Text(
                        text = stringResource(detailRes),
                        style = MaterialTheme.typography.bodyLarge,
                        color = FmColors.TextMuted,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        PlayerControlButton(
                            label = stringResource(R.string.retry),
                            primary = true,
                            modifier = Modifier.focusRequester(retryFocusRequester),
                            onClick = {
                                errorKind = null
                                reconnectAttempt = 0
                                isBuffering = true
                                exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(activeUrl)))
                                if (lastGoodPositionMs > 0L) exoPlayer.seekTo(lastGoodPositionMs)
                                exoPlayer.prepare()
                                exoPlayer.play()
                            },
                        ) { color -> ReplayIcon(color = color, size = 18.dp) }
                        PlayerControlButton(
                            label = stringResource(R.string.player_external),
                            onClick = ::openExternalPlayer,
                        ) { color -> ExternalPlayerIcon(color = color, size = 18.dp) }
                        PlayerControlButton(
                            label = stringResource(R.string.player_back),
                            onClick = onBack,
                        ) { color -> BackArrowRtlIcon(color = color, size = 18.dp) }
                    }
                }
            }
        }
    }
}

private fun togglePanel(current: PlayerPanelType, target: PlayerPanelType): PlayerPanelType =
    if (current == target) PlayerPanelType.NONE else target

@Composable
private fun StatusChip(text: String, accent: Boolean = false) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(FmColors.Surface.copy(alpha = 0.92f))
            .border(1.dp, if (accent) FmColors.Accent.copy(alpha = 0.65f) else FmColors.Border, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = if (accent) FmColors.Accent2 else FmColors.TextPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun PlayerTimeline(
    positionMs: Long,
    bufferedPositionMs: Long,
    durationMs: Long,
    bookmarks: List<PlayerBookmark>,
    onSeekDelta: (Long) -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val progress = PlayerLogic.calculateProgressFraction(positionMs, durationMs)
    val buffered = PlayerLogic.calculateProgressFraction(bufferedPositionMs, durationMs)
    val remainingMs = PlayerLogic.calculateRemainingMs(positionMs, durationMs)
    val percentInt = (progress * 100f).toInt().coerceIn(0, 100)
    val trackHeight by animateDpAsState(targetValue = if (isFocused) 9.dp else 5.dp, animationSpec = tween(150), label = "tlH")
    val thumbSize by animateDpAsState(targetValue = if (isFocused) 20.dp else 12.dp, animationSpec = tween(150), label = "tlT")

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            AnimatedVisibility(visible = isFocused && durationMs > 0L, enter = fadeIn(tween(120)), exit = fadeOut(tween(120))) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val clampedStart = progress.coerceIn(0.04f, 0.90f)
                    Spacer(modifier = Modifier.weight(clampedStart))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xEB0A101E))
                            .border(1.5.dp, FmColors.Accent, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = PersianFormatters.formatDuration(positionMs / 1000L),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = FmColors.Accent2,
                        )
                        Text(
                            text = stringResource(R.string.player_percent_badge, PersianFormatters.formatNumber(percentInt)),
                            style = MaterialTheme.typography.labelSmall,
                            color = FmColors.TextMuted,
                        )
                    }
                    Spacer(modifier = Modifier.weight((1f - clampedStart).coerceAtLeast(0.04f)))
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .onFocusChanged { isFocused = it.isFocused }
                    .focusable()
                    .onKeyEvent { event ->
                        if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                            val step = PlayerLogic.calculateAcceleratedSeekStep(event.nativeKeyEvent.repeatCount)
                            when (event.nativeKeyEvent.keyCode) {
                                KeyEvent.KEYCODE_DPAD_RIGHT -> { onSeekDelta(step); true }
                                KeyEvent.KEYCODE_DPAD_LEFT -> { onSeekDelta(-step); true }
                                else -> false
                            }
                        } else false
                    },
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(trackHeight)
                        .clip(CircleShape)
                        .background(Color(0x45FFFFFF)),
                ) {
                    if (buffered > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(buffered)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(Color(0x66CBD5E1)),
                        )
                    }
                    if (progress > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(FmColors.Accent, FmColors.Accent2),
                                    ),
                                ),
                        )
                    }
                }

                // Bookmark marker ticks on the timeline
                if (durationMs > 0L && bookmarks.isNotEmpty()) {
                    bookmarks.forEach { bm ->
                        val frac = PlayerLogic.calculateProgressFraction(bm.positionMs, durationMs).coerceIn(0.01f, 0.99f)
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Spacer(modifier = Modifier.weight(frac))
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.95f))
                                    .border(1.5.dp, FmColors.Background, CircleShape),
                            )
                            Spacer(modifier = Modifier.weight((1f - frac).coerceAtLeast(0.01f)))
                        }
                    }
                }

                // Scrubber thumb
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (progress > 0f) Spacer(modifier = Modifier.weight(progress.coerceAtLeast(0.001f)))
                    Box(
                        modifier = Modifier
                            .size(thumbSize)
                            .clip(CircleShape)
                            .background(if (isFocused) Color.White else FmColors.Accent2)
                            .border(
                                width = if (isFocused) 3.dp else 0.dp,
                                color = if (isFocused) FmColors.Accent else Color.Transparent,
                                shape = CircleShape,
                            ),
                    )
                    Spacer(modifier = Modifier.weight((1f - progress).coerceAtLeast(0.001f)))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = PersianFormatters.formatDuration(positionMs / 1000L),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (isFocused) FmColors.Accent2 else FmColors.TextPrimary,
                )
                if (isFocused) {
                    Text(text = stringResource(R.string.player_seek_hint), style = MaterialTheme.typography.labelMedium, color = FmColors.TextMuted)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (durationMs > 0L) {
                        Text(
                            text = stringResource(R.string.player_remaining, PersianFormatters.formatDuration(remainingMs / 1000L)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = FmColors.TextMuted,
                        )
                    }
                    Text(
                        text = PersianFormatters.formatDuration(durationMs / 1000L),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = FmColors.TextPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerIconPill(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    icon: @Composable (color: Color) -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(targetValue = if (isFocused) 1.08f else 1.0f, animationSpec = tween(150), label = "pillScale")
    Box(
        modifier = modifier
            .scale(scale)
            .size(40.dp)
            .clip(CircleShape)
            .background(if (isFocused) FmColors.Accent else FmColors.Surface.copy(alpha = if (highlighted) 0.95f else 0.78f))
            .border(
                BorderStroke(
                    width = if (isFocused) FmSpacing.FocusBorderWidth else 1.dp,
                    color = when {
                        isFocused -> FmColors.Accent2
                        highlighted -> FmColors.Accent.copy(alpha = 0.6f)
                        else -> FmColors.Hairline
                    },
                ),
                CircleShape,
            )
            .semantics { this.contentDescription = contentDescription }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        icon(when { isFocused -> FmColors.OnAccent; highlighted -> FmColors.Accent2; else -> FmColors.TextPrimary })
    }
}

@Composable
private fun PlayerControlButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    highlighted: Boolean = false,
    icon: @Composable (color: Color) -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(targetValue = if (isFocused) 1.06f else 1.0f, animationSpec = tween(150), label = "ctrlScale")
    val bg = when {
        primary && isFocused -> FmColors.Accent2
        primary -> FmColors.Accent
        isFocused -> Color(0xFF283548)
        highlighted -> FmColors.Surface.copy(alpha = 0.95f)
        else -> FmColors.Surface.copy(alpha = 0.72f)
    }
    val fg = when {
        primary -> FmColors.OnAccent
        highlighted && !isFocused -> FmColors.Accent2
        else -> FmColors.TextPrimary
    }
    val borderColor = when {
        isFocused -> FmColors.Accent
        highlighted -> FmColors.Accent.copy(alpha = 0.45f)
        primary -> Color.Transparent
        else -> FmColors.Hairline
    }
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(bg)
            .border(width = if (isFocused) FmSpacing.FocusBorderWidth else 1.dp, color = borderColor, shape = shape)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        icon(fg)
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium,
                letterSpacing = 0.sp,
            ),
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
private fun PlayerSidePanel(
    panelType: PlayerPanelType,
    subtitlesEnabled: Boolean,
    subtitleTracks: List<PlayerTrackOption>,
    externalSubName: String?,
    secondarySubName: String?,
    xrayTitle: Title?,
    xrayExtras: TitleExtras?,
    subtitleSizeSp: Int,
    subtitleBackground: String,
    subtitleColor: String,
    subtitleBottomMarginPercent: Int,
    subtitleDelayMs: Int,
    audioTracks: List<PlayerTrackOption>,
    audioBoostDb: Int,
    availableLinks: List<DownloadLink>,
    activeUrl: String,
    playbackSpeed: Float,
    resizeMode: PlayerResizeMode,
    seasons: List<Season>,
    activeSeason: Int?,
    activeEpisode: Int?,
    bookmarks: List<PlayerBookmark>,
    sleepRemainingMin: Int,
    telemetry: PlaybackTelemetry,
    onSelectSubtitleOff: () -> Unit,
    onSelectSubtitleTrack: (PlayerTrackOption) -> Unit,
    onPickExternalSubtitle: () -> Unit,
    onClearExternalSubtitle: () -> Unit,
    onPickSecondarySubtitle: () -> Unit,
    onClearSecondarySubtitle: () -> Unit,
    onSelectSubtitleSize: (Int) -> Unit,
    onSelectSubtitleBg: (String) -> Unit,
    onSelectSubtitleColor: (String) -> Unit,
    onSelectSubtitleMargin: (Int) -> Unit,
    onAdjustSubtitleDelay: (Int) -> Unit,
    onSelectAudioTrack: (PlayerTrackOption) -> Unit,
    onSelectAudioBoost: (Int) -> Unit,
    onSelectQuality: (String) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSelectResizeMode: (PlayerResizeMode) -> Unit,
    onSelectEpisode: (season: Int, episode: Int, url: String) -> Unit,
    onAddBookmark: () -> Unit,
    onJumpBookmark: (PlayerBookmark) -> Unit,
    onDeleteBookmark: (PlayerBookmark) -> Unit,
    onSelectSleepMinutes: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val firstOptionFocus = remember { FocusRequester() }
    LaunchedEffect(panelType) {
        delay(80L)
        runCatching { firstOptionFocus.requestFocus() }
    }

    val panelTitle = when (panelType) {
        PlayerPanelType.SUBTITLES -> stringResource(R.string.player_subtitles_title)
        PlayerPanelType.AUDIO -> stringResource(R.string.player_audio_title)
        PlayerPanelType.QUALITY -> stringResource(R.string.player_quality_title)
        PlayerPanelType.SPEED -> stringResource(R.string.player_speed_title)
        PlayerPanelType.ASPECT -> stringResource(R.string.player_aspect_title)
        PlayerPanelType.EPISODES -> stringResource(R.string.player_episodes_title)
        PlayerPanelType.BOOKMARKS -> stringResource(R.string.player_bookmarks_title)
        PlayerPanelType.SLEEP_TIMER -> stringResource(R.string.player_sleep_title)
        PlayerPanelType.INFO -> stringResource(R.string.player_info_title)
        PlayerPanelType.XRAY -> stringResource(R.string.player_xray_title)
        PlayerPanelType.NONE -> ""
    }

    Column(
        modifier = Modifier
            .width(356.dp)
            .fillMaxHeight()
            .background(FmColors.GlassStrong)
            .border(BorderStroke(1.dp, FmColors.Hairline))
            .padding(horizontal = 24.dp, vertical = 26.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = panelTitle, style = MaterialTheme.typography.headlineSmall, color = FmColors.Accent2)
            FmActionButton(label = stringResource(R.string.player_close), onClick = onClose)
        }
        Spacer(modifier = Modifier.height(4.dp))

        when (panelType) {
            PlayerPanelType.SUBTITLES -> {
                PanelOptionRow(
                    label = stringResource(R.string.player_off),
                    selected = !subtitlesEnabled,
                    modifier = Modifier.focusRequester(firstOptionFocus),
                    onClick = onSelectSubtitleOff,
                )
                PanelOptionRow(
                    label = stringResource(R.string.player_sub_load_file),
                    selected = false,
                    onClick = onPickExternalSubtitle,
                )
                if (!externalSubName.isNullOrBlank()) {
                    PanelOptionRow(
                        label = stringResource(R.string.player_sub_external_loaded, externalSubName),
                        selected = subtitlesEnabled,
                        onClick = onClearExternalSubtitle,
                    )
                }
                PanelOptionRow(
                    label = stringResource(R.string.player_sub_dual_load),
                    selected = false,
                    onClick = onPickSecondarySubtitle,
                )
                if (!secondarySubName.isNullOrBlank()) {
                    PanelOptionRow(
                        label = stringResource(R.string.player_sub_dual_loaded, secondarySubName),
                        selected = true,
                        onClick = onClearSecondarySubtitle,
                    )
                }
                subtitleTracks.forEach { track ->
                    PanelOptionRow(
                        label = track.label,
                        selected = track.isSelected,
                        onClick = { onSelectSubtitleTrack(track) },
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                PanelDivider()
                Text(text = stringResource(R.string.player_sub_delay_label), style = MaterialTheme.typography.labelLarge, color = FmColors.Accent2)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompactOptionChip(label = "−۰.۵s", selected = false, onClick = { onAdjustSubtitleDelay(-500) }, modifier = Modifier.weight(1f))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = PlayerLogic.formatSubtitleDelayLabel(subtitleDelayMs),
                                style = MaterialTheme.typography.titleMedium,
                                color = FmColors.TextPrimary,
                            )
                        }
                    }
                    CompactOptionChip(label = "+۰.۵s", selected = false, onClick = { onAdjustSubtitleDelay(500) }, modifier = Modifier.weight(1f))
                }

                Text(text = stringResource(R.string.player_sub_style_title), style = MaterialTheme.typography.labelLarge, color = FmColors.Accent2)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        18 to R.string.player_sub_size_small,
                        22 to R.string.player_sub_size_medium,
                        26 to R.string.player_sub_size_large,
                        30 to R.string.player_sub_size_xlarge,
                    ).forEach { (sp, res) ->
                        CompactOptionChip(label = stringResource(res), selected = subtitleSizeSp == sp, onClick = { onSelectSubtitleSize(sp) }, modifier = Modifier.weight(1f))
                    }
                }
                Text(text = stringResource(R.string.player_sub_bg_label), style = MaterialTheme.typography.labelLarge, color = FmColors.TextMuted)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "none" to R.string.player_sub_bg_none,
                        "semi" to R.string.player_sub_bg_semi,
                        "solid" to R.string.player_sub_bg_solid,
                    ).forEach { (key, res) ->
                        CompactOptionChip(label = stringResource(res), selected = subtitleBackground == key, onClick = { onSelectSubtitleBg(key) }, modifier = Modifier.weight(1f))
                    }
                }
                Text(text = stringResource(R.string.player_sub_color_label), style = MaterialTheme.typography.labelLarge, color = FmColors.TextMuted)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompactOptionChip(label = stringResource(R.string.player_sub_color_white), selected = subtitleColor == "white", onClick = { onSelectSubtitleColor("white") }, modifier = Modifier.weight(1f))
                    CompactOptionChip(label = stringResource(R.string.player_sub_color_amber), selected = subtitleColor == "amber", onClick = { onSelectSubtitleColor("amber") }, modifier = Modifier.weight(1f))
                }
                Text(text = stringResource(R.string.player_sub_margin_label), style = MaterialTheme.typography.labelLarge, color = FmColors.TextMuted)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlayerLogic.SUBTITLE_MARGIN_OPTIONS.forEach { pct ->
                        CompactOptionChip(
                            label = stringResource(R.string.player_sub_margin_value, PersianFormatters.formatNumber(pct)),
                            selected = subtitleBottomMarginPercent == pct,
                            onClick = { onSelectSubtitleMargin(pct) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            PlayerPanelType.AUDIO -> {
                if (audioTracks.isEmpty()) {
                    Text(text = stringResource(R.string.player_audio_default), style = MaterialTheme.typography.bodyMedium, color = FmColors.TextMuted)
                } else {
                    audioTracks.forEachIndexed { idx, track ->
                        PanelOptionRow(
                            label = track.label,
                            selected = track.isSelected,
                            modifier = if (idx == 0) Modifier.focusRequester(firstOptionFocus) else Modifier,
                            onClick = { onSelectAudioTrack(track) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                PanelDivider()
                Text(text = stringResource(R.string.player_audio_boost_label), style = MaterialTheme.typography.labelLarge, color = FmColors.Accent2)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlayerLogic.AUDIO_BOOST_DB_OPTIONS.forEachIndexed { idx, db ->
                        val label = if (db == 0) stringResource(R.string.player_off) else stringResource(R.string.player_audio_boost_db, PersianFormatters.formatNumber(db))
                        CompactOptionChip(
                            label = label,
                            selected = audioBoostDb == db,
                            onClick = { onSelectAudioBoost(db) },
                            modifier = Modifier.weight(1f).then(if (audioTracks.isEmpty() && idx == 0) Modifier.focusRequester(firstOptionFocus) else Modifier),
                        )
                    }
                }
            }

            PlayerPanelType.QUALITY -> {
                availableLinks.forEachIndexed { idx, link ->
                    val label = buildString {
                        append(link.quality.ifBlank { "Auto" })
                        if (!link.size.isNullOrBlank()) append("  (${link.size})")
                    }
                    PanelOptionRow(
                        label = label,
                        selected = link.url == activeUrl,
                        modifier = if (idx == 0) Modifier.focusRequester(firstOptionFocus) else Modifier,
                        onClick = { onSelectQuality(link.url) },
                    )
                }
            }

            PlayerPanelType.SPEED -> {
                PlayerLogic.SPEED_OPTIONS.forEachIndexed { idx, speed ->
                    PanelOptionRow(
                        label = PlayerLogic.formatPlaybackSpeedLabel(speed),
                        selected = speed == playbackSpeed,
                        modifier = if (idx == 0) Modifier.focusRequester(firstOptionFocus) else Modifier,
                        onClick = { onSelectSpeed(speed) },
                    )
                }
            }

            PlayerPanelType.ASPECT -> {
                listOf(
                    PlayerResizeMode.FIT to R.string.player_aspect_fit,
                    PlayerResizeMode.ZOOM to R.string.player_aspect_zoom,
                    PlayerResizeMode.FILL to R.string.player_aspect_fill,
                ).forEachIndexed { idx, (mode, labelRes) ->
                    PanelOptionRow(
                        label = stringResource(labelRes),
                        selected = mode == resizeMode,
                        modifier = if (idx == 0) Modifier.focusRequester(firstOptionFocus) else Modifier,
                        onClick = { onSelectResizeMode(mode) },
                    )
                }
            }

            PlayerPanelType.EPISODES -> {
                var focusAssigned = false
                seasons.forEach { season ->
                    val seasonHeader = season.name.trim().ifBlank {
                        stringResource(R.string.detail_season_label, PersianFormatters.formatNumber(season.seasonNumber))
                    }
                    Text(
                        text = seasonHeader,
                        style = MaterialTheme.typography.titleMedium,
                        color = FmColors.Accent2,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    season.episodes.forEach { ep ->
                        val epUrl = ep.url ?: return@forEach
                        val isCurrent = season.seasonNumber == activeSeason && ep.number == activeEpisode
                        val label = buildString {
                            if (ep.name.isNotBlank() && ep.name != ep.number.toString()) {
                                append(ep.name)
                            } else {
                                append(stringResource(R.string.detail_episode_label, PersianFormatters.formatNumber(ep.number)))
                            }
                            if (isCurrent) {
                                append(" — ")
                                append(stringResource(R.string.player_now_playing_ep))
                            }
                        }
                        val mod = if (!focusAssigned) { focusAssigned = true; Modifier.focusRequester(firstOptionFocus) } else Modifier
                        PanelOptionRow(label = label, selected = isCurrent, modifier = mod, onClick = { onSelectEpisode(season.seasonNumber, ep.number, epUrl) })
                    }
                }
            }

            PlayerPanelType.BOOKMARKS -> {
                FmActionButton(
                    label = stringResource(R.string.player_bookmark_add),
                    primary = true,
                    modifier = Modifier.fillMaxWidth().focusRequester(firstOptionFocus),
                    onClick = onAddBookmark,
                )
                if (bookmarks.isEmpty()) {
                    Text(text = stringResource(R.string.player_bookmarks_empty), style = MaterialTheme.typography.bodyMedium, color = FmColors.TextMuted, modifier = Modifier.padding(top = 8.dp))
                } else {
                    bookmarks.forEach { bm ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PanelOptionRow(
                                label = bm.label,
                                selected = false,
                                modifier = Modifier.weight(1f),
                                onClick = { onJumpBookmark(bm) },
                            )
                            PlayerIconPill(
                                onClick = { onDeleteBookmark(bm) },
                                contentDescription = stringResource(R.string.downloads_delete),
                            ) { color -> TrashIcon(color = color, size = 16.dp) }
                        }
                    }
                }
            }

            PlayerPanelType.SLEEP_TIMER -> {
                PlayerLogic.SLEEP_TIMER_MINUTES.forEachIndexed { idx, minutes ->
                    val label = if (minutes == 0) stringResource(R.string.player_off) else stringResource(R.string.player_sleep_minutes, PersianFormatters.formatNumber(minutes))
                    PanelOptionRow(
                        label = label,
                        selected = if (minutes == 0) sleepRemainingMin == 0 else false,
                        modifier = if (idx == 0) Modifier.focusRequester(firstOptionFocus) else Modifier,
                        onClick = { onSelectSleepMinutes(minutes) },
                    )
                }
            }

            PlayerPanelType.INFO -> {
                telemetry.resolution?.let { InfoRow(stringResource(R.string.player_info_resolution), it) }
                telemetry.videoCodec?.let { InfoRow(stringResource(R.string.player_info_video_codec), it) }
                telemetry.frameRate?.let { InfoRow(stringResource(R.string.player_info_fps), PersianFormatters.toPersianDigits(String.format("%.2f", it))) }
                telemetry.audioCodec?.let { InfoRow(stringResource(R.string.player_info_audio_codec), it) }
                telemetry.audioChannels?.let { InfoRow(stringResource(R.string.player_info_channels), PersianFormatters.formatNumber(it)) }
                InfoRow(stringResource(R.string.player_info_buffer), stringResource(R.string.player_info_seconds, PersianFormatters.formatNumber(telemetry.bufferedAheadSeconds.toInt())))
                InfoRow(stringResource(R.string.player_decoder_fallback), stringResource(R.string.settings_on))
            }

            PlayerPanelType.XRAY -> {
                val meta = xrayTitle
                val extras = xrayExtras
                if (meta == null && extras == null) {
                    Text(
                        text = stringResource(R.string.player_xray_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = FmColors.TextMuted,
                    )
                } else {
                    meta?.let { t ->
                        Text(
                            text = t.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = FmColors.TextPrimary,
                        )
                        val infoLine = buildList {
                            t.year?.let { add(PersianFormatters.formatNumber(it)) }
                            t.rating?.let { add(PersianFormatters.formatRating(it)) }
                            t.runtimeMinutes?.let {
                                add(stringResource(R.string.detail_runtime_minutes, PersianFormatters.formatNumber(it)))
                            }
                        }.joinToString("   ")
                        if (infoLine.isNotEmpty()) {
                            Text(
                                text = infoLine,
                                style = MaterialTheme.typography.bodyMedium,
                                color = FmColors.Accent2,
                            )
                        }
                        extras?.director?.let { dir ->
                            Text(
                                text = stringResource(R.string.detail_director_label, dir.name),
                                style = MaterialTheme.typography.bodyMedium,
                                color = FmColors.Accent,
                            )
                        }
                        t.overview?.takeIf { it.isNotBlank() }?.let { ov ->
                            Text(
                                text = ov,
                                style = MaterialTheme.typography.bodySmall,
                                color = FmColors.TextMuted,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    val cast = extras?.cast.orEmpty()
                    if (cast.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        PanelDivider()
                        Text(
                            text = stringResource(R.string.player_xray_cast),
                            style = MaterialTheme.typography.labelLarge,
                            color = FmColors.Accent2,
                        )
                        cast.take(8).forEach { member ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(FmColors.Surface.copy(alpha = 0.65f))
                                    .border(1.dp, FmColors.Hairline, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = member.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = FmColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                member.character?.let { role ->
                                    Text(
                                        text = role,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = FmColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            PlayerPanelType.NONE -> Unit
        }
    }
}

@Composable
private fun PanelDivider() {
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(FmColors.Hairline))
}

@Composable
private fun CompactOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(when { isFocused -> FmColors.Accent.copy(alpha = 0.25f); selected -> FmColors.Accent; else -> FmColors.Surface.copy(alpha = 0.65f) })
            .border(width = if (isFocused) FmSpacing.FocusBorderWidth else 1.dp, color = if (isFocused) FmColors.Accent2 else if (selected) FmColors.Accent else FmColors.Hairline, shape = shape)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = if (selected && !isFocused) FmColors.OnAccent else FmColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(FmColors.Surface.copy(alpha = 0.6f))
            .border(1.dp, FmColors.Hairline, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = FmColors.TextMuted)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(text = value, style = MaterialTheme.typography.titleMedium, color = FmColors.TextPrimary)
        }
    }
}

@Composable
private fun PanelOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(when { isFocused -> FmColors.Accent.copy(alpha = 0.22f); selected -> FmColors.Surface; else -> FmColors.Surface.copy(alpha = 0.45f) })
            .border(width = if (isFocused) FmSpacing.FocusBorderWidth else 1.dp, color = if (isFocused) FmColors.Accent else if (selected) FmColors.Accent.copy(alpha = 0.5f) else FmColors.Hairline, shape = shape)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected || isFocused) FmColors.TextPrimary else FmColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            CheckIcon(color = FmColors.Accent2, size = 18.dp)
        }
    }
}
