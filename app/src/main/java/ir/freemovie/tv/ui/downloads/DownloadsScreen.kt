package ir.freemovie.tv.ui.downloads

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import ir.freemovie.tv.R
import ir.freemovie.tv.core.designsystem.components.FmActionButton
import ir.freemovie.tv.core.designsystem.components.FmMessageState
import ir.freemovie.tv.core.designsystem.components.FmQualityBadge
import ir.freemovie.tv.core.designsystem.components.FmSpacing
import ir.freemovie.tv.core.designsystem.components.PersianFormatters
import ir.freemovie.tv.core.designsystem.theme.FmColors
import ir.freemovie.tv.core.designsystem.theme.LocalCompactLayout
import ir.freemovie.tv.core.model.DownloadState
import ir.freemovie.tv.core.model.DownloadTask
import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.data.CatalogRepository
import ir.freemovie.tv.data.DownloadRepository
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.util.Locale

private val URL_QUALITY_REGEX = Regex("""(?:^|[^0-9])((?:2160|1440|1080|720|540|480|360)p)(?![a-z0-9])""", RegexOption.IGNORE_CASE)

internal fun resolveDownloadQuality(quality: String, url: String): String {
    val trimmed = quality.trim()
    if (trimmed.isNotEmpty() && !trimmed.equals("unknown", ignoreCase = true)) {
        return trimmed
    }
    return URL_QUALITY_REGEX.find(url)?.groupValues?.getOrNull(1)?.lowercase() ?: ""
}

internal fun formatDownloadBytes(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    val mb = safe / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else if (mb >= 1.0) {
        String.format(Locale.US, "%.0f MB", mb)
    } else {
        String.format(Locale.US, "%.0f KB", safe / 1024.0)
    }
}

@Composable
fun DownloadsScreen(
    onPlayLocal: (titleId: String, localPath: String, season: Int?, episode: Int?) -> Unit,
    downloadRepository: DownloadRepository = koinInject(),
    catalogRepository: CatalogRepository = koinInject(),
) {
    val tasks by downloadRepository.tasks.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val cachedTitles = remember { mutableStateMapOf<String, Title>() }

    LaunchedEffect(tasks) {
        val missingIds = tasks.map { it.titleId }.distinct().filter { it !in cachedTitles }
        missingIds.forEach { titleId ->
            catalogRepository.getCachedTitleByKey(titleId)?.let { cachedTitles[titleId] = it }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.Background)
            .padding(horizontal = FmSpacing.horizontalSafe(), vertical = FmSpacing.verticalSafe()),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            text = stringResource(R.string.downloads_title),
            style = MaterialTheme.typography.headlineMedium,
            color = FmColors.TextPrimary,
        )

        if (tasks.isEmpty()) {
            FmMessageState(title = stringResource(R.string.downloads_empty))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(tasks, key = { it.id }) { task ->
                    val titleInfo = cachedTitles[task.titleId]
                    val posterUrl = titleInfo?.posterPath?.let {
                        catalogRepository.config.posterUrl(it, "w185")
                    }
                    DownloadTaskCard(
                        task = task,
                        title = titleInfo,
                        posterUrl = posterUrl,
                        onPlayOffline = {
                            val path = task.localPath ?: return@DownloadTaskCard
                            onPlayLocal(task.titleId, path, task.seasonNumber, task.episodeNumber)
                        },
                        onPause = { scope.launch { downloadRepository.pauseDownload(task.id) } },
                        onResume = { scope.launch { downloadRepository.resumeDownload(task.id) } },
                        onDelete = { scope.launch { downloadRepository.deleteDownload(task.id) } },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DownloadTaskCard(
    task: DownloadTask,
    title: Title?,
    posterUrl: String?,
    onPlayOffline: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDelete: () -> Unit,
) {
    val isCompact = LocalCompactLayout.current
    val stateLabelRes = when (task.state) {
        DownloadState.QUEUED -> R.string.downloads_state_queued
        DownloadState.RUNNING -> R.string.downloads_state_running
        DownloadState.PAUSED -> R.string.downloads_state_paused
        DownloadState.DONE -> R.string.downloads_state_done
        DownloadState.FAILED -> R.string.downloads_state_failed
    }
    val stateColor = when (task.state) {
        DownloadState.RUNNING -> FmColors.Accent2
        DownloadState.DONE -> FmColors.Accent
        DownloadState.FAILED -> FmColors.Error
        DownloadState.QUEUED, DownloadState.PAUSED -> FmColors.TextMuted
    }
    val resolvedQuality = resolveDownloadQuality(task.quality, task.url)
    val displayTitle = title?.title?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.downloads_unknown_title)
    val animatedProgress by animateFloatAsState(
        targetValue = task.progress.coerceIn(0, 100) / 100f,
        animationSpec = tween(durationMillis = 250),
        label = "downloadProgress",
    )

    val sizeSummary = when {
        task.totalBytes != null && task.totalBytes!! > 0L -> {
            if (task.state == DownloadState.DONE) {
                formatDownloadBytes(task.totalBytes!!)
            } else {
                "${formatDownloadBytes(task.savedBytes)} / ${formatDownloadBytes(task.totalBytes!!)}"
            }
        }
        task.savedBytes > 0L -> formatDownloadBytes(task.savedBytes)
        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FmSpacing.CardRadius))
            .background(FmColors.Surface)
            .border(1.dp, FmColors.Hairline, RoundedCornerShape(FmSpacing.CardRadius))
            .padding(horizontal = if (isCompact) 14.dp else 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Poster thumbnail
            Box(
                modifier = Modifier
                    .width(if (isCompact) 52.dp else 58.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(FmColors.Background)
                    .border(1.dp, FmColors.Hairline, RoundedCornerShape(8.dp)),
            ) {
                if (!posterUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = posterUrl,
                        contentDescription = displayTitle,
                        contentScale = ContentScale.Crop,
                        placeholder = painterResource(id = R.drawable.default_poster),
                        error = painterResource(id = R.drawable.default_poster),
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.default_poster),
                        contentDescription = displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Title, episode, quality badge, status, progress, and size
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = FmColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    FmQualityBadge(
                        quality = resolvedQuality.ifBlank {
                            stringResource(R.string.downloads_quality_unknown)
                        },
                    )
                }

                // Episode / year metadata row
                val season = task.seasonNumber
                val episode = task.episodeNumber
                if (season != null || episode != null || title?.year != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (season != null) {
                            DownloadMetaChip(
                                text = stringResource(
                                    R.string.detail_season_label,
                                    PersianFormatters.formatNumber(season),
                                ),
                            )
                        }
                        if (episode != null) {
                            DownloadMetaChip(
                                text = stringResource(
                                    R.string.detail_episode_label,
                                    PersianFormatters.formatNumber(episode),
                                ),
                            )
                        }
                        title?.year?.let { year ->
                            Text(
                                text = PersianFormatters.formatNumber(year),
                                style = MaterialTheme.typography.bodySmall,
                                color = FmColors.TextMuted,
                            )
                        }
                    }
                }

                // Status + percentage + file size
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(stateLabelRes),
                            style = MaterialTheme.typography.labelMedium,
                            color = stateColor,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "${PersianFormatters.formatNumber(task.progress)}٪",
                            style = MaterialTheme.typography.labelMedium,
                            color = FmColors.TextPrimary,
                        )
                    }
                    if (sizeSummary != null) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = sizeSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = FmColors.TextMuted,
                            )
                        }
                    }
                }

                // Progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(FmColors.Border),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (task.state == DownloadState.FAILED) FmColors.Error else FmColors.Accent),
                    )
                }
            }

            if (!isCompact) {
                Spacer(modifier = Modifier.width(4.dp))
                DownloadActionButtons(
                    task = task,
                    onPlayOffline = onPlayOffline,
                    onPause = onPause,
                    onResume = onResume,
                    onDelete = onDelete,
                )
            }
        }

        if (isCompact) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DownloadActionButtons(
                    task = task,
                    onPlayOffline = onPlayOffline,
                    onPause = onPause,
                    onResume = onResume,
                    onDelete = onDelete,
                )
            }
        }
    }
}

@Composable
private fun DownloadActionButtons(
    task: DownloadTask,
    onPlayOffline: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            task.state == DownloadState.DONE && !task.localPath.isNullOrBlank() -> {
                FmActionButton(
                    label = stringResource(R.string.downloads_play_offline),
                    onClick = onPlayOffline,
                    primary = true,
                )
            }
            task.state == DownloadState.RUNNING || task.state == DownloadState.QUEUED -> {
                FmActionButton(
                    label = stringResource(R.string.downloads_pause),
                    onClick = onPause,
                )
            }
            else -> {
                FmActionButton(
                    label = stringResource(R.string.downloads_resume),
                    onClick = onResume,
                )
            }
        }
        FmActionButton(
            label = stringResource(R.string.downloads_delete),
            onClick = onDelete,
        )
    }
}

@Composable
private fun DownloadMetaChip(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(FmColors.Background.copy(alpha = 0.7f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = FmColors.TextMuted,
        )
    }
}
