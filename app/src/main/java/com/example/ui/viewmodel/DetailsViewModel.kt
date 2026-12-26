package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.EpisodeWatchEntity
import com.example.data.local.LibraryEntryEntity
import com.example.data.local.SettingsStore
import com.example.data.local.WatchProgressEntity
import com.example.data.model.Episode
import com.example.data.model.MediaDetails
import com.example.data.model.PersonDetails
import com.example.data.model.SeasonDetails
import com.example.data.model.StreamItem
import com.example.data.remote.TmdbClient
import com.example.data.remote.TrailerResolver
import com.example.data.remote.TrailerStreamResult
import com.example.data.repository.DownloadRepository
import com.example.data.repository.LibraryStatus
import com.example.data.repository.StreamRepository
import com.example.data.repository.WatchTrackerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailsUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val details: MediaDetails? = null,
    val selectedSeasonNumber: Int = 1,
    val seasonDetails: SeasonDetails? = null,
    val isSeasonLoading: Boolean = false,
    val episodeProgressMap: Map<String, EpisodeWatchEntity> = emptyMap(),
    val showProgress: WatchProgressEntity? = null,
    val libraryEntry: LibraryEntryEntity? = null,
    val isFetchingStreams: Boolean = false,
    val fetchedStreams: List<StreamItem> = emptyList(),
    val streamError: String? = null,
    val pendingSeason: Int? = null,
    val pendingEpisode: Episode? = null,
    val isLoadingTrailer: Boolean = false,
    val trailerResult: TrailerStreamResult? = null,
    val trailerError: String? = null
)

class DetailsViewModel(
    private val tmdbClient: TmdbClient,
    private val streamRepository: StreamRepository,
    private val trailerResolver: TrailerResolver,
    private val watchTracker: WatchTrackerRepository,
    private val downloadRepository: DownloadRepository,
    private val settingsStore: SettingsStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(DetailsUiState())
    val uiState: StateFlow<DetailsUiState> = _uiState.asStateFlow()

    private var activeId: Int = -1
    private var activeType: String = "movie"
    private var streamFetchJob: kotlinx.coroutines.Job? = null
    private var trailerJob: kotlinx.coroutines.Job? = null

    fun load(tmdbId: Int, mediaType: String) {
        if (activeId == tmdbId && activeType == mediaType && _uiState.value.details != null) return
        activeId = tmdbId
        activeType = mediaType
        streamFetchJob?.cancel()
        trailerJob?.cancel()

        // Reset state immediately when id changes so stale seasons/streams never leak
        _uiState.value = DetailsUiState(isLoading = true)

        viewModelScope.launch {
            val settings = settingsStore.settingsFlow.first()
            val apiKey = settings.effectiveTmdbApiKey
            val profileId = settings.activeProfileId

            // Observe library & episode watch status reactively
            launch {
                watchTracker.observeLibraryEntry(profileId, mediaType, tmdbId).collect { entry ->
                    _uiState.update { it.copy(libraryEntry = entry) }
                }
            }
            if (mediaType == "tv") {
                launch {
                    watchTracker.observeShowEpisodes(profileId, tmdbId).collect { list ->
                        val map = list.associateBy { "S${it.seasonNumber}_E${it.episodeNumber}" }
                        _uiState.update { it.copy(episodeProgressMap = map) }
                    }
                }
            }
            val savedProgress = watchTracker.getProgress(profileId, mediaType, tmdbId)
            _uiState.update { it.copy(showProgress = savedProgress) }

            try {
                val details = tmdbClient.getDetails(apiKey, mediaType, tmdbId)
                val defaultSeason = if (mediaType == "tv") {
                    savedProgress?.seasonNumber
                        ?: details.validSeasons.firstOrNull { it.seasonNumber >= 1 }?.seasonNumber
                        ?: details.validSeasons.firstOrNull()?.seasonNumber
                        ?: 1
                } else 1

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        details = details,
                        selectedSeasonNumber = defaultSeason
                    )
                }

                if (mediaType == "tv" && details.validSeasons.isNotEmpty()) {
                    loadSeason(tmdbId, defaultSeason)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = e.message ?: "Failed to load details")
                }
            }
        }
    }

    fun selectSeason(seasonNumber: Int) {
        val id = activeId
        if (id <= 0) return
        streamFetchJob?.cancel()
        _uiState.update {
            it.copy(
                selectedSeasonNumber = seasonNumber,
                isFetchingStreams = false,
                fetchedStreams = emptyList(),
                streamError = null,
                pendingSeason = null,
                pendingEpisode = null
            )
        }
        viewModelScope.launch { loadSeason(id, seasonNumber) }
    }

    private suspend fun loadSeason(tvId: Int, seasonNumber: Int) {
        _uiState.update { it.copy(isSeasonLoading = true) }
        val apiKey = settingsStore.settingsFlow.first().effectiveTmdbApiKey
        runCatching {
            tmdbClient.getSeasonDetails(apiKey, tvId, seasonNumber)
        }.onSuccess { season ->
            _uiState.update { it.copy(isSeasonLoading = false, seasonDetails = season) }
        }.onFailure { err ->
            _uiState.update { it.copy(isSeasonLoading = false, errorMessage = err.message) }
        }
    }

    fun fetchStreamsFor(season: Int? = null, episode: Episode? = null) {
        val details = _uiState.value.details ?: return
        streamFetchJob?.cancel()
        streamFetchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isFetchingStreams = true,
                    streamError = null,
                    fetchedStreams = emptyList(),
                    pendingSeason = season,
                    pendingEpisode = episode
                )
            }
            var lastError: String? = null
            streamRepository.observeStreams(
                tmdbId = details.id,
                type = activeType,
                season = season,
                episode = episode?.episodeNumber,
                expectedTitle = details.displayTitle,
                expectedYear = details.releaseYear,
                isAnime = details.isAnimationOrAnime
            ).collect { outcome ->
                lastError = outcome.diagnostics.error
                _uiState.update {
                    it.copy(
                        fetchedStreams = outcome.response.streams,
                        streamError = lastError
                    )
                }
            }
            _uiState.update {
                it.copy(
                    isFetchingStreams = false,
                    streamError = if (it.fetchedStreams.isEmpty()) {
                        lastError ?: "No streams returned across active providers."
                    } else null
                )
            }
        }
    }

    fun loadTrailer() {
        val details = _uiState.value.details ?: return
        trailerJob?.cancel()
        trailerJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingTrailer = true,
                    trailerError = null,
                    trailerResult = null
                )
            }
            val resolved = runCatching {
                trailerResolver.resolvePlayableTrailer(
                    title = details.displayTitle,
                    releaseYear = details.releaseYear.takeIf { it.isNotBlank() },
                    mediaType = activeType,
                    youtubeKey = details.officialTrailerKey
                )
            }.getOrNull()

            _uiState.update {
                it.copy(
                    isLoadingTrailer = false,
                    trailerResult = resolved,
                    trailerError = if (resolved == null) {
                        "No playable in-app trailer stream was found for ${details.displayTitle}."
                    } else null
                )
            }
        }
    }

    fun clearTrailerState() {
        trailerJob?.cancel()
        _uiState.update {
            it.copy(
                isLoadingTrailer = false,
                trailerResult = null,
                trailerError = null
            )
        }
    }

    fun toggleMyList() {
        val details = _uiState.value.details ?: return
        viewModelScope.launch {
            val profileId = settingsStore.settingsFlow.first().activeProfileId
            val current = _uiState.value.libraryEntry
            if (current != null && current.status == LibraryStatus.PLAN_TO_WATCH) {
                watchTracker.removeFromLibrary(current.key)
            } else {
                watchTracker.setLibraryStatus(
                    profileId = profileId,
                    tmdbId = details.id,
                    mediaType = activeType,
                    title = details.displayTitle,
                    posterPath = details.posterPath,
                    voteAverage = details.voteAverage,
                    releaseYear = details.releaseYear,
                    status = LibraryStatus.PLAN_TO_WATCH
                )
            }
        }
    }

    fun toggleLike() {
        val details = _uiState.value.details ?: return
        viewModelScope.launch {
            val profileId = settingsStore.settingsFlow.first().activeProfileId
            watchTracker.toggleLike(
                profileId = profileId,
                tmdbId = details.id,
                mediaType = activeType,
                title = details.displayTitle,
                posterPath = details.posterPath,
                voteAverage = details.voteAverage,
                releaseYear = details.releaseYear
            )
        }
    }

    fun toggleEpisodeWatched(seasonNumber: Int, episodeNumber: Int) {
        val details = _uiState.value.details ?: return
        viewModelScope.launch {
            val profileId = settingsStore.settingsFlow.first().activeProfileId
            watchTracker.toggleEpisodeWatched(profileId, details.id, seasonNumber, episodeNumber)
        }
    }

    fun enqueueDownload(stream: StreamItem, seasonNumber: Int? = null, episode: Episode? = null) {
        val details = _uiState.value.details ?: return
        viewModelScope.launch {
            val profileId = settingsStore.settingsFlow.first().activeProfileId
            val subtitle = if (activeType == "tv" && seasonNumber != null && episode != null) {
                "S$seasonNumber E${episode.episodeNumber} · ${episode.name}"
            } else {
                "${details.releaseYear} · ${stream.quality}"
            }
            downloadRepository.enqueueDownload(
                profileId = profileId,
                tmdbId = details.id,
                mediaType = activeType,
                title = details.displayTitle,
                subtitle = subtitle,
                posterPath = details.posterPath,
                stream = stream,
                seasonNumber = seasonNumber,
                episodeNumber = episode?.episodeNumber
            )
        }
    }

    suspend fun loadPerson(personId: Int): Result<PersonDetails> {
        val apiKey = settingsStore.settingsFlow.first().effectiveTmdbApiKey
        return runCatching { tmdbClient.getPersonDetails(apiKey, personId) }
    }
}
