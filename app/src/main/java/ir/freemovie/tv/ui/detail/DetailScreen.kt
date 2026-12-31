package ir.freemovie.tv.ui.detail

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import ir.freemovie.tv.BuildConfig
import ir.freemovie.tv.R
import ir.freemovie.tv.core.database.MyListDao
import ir.freemovie.tv.core.database.MyListEntity
import ir.freemovie.tv.core.database.WatchProgressDao
import ir.freemovie.tv.core.designsystem.components.FmActionButton
import ir.freemovie.tv.core.designsystem.components.FmFocusableCard
import ir.freemovie.tv.core.designsystem.components.FmLoadingView
import ir.freemovie.tv.core.designsystem.components.FmMessageState
import ir.freemovie.tv.core.designsystem.components.FmOfflineBanner
import ir.freemovie.tv.core.designsystem.components.FmQualityBadge
import ir.freemovie.tv.core.designsystem.components.FmSpacing
import ir.freemovie.tv.core.designsystem.components.PersianFormatters
import ir.freemovie.tv.core.designsystem.theme.FmColors
import ir.freemovie.tv.core.designsystem.theme.LocalCompactLayout
import ir.freemovie.tv.core.model.CastMember
import ir.freemovie.tv.core.model.DownloadLink
import ir.freemovie.tv.core.model.StremioStream
import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.core.model.TitleExtras
import ir.freemovie.tv.core.model.TitleType
import ir.freemovie.tv.core.network.AppError
import ir.freemovie.tv.core.network.AppResult
import ir.freemovie.tv.core.network.stremio.StremioDeepLink
import ir.freemovie.tv.core.network.stremio.StremioResult
import ir.freemovie.tv.core.network.tvi.TviMcpResult
import ir.freemovie.tv.core.datastore.UserPreferences
import ir.freemovie.tv.core.datastore.UserPreferencesRepository
import ir.freemovie.tv.data.CatalogRepository
import ir.freemovie.tv.data.DownloadRepository
import ir.freemovie.tv.data.TitleDetailsBundle
import ir.freemovie.tv.remote.RemoteQueueItemDto
import ir.freemovie.tv.remote.TvConnectManager
import ir.freemovie.tv.stremio.StremioManager
import ir.freemovie.tv.tvi.TviSyncManager
import org.koin.compose.koinInject
import ir.freemovie.tv.ui.cinephile.rememberAmbientColor
import ir.freemovie.tv.ui.player.interactive.BandersnatchEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DetailUiState {
    data object Loading : DetailUiState
    data class Content(val bundle: TitleDetailsBundle) : DetailUiState
    data class Error(val messageRes: Int) : DetailUiState
}

class DetailViewModel(
    private val typeParam: String,
    private val tmdbId: Int,
    private val catalogRepository: CatalogRepository,
    private val myListDao: MyListDao,
    private val downloadRepository: DownloadRepository,
    private val watchProgressDao: WatchProgressDao,
) : ViewModel() {
    private val titleType = if (typeParam.equals("tv", ignoreCase = true)) TitleType.TV else TitleType.MOVIE
    private val titleKey = "${titleType.name.lowercase()}:$tmdbId"

    private val _state = MutableStateFlow<DetailUiState>(DetailUiState.Loading)
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    private val _extras = MutableStateFlow<TitleExtras?>(null)
    val extras: StateFlow<TitleExtras?> = _extras.asStateFlow()

    private val _noticeRes = MutableStateFlow<Int?>(null)
    val noticeRes: StateFlow<Int?> = _noticeRes.asStateFlow()

    val isInMyList: StateFlow<Boolean> = myListDao.observeContains(titleKey)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val watchedKeys: StateFlow<Set<String>> = watchProgressDao.observeAll()
        .map { list -> list.map { it.titleId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val imageConfig get() = catalogRepository.config

    init {
        load(forceRefreshLinks = false)
        viewModelScope.launch {
            val res = catalogRepository.loadTitleExtras(titleType, tmdbId)
            if (res is AppResult.Success) {
                _extras.value = res.data
            }
        }
    }

    fun load(forceRefreshLinks: Boolean) {
        viewModelScope.launch {
            _state.value = DetailUiState.Loading
            when (val res = catalogRepository.loadTitleDetails(titleType, tmdbId, forceRefreshLinks)) {
                is AppResult.Success -> _state.value = DetailUiState.Content(res.data)
                is AppResult.Failure -> {
                    val msg = if (res.error is AppError.NotConfigured) R.string.home_not_configured else R.string.error_network
                    _state.value = DetailUiState.Error(msg)
                }
            }
        }
    }

    fun toggleMyList() {
        viewModelScope.launch {
            if (isInMyList.value) {
                myListDao.remove(titleKey)
            } else {
                myListDao.add(MyListEntity(titleId = titleKey, addedAt = System.currentTimeMillis()))
            }
        }
    }

    fun startDownload(quality: String, url: String, seasonNumber: Int? = null, episodeNumber: Int? = null) {
        viewModelScope.launch {
            val ok = downloadRepository.enqueueDownload(titleKey, quality, url, seasonNumber, episodeNumber)
            _noticeRes.value = if (ok) R.string.download_started else R.string.insufficient_storage
        }
    }
}

@Composable
fun DetailScreen(
    viewModel: DetailViewModel,
    onPlay: (titleId: String, title: String, url: String, season: Int?, episode: Int?) -> Unit,
    onTitleClick: (Title) -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val extras by viewModel.extras.collectAsState()
    val watchedKeys by viewModel.watchedKeys.collectAsState()
    val inMyList by viewModel.isInMyList.collectAsState()
    val noticeRes by viewModel.noticeRes.collectAsState()
    val tvConnectManager: TvConnectManager = koinInject()
    val tvConnState by tvConnectManager.state.collectAsState()
    val canCastToTv = BuildConfig.IS_MOBILE && tvConnState.isConnected
    val prefsRepository: UserPreferencesRepository = koinInject()
    val prefs by prefsRepository.preferences.collectAsState(initial = UserPreferences())
    val tviSyncManager: TviSyncManager = koinInject()
    val stremioManager: StremioManager = koinInject()
    val context = LocalContext.current
    val tviScope = rememberCoroutineScope()
    var tviActionFeedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var stremioStreams by remember { mutableStateOf<List<StremioStream>>(emptyList()) }
    var stremioFeedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    val loadedTitle = (state as? DetailUiState.Content)?.bundle?.title
    LaunchedEffect(loadedTitle?.key, prefs.stremioAddonsJson) {
        stremioStreams = if (loadedTitle != null) {
            runCatching { stremioManager.fetchStreamsForTitle(loadedTitle) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
    }

    val heroUrl = (state as? DetailUiState.Content)?.bundle?.title?.let {
        viewModel.imageConfig.backdropUrl(it.backdropPath, "w780")
            ?: viewModel.imageConfig.posterUrl(it.posterPath, "w342")
    }
    val ambientColor = rememberAmbientColor(heroUrl)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.Background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(ambientColor.copy(alpha = 0.24f), Color.Transparent),
                        radius = 1050f,
                    ),
                ),
        )
        when (val current = state) {
            is DetailUiState.Loading -> FmLoadingView(stringResource(R.string.detail_loading))
            is DetailUiState.Error -> FmMessageState(
                title = stringResource(current.messageRes),
                actionLabel = stringResource(R.string.retry),
                onAction = { viewModel.load(true) },
                isError = true,
            )
            is DetailUiState.Content -> {
                val bundle = current.bundle
                val title = bundle.title
                val isCompact = LocalCompactLayout.current
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = FmSpacing.horizontalSafe(),
                        vertical = FmSpacing.verticalSafe(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (isCompact) 16.dp else 20.dp),
                ) {
                    if (bundle.fromCache) {
                        item { FmOfflineBanner(stringResource(R.string.offline_banner)) }
                    }
                    noticeRes?.let { resId ->
                        item { FmOfflineBanner(stringResource(resId)) }
                    }

                    item {
                        @OptIn(ExperimentalLayoutApi::class)
                        @Composable
                        fun InfoBlock(blockModifier: Modifier = Modifier) {
                            Column(
                                modifier = blockModifier,
                                verticalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 10.dp),
                                horizontalAlignment = if (isCompact) Alignment.CenterHorizontally else Alignment.Start,
                            ) {
                                Text(
                                    text = title.title,
                                    style = if (isCompact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
                                    color = FmColors.TextPrimary,
                                )
                                title.titleEn?.takeIf { it != title.title }?.let { en ->
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            text = en,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = FmColors.TextMuted,
                                        )
                                    }
                                }
                                val metadata = buildList {
                                    title.year?.let { add(PersianFormatters.formatNumber(it)) }
                                    title.rating?.let { add(PersianFormatters.formatRating(it)) }
                                    title.runtimeMinutes?.let {
                                        add(stringResource(R.string.detail_runtime_minutes, PersianFormatters.formatNumber(it)))
                                    }
                                }.joinToString("   ")
                                if (metadata.isNotEmpty()) {
                                    Text(
                                        text = metadata,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = FmColors.Accent2,
                                    )
                                }
                                if (title.genres.isNotEmpty()) {
                                    Text(
                                        text = title.genres.joinToString("، "),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = FmColors.TextMuted,
                                    )
                                }
                                extras?.director?.let { dir ->
                                    Text(
                                        text = stringResource(R.string.detail_director_label, dir.name),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = FmColors.Accent,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                                title.overview?.let { overview ->
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = overview,
                                        style = if (isCompact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                                        color = FmColors.TextPrimary,
                                    )
                                }
                                if (BandersnatchEngine.isBandersnatch(title.tmdbId)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(FmColors.Accent.copy(alpha = 0.16f))
                                            .border(1.dp, FmColors.Accent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.interactive_badge),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = FmColors.Accent2,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = stringResource(R.string.interactive_detail_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = FmColors.TextPrimary,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    FmActionButton(
                                        label = stringResource(
                                            if (inMyList) R.string.detail_remove_from_list else R.string.detail_add_to_list,
                                        ),
                                        onClick = viewModel::toggleMyList,
                                    )
                                    FmActionButton(
                                        label = stringResource(R.string.refresh),
                                        onClick = { viewModel.load(true) },
                                    )
                                    if (prefs.tviMcpToken.isNotEmpty()) {
                                        val queryTitle = title.titleEn?.takeIf { it.isNotBlank() } ?: title.title
                                        val releaseYear = title.year
                                        if (title.type == TitleType.MOVIE) {
                                            FmActionButton(
                                                label = stringResource(R.string.tvi_mark_watched),
                                                onClick = {
                                                    tviScope.launch {
                                                        tviActionFeedback = when (val r = tviSyncManager.markMovieStatus(queryTitle, "watched", year = releaseYear)) {
                                                            is TviMcpResult.Success -> r.data to false
                                                            is TviMcpResult.Error -> r.message to true
                                                        }
                                                    }
                                                },
                                            )
                                            FmActionButton(
                                                label = stringResource(R.string.tvi_add_watchlist),
                                                onClick = {
                                                    tviScope.launch {
                                                        tviActionFeedback = when (val r = tviSyncManager.markMovieStatus(queryTitle, "watchlist", year = releaseYear)) {
                                                            is TviMcpResult.Success -> r.data to false
                                                            is TviMcpResult.Error -> r.message to true
                                                        }
                                                    }
                                                },
                                            )
                                        } else {
                                            FmActionButton(
                                                label = stringResource(R.string.tvi_mark_watched),
                                                onClick = {
                                                    tviScope.launch {
                                                        tviActionFeedback = when (val r = tviSyncManager.markSeriesWatched(queryTitle)) {
                                                            is TviMcpResult.Success -> r.data to false
                                                            is TviMcpResult.Error -> r.message to true
                                                        }
                                                    }
                                                },
                                            )
                                            FmActionButton(
                                                label = stringResource(R.string.tvi_unmark_watched),
                                                onClick = {
                                                    tviScope.launch {
                                                        tviActionFeedback = when (val r = tviSyncManager.unmarkSeriesWatched(queryTitle)) {
                                                            is TviMcpResult.Success -> r.data to false
                                                            is TviMcpResult.Error -> r.message to true
                                                        }
                                                    }
                                                },
                                            )
                                        }
                                        FmActionButton(
                                            label = stringResource(R.string.tvi_toggle_favorite),
                                            onClick = {
                                                tviScope.launch {
                                                    tviActionFeedback = when (val r = tviSyncManager.toggleFavorite(queryTitle)) {
                                                        is TviMcpResult.Success -> r.data to false
                                                        is TviMcpResult.Error -> r.message to true
                                                    }
                                                }
                                            },
                                        )
                                    }
                                }
                                tviActionFeedback?.let { (msg, isErr) ->
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isErr) FmColors.Error else FmColors.Accent2,
                                    )
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FmActionButton(
                                        label = stringResource(R.string.stremio_open_in_app),
                                        onClick = {
                                            val stremioType = if (title.type == TitleType.TV) "series" else "movie"
                                            val imdbId = title.imdbId?.takeIf { it.startsWith("tt") }
                                            val appUri = if (imdbId != null) {
                                                StremioDeepLink.detailUri(stremioType, imdbId)
                                            } else {
                                                StremioDeepLink.searchUri(title.titleEn ?: title.title)
                                            }
                                            val webUri = if (imdbId != null) {
                                                StremioDeepLink.webDetailUrl(stremioType, imdbId)
                                            } else {
                                                StremioDeepLink.webSearchUrl(title.titleEn ?: title.title)
                                            }
                                            val opened = runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(appUri)))
                                            }.isSuccess
                                            if (!opened) {
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webUri)))
                                                }
                                            }
                                        },
                                    )
                                    if (prefs.stremioConnected && prefs.stremioAuthKey.isNotBlank()) {
                                        FmActionButton(
                                            label = stringResource(R.string.stremio_add_to_library),
                                            onClick = {
                                                tviScope.launch {
                                                    val poster = viewModel.imageConfig.posterUrl(title.posterPath)
                                                    stremioFeedback = when (val r = stremioManager.addToLibrary(title, poster)) {
                                                        is StremioResult.Success -> r.data to false
                                                        is StremioResult.Error -> r.message to true
                                                    }
                                                }
                                            },
                                        )
                                    }
                                }
                                stremioFeedback?.let { (msg, isErr) ->
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isErr) FmColors.Error else FmColors.Accent2,
                                    )
                                }
                            }
                        }

                        if (isCompact) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                AsyncImage(
                                    model = viewModel.imageConfig.posterUrl(title.posterPath),
                                    contentDescription = title.title,
                                    contentScale = ContentScale.Crop,
                                    placeholder = painterResource(R.drawable.default_poster),
                                    error = painterResource(R.drawable.default_poster),
                                    modifier = Modifier
                                        .width(156.dp)
                                        .aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(FmSpacing.CardRadius)),
                                )
                                InfoBlock(Modifier.fillMaxWidth())
                            }
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(28.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                AsyncImage(
                                    model = viewModel.imageConfig.posterUrl(title.posterPath),
                                    contentDescription = title.title,
                                    contentScale = ContentScale.Crop,
                                    placeholder = painterResource(R.drawable.default_poster),
                                    error = painterResource(R.drawable.default_poster),
                                    modifier = Modifier
                                        .width(210.dp)
                                        .aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(FmSpacing.CardRadius)),
                                )
                                InfoBlock(Modifier.weight(1f))
                            }
                        }
                    }

                    if (stremioStreams.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.stremio_addon_streams_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = FmColors.TextPrimary,
                            )
                        }
                        items(stremioStreams) { stream ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(FmSpacing.CardRadius))
                                    .background(FmColors.Surface)
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stream.displayLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = FmColors.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    stream.addonName?.let { addonName ->
                                        Text(
                                            text = if (stream.isDirectPlayable) addonName
                                            else "$addonName · ${stringResource(R.string.stremio_stream_torrent_hint)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = FmColors.TextMuted,
                                        )
                                    }
                                }
                                if (stream.isDirectPlayable && !stream.url.isNullOrBlank()) {
                                    FmActionButton(
                                        label = stringResource(R.string.stremio_play_stream),
                                        primary = true,
                                        onClick = { onPlay(title.key, title.title, stream.url!!, null, null) },
                                    )
                                } else {
                                    val target = stream.externalUrl ?: title.imdbId?.let {
                                        StremioDeepLink.detailUri(if (title.type == TitleType.TV) "series" else "movie", it)
                                    }
                                    if (!target.isNullOrBlank()) {
                                        FmActionButton(
                                            label = stringResource(R.string.stremio_open_external),
                                            onClick = {
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (stremioStreams.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.stremio_addon_streams_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = FmColors.TextPrimary,
                            )
                        }
                        items(stremioStreams) { stream ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(FmSpacing.CardRadius))
                                    .background(FmColors.Surface)
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stream.displayLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = FmColors.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    stream.addonName?.let { addonName ->
                                        Text(
                                            text = if (stream.isDirectPlayable) addonName
                                            else "$addonName · ${stringResource(R.string.stremio_stream_torrent_hint)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = FmColors.TextMuted,
                                        )
                                    }
                                }
                                if (stream.isDirectPlayable && !stream.url.isNullOrBlank()) {
                                    FmActionButton(
                                        label = stringResource(R.string.stremio_play_stream),
                                        primary = true,
                                        onClick = { onPlay(title.key, title.title, stream.url!!, null, null) },
                                    )
                                } else {
                                    val target = stream.externalUrl ?: title.imdbId?.let {
                                        StremioDeepLink.detailUri(if (title.type == TitleType.TV) "series" else "movie", it)
                                    }
                                    if (!target.isNullOrBlank()) {
                                        FmActionButton(
                                            label = stringResource(R.string.stremio_open_external),
                                            onClick = {
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (title.type == TitleType.MOVIE) {
                        item {
                            Text(
                                text = stringResource(R.string.detail_links_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = FmColors.TextPrimary,
                            )
                        }
                        when {
                            bundle.linksError is AppError.ExpiredLink -> item {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.expired_link),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = FmColors.Error,
                                    )
                                    FmActionButton(
                                        label = stringResource(R.string.refresh),
                                        onClick = { viewModel.load(true) },
                                        primary = true,
                                    )
                                }
                            }
                            bundle.links.isEmpty() -> item {
                                Text(
                                    text = stringResource(R.string.empty_links),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = FmColors.TextMuted,
                                )
                            }
                            else -> items(bundle.links) { link ->
                                DownloadLinkRow(
                                    link = link,
                                    onPlay = { onPlay(title.key, title.title, link.url, null, null) },
                                    onDownload = { viewModel.startDownload(link.quality, link.url) },
                                    onCastToTv = if (canCastToTv) {
                                        {
                                            tvConnectManager.castToTv(
                                                type = "movie",
                                                tmdbId = title.tmdbId,
                                                title = title.title,
                                                url = link.url,
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onAddToTvQueue = if (canCastToTv) {
                                        {
                                            tvConnectManager.addToQueue(
                                                RemoteQueueItemDto(
                                                    id = "${title.key}:${link.quality}",
                                                    type = "movie",
                                                    tmdbId = title.tmdbId,
                                                    title = title.title,
                                                    url = link.url,
                                                    posterUrl = viewModel.imageConfig.posterUrl(title.posterPath),
                                                ),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                )
                            }
                        }
                    } else {
                        item {
                            Text(
                                text = stringResource(R.string.detail_seasons_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = FmColors.TextPrimary,
                            )
                        }
                        if (bundle.seasons.isEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.empty_links),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = FmColors.TextMuted,
                                )
                            }
                        } else {
                            items(bundle.seasons) { season ->
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    val seasonHeader = season.name.trim().ifBlank {
                                        stringResource(
                                            R.string.detail_season_label,
                                            PersianFormatters.formatNumber(season.seasonNumber),
                                        )
                                    }
                                    Text(
                                        text = seasonHeader,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = FmColors.Accent2,
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        items(season.episodes) { ep ->
                                            val epUrl = ep.url
                                            FmFocusableCard(
                                                onClick = {
                                                    if (!epUrl.isNullOrBlank()) {
                                                        onPlay(title.key, title.title, epUrl, season.seasonNumber, ep.number)
                                                    }
                                                },
                                                modifier = Modifier
                                                    .width(200.dp)
                                                    .padding(4.dp),
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(14.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    val epLabel = if (ep.name.isNotBlank() && ep.name != ep.number.toString()) {
                                                        ep.name
                                                    } else {
                                                        stringResource(
                                                            R.string.detail_episode_label,
                                                            PersianFormatters.formatNumber(ep.number),
                                                        )
                                                    }
                                                    Text(
                                                        text = epLabel,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = FmColors.TextPrimary,
                                                        maxLines = 2,
                                                    )
                                                    ep.size?.let { sz ->
                                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                            Text(
                                                                text = sz,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                color = FmColors.TextMuted,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Cast row
                    val castList = extras?.cast.orEmpty()
                    if (castList.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = stringResource(R.string.detail_cast_title),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = FmColors.TextPrimary,
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(castList, key = { it.id }) { member ->
                                        CastChipCard(
                                            member = member,
                                            imageUrl = viewModel.imageConfig.posterUrl(member.profilePath, "w185"),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Collection Timeline
                    val collection = extras?.collection
                    val collectionParts = extras?.collectionParts.orEmpty()
                    if (collection != null && collectionParts.size > 1) {
                        val seenCount = collectionParts.count { it.key in watchedKeys }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.detail_collection_title, collection.name),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = FmColors.TextPrimary,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(FmColors.Accent.copy(alpha = 0.18f))
                                            .border(1.dp, FmColors.Accent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 12.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = stringResource(
                                                R.string.detail_collection_progress,
                                                PersianFormatters.formatNumber(seenCount),
                                                PersianFormatters.formatNumber(collectionParts.size),
                                            ),
                                            color = FmColors.Accent2,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    items(collectionParts, key = { it.key }) { part ->
                                        RelatedTitleCard(
                                            title = part,
                                            posterUrl = viewModel.imageConfig.posterUrl(part.posterPath, "w342"),
                                            watched = part.key in watchedKeys,
                                            isCurrent = part.tmdbId == title.tmdbId,
                                            onClick = { onTitleClick(part) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // More from Director
                    val director = extras?.director
                    val directorMovies = extras?.directorMovies.orEmpty()
                    if (director != null && directorMovies.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = stringResource(R.string.detail_more_from_director, director.name),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = FmColors.TextPrimary,
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    items(directorMovies, key = { it.key }) { item ->
                                        RelatedTitleCard(
                                            title = item,
                                            posterUrl = viewModel.imageConfig.posterUrl(item.posterPath, "w342"),
                                            watched = item.key in watchedKeys,
                                            isCurrent = false,
                                            onClick = { onTitleClick(item) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CastChipCard(
    member: CastMember,
    imageUrl: String?,
) {
    Row(
        modifier = Modifier
            .width(210.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(FmColors.Surface)
            .border(1.dp, FmColors.Hairline, RoundedCornerShape(12.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = imageUrl,
            contentDescription = member.name,
            contentScale = ContentScale.Crop,
            placeholder = painterResource(R.drawable.default_poster),
            error = painterResource(R.drawable.default_poster),
            modifier = Modifier
                .width(48.dp)
                .height(64.dp)
                .clip(RoundedCornerShape(8.dp)),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = member.name,
                color = FmColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            member.character?.let { role ->
                Text(
                    text = role,
                    color = FmColors.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RelatedTitleCard(
    title: Title,
    posterUrl: String?,
    watched: Boolean,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    FmFocusableCard(
        onClick = onClick,
        modifier = Modifier.width(150.dp),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(FmColors.Background),
            ) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = title.title,
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(R.drawable.default_poster),
                    error = painterResource(R.drawable.default_poster),
                    modifier = Modifier.fillMaxSize(),
                )
                if (watched || isCurrent) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isCurrent) FmColors.Accent else FmColors.Background.copy(alpha = 0.88f))
                            .border(1.dp, FmColors.Accent, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (isCurrent) stringResource(R.string.player_now_playing_ep) else stringResource(R.string.detail_watched_badge),
                            color = if (isCurrent) FmColors.OnAccent else FmColors.Accent2,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title.title,
                    color = FmColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                title.year?.let { y ->
                    Text(
                        text = PersianFormatters.formatNumber(y),
                        color = FmColors.TextMuted,
                        fontSize = 11.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadLinkRow(
    link: DownloadLink,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onCastToTv: (() -> Unit)? = null,
    onAddToTvQueue: (() -> Unit)? = null,
) {
    val isCompact = LocalCompactLayout.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FmSpacing.CardRadius))
            .background(FmColors.Surface)
            .padding(horizontal = if (isCompact) 14.dp else 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (link.quality.isNotBlank()) {
                FmQualityBadge(quality = link.quality)
            }
            Column(modifier = Modifier.weight(1f)) {
                if (!link.hint.isNullOrBlank()) {
                    Text(
                        text = link.hint.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        color = FmColors.TextPrimary,
                    )
                }
                if (!link.size.isNullOrBlank()) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = link.size.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = FmColors.TextMuted,
                        )
                    }
                }
            }
            FmActionButton(label = stringResource(R.string.detail_play), onClick = onPlay, primary = true)
            FmActionButton(label = stringResource(R.string.detail_download), onClick = onDownload)
        }
        if (onCastToTv != null || onAddToTvQueue != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onCastToTv != null) {
                    FmActionButton(label = "پخش روی TV", onClick = onCastToTv, primary = false)
                }
                if (onAddToTvQueue != null) {
                    FmActionButton(label = "افزودن به صف TV", onClick = onAddToTvQueue, primary = false)
                }
            }
        }
    }
}
