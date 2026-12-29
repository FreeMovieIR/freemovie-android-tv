package ir.freemovie.tv.ui.detail

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import ir.freemovie.tv.R
import ir.freemovie.tv.core.database.MyListDao
import ir.freemovie.tv.core.database.MyListEntity
import ir.freemovie.tv.core.designsystem.components.FmActionButton
import ir.freemovie.tv.core.designsystem.components.FmFocusableCard
import ir.freemovie.tv.core.designsystem.components.FmLoadingView
import ir.freemovie.tv.core.designsystem.components.FmMessageState
import ir.freemovie.tv.core.designsystem.components.FmOfflineBanner
import ir.freemovie.tv.core.designsystem.components.FmQualityBadge
import ir.freemovie.tv.core.designsystem.components.FmSpacing
import ir.freemovie.tv.core.designsystem.components.PersianFormatters
import ir.freemovie.tv.core.designsystem.theme.FmColors
import ir.freemovie.tv.core.model.DownloadLink
import ir.freemovie.tv.core.model.TitleType
import ir.freemovie.tv.core.network.AppError
import ir.freemovie.tv.core.network.AppResult
import ir.freemovie.tv.data.CatalogRepository
import ir.freemovie.tv.data.DownloadRepository
import ir.freemovie.tv.data.TitleDetailsBundle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
) : ViewModel() {
    private val titleType = if (typeParam.equals("tv", ignoreCase = true)) TitleType.TV else TitleType.MOVIE
    private val titleKey = "${titleType.name.lowercase()}:$tmdbId"

    private val _state = MutableStateFlow<DetailUiState>(DetailUiState.Loading)
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    private val _noticeRes = MutableStateFlow<Int?>(null)
    val noticeRes: StateFlow<Int?> = _noticeRes.asStateFlow()

    val isInMyList: StateFlow<Boolean> = myListDao.observeContains(titleKey)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val imageConfig get() = catalogRepository.config

    init {
        load(forceRefreshLinks = false)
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
) {
    val state by viewModel.state.collectAsState()
    val inMyList by viewModel.isInMyList.collectAsState()
    val noticeRes by viewModel.noticeRes.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.Background),
    ) {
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
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = FmSpacing.SafeHorizontal,
                        vertical = FmSpacing.SafeVertical,
                    ),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    if (bundle.fromCache) {
                        item { FmOfflineBanner(stringResource(R.string.offline_banner)) }
                    }
                    noticeRes?.let { resId ->
                        item { FmOfflineBanner(stringResource(resId)) }
                    }

                    item {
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
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = title.title,
                                    style = MaterialTheme.typography.displaySmall,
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
                                title.overview?.let { overview ->
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = overview,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = FmColors.TextPrimary,
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                }
                            }
                        }
                    }

                    // Movie direct links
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
                                )
                            }
                        }
                    } else {
                        // TV seasons & episodes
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
                                    Text(
                                        text = stringResource(
                                            R.string.detail_season_label,
                                            PersianFormatters.formatNumber(season.seasonNumber),
                                        ),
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
                                                    .width(180.dp)
                                                    .padding(4.dp),
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(14.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Text(
                                                        text = stringResource(
                                                            R.string.detail_episode_label,
                                                            PersianFormatters.formatNumber(ep.number),
                                                        ),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = FmColors.TextPrimary,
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
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FmSpacing.CardRadius))
            .background(FmColors.Surface)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        FmQualityBadge(quality = link.quality)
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
}
