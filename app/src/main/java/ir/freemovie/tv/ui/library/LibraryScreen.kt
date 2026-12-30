package ir.freemovie.tv.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ir.freemovie.tv.R
import ir.freemovie.tv.core.database.MyListDao
import ir.freemovie.tv.core.database.WatchProgressDao
import ir.freemovie.tv.core.designsystem.components.FmSpacing
import ir.freemovie.tv.core.designsystem.theme.FmColors
import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.data.CatalogRepository
import ir.freemovie.tv.ui.home.CatalogRow
import org.koin.compose.koinInject

@Composable
fun LibraryScreen(
    onTitleClick: (Title) -> Unit,
    myListDao: MyListDao = koinInject(),
    watchProgressDao: WatchProgressDao = koinInject(),
    catalogRepository: CatalogRepository = koinInject(),
) {
    var myListTitles by remember { mutableStateOf<List<Title>>(emptyList()) }
    var historyTitles by remember { mutableStateOf<List<Title>>(emptyList()) }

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
