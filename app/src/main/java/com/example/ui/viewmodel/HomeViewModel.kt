package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SettingsStore
import com.example.data.local.WatchProgressEntity
import com.example.data.model.Genre
import com.example.data.model.MediaSummary
import com.example.data.remote.TmdbApiException
import com.example.data.remote.TmdbClient
import com.example.data.repository.WatchTrackerRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val tmdbKeyMissing: Boolean = false,
    val heroItems: List<MediaSummary> = emptyList(),
    val continueWatching: List<WatchProgressEntity> = emptyList(),
    val trending: List<MediaSummary> = emptyList(),
    val popularMovies: List<MediaSummary> = emptyList(),
    val popularTvAndCartoons: List<MediaSummary> = emptyList(),
    val topRated: List<MediaSummary> = emptyList(),
    val becauseYouWatchedTitle: String? = null,
    val becauseYouWatched: List<MediaSummary> = emptyList(),
    val genres: List<Genre> = emptyList(),
    val selectedGenreId: Int? = null,
    val genreItems: List<MediaSummary> = emptyList(),
    val upcoming: List<MediaSummary> = emptyList()
)

class HomeViewModel(
    private val tmdbClient: TmdbClient,
    private val watchTracker: WatchTrackerRepository,
    private val settingsStore: SettingsStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        observeProfileAndContinueWatching()
        refresh()
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun observeProfileAndContinueWatching() {
        viewModelScope.launch {
            settingsStore.settingsFlow
                .flatMapLatest { settings ->
                    combine(
                        watchTracker.observeContinueWatching(settings.activeProfileId),
                        watchTracker.observeProfiles()
                    ) { continueList, profiles ->
                        val active = profiles.firstOrNull { it.id == settings.activeProfileId }
                        continueList to (active?.isKids == true)
                    }
                }
                .collect { (continueList, _) ->
                    _uiState.update { it.copy(continueWatching = continueList) }
                }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val settings = settingsStore.settingsFlow.first()
            val apiKey = settings.effectiveTmdbApiKey
            if (apiKey.isBlank()) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        tmdbKeyMissing = true,
                        errorMessage = null
                    )
                }
                return@launch
            }

            _uiState.update { it.copy(isLoading = true, tmdbKeyMissing = false, errorMessage = null) }
            try {
                val profiles = watchTracker.observeProfiles().first()
                val isKids = profiles.firstOrNull { it.id == settings.activeProfileId }?.isKids == true

                val trendingDef = async { tmdbClient.getTrending(apiKey) }
                val moviesDef = async {
                    if (isKids) tmdbClient.discover(apiKey, "movie", genreId = 16, includeKidsOnly = true)
                    else tmdbClient.getPopularMovies(apiKey)
                }
                val tvDef = async {
                    if (isKids) tmdbClient.discover(apiKey, "tv", genreId = 16, includeKidsOnly = true)
                    else tmdbClient.getPopularTvAndCartoons(apiKey)
                }
                val topRatedDef = async { tmdbClient.getTopRated(apiKey) }
                val upcomingDef = async { tmdbClient.getUpcoming(apiKey) }
                val genresDef = async { tmdbClient.getGenres(apiKey) }

                val trending = trendingDef.await().let { list ->
                    if (isKids) list.filter { !it.adult } else list
                }
                val movies = moviesDef.await()
                val tvCartoons = tvDef.await()
                val topRated = topRatedDef.await()
                val upcoming = upcomingDef.await()
                val genres = genresDef.await()

                val latestWatched = _uiState.value.continueWatching.firstOrNull()
                val recs = if (latestWatched != null) {
                    runCatching {
                        tmdbClient.getDetails(apiKey, latestWatched.mediaType, latestWatched.tmdbId)
                            .similar?.results.orEmpty()
                            .map { it.copy(mediaType = latestWatched.mediaType) }
                    }.getOrDefault(emptyList())
                } else emptyList()

                val initialGenre = genres.firstOrNull { it.id == 16 } ?: genres.firstOrNull()
                val genreItems = if (initialGenre != null) {
                    runCatching {
                        tmdbClient.discover(apiKey, "movie", genreId = initialGenre.id, includeKidsOnly = isKids)
                    }.getOrDefault(emptyList())
                } else emptyList()

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        heroItems = trending.take(6),
                        trending = trending,
                        popularMovies = movies,
                        popularTvAndCartoons = tvCartoons,
                        topRated = topRated,
                        becauseYouWatchedTitle = latestWatched?.title,
                        becauseYouWatched = recs,
                        genres = genres,
                        selectedGenreId = initialGenre?.id,
                        genreItems = genreItems,
                        upcoming = upcoming
                    )
                }
            } catch (e: TmdbApiException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        tmdbKeyMissing = e.code == 401,
                        errorMessage = e.message
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = e.message ?: "Failed to load catalog")
                }
            }
        }
    }

    fun selectGenre(genreId: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(selectedGenreId = genreId) }
            val settings = settingsStore.settingsFlow.first()
            val apiKey = settings.effectiveTmdbApiKey
            if (apiKey.isBlank()) return@launch
            val items = runCatching {
                tmdbClient.discover(apiKey, "movie", genreId = genreId)
            }.getOrDefault(emptyList())
            _uiState.update { it.copy(genreItems = items) }
        }
    }
}
