package ir.freemovie.tv.ui.cinephile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.tv.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.freemovie.tv.R
import ir.freemovie.tv.core.database.MyListDao
import ir.freemovie.tv.core.database.TitleDao
import ir.freemovie.tv.core.database.WatchProgressDao
import ir.freemovie.tv.core.designsystem.components.FmActionButton
import ir.freemovie.tv.core.designsystem.components.FmSpacing
import ir.freemovie.tv.core.designsystem.components.PersianFormatters
import ir.freemovie.tv.core.designsystem.theme.FmColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class PassportViewModel(
    watchProgressDao: WatchProgressDao,
    myListDao: MyListDao,
    titleDao: TitleDao,
) : ViewModel() {
    val stats: StateFlow<CinephileStats?> = combine(
        watchProgressDao.observeAll(),
        myListDao.observeAll(),
    ) { progressEntities, myListEntities ->
        val titleMap = titleDao.getRecent(500)
            .map { it.toDomain() }
            .associateBy { it.key }
        PassportStatsCalculator.calculate(
            progressList = progressEntities.map { it.toDomain() },
            titleByKey = titleMap,
            myListCount = myListEntities.size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun PassportScreen(
    viewModel: PassportViewModel,
) {
    val context = LocalContext.current
    val stats by viewModel.stats.collectAsState()
    var exportMessage by remember { mutableStateOf<String?>(null) }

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
                        colors = listOf(FmColors.Accent.copy(alpha = 0.16f), Color.Transparent),
                        radius = 1000f,
                    ),
                ),
        )

        val current = stats
        if (current == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.home_loading), color = FmColors.TextMuted)
            }
            return@Box
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = FmSpacing.horizontalSafe(), vertical = FmSpacing.verticalSafe()),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.passport_title),
                            color = FmColors.TextPrimary,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.passport_privacy_note),
                            color = FmColors.TextMuted,
                            fontSize = 14.sp,
                        )
                    }
                    FmActionButton(
                        label = stringResource(R.string.passport_export_png),
                        primary = true,
                        onClick = {
                            val savedPath = PassportPosterExporter.exportPng(context, current)
                            exportMessage = if (savedPath != null) {
                                context.getString(R.string.passport_export_success, savedPath)
                            } else {
                                context.getString(R.string.passport_export_failed)
                            }
                        },
                    )
                }
            }

            exportMessage?.let { msg ->
                item {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(FmColors.Surface)
                            .border(1.dp, FmColors.Accent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(text = msg, color = FmColors.Accent2, fontSize = 13.sp)
                    }
                }
            }

            // Hero Passport Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(FmColors.Surface, Color(0xFF0F172A)),
                            ),
                        )
                        .border(1.5.dp, FmColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                        .padding(28.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.passport_archetype_label),
                            color = FmColors.Accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = current.archetypeTitle,
                            color = FmColors.TextPrimary,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = current.archetypeSubtitle,
                            color = FmColors.TextMuted,
                            fontSize = 16.sp,
                        )
                    }
                }
            }

            // Primary stat grid
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    StatTile(
                        label = stringResource(R.string.passport_stat_hours),
                        value = PersianFormatters.formatNumber(current.totalHoursWatched),
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = stringResource(R.string.passport_stat_completed),
                        value = PersianFormatters.formatNumber(current.completedCount),
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = stringResource(R.string.passport_stat_in_progress),
                        value = PersianFormatters.formatNumber(current.inProgressCount),
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = stringResource(R.string.passport_stat_list),
                        value = PersianFormatters.formatNumber(current.myListCount),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Top Genres & Decades
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    RankedPanel(
                        title = stringResource(R.string.passport_top_genres),
                        items = current.topGenres,
                        emptyText = stringResource(R.string.passport_no_data),
                        modifier = Modifier.weight(1f),
                    )
                    RankedPanel(
                        title = stringResource(R.string.passport_top_decades),
                        items = current.topDecades,
                        emptyText = stringResource(R.string.passport_no_data),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(FmColors.Surface)
            .border(1.dp, FmColors.Border, RoundedCornerShape(16.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = value,
            color = FmColors.Accent2,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            color = FmColors.TextMuted,
            fontSize = 14.sp,
        )
    }
}

@Composable
private fun RankedPanel(
    title: String,
    items: List<RankedLabel>,
    emptyText: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(FmColors.Surface)
            .border(1.dp, FmColors.Border, RoundedCornerShape(16.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            color = FmColors.TextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (items.isEmpty()) {
            Text(text = emptyText, color = FmColors.TextMuted, fontSize = 14.sp)
        } else {
            val max = items.maxOf { it.count }.coerceAtLeast(1)
            items.forEach { item ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(text = item.label, color = FmColors.TextPrimary, fontSize = 14.sp)
                        Text(
                            text = PersianFormatters.formatNumber(item.count),
                            color = FmColors.Accent2,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(FmColors.Background),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(item.count.toFloat() / max.toFloat())
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(FmColors.Accent),
                        )
                    }
                }
            }
        }
    }
}
