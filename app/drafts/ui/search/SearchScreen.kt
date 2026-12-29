package ir.freemovie.tv.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import ir.freemovie.tv.R
import ir.freemovie.tv.core.database.SearchHistoryDao
import ir.freemovie.tv.core.database.SearchHistoryEntity
import ir.freemovie.tv.core.designsystem.components.FmActionButton
import ir.freemovie.tv.core.designsystem.components.FmLoadingView
import ir.freemovie.tv.core.designsystem.components.FmMessageState
import ir.freemovie.tv.core.designsystem.components.FmSpacing
import ir.freemovie.tv.core.designsystem.theme.FmColors
import ir.freemovie.tv.core.model.Title
import ir.freemovie.tv.core.network.AppResult
import ir.freemovie.tv.data.CatalogRepository
import ir.freemovie.tv.ui.home.FmPosterCard
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SearchUiState {
    data object Idle : SearchUiState
    data object Loading : SearchUiState
    data class Results(val items: List<Title>) : SearchUiState
    data object Empty : SearchUiState
    data object Error : SearchUiState
}

@OptIn(FlowPreview::class)
class SearchViewModel(
    private val catalogRepository: CatalogRepository,
    private val searchHistoryDao: SearchHistoryDao,
) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _state = MutableStateFlow<SearchUiState>(SearchUiState.Idle)
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    val history: StateFlow<List<String>> = searchHistoryDao.observeRecent(10)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
        .let { flow ->
            val mapped = MutableStateFlow<List<String>>(emptyList())
            viewModelScope.launch {
                flow.collect { list -> mapped.value = list.map { it.query } }
            }
            mapped.asStateFlow()
        }

    val imageConfig get() = catalogRepository.config

    init {
        viewModelScope.launch {
            _query
                .debounce(300L)
                .distinctUntilChanged()
                .collect { q -> performSearch(q) }
        }
    }

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
    }

    fun clearHistory() {
        viewModelScope.launch { searchHistoryDao.clear() }
    }

    private suspend fun performSearch(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.length < 2) {
            _state.value = SearchUiState.Idle
            return
        }
        _state.value = SearchUiState.Loading
        when (val res = catalogRepository.search(trimmed)) {
            is AppResult.Success -> {
                if (res.data.isEmpty()) {
                    _state.value = SearchUiState.Empty
                } else {
                    searchHistoryDao.upsert(SearchHistoryEntity(trimmed, System.currentTimeMillis()))
                    _state.value = SearchUiState.Results(res.data)
                }
            }
            is AppResult.Failure -> _state.value = SearchUiState.Error
        }
    }
}

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onTitleClick: (Title) -> Unit,
) {
    val query by viewModel.query.collectAsState()
    val state by viewModel.state.collectAsState()
    val history by viewModel.history.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.Background)
            .padding(horizontal = FmSpacing.SafeHorizontal, vertical = FmSpacing.SafeVertical),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(
            text = stringResource(R.string.nav_search),
            style = MaterialTheme.typography.headlineMedium,
            color = FmColors.TextPrimary,
        )
        OutlinedTextField(
            value = query,
            onValueChange = viewModel::onQueryChange,
            singleLine = true,
            placeholder = {
                Text(
                    text = stringResource(R.string.search_hint),
                    color = FmColors.TextMuted,
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = FmColors.Accent,
                unfocusedBorderColor = FmColors.Border,
                focusedTextColor = FmColors.TextPrimary,
                unfocusedTextColor = FmColors.TextPrimary,
                cursorColor = FmColors.Accent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        if (state is SearchUiState.Idle && history.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.search_recent),
                    style = MaterialTheme.typography.titleMedium,
                    color = FmColors.TextMuted,
                )
                FmActionButton(
                    label = stringResource(R.string.search_clear_history),
                    onClick = viewModel::clearHistory,
                )
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(history) { item ->
                    FmActionButton(label = item, onClick = { viewModel.onQueryChange(item) })
                }
            }
        }

        when (val current = state) {
            is SearchUiState.Idle -> Unit
            is SearchUiState.Loading -> FmLoadingView(stringResource(R.string.search_loading))
            is SearchUiState.Empty -> FmMessageState(
                title = stringResource(R.string.empty_search),
                subtitle = stringResource(R.string.empty_search_hint),
            )
            is SearchUiState.Error -> FmMessageState(
                title = stringResource(R.string.error_network),
                actionLabel = stringResource(R.string.retry),
                onAction = { viewModel.onQueryChange("$query ") },
                isError = true,
            )
            is SearchUiState.Results -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 152.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(current.items, key = { it.key }) { item ->
                        FmPosterCard(
                            title = item,
                            posterUrl = viewModel.imageConfig.posterUrl(item.posterPath),
                            onClick = { onTitleClick(item) },
                        )
                    }
                }
            }
        }
    }
}
