package ir.freemovie.tv.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ir.freemovie.tv.R
import ir.freemovie.tv.core.database.MyListDao
import ir.freemovie.tv.core.database.WatchProgressDao
import ir.freemovie.tv.core.datastore.UserPreferences
import ir.freemovie.tv.core.datastore.UserPreferencesRepository
import ir.freemovie.tv.core.designsystem.components.FmActionButton
import ir.freemovie.tv.core.designsystem.components.FmSpacing
import ir.freemovie.tv.core.designsystem.theme.FmColors
import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.data.CatalogRepository
import ir.freemovie.tv.tvi.TviSyncManager
import ir.freemovie.tv.ui.home.CatalogRow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun LibraryScreen(
    onTitleClick: (Title) -> Unit,
    myListDao: MyListDao = koinInject(),
    watchProgressDao: WatchProgressDao = koinInject(),
    catalogRepository: CatalogRepository = koinInject(),
    prefsRepository: UserPreferencesRepository = koinInject(),
    tviSyncManager: TviSyncManager = koinInject(),
) {
    var myListTitles by remember { mutableStateOf<List<Title>>(emptyList()) }
    var historyTitles by remember { mutableStateOf<List<Title>>(emptyList()) }
    val prefs by prefsRepository.preferences.collectAsState(initial = UserPreferences())
    val tviState by tviSyncManager.state.collectAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        myListDao.observeAll().collect { entries ->
            myListTitles = entries.mapNotNull { catalogRepository.getCachedTitleByKey(it.titleId) }
        }
    }
    LaunchedEffect(Unit) {
        watchProgressDao.observeRecent(30).collect { entries ->
            historyTitles = entries.mapNotNull { catalogRepository.getCachedTitleByKey(it.titleId) }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.Background),
        contentPadding = PaddingValues(vertical = FmSpacing.verticalSafe()),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        if (prefs.tviMcpToken.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FmSpacing.horizontalSafe())
                        .clip(RoundedCornerShape(FmSpacing.CardRadius))
                        .background(FmColors.Surface)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.tvi_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = FmColors.Accent,
                        )
                        val detailText = when {
                            tviState.statusMessage != null -> tviState.statusMessage!!
                            tviState.watchlistCount != null || tviState.favoritesCount != null -> stringResource(
                                R.string.tvi_stats_summary,
                                tviState.watchlistCount?.toString() ?: "—",
                                tviState.favoritesCount?.toString() ?: "—",
                            )
                            else -> stringResource(
                                if (prefs.tviMcpConnected) R.string.tvi_status_connected
                                else R.string.tvi_status_disconnected,
                            )
                        }
                        Text(
                            text = detailText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (tviState.isError) FmColors.Error else FmColors.TextMuted,
                        )
                    }
                    FmActionButton(
                        label = stringResource(
                            if (tviState.isBusy) R.string.tvi_connecting else R.string.tvi_sync_now,
                        ),
                        onClick = {
                            if (!tviState.isBusy) {
                                scope.launch { tviSyncManager.syncNow() }
                            }
                        },
                    )
                }
            }
        }

        item {
            if (myListTitles.isEmpty()) {
                Column(modifier = Modifier.padding(horizontal = FmSpacing.horizontalSafe())) {
                    Text(
                        text = stringResource(R.string.library_my_list),
                        style = MaterialTheme.typography.headlineMedium,
                        color = FmColors.TextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.library_empty_list),
                        style = MaterialTheme.typography.bodyLarge,
                        color = FmColors.TextMuted,
                    )
                }
            } else {
                CatalogRow(
                    header = stringResource(R.string.library_my_list),
                    titles = myListTitles,
                    posterUrlFor = { catalogRepository.config.posterUrl(it.posterPath) },
                    onTitleClick = onTitleClick,
                )
            }
        }

        item {
            if (historyTitles.isEmpty()) {
                Column(modifier = Modifier.padding(horizontal = FmSpacing.horizontalSafe())) {
                    Text(
                        text = stringResource(R.string.library_history),
                        style = MaterialTheme.typography.headlineMedium,
                        color = FmColors.TextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.library_empty_history),
                        style = MaterialTheme.typography.bodyLarge,
                        color = FmColors.TextMuted,
                    )
                }
            } else {
                CatalogRow(
                    header = stringResource(R.string.library_history),
                    titles = historyTitles,
                    posterUrlFor = { catalogRepository.config.posterUrl(it.posterPath) },
                    onTitleClick = onTitleClick,
                )
            }
        }
    }
}
