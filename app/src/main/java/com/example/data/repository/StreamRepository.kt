package com.example.data.repository

import com.example.data.local.SettingsStore
import com.example.data.model.ProviderStatusInfo
import com.example.data.model.StreamItem
import com.example.data.model.StreamResponse
import com.example.data.remote.RemoteCallDiagnostics
import com.example.data.remote.RemoteProviderClient
import com.example.data.model.SubtitleTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

data class StreamQueryOutcome(
    val response: StreamResponse,
    val diagnostics: RemoteCallDiagnostics
)

class StreamRepository(
    private val remoteClient: RemoteProviderClient,
    private val settingsStore: SettingsStore,
    private val ensureLocalServerBaseUrl: (() -> String)? = null
) {
    /**
     * Progressive CloudStream/Nuvio stream resolver: emits updates as provider batches complete
     * so playback begins immediately on the fastest server while remaining providers load.
     */
    fun observeStreams(
        tmdbId: Int,
        type: String,
        season: Int? = null,
        episode: Int? = null,
        providers: List<String>? = null,
        expectedTitle: String? = null,
        expectedYear: String? = null,
        isAnime: Boolean = false
    ): Flow<StreamQueryOutcome> = flow {
        val settings = settingsStore.settingsFlow.first()
        val chosenProviders = providers ?: settings.preferredProvidersCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val resolvedBaseUrl = withContext(Dispatchers.IO) {
            ensureLocalServerBaseUrl?.invoke() ?: settings.remoteApiBaseUrl
        }
        val isLoopback = resolvedBaseUrl.contains("127.0.0.1") || resolvedBaseUrl.contains("localhost")

        remoteClient.streamProgressively(
            baseUrl = resolvedBaseUrl,
            authToken = if (isLoopback) "" else settings.remoteApiAuth,
            tmdbId = tmdbId,
            type = type,
            season = season,
            episode = episode,
            providers = chosenProviders,
            expectedTitle = expectedTitle,
            expectedYear = expectedYear,
            isAnime = isAnime
        ).collect { (resp, diag) ->
            val ranked = rankStreams(resp.streams)
            emit(
                StreamQueryOutcome(
                    response = resp.copy(streams = ranked, count = ranked.size),
                    diagnostics = diag
                )
            )
        }
    }

    suspend fun getStreams(
        tmdbId: Int,
        type: String,
        season: Int? = null,
        episode: Int? = null,
        providers: List<String>? = null,
        expectedTitle: String? = null,
        expectedYear: String? = null,
        isAnime: Boolean = false
    ): StreamQueryOutcome {
        val settings = settingsStore.settingsFlow.first()
        val chosenProviders = providers ?: settings.preferredProvidersCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val resolvedBaseUrl = withContext(Dispatchers.IO) {
            ensureLocalServerBaseUrl?.invoke() ?: settings.remoteApiBaseUrl
        }
        val isLoopback = resolvedBaseUrl.contains("127.0.0.1") || resolvedBaseUrl.contains("localhost")

        val (remoteResp, diag) = remoteClient.fetchStreams(
            baseUrl = resolvedBaseUrl,
            authToken = if (isLoopback) "" else settings.remoteApiAuth,
            tmdbId = tmdbId,
            type = type,
            season = season,
            episode = episode,
            providers = chosenProviders,
            expectedTitle = expectedTitle,
            expectedYear = expectedYear,
            isAnime = isAnime
        )

        if (remoteResp != null) {
            val ranked = rankStreams(remoteResp.streams)
            return StreamQueryOutcome(
                response = remoteResp.copy(streams = ranked, count = ranked.size),
                diagnostics = diag
            )
        }

        val emptyResp = StreamResponse(
            tmdbId = tmdbId.toString(),
            type = type,
            season = season,
            episode = episode,
            count = 0,
            providerStatus = mapOf(
                "remote_server" to ProviderStatusInfo(
                    status = "error",
                    count = 0,
                    error = diag.error ?: "Unable to reach provider server"
                )
            ),
            streams = emptyList()
        )

        return StreamQueryOutcome(
            response = emptyResp,
            diagnostics = diag
        )
    }

    suspend fun getSubtitles(
        mediaType: String,
        imdbId: String?,
        season: Int?,
        episode: Int?
    ): List<SubtitleTrack> = remoteClient.fetchOpenSubtitles(
        mediaType = mediaType,
        imdbId = imdbId,
        season = season,
        episode = episode
    )

    private fun rankStreams(streams: List<StreamItem>): List<StreamItem> {
        return streams
            .filter { it.url.isNotBlank() }
            .distinctBy { it.url }
            .sortedWith(
                compareByDescending<StreamItem> { it.verified }
                    .thenByDescending { qualityScore(it.quality) }
                    .thenByDescending { typeScore(it.resolvedType) }
            )
    }

    private fun qualityScore(quality: String): Int {
        val q = quality.lowercase()
        return when {
            "2160" in q || "4k" in q || "uhd" in q -> 500
            "1080" in q || "fhd" in q -> 400
            "720" in q || "hd" in q -> 300
            "480" in q || "sd" in q -> 200
            "360" in q -> 100
            else -> 250
        }
    }

    private fun typeScore(type: String): Int = when (type) {
        "hls" -> 30
        "mp4" -> 20
        "dash" -> 15
        else -> 10
    }
}
