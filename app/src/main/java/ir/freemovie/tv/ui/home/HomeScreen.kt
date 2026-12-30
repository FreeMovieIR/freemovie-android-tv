package ir.freemovie.tv.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
        // Quiet brand + navigation bar reachable with D-pad
        Row(
            modifier = Modifier
                .fillMaxWidth()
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
            )
        }
    }
}

@Composable
private fun HomeContent(
    catalog: HomeCatalog,
    continueWatching: List<Title>,
    viewModel: HomeViewModel,
    onTitleClick: (Title) -> Unit,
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
        if (catalog.isOffline) {
            item(key = "offline_banner") {
                FmOfflineBanner(
                    text = stringResource(R.string.offline_banner),
                    modifier = Modifier.padding(horizontal = FmSpacing.horizontalSafe()),
                )
            }
        }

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

@Composable
private fun FmHeroSlider(
    items: List<Title>,
    viewModel: HomeViewModel,
    focusRequester: FocusRequester,
    onTitleClick: (Title) -> Unit,
) {
    var activeIndex by remember(items.size) { mutableIntStateOf(0) }
    var isFocused by remember { mutableStateOf(false) }

    // Pause auto-rotation whenever the user focuses the hero slider
    LaunchedEffect(items.size, isFocused) {
        if (items.size <= 1 || isFocused) return@LaunchedEffect
        while (true) {
            delay(6_000L)
            activeIndex = (activeIndex + 1) % items.size
        }
    }

    val hero = items[activeIndex.coerceIn(0, items.lastIndex)]
    var useProxy by remember(hero.backdropPath) { mutableStateOf(false) }
    val backdropUrl = if (useProxy) {
        viewModel.imageConfig.backdropProxyUrl(hero.backdropPath, "w1280")
    } else {
        viewModel.imageConfig.backdropUrl(hero.backdropPath, "w1280")
    }
    val rawAmbient = rememberAmbientColor(backdropUrl)
    val ambientColor by animateColorAsState(
        targetValue = rawAmbient,
        animationSpec = tween(durationMillis = 650),
        label = "heroAmbilight",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.radialGradient(
                    colors = listOf(ambientColor.copy(alpha = 0.24f), Color.Transparent),
                    radius = 900f,
                ),
            )
            .padding(vertical = 4.dp),
    ) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FmSpacing.horizontalSafe())
            .height(if (LocalCompactLayout.current) 210.dp else 250.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(FmColors.Surface)
            .border(
                width = if (isFocused) FmSpacing.FocusBorderWidth else 1.dp,
                color = if (isFocused) FmColors.Accent else FmColors.Hairline,
                shape = RoundedCornerShape(16.dp),
            )
            .focusRequester(focusRequester)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && items.size > 1) {
                    when (event.nativeKeyEvent.keyCode) {
                        android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                            activeIndex = (activeIndex + 1) % items.size
                            true
                        }
                        android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            activeIndex = (activeIndex - 1 + items.size) % items.size
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
            .clickable { onTitleClick(hero) },
    ) {
        if (backdropUrl != null) {
            AsyncImage(
                model = backdropUrl,
                contentDescription = hero.title,
                contentScale = ContentScale.Crop,
                onError = { if (!useProxy) useProxy = true },
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to FmColors.Background.copy(alpha = 0.25f),
                            0.55f to FmColors.Background.copy(alpha = 0.78f),
                            1.0f to FmColors.Background.copy(alpha = 0.94f),
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(0.62f)
                .padding(horizontal = 28.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.row_latest_hero),
                style = MaterialTheme.typography.labelMedium,
                color = FmColors.Accent2,
            )
            Text(
                text = hero.title,
                style = MaterialTheme.typography.displaySmall,
                color = FmColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(FmColors.Accent)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = stringResource(if (hero.type == TitleType.TV) R.string.type_tv else R.string.type_movie),
                        style = MaterialTheme.typography.labelMedium,
                        color = FmColors.OnAccent,
                        fontWeight = FontWeight.Bold,
                    )
                }
                hero.year?.let { year ->
                    Text(
                        text = PersianFormatters.formatNumber(year),
                        style = MaterialTheme.typography.bodyMedium,
                        color = FmColors.TextMuted,
                    )
                }
                hero.rating?.let { rating ->
                    Text(
                        text = PersianFormatters.formatRating(rating),
                        style = MaterialTheme.typography.bodyMedium,
                        color = FmColors.Accent2,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            hero.overview?.let { overview ->
                Text(
                    text = overview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = FmColors.TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 20.sp,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isFocused) FmColors.Accent2 else FmColors.Accent)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text(
                    text = stringResource(R.string.action_details),
                    style = MaterialTheme.typography.labelMedium,
                    color = FmColors.OnAccent,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Slide indicator dots
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(items.size) { index ->
                val active = index == activeIndex
                Box(
                    modifier = Modifier
                        .size(if (active) 10.dp else 7.dp)
                        .clip(CircleShape)
                        .background(if (active) FmColors.Accent else FmColors.TextMuted.copy(alpha = 0.5f)),
                )
            }
        }
    }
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
