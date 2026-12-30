package ir.freemovie.tv.ui.cinephile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.tv.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import ir.freemovie.tv.R
import ir.freemovie.tv.core.database.WatchProgressDao
import ir.freemovie.tv.core.designsystem.components.FmActionButton
import ir.freemovie.tv.core.designsystem.components.FmSpacing
import ir.freemovie.tv.core.designsystem.components.PersianFormatters
import ir.freemovie.tv.core.designsystem.theme.FmColors
import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.core.network.AppResult
import ir.freemovie.tv.data.CatalogRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.random.Random

data class RouletteUiState(
    val mood: MoodFilter = MoodFilter.THRILL,
    val runtime: RuntimeFilter = RuntimeFilter.STANDARD,
    val rating: RatingFilter = RatingFilter.GOOD,
    val isSpinning: Boolean = false,
    val picks: List<RoulettePick> = emptyList(),
    val error: String? = null,
    val usedOfflineFallback: Boolean = false,
)

class RouletteViewModel(
    private val catalogRepository: CatalogRepository,
    private val watchProgressDao: WatchProgressDao,
) : ViewModel() {
    private val _state = MutableStateFlow(RouletteUiState())
    val state: StateFlow<RouletteUiState> = _state.asStateFlow()

    val imageBaseUrl: String get() = catalogRepository.config.tmdbImageProxyBaseUrl

    fun selectMood(mood: MoodFilter) {
        _state.value = _state.value.copy(mood = mood)
    }

    fun selectRuntime(runtime: RuntimeFilter) {
        _state.value = _state.value.copy(runtime = runtime)
    }

    fun selectRating(rating: RatingFilter) {
        _state.value = _state.value.copy(rating = rating)
    }

    fun spin() {
        val current = _state.value
        if (current.isSpinning) return
        viewModelScope.launch {
            _state.value = current.copy(isSpinning = true, error = null, usedOfflineFallback = false)
            val watchedKeys = runCatching {
                watchProgressDao.observeAll().first().map { it.titleId }.toSet()
            }.getOrDefault(emptySet())

            val page = Random.nextInt(1, 4)
            val discoverResult = catalogRepository.discoverMoviesForRoulette(
                withGenres = current.mood.tmdbGenres,
                runtimeLte = current.runtime.lteMinutes,
                runtimeGte = current.runtime.gteMinutes,
                voteAverageGte = current.rating.minRating.takeIf { it > 0.0 },
                page = page,
            )

            // Brief cinema reveal beat so the transition feels intentional.
            delay(450L)

            val (candidates, offline) = when (discoverResult) {
                is AppResult.Success -> {
                    if (discoverResult.data.isNotEmpty()) discoverResult.data to false
                    else catalogRepository.getRecentCachedTitles(120) to true
                }
                is AppResult.Failure -> catalogRepository.getRecentCachedTitles(120) to true
            }

            if (candidates.isEmpty()) {
                _state.value = _state.value.copy(
                    isSpinning = false,
                    picks = emptyList(),
                    error = "هنوز فیلمی برای پیشنهاد در دسترس نیست. لطفاً اتصال اینترنت را بررسی کنید.",
                )
                return@launch
            }

            val picks = RouletteEngine.pickTopThree(
                candidates = candidates,
                watchedTitleKeys = watchedKeys,
                mood = current.mood,
                runtime = current.runtime,
                rating = current.rating,
            )
            _state.value = _state.value.copy(
                isSpinning = false,
                picks = picks,
                usedOfflineFallback = offline,
                error = null,
            )
        }
    }
}

@Composable
fun RouletteScreen(
    viewModel: RouletteViewModel,
    onTitleClick: (Title) -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val firstPickBackdrop = state.picks.firstOrNull()?.title?.backdropPath?.let {
        "${viewModel.imageBaseUrl}w780$it"
    }
    val ambientColor = rememberAmbientColor(firstPickBackdrop)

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
                        colors = listOf(ambientColor.copy(alpha = 0.22f), Color.Transparent),
                        radius = 900f,
                    ),
                ),
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = FmSpacing.horizontalSafe(), vertical = FmSpacing.verticalSafe()),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.roulette_title),
                        color = FmColors.TextPrimary,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.roulette_subtitle),
                        color = FmColors.TextMuted,
                        fontSize = 15.sp,
                    )
                }
            }

            item {
                FilterGroupRow(
                    label = stringResource(R.string.roulette_step_mood),
                    options = MoodFilter.entries,
                    selected = state.mood,
                    labelOf = { it.labelFa },
                    onSelect = viewModel::selectMood,
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        FilterGroupRow(
                            label = stringResource(R.string.roulette_step_runtime),
                            options = RuntimeFilter.entries,
                            selected = state.runtime,
                            labelOf = { it.labelFa },
                            onSelect = viewModel::selectRuntime,
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        FilterGroupRow(
                            label = stringResource(R.string.roulette_step_rating),
                            options = RatingFilter.entries,
                            selected = state.rating,
                            labelOf = { it.labelFa },
                            onSelect = viewModel::selectRating,
                        )
                    }
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FmActionButton(
                        label = if (state.picks.isEmpty()) {
                            stringResource(R.string.roulette_spin)
                        } else {
                            stringResource(R.string.roulette_spin_again)
                        },
                        primary = true,
                        onClick = viewModel::spin,
                    )
                    if (state.isSpinning) {
                        Text(
                            text = stringResource(R.string.roulette_spinning),
                            color = FmColors.Accent2,
                            fontSize = 14.sp,
                        )
                    } else if (state.usedOfflineFallback) {
                        Text(
                            text = stringResource(R.string.roulette_offline_note),
                            color = FmColors.TextMuted,
                            fontSize = 13.sp,
                        )
                    }
                }
            }

            state.error?.let { msg ->
                item {
                    Text(text = msg, color = FmColors.Error, fontSize = 15.sp)
                }
            }

            if (state.picks.isNotEmpty() && !state.isSpinning) {
                item {
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 4 },
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = stringResource(R.string.roulette_results_title),
                                color = FmColors.Accent2,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                            ) {
                                state.picks.forEach { pick ->
                                    RoulettePickCard(
                                        pick = pick,
                                        imageBaseUrl = viewModel.imageBaseUrl,
                                        onClick = { onTitleClick(pick.title) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun <T> FilterGroupRow(
    label: String,
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            color = FmColors.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(options) { option ->
                val isSelected = option == selected
                SelectableChip(
                    label = labelOf(option),
                    selected = isSelected,
                    onClick = { onSelect(option) },
                )
            }
        }
    }
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, tween(140), label = "chipScale")
    val bg = when {
        selected -> FmColors.Accent.copy(alpha = 0.22f)
        focused -> FmColors.Surface
        else -> FmColors.Surface.copy(alpha = 0.72f)
    }
    val border = when {
        focused -> FmColors.Accent
        selected -> FmColors.Accent.copy(alpha = 0.8f)
        else -> FmColors.Border
    }

    Box(
        modifier = Modifier
            .scale(scale)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(if (focused) 2.5.dp else 1.dp, border, RoundedCornerShape(12.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .focusable(interactionSource = interaction)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            color = if (selected || focused) FmColors.Accent2 else FmColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun RoulettePickCard(
    pick: RoulettePick,
    imageBaseUrl: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, tween(160), label = "pickScale")
    val posterUrl = pick.title.backdropPath?.let { "${imageBaseUrl}w500$it" }
        ?: pick.title.posterPath?.let { "${imageBaseUrl}w342$it" }

    Column(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(14.dp))
            .background(FmColors.Surface)
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) FmColors.Accent else FmColors.Hairline,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .focusable(interactionSource = interaction),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(FmColors.Background),
        ) {
            if (posterUrl != null) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = pick.title.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            pick.title.rating?.takeIf { it > 0.0 }?.let { r ->
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(FmColors.Background.copy(alpha = 0.85f))
                        .border(1.dp, FmColors.Accent.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = PersianFormatters.formatRating(r),
                        color = FmColors.Accent2,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = pick.title.title,
                color = FmColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pick.rationale,
                color = FmColors.TextMuted,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 19.sp,
            )
        }
    }
}
