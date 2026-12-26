package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.RecentSearchEntity
import com.example.data.local.SettingsStore
import com.example.data.model.Genre
import com.example.data.model.MediaSummary
import com.example.data.remote.TmdbClient
import com.example.data.repository.WatchTrackerRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchFilters(
    val mediaType: String = "all", // all, movie, tv
    val genreId: Int? = null,
    val year: String = "",
    val minRating: Float = 0f,
    val language: String = "",
    val providerFilter: String = ""
)

data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val results: List<MediaSummary> = emptyList(),
    val trendingSuggestions: List<MediaSummary> = emptyList(),
    val recentSearches: List<RecentSearchEntity> = emptyList(),
    val genres: List<Genre> = emptyList(),
    val filters: SearchFilters = SearchFilters(),
    val errorMessage: String? = null
)

class SearchViewModel(
    private val tmdbClient: TmdbClient,
    private val watchTracker: WatchTrackerRepository,
    private val settingsStore: SettingsStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            watchTracker.observeRecentSearches().collect { recent ->
                _uiState.update { it.copy(recentSearches = recent) }
            }
        }
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            val apiKey = settingsStore.settingsFlow.first().effectiveTmdbApiKey
            if (apiKey.isBlank()) return@launch
            val trending = runCatching { tmdbClient.getTrending(apiKey) }.getOrDefault(emptyList())
            val genres = runCatching { tmdbClient.getGenres(apiKey) }.getOrDefault(emptyList())
            _uiState.update {
                it.copy(trendingSuggestions = trending.take(12), genres = genres)
            }
        }
    }

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
        searchJob?.cancel()
        if (newQuery.isBlank()) {
            applyDiscoverOrClear()
            return
        }
        searchJob = viewModelScope.launch {
            delay(380L)
            executeSearch(newQuery)
        }
    }

    fun submitSearch() {
        val q = _uiState.value.query.trim()
        if (q.isNotBlank()) {
            viewModelScope.launch {
                watchTracker.addRecentSearch(q)
                executeSearch(q)
            }
        }
    }

    fun updateFilters(filters: SearchFilters) {
        _uiState.update { it.copy(filters = filters) }
        if (_uiState.value.query.isBlank()) {
            applyDiscoverOrClear()
        } else {
            viewModelScope.launch { executeSearch(_uiState.value.query) }
        }
    }

    fun deleteRecent(query: String) {
        viewModelScope.launch { watchTracker.deleteRecentSearch(query) }
    }

    fun clearRecent() {
        viewModelScope.launch { watchTracker.clearRecentSearches() }
    }

    private fun applyDiscoverOrClear() {
        val f = _uiState.value.filters
        val hasDiscoverFilter = f.genreId != null || f.year.isNotBlank() || f.minRating > 0f ||
            f.language.isNotBlank() || f.mediaType != "all"
        if (!hasDiscoverFilter) {
            _uiState.update { it.copy(results = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            val apiKey = settingsStore.settingsFlow.first().effectiveTmdbApiKey
            if (apiKey.isBlank()) return@launch
            _uiState.update { it.copy(isSearching = true, errorMessage = null) }
            val targetType = if (f.mediaType == "tv") "tv" else "movie"
            val list = runCatching {
                tmdbClient.discover(
                    apiKey = apiKey,
                    type = targetType,
                    genreId = f.genreId,
                    year = f.year.ifBlank { null },
                    minRating = f.minRating.takeIf { it > 0f },
                    language = f.language.ifBlank { null }
                )
            }.getOrElse {
                _uiState.update { s -> s.copy(isSearching = false, errorMessage = it.message) }
                return@launch
            }
            _uiState.update { it.copy(isSearching = false, results = list) }
        }
    }

    private suspend fun executeSearch(query: String) {
        val apiKey = settingsStore.settingsFlow.first().effectiveTmdbApiKey
        if (apiKey.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Configure TMDb API Key in Settings first.") }
            return
        }
        _uiState.update { it.copy(isSearching = true, errorMessage = null) }
        try {
            val raw = tmdbClient.searchMulti(apiKey, query)
            val f = _uiState.value.filters
            val filtered = raw.filter { item ->
                val matchesType = f.mediaType == "all" || item.resolvedMediaType == f.mediaType
                val matchesGenre = f.genreId == null || item.genreIds.contains(f.genreId)
                val matchesYear = f.year.isBlank() || item.releaseYear == f.year
                val matchesRating = f.minRating <= 0f || item.voteAverage >= f.minRating
                val matchesLang = f.language.isBlank() ||
                    item.originalLanguage.equals(f.language, ignoreCase = true)
                matchesType && matchesGenre && matchesYear && matchesRating && matchesLang
            }
            _uiState.update { it.copy(isSearching = false, results = filtered) }
        } catch (e: Exception) {
            _uiState.update { it.copy(isSearching = false, errorMessage = e.message) }
        }
    }
}
