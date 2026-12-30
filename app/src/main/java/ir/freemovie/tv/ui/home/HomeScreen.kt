package ir.freemovie.tv.ui.home

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.lifecycle.ViewModel
import ir.freemovie.tv.core.designsystem.theme.LocalCompactLayout
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import ir.freemovie.tv.BuildConfig
import ir.freemovie.tv.R
import ir.freemovie.tv.core.database.WatchProgressDao
import ir.freemovie.tv.core.designsystem.components.FmActionButton
import ir.freemovie.tv.core.designsystem.components.FmLoadingView
import ir.freemovie.tv.core.designsystem.components.FmMessageState
import ir.freemovie.tv.core.designsystem.components.FmOfflineBanner
import ir.freemovie.tv.core.designsystem.components.FmSpacing
import ir.freemovie.tv.core.designsystem.components.PersianFormatters
import ir.freemovie.tv.core.designsystem.theme.FmColors
import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.core.model.TitleType
import ir.freemovie.tv.core.network.AppError
import ir.freemovie.tv.core.network.AppResult
import ir.freemovie.tv.data.CatalogRepository
import ir.freemovie.tv.data.HomeCatalog
import ir.freemovie.tv.ui.cinephile.rememberAmbientColor
import ir.freemovie.tv.remote.TvConnectManager
import ir.freemovie.tv.update.AppUpdateManager
import org.koin.compose.koinInject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Content(
        val catalog: HomeCatalog,
        val continueWatching: List<Title> = emptyList(),
    ) : HomeUiState
    data object Empty : HomeUiState
    data class Error(val messageRes: Int) : HomeUiState
}

class HomeViewModel(
    private val catalogRepository: CatalogRepository,
    private val watchProgressDao: WatchProgressDao,
) : ViewModel() {
    private val _state = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var continueWatchingTitles: List<Title> = emptyList()

    val imageConfig get() = catalogRepository.config

    init {
        viewModelScope.launch {
            watchProgressDao.observeRecent(12).collect { entries ->
                continueWatchingTitles = entries.mapNotNull { catalogRepository.getCachedTitleByKey(it.titleId) }
                val current = _state.value
                if (current is HomeUiState.Content) {
                    _state.value = current.copy(continueWatching = continueWatchingTitles)
                }
            }
        }
        load(forceRefresh = false)
    }

    fun load(forceRefresh: Boolean) {
        viewModelScope.launch {
            _state.value = HomeUiState.Loading
            when (val res = catalogRepository.loadHomeCatalog(forceRefresh)) {
                is AppResult.Success -> {
                    if (res.data.isEmpty) {
                        _state.value = HomeUiState.Empty
                    } else {
                        _state.value = HomeUiState.Content(
                            catalog = res.data,
                            continueWatching = continueWatchingTitles,
                        )
                    }
                }
                is AppResult.Failure -> {
                    val msg = if (res.error is AppError.NotConfigured) {
                        R.string.home_not_configured
                    } else {
                        R.string.error_load_catalog
                    }
                    _state.value = HomeUiState.Error(msg)
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onTitleClick: (Title) -> Unit,
    onNavigateSearch: () -> Unit,
    onNavigateLibrary: () -> Unit,
    onNavigateDownloads: () -> Unit,
    onNavigateSettings: () -> Unit,
    onNavigateRoulette: () -> Unit = {},
    onNavigatePassport: () -> Unit = {},
    onNavigateTvConnect: () -> Unit = {},
) {
    val uiState by viewModel.state.collectAsState()
    val updateManager: AppUpdateManager = koinInject()
    val updateState by updateManager.state.collectAsState()
    val tvConnectManager: TvConnectManager = koinInject()
    val tvState by tvConnectManager.state.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.Background),
    ) {
        // Move hero slider to the very top section; overlay nav bar on top of it when content is loaded
        Box(modifier = Modifier.fillMaxSize()) {
            when (val current = uiState) {
                HomeUiState.Loading -> FmLoadingView(stringResource(R.string.home_loading))
                HomeUiState.Empty -> FmMessageState(
                    title = stringResource(R.string.empty_catalog),
                    actionLabel = stringResource(R.string.retry),
                    onAction = { viewModel.load(true) },
                )
                is HomeUiState.Error -> FmMessageState(
                    title = stringResource(current.messageRes),
                    actionLabel = stringResource(R.string.retry),
                    onAction = { viewModel.load(true) },
                    isError = true,
                )
                is HomeUiState.Content -> HomeContent(
                    catalog = current.catalog,
                    continueWatching = current.continueWatching,
                    viewModel = viewModel,
                    onTitleClick = onTitleClick,
                    updateBanner = {
                        val pendingUpdate = updateState.latestUpdate
                        if (updateState.showBanner && pendingUpdate != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = FmSpacing.horizontalSafe(), vertical = 4.dp)
                                    .clip(RoundedCornerShape(FmSpacing.CardRadius))
                                    .background(FmColors.Surface)
                                    .border(1.dp, FmColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(FmSpacing.CardRadius))
                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.update_banner_title, pendingUpdate.tagName),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = FmColors.Accent,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = stringResource(R.string.update_banner_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = FmColors.TextMuted,
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FmActionButton(
                                        label = stringResource(R.string.update_install_action),
                                        primary = true,
                                        onClick = { updateManager.openDownload(pendingUpdate.downloadUrl) },
                                    )
                                    FmActionButton(
                                        label = stringResource(R.string.update_later_action),
                                        onClick = { updateManager.dismissForWeek() },
                                    )
                                }
                            }
                        }
                    },
                )
            }

            // Quiet brand + navigation bar overlaid at the top edge so the slider sits at y = 0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                FmColors.Background.copy(alpha = 0.78f),
                                FmColors.Background.copy(alpha = 0.35f),
                                Color.Transparent,
                            ),
                        ),
                    )
                    .padding(
                        horizontal = FmSpacing.horizontalSafe(),
                        vertical = if (LocalCompactLayout.current) 10.dp else 16.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.mipmap.ic_launcher),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = FmColors.Accent,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (BuildConfig.IS_MOBILE) {
                        FmActionButton(
                            label = if (tvState.isConnected) "TV ●" else "TV",
                            primary = tvState.isConnected,
                            onClick = onNavigateTvConnect,
                        )
                    }
                    FmActionButton(label = stringResource(R.string.nav_roulette), onClick = onNavigateRoulette, primary = true)
                    FmActionButton(label = stringResource(R.string.nav_passport), onClick = onNavigatePassport)
                    if (!BuildConfig.IS_MOBILE) {
                        FmActionButton(label = stringResource(R.string.nav_search), onClick = onNavigateSearch)
                        FmActionButton(label = stringResource(R.string.nav_library), onClick = onNavigateLibrary)
                        FmActionButton(label = stringResource(R.string.nav_downloads), onClick = onNavigateDownloads)
                        FmActionButton(label = stringResource(R.string.nav_settings), onClick = onNavigateSettings)
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeContent(
    catalog: HomeCatalog,
    continueWatching: List<Title>,
    viewModel: HomeViewModel,
    onTitleClick: (Title) -> Unit,
    updateBanner: @Composable () -> Unit = {},
) {
    val initialFocusRequester = remember { FocusRequester() }
    val heroItems = catalog.heroItems

    LaunchedEffect(Unit) {
        runCatching { initialFocusRequester.requestFocus() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        if (heroItems.isNotEmpty()) {
            item(key = "hero_slider") {
                FmHeroSlider(
                    items = heroItems,
                    viewModel = viewModel,
                    focusRequester = initialFocusRequester,
                    onTitleClick = onTitleClick,
                )
            }
        }

        item(key = "update_banner") {
            updateBanner()
        }

        if (catalog.isOffline) {
            item(key = "offline_banner") {
                FmOfflineBanner(
                    text = stringResource(R.string.offline_banner),
                    modifier = Modifier.padding(horizontal = FmSpacing.horizontalSafe()),
                )
            }
        }

        if (continueWatching.isNotEmpty()) {
            item(key = "row_continue") {
                CatalogRow(
                    header = stringResource(R.string.row_continue_watching),
                    titles = continueWatching,
                    posterUrlFor = { viewModel.imageConfig.posterUrl(it.posterPath, "w342") },
                    onTitleClick = onTitleClick,
                )
            }
        }

        if (catalog.trendingMovies.isNotEmpty()) {
            item(key = "row_movies") {
                CatalogRow(
                    header = stringResource(R.string.row_trending_movies),
                    titles = catalog.trendingMovies,
                    posterUrlFor = { viewModel.imageConfig.posterUrl(it.posterPath, "w342") },
                    onTitleClick = onTitleClick,
                )
            }
        }

        if (catalog.trendingTv.isNotEmpty()) {
            item(key = "row_tv") {
                CatalogRow(
                    header = stringResource(R.string.row_trending_tv),
                    titles = catalog.trendingTv,
                    posterUrlFor = { viewModel.imageConfig.posterUrl(it.posterPath, "w342") },
                    onTitleClick = onTitleClick,
                )
            }
        }

        if (catalog.nowPlaying.isNotEmpty()) {
            item(key = "row_now") {
                CatalogRow(
                    header = stringResource(R.string.row_now_playing),
                    titles = catalog.nowPlaying,
                    posterUrlFor = { viewModel.imageConfig.posterUrl(it.posterPath, "w342") },
                    onTitleClick = onTitleClick,
                )
            }
        }
    }
}

private const val HERO_AUTO_ADVANCE_MS = 6_000

internal fun wrapSlideIndex(index: Int, count: Int): Int {
    if (count <= 0) return 0
    return ((index % count) + count) % count
}

@Composable
private fun FmHeroSlider(
    items: List<Title>,
    viewModel: HomeViewModel,
    focusRequester: FocusRequester,
    onTitleClick: (Title) -> Unit,
) {
    val isCompact = LocalCompactLayout.current
    var activeIndex by remember(items.size) { mutableIntStateOf(0) }
    var isFocused by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    val safeIndex = activeIndex.coerceIn(0, items.lastIndex)
    val hero = items[safeIndex]
    val progress = remember { Animatable(0f) }
    val kenBurns = remember { Animatable(1f) }

    // Reset progress and subtle Ken Burns scale whenever slide changes
    LaunchedEffect(safeIndex, items.size) {
        progress.snapTo(0f)
        kenBurns.snapTo(1f)
    }

    // Drive auto-advance progress bar & Ken Burns motion; pause cleanly while focused or dragging
    LaunchedEffect(safeIndex, items.size, isFocused, isDragging) {
        if (items.size <= 1 || isFocused || isDragging) return@LaunchedEffect
        val remainingFraction = (1f - progress.value).coerceIn(0f, 1f)
        val remainingMs = (HERO_AUTO_ADVANCE_MS * remainingFraction).toInt().coerceAtLeast(1)
        launch {
            kenBurns.animateTo(
                targetValue = 1.06f,
                animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing),
            )
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing),
        )
        activeIndex = wrapSlideIndex(safeIndex + 1, items.size)
    }

    var useProxy by remember(hero.backdropPath) { mutableStateOf(false) }
    val backdropUrl = if (useProxy) {
        viewModel.imageConfig.backdropProxyUrl(hero.backdropPath, "w1280")
    } else {
        viewModel.imageConfig.backdropUrl(hero.backdropPath, "w1280")
    }
    val rawAmbient = rememberAmbientColor(backdropUrl)
    val ambientColor by animateColorAsState(
        targetValue = rawAmbient,
        animationSpec = tween(durationMillis = 700),
        label = "heroAmbilight",
    )

    val goNext: () -> Unit = {
        activeIndex = wrapSlideIndex(safeIndex + 1, items.size)
    }
    val goPrev: () -> Unit = {
        activeIndex = wrapSlideIndex(safeIndex - 1, items.size)
    }

    val cardRadius = if (isCompact) 18.dp else 20.dp
    val cardHeight = if (isCompact) 268.dp else 320.dp
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) FmColors.Accent else Color.White.copy(alpha = 0.12f),
        animationSpec = tween(durationMillis = 180),
        label = "heroBorderColor",
    )
    val ctaColor by animateColorAsState(
        targetValue = if (isFocused) FmColors.Accent2 else FmColors.Accent,
        animationSpec = tween(durationMillis = 150),
        label = "heroCtaColor",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.radialGradient(
                    colors = listOf(ambientColor.copy(alpha = 0.30f), Color.Transparent),
                    radius = if (isCompact) 620f else 1000f,
                ),
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isCompact) {
                        Modifier.aspectRatio(16f / 9f)
                    } else {
                        Modifier.height(cardHeight)
                    },
                )
                .clip(RoundedCornerShape(bottomStart = cardRadius, bottomEnd = cardRadius))
                .background(FmColors.Surface)
                .border(
                    width = if (isFocused) FmSpacing.FocusBorderWidth else 1.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(bottomStart = cardRadius, bottomEnd = cardRadius),
                )
                .focusRequester(focusRequester)
                .onFocusChanged { isFocused = it.isFocused }
                .focusable()
                .onKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && items.size > 1) {
                        when (event.nativeKeyEvent.keyCode) {
                            // RTL layout: Left moves forward to next slide, Right goes back
                            android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                                goNext()
                                true
                            }
                            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                goPrev()
                                true
                            }
                            else -> false
                        }
                    } else {
                        false
                    }
                }
                .pointerInput(items.size) {
                    if (items.size <= 1) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = {
                            isDragging = true
                            dragAccumulator = 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccumulator += dragAmount
                        },
                        onDragEnd = {
                            val threshold = 60f
                            // In RTL, dragging right reveals next item, dragging left reveals previous
                            when {
                                dragAccumulator > threshold -> goNext()
                                dragAccumulator < -threshold -> goPrev()
                            }
                            isDragging = false
                            dragAccumulator = 0f
                        },
                        onDragCancel = {
                            isDragging = false
                            dragAccumulator = 0f
                        },
                    )
                }
                .clickable { onTitleClick(hero) },
        ) {
            // Smooth crossfade backdrop with subtle Ken Burns motion
            Crossfade(
                targetState = hero,
                animationSpec = tween(durationMillis = 520),
                label = "heroBackdropCrossfade",
            ) { item ->
                var itemUseProxy by remember(item.backdropPath) { mutableStateOf(false) }
                val itemBackdrop = if (itemUseProxy) {
                    viewModel.imageConfig.backdropProxyUrl(item.backdropPath, "w1280")
                } else {
                    viewModel.imageConfig.backdropUrl(item.backdropPath, "w1280")
                }
                if (itemBackdrop != null) {
                    AsyncImage(
                        model = itemBackdrop,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        onError = { if (!itemUseProxy) itemUseProxy = true },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = kenBurns.value
                                scaleY = kenBurns.value
                            },
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(FmColors.Surface, FmColors.Background),
                                ),
                            ),
                    )
                }
            }

            // Multi-layered cinematic scrim for crisp text legibility on both TV and Mobile
            if (isCompact) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to FmColors.Background.copy(alpha = 0.25f),
                                    0.38f to FmColors.Background.copy(alpha = 0.45f),
                                    0.72f to FmColors.Background.copy(alpha = 0.86f),
                                    1.0f to FmColors.Background.copy(alpha = 0.96f),
                                ),
                            ),
                        ),
                )
            } else {
                // RTL directional scrim: richly shaded on the right (start), open on the left (end)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0.0f to FmColors.Background.copy(alpha = 0.12f),
                                    0.42f to FmColors.Background.copy(alpha = 0.48f),
                                    0.74f to FmColors.Background.copy(alpha = 0.88f),
                                    1.0f to FmColors.Background.copy(alpha = 0.96f),
                                ),
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to FmColors.Background.copy(alpha = 0.28f),
                                    0.25f to Color.Transparent,
                                    0.75f to Color.Transparent,
                                    1.0f to FmColors.Background.copy(alpha = 0.88f),
                                ),
                            ),
                        ),
                )
            }

            // Editorial content overlay with smooth crossfade
            Crossfade(
                targetState = hero,
                animationSpec = tween(durationMillis = 380),
                modifier = Modifier
                    .align(if (isCompact) Alignment.BottomStart else Alignment.CenterStart)
                    .fillMaxWidth(if (isCompact) 1f else 0.60f),
                label = "heroContentCrossfade",
            ) { item ->
                Column(
                    modifier = Modifier.padding(
                        start = if (isCompact) 18.dp else 32.dp,
                        end = if (isCompact) 18.dp else 20.dp,
                        top = if (isCompact) 16.dp else 24.dp,
                        bottom = if (isCompact) 36.dp else 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (isCompact) 7.dp else 10.dp),
                ) {
                    // Eyebrow tag with amber accent bar
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(13.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(FmColors.Accent),
                        )
                        Text(
                            text = stringResource(R.string.row_latest_hero),
                            style = MaterialTheme.typography.labelMedium,
                            color = FmColors.Accent2,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    Text(
                        text = item.title,
                        style = if (isCompact) {
                            MaterialTheme.typography.headlineMedium
                        } else {
                            MaterialTheme.typography.displaySmall
                        },
                        color = FmColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = if (isCompact) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    // Glassmorphic metadata pills
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(FmColors.Accent)
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    if (item.type == TitleType.TV) R.string.type_tv else R.string.type_movie,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = FmColors.OnAccent,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        item.year?.let { year ->
                            HeroMetaPill {
                                Text(
                                    text = PersianFormatters.formatNumber(year),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FmColors.TextPrimary,
                                )
                            }
                        }
                        item.rating?.let { rating ->
                            HeroMetaPill {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    HeroStarIcon(
                                        color = FmColors.Accent2,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = PersianFormatters.formatRating(rating),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = FmColors.Accent2,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }

                    item.overview?.takeIf { it.isNotBlank() }?.let { overview ->
                        Text(
                            text = overview,
                            style = if (isCompact) {
                                MaterialTheme.typography.bodySmall
                            } else {
                                MaterialTheme.typography.bodyMedium
                            },
                            color = FmColors.TextPrimary.copy(alpha = 0.78f),
                            maxLines = if (isCompact) 2 else 3,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = if (isCompact) 18.sp else 22.sp,
                        )
                    }

                    Spacer(modifier = Modifier.height(if (isCompact) 2.dp else 4.dp))

                    // Polished CTA pill with crisp vector play icon
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(ctaColor)
                            .padding(
                                horizontal = if (isCompact) 14.dp else 18.dp,
                                vertical = if (isCompact) 7.dp else 9.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HeroPlayIcon(
                            color = FmColors.OnAccent,
                            modifier = Modifier.size(if (isCompact) 13.dp else 15.dp),
                        )
                        Text(
                            text = stringResource(R.string.action_details),
                            style = if (isCompact) {
                                MaterialTheme.typography.labelLarge
                            } else {
                                MaterialTheme.typography.titleSmall
                            },
                            color = FmColors.OnAccent,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Subtle prev / next chevron buttons for quick slide switching
            if (items.size > 1) {
                val prevDesc = stringResource(R.string.hero_prev_slide)
                val nextDesc = stringResource(R.string.hero_next_slide)
                val arrowAlpha = if (isCompact || isFocused) 0.85f else 0.42f

                // In RTL, Start is right (previous), End is left (next)
                HeroChevronButton(
                    isLeftArrow = false,
                    contentDesc = prevDesc,
                    onClick = goPrev,
                    modifier = Modifier
                        .align(if (isCompact) Alignment.TopStart else Alignment.CenterStart)
                        .padding(
                            top = if (isCompact) 14.dp else 0.dp,
                            start = 10.dp,
                        )
                        .graphicsLayer { alpha = arrowAlpha },
                )
                HeroChevronButton(
                    isLeftArrow = true,
                    contentDesc = nextDesc,
                    onClick = goNext,
                    modifier = Modifier
                        .align(if (isCompact) Alignment.TopEnd else Alignment.CenterEnd)
                        .padding(
                            top = if (isCompact) 14.dp else 0.dp,
                            end = 10.dp,
                        )
                        .graphicsLayer { alpha = arrowAlpha },
                )

                // Frosted pill indicator bar with animated active progress sweep
                Row(
                    modifier = Modifier
                        .align(if (isCompact) Alignment.BottomCenter else Alignment.BottomEnd)
                        .padding(
                            bottom = if (isCompact) 12.dp else 20.dp,
                            end = if (isCompact) 0.dp else 26.dp,
                        )
                        .clip(CircleShape)
                        .background(FmColors.Background.copy(alpha = 0.56f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(items.size) { index ->
                        val active = index == safeIndex
                        val pillWidth by animateDpAsState(
                            targetValue = if (active) 30.dp else 7.dp,
                            animationSpec = tween(durationMillis = 280),
                            label = "heroIndicatorWidth",
                        )
                        Box(
                            modifier = Modifier
                                .width(pillWidth)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.28f))
                                .clickable { activeIndex = index },
                        ) {
                            if (active) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(if (isFocused) 1f else progress.value.coerceIn(0.08f, 1f))
                                        .clip(CircleShape)
                                        .background(FmColors.Accent),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetaPill(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(FmColors.Background.copy(alpha = 0.58f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun HeroChevronButton(
    isLeftArrow: Boolean,
    contentDesc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(FmColors.Background.copy(alpha = 0.52f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = contentDesc },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(14.dp)) {
            val path = Path().apply {
                if (isLeftArrow) {
                    moveTo(size.width * 0.65f, size.height * 0.18f)
                    lineTo(size.width * 0.30f, size.height * 0.50f)
                    lineTo(size.width * 0.65f, size.height * 0.82f)
                } else {
                    moveTo(size.width * 0.35f, size.height * 0.18f)
                    lineTo(size.width * 0.70f, size.height * 0.50f)
                    lineTo(size.width * 0.35f, size.height * 0.82f)
                }
            }
            drawPath(
                path = path,
                color = FmColors.TextPrimary,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
private fun HeroPlayIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val path = Path().apply {
            moveTo(size.width * 0.2f, size.height * 0.1f)
            lineTo(size.width * 0.9f, size.height * 0.5f)
            lineTo(size.width * 0.2f, size.height * 0.9f)
            close()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
private fun HeroStarIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension / 2f
        val innerR = outerR * 0.45f
        val path = Path()
        for (i in 0 until 10) {
            val angle = (-90.0 + i * 36.0) * PI / 180.0
            val r = if (i % 2 == 0) outerR else innerR
            val x = (cx + r * cos(angle)).toFloat()
            val y = (cy + r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path = path, color = color)
    }
}

@Composable
fun CatalogRow(
    header: String,
    titles: List<Title>,
    posterUrlFor: (Title) -> String?,
    onTitleClick: (Title) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = header,
            style = MaterialTheme.typography.titleMedium,
            color = FmColors.TextPrimary,
            modifier = Modifier.padding(horizontal = FmSpacing.horizontalSafe()),
        )
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = FmSpacing.horizontalSafe()),
            horizontalArrangement = Arrangement.spacedBy(if (LocalCompactLayout.current) 10.dp else 16.dp),
        ) {
            itemsIndexed(titles, key = { _, item -> item.key }) { _, item ->
                FmPosterCard(
                    title = item,
                    posterUrl = posterUrlFor(item),
                    onClick = { onTitleClick(item) },
                )
            }
        }
    }
}

@Composable
fun FmPosterCard(
    title: Title,
    posterUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isCompact = LocalCompactLayout.current
    val cardWidth = if (isCompact) 118.dp else 136.dp
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (!isCompact && isFocused) 1.05f else 1.0f,
        animationSpec = tween(durationMillis = 150),
        label = "posterScale",
    )
    val borderColor = if (isFocused) FmColors.Accent else FmColors.Hairline
    val borderWidth = if (isFocused) FmSpacing.FocusBorderWidth else 1.dp

    Column(
        modifier = modifier
            .width(cardWidth)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .width(cardWidth)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(FmSpacing.CardRadius))
                .background(FmColors.Surface)
                .border(borderWidth, borderColor, RoundedCornerShape(FmSpacing.CardRadius)),
        ) {
            if (!posterUrl.isNullOrBlank()) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = title.title,
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(id = R.drawable.default_poster),
                    error = painterResource(id = R.drawable.default_poster),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.default_poster),
                    contentDescription = title.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            title.rating?.let { rating ->
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(FmColors.Background.copy(alpha = 0.82f))
                        .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = PersianFormatters.formatRating(rating),
                        style = MaterialTheme.typography.labelMedium,
                        color = FmColors.Accent2,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title.title,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isFocused) FmColors.TextPrimary else FmColors.TextMuted,
            fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
