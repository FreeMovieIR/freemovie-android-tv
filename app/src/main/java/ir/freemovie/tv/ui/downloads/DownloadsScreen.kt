package ir.freemovie.tv.ui.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ir.freemovie.tv.R
import ir.freemovie.tv.core.designsystem.components.FmActionButton
import ir.freemovie.tv.core.designsystem.components.FmMessageState
import ir.freemovie.tv.core.designsystem.components.FmQualityBadge
import ir.freemovie.tv.core.designsystem.components.FmSpacing
import ir.freemovie.tv.core.designsystem.components.PersianFormatters
import ir.freemovie.tv.core.designsystem.theme.FmColors
import ir.freemovie.tv.core.model.DownloadState
import ir.freemovie.tv.data.DownloadRepository
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun DownloadsScreen(
    onPlayLocal: (titleId: String, localPath: String, season: Int?, episode: Int?) -> Unit,
    downloadRepository: DownloadRepository = koinInject(),
) {
    val tasks by downloadRepository.tasks.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.Background)
            .padding(horizontal = FmSpacing.horizontalSafe(), vertical = FmSpacing.verticalSafe()),
        verticalArrangement = Arrangement.spacedBy(20.dp),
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
                    val stateLabel = when (task.state) {
                        DownloadState.QUEUED -> R.string.downloads_state_queued
                        DownloadState.RUNNING -> R.string.downloads_state_running
                        DownloadState.PAUSED -> R.string.downloads_state_paused
                        DownloadState.DONE -> R.string.downloads_state_done
                        DownloadState.FAILED -> R.string.downloads_state_failed
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(FmSpacing.CardRadius))
                            .background(FmColors.Surface)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (task.quality.isNotBlank()) {
                            FmQualityBadge(quality = task.quality)
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "${stringResource(stateLabel)}  ${PersianFormatters.formatNumber(task.progress)}%",
                                style = MaterialTheme.typography.titleMedium,
                                color = FmColors.TextPrimary,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(FmColors.Border),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(task.progress.coerceIn(0, 100) / 100f)
                                        .height(6.dp)
                                        .background(FmColors.Accent),
                                )
                            }
                        }
                        if (task.state == DownloadState.DONE && !task.localPath.isNullOrBlank()) {
                            FmActionButton(
                                label = stringResource(R.string.downloads_play_offline),
                                onClick = {
                                    onPlayLocal(task.titleId, task.localPath!!, task.seasonNumber, task.episodeNumber)
                                },
                                primary = true,
                            )
                        } else if (task.state == DownloadState.RUNNING || task.state == DownloadState.QUEUED) {
                            FmActionButton(
                                label = stringResource(R.string.downloads_pause),
                                onClick = { scope.launch { downloadRepository.pauseDownload(task.id) } },
                            )
                        } else {
                            FmActionButton(
                                label = stringResource(R.string.downloads_resume),
                                onClick = { scope.launch { downloadRepository.resumeDownload(task.id) } },
                            )
                        }
                        FmActionButton(
                            label = stringResource(R.string.downloads_delete),
                            onClick = { scope.launch { downloadRepository.deleteDownload(task.id) } },
                        )
                    }
                }
            }
        }
    }
}
