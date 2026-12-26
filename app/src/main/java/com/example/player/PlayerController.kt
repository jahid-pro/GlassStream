package com.example.player

import android.content.Context
import android.media.MediaCodecList
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.data.local.EpisodeWatchEntity
import com.example.data.local.SettingsStore
import com.example.data.model.Episode
import com.example.data.model.ProviderStatusInfo
import com.example.data.model.SeasonSummary
import com.example.data.model.StreamItem
import com.example.data.model.SubtitleTrack
import com.example.data.model.groupByServer
import com.example.data.remote.TmdbClient
import com.example.data.repository.StreamRepository
import com.example.data.repository.WatchTrackerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.io.File
import java.util.Locale

enum class PlayerResizeMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom")
}

data class TrackOption(
    val id: String,
    val label: String,
    val language: String?,
    val groupIndex: Int,
    val trackIndex: Int,
    val isSelected: Boolean,
    val trackGroup: TrackGroup? = null,
    val detailLabel: String? = null
)

data class VideoTrackOption(
    val id: String,
    val width: Int,
    val height: Int,
    val bitrate: Int,
    val label: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val isSelected: Boolean,
    val trackGroup: TrackGroup? = null
)

data class AudioChipItem(
    val id: String,
    val label: String,
    val isEmbedded: Boolean,
    val isSelected: Boolean,
    val trackOption: TrackOption? = null,
    val targetStreamIndex: Int? = null
)

data class AudioChoice(
    val id: String,
    val label: String,
    val subLabel: String? = null,
    val isSelected: Boolean = false,
    val trackOption: TrackOption? = null,
    val targetStreamUrl: String? = null
)

data class SubtitleChoice(
    val id: String,
    val label: String,
    val subLabel: String? = null,
    val isSelected: Boolean = false,
    val trackOption: TrackOption? = null,
    val externalSubtitle: SubtitleTrack? = null
)

data class PlaybackSession(
    val tmdbId: Int = 0,
    val imdbId: String? = null,
    val mediaType: String = "movie",
    val isAnime: Boolean = false,
    val title: String = "",
    val releaseYear: String? = null,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val episodeTitle: String? = null,
    val seasons: List<SeasonSummary> = emptyList(),
    val seasonEpisodes: List<Episode> = emptyList(),
    val browsingSeasonNumber: Int = 1,
    val browsingSeasonEpisodes: List<Episode> = emptyList(),
    val isLoadingEpisodes: Boolean = false,
    val episodeWatchMap: Map<String, EpisodeWatchEntity> = emptyMap(),
    val streams: List<StreamItem> = emptyList(),
    val providerStatus: Map<String, ProviderStatusInfo> = emptyMap(),
    val activeProviderFilter: String? = null,
    val qualityFilter: String = "All",
    val activeStreamIndex: Int = 0,
    val failedStreamIndices: Set<Int> = emptySet(),
    val userPinnedStream: Boolean = false,
    val pinnedAudioLabel: String? = null,
    val localFilePath: String? = null,
    val isResolvingStreams: Boolean = false,
    val isStillSearchingProviders: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val resizeMode: PlayerResizeMode = PlayerResizeMode.FIT,
    val qualityCapHeight: Int = Int.MAX_VALUE,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    val externalSubtitles: List<SubtitleTrack> = emptyList(),
    val selectedExternalSubUrl: String? = null,
    val statusNotice: String? = null,
    val errorMessage: String? = null,
    val hasActiveMedia: Boolean = false,
    val episodeEnded: Boolean = false,
    val resumeTargetMs: Long = 0L,
    val activeQualitySelection: String = "Auto",
    val actualVideoWidth: Int = 0,
    val actualVideoHeight: Int = 0,
    val videoTracks: List<VideoTrackOption> = emptyList()
) {
    val activeStream: StreamItem?
        get() = streams.getOrNull(activeStreamIndex)

    val actualQualityLabel: String
        get() = when {
            actualVideoHeight >= 2000 -> "2160p"
            actualVideoHeight >= 1000 -> "1080p"
            actualVideoHeight >= 700 -> "720p"
            actualVideoHeight >= 460 -> "480p"
            actualVideoHeight >= 340 -> "360p"
            actualVideoHeight > 0 -> "${actualVideoHeight}p"
            else -> ""
        }

    val availableAudioTracks: List<TrackOption>
        get() = audioTracks

    val availableServerLanguages: List<String>
        get() {
            val active = activeStream ?: return emptyList()
            return streams
                .filter { it.provider == active.provider }
                .flatMap { it.languages }
                .filter { it.isNotBlank() }
                .distinctBy { it.trim().lowercase(Locale.US) }
        }

    val audioChipItems: List<AudioChipItem>
        get() {
            val items = mutableListOf<AudioChipItem>()
            val seenKeys = mutableSetOf<String>()
            // 1. All real embedded ExoPlayer audio tracks
            audioTracks.forEach { track ->
                val baseKey = (track.language ?: track.label).trim().lowercase(Locale.US)
                val uniqueKey = "${baseKey}_${track.id}"
                if (seenKeys.add(uniqueKey)) {
                    items += AudioChipItem(
                        id = "emb_${track.id}",
                        label = track.label,
                        isEmbedded = true,
                        isSelected = track.isSelected,
                        trackOption = track
                    )
                }
            }
            // 2. Separate single-audio variants from the SAME server
            val active = activeStream
            if (active != null) {
                streams.forEachIndexed { idx, s ->
                    if (s.provider != active.provider || idx in failedStreamIndices) return@forEachIndexed
                    s.languages.filter { it.isNotBlank() }.forEach { lang ->
                        val lower = lang.trim().lowercase(Locale.US)
                        val alreadyEmbedded = audioTracks.any { t ->
                            val tLabel = t.label.lowercase(Locale.US)
                            val tLang = t.language.orEmpty().lowercase(Locale.US)
                            tLabel.startsWith(lower) || tLabel.contains(lower) || (tLang.isNotBlank() && lower.startsWith(tLang))
                        }
                        if (!alreadyEmbedded && seenKeys.add("srv_$lower")) {
                            items += AudioChipItem(
                                id = "srv_${idx}_$lower",
                                label = lang,
                                isEmbedded = false,
                                isSelected = idx == activeStreamIndex && audioTracks.isEmpty(),
                                targetStreamIndex = idx
                            )
                        }
                    }
                }
            }
            return items
        }

    val activeServerQualities: List<String>
        get() {
            val active = activeStream ?: return emptyList()
            if (videoTracks.isNotEmpty()) {
                val realLabels = videoTracks
                    .sortedByDescending { it.height }
                    .map { it.label }
                    .distinct()
                if (realLabels.size > 1) return listOf("Auto") + realLabels
                if (realLabels.isNotEmpty()) return realLabels
            }
            val group = streams.groupByServer().firstOrNull { it.providerId == active.provider }
            return group?.qualities ?: listOf(active.qualityBucket.takeIf { it != "Other" } ?: "Auto")
        }

    val activeServerLanguages: List<String>
        get() = audioChipItems.map { it.label }

    val hasNoStreamsAvailable: Boolean
        get() = hasActiveMedia && !isResolvingStreams && localFilePath == null &&
            (streams.isEmpty() || failedStreamIndices.size >= streams.size)

    val subtitleLabel: String
        get() = when {
            isResolvingStreams -> "Connecting to fastest server..."
            mediaType == "tv" && seasonNumber != null && episodeNumber != null -> {
                val epLabel = "S$seasonNumber E$episodeNumber" + (episodeTitle?.let { " · $it" } ?: "")
                if (actualQualityLabel.isNotBlank()) "$epLabel · $actualQualityLabel" else epLabel
            }
            localFilePath != null -> if (actualQualityLabel.isNotBlank()) "Offline · $actualQualityLabel" else "Offline MP4"
            activeStream != null -> {
                val qLabel = actualQualityLabel.ifBlank { activeStream!!.quality }
                "${activeStream!!.resolvedProviderDisplay} · $qLabel"
            }
            else -> "No stream active"
        }

    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val audioChoices: List<AudioChoice>
        get() {
            val result = mutableListOf<AudioChoice>()
            val seenLabels = mutableSetOf<String>()
            val activeLangs = activeStream?.languages?.joinToString(" · ")?.takeIf { it.isNotBlank() }

            if (audioTracks.isNotEmpty()) {
                audioTracks.forEachIndexed { idx, track ->
                    val rawLabel = track.label
                    val isGeneric = rawLabel.startsWith("Audio ", ignoreCase = true) ||
                        rawLabel.equals("und", ignoreCase = true)
                    val displayLabel = if (isGeneric && audioTracks.size == 1 && activeLangs != null) {
                        activeLangs
                    } else {
                        rawLabel
                    }
                    seenLabels += displayLabel.lowercase(Locale.US)
                    result += AudioChoice(
                        id = track.id,
                        label = displayLabel,
                        subLabel = listOfNotNull(
                            activeStream?.resolvedProviderDisplay,
                            activeStream?.audioInfo,
                            track.language?.uppercase()?.takeIf { it != "UND" }
                        ).joinToString(" · ").ifBlank { "Current Stream #${idx + 1}" },
                        isSelected = track.isSelected,
                        trackOption = track
                    )
                }
            } else if (activeStream != null) {
                val label = activeLangs ?: activeStream?.audioInfo ?: "Default Audio"
                seenLabels += label.lowercase(Locale.US)
                result += AudioChoice(
                    id = "active_stream_audio",
                    label = label,
                    subLabel = "${activeStream!!.resolvedProviderDisplay} · ${activeStream!!.quality}",
                    isSelected = true,
                    targetStreamUrl = activeStream!!.url
                )
            }

            // Include other resolved stream sources offering additional audio languages (preserving original labels like HINDI)
            streams.forEachIndexed { idx, s ->
                if (idx == activeStreamIndex || idx in failedStreamIndices) return@forEachIndexed
                val langLabel = s.languages.joinToString(" · ").takeIf { it.isNotBlank() }
                    ?: s.audioInfo?.takeIf { it.isNotBlank() }
                    ?: return@forEachIndexed
                val key = langLabel.lowercase(Locale.US)
                if (seenLabels.add(key)) {
                    result += AudioChoice(
                        id = "stream_audio_${s.url.hashCode()}_${key}",
                        label = langLabel,
                        subLabel = "${s.resolvedProviderDisplay} · ${s.quality}",
                        isSelected = false,
                        targetStreamUrl = s.url
                    )
                }
            }
            return result
        }

    val subtitleChoices: List<SubtitleChoice>
        get() {
            val result = mutableListOf<SubtitleChoice>()
            val seenKeys = mutableSetOf<String>()

            subtitleTracks.forEach { track ->
                val key = "${track.language.orEmpty().lowercase(Locale.US)}_${track.label.lowercase(Locale.US)}"
                seenKeys += key
                val matchesForced = selectedExternalSubUrl != null &&
                    (track.id == selectedExternalSubUrl ||
                        externalSubtitles.any { it.url == selectedExternalSubUrl && it.label.equals(track.label, ignoreCase = true) })
                result += SubtitleChoice(
                    id = track.id,
                    label = track.label,
                    subLabel = track.language?.uppercase()?.takeIf { it.isNotBlank() } ?: "Embedded / Attached",
                    isSelected = track.isSelected || matchesForced,
                    trackOption = track
                )
            }

            val combinedExternal = (activeStream?.subtitles.orEmpty() + externalSubtitles)
                .distinctBy { it.url }

            combinedExternal.forEachIndexed { idx, sub ->
                val key = "${sub.lang.lowercase(Locale.US)}_${sub.label.lowercase(Locale.US)}"
                val alreadyAttached = result.any {
                    it.label.equals(sub.label, ignoreCase = true) &&
                        (it.trackOption?.language.equals(sub.lang, ignoreCase = true) ||
                            it.label.startsWith(sub.label.substringBefore(" "), ignoreCase = true))
                }
                if (sub.url == selectedExternalSubUrl || (!alreadyAttached && seenKeys.add("ext_${idx}_$key"))) {
                    if (result.none { it.externalSubtitle?.url == sub.url }) {
                        result += SubtitleChoice(
                            id = "ext_${idx}_${sub.url.hashCode()}",
                            label = sub.label,
                            subLabel = "${sub.lang.uppercase()} · OpenSubtitles / Provider",
                            isSelected = selectedExternalSubUrl == sub.url,
                            externalSubtitle = sub
                        )
                    }
                }
            }
            return result
        }
}

class PlayerController(
    private val context: Context,
    private val httpClient: OkHttpClient,
    private val tmdbClient: TmdbClient,
    private val streamRepository: StreamRepository,
    private val watchTracker: WatchTrackerRepository,
    private val settingsStore: SettingsStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var exoPlayer: ExoPlayer? = null
    private var tickerJob: Job? = null
    private var resolutionJob: Job? = null
    private var metadataJob: Job? = null
    private var watchObserverJob: Job? = null
    private var bufferingWatchdogJob: Job? = null
    private var lastSavedAtMs = 0L

    private val _playerFlow = MutableStateFlow<ExoPlayer?>(null)
    val playerFlow: StateFlow<ExoPlayer?> = _playerFlow.asStateFlow()

    private val _session = MutableStateFlow(PlaybackSession())
    val session: StateFlow<PlaybackSession> = _session.asStateFlow()

    @Volatile
    private var avoidDolbyVisionThisSession = false

    @Volatile
    private var avoid4kHevcThisSession = false

    private data class DeviceVideoCapabilities(
        val supportsDolbyVision: Boolean,
        val supportsHardware4kHevc: Boolean
    )

    private val deviceCaps: DeviceVideoCapabilities by lazy { detectDeviceVideoCapabilities() }

    private fun detectDeviceVideoCapabilities(): DeviceVideoCapabilities {
        var supportsDv = false
        var supportsHw4kHevc = false
        runCatching {
            val infos = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            for (info in infos) {
                if (info.isEncoder) continue
                val lowerName = info.name.lowercase(Locale.US)
                val isSoftwareOnly = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    info.isSoftwareOnly
                } else {
                    lowerName.startsWith("omx.google.") || lowerName.startsWith("c2.android.")
                }
                if (isSoftwareOnly) continue
                for (type in info.supportedTypes) {
                    when {
                        type.equals(MimeTypes.VIDEO_DOLBY_VISION, ignoreCase = true) -> {
                            supportsDv = true
                        }
                        type.equals(MimeTypes.VIDEO_H265, ignoreCase = true) -> {
                            val vCaps = runCatching {
                                info.getCapabilitiesForType(type).videoCapabilities
                            }.getOrNull()
                            if (vCaps != null &&
                                (vCaps.areSizeAndRateSupported(3840, 2160, 24.0) ||
                                    vCaps.isSizeSupported(3840, 1744))
                            ) {
                                supportsHw4kHevc = true
                            }
                        }
                    }
                }
            }
        }
        return DeviceVideoCapabilities(
            supportsDolbyVision = supportsDv,
            supportsHardware4kHevc = supportsHw4kHevc
        )
    }

    private fun isDolbyVisionStream(stream: StreamItem): Boolean {
        val text = listOfNotNull(
            stream.codec,
            stream.quality,
            stream.title,
            stream.rawName,
            stream.description,
            stream.url
        ).joinToString(" ").lowercase(Locale.US)
        return DOLBY_VISION_REGEX.containsMatchIn(text)
    }

    private fun is4kHevcOrMkvStream(stream: StreamItem): Boolean {
        if (stream.qualityBucket != "4K") return false
        val text = listOfNotNull(
            stream.codec,
            stream.quality,
            stream.title,
            stream.rawName,
            stream.description,
            stream.url
        ).joinToString(" ").lowercase(Locale.US)
        return stream.resolvedType == "mkv" ||
            "hevc" in text ||
            "h265" in text ||
            "h.265" in text ||
            "x265" in text ||
            "10bit" in text ||
            "10-bit" in text ||
            "hdr" in text
    }

    private fun pickBestPlayableStreamIndex(
        streams: List<StreamItem>,
        excludedIndices: Set<Int>,
        avoidDv: Boolean,
        avoid4kHevc: Boolean,
        candidateIndices: Iterable<Int> = streams.indices
    ): Int? {
        val eligible = candidateIndices.filter { it in streams.indices && it !in excludedIndices }
        if (eligible.isEmpty()) return null
        // 1. Prefer streams that avoid both unsupported DV and unsupported 4K HEVC/MKV
        eligible.firstOrNull { idx ->
            val s = streams[idx]
            (!avoidDv || !isDolbyVisionStream(s)) && (!avoid4kHevc || !is4kHevcOrMkvStream(s))
        }?.let { return it }
        // 2. Next prefer streams that at least avoid Dolby Vision (e.g. non-DV 4K HDR/SDR)
        if (avoidDv) {
            eligible.firstOrNull { idx -> !isDolbyVisionStream(streams[idx]) }?.let { return it }
        }
        // 3. Last resort only when no alternative exists
        return if (avoidDv || avoid4kHevc) null else eligible.firstOrNull()
    }

    private fun syncWakeMode(player: ExoPlayer?, keepAwake: Boolean) {
        if (player == null) return
        val mode = if (keepAwake) {
            if (_session.value.localFilePath != null) C.WAKE_MODE_LOCAL else C.WAKE_MODE_NETWORK
        } else {
            C.WAKE_MODE_NONE
        }
        runCatching { player.setWakeMode(mode) }
    }

    private fun resetPlayerSafely() {
        val old = exoPlayer ?: return
        exoPlayer = null
        _playerFlow.value = null
        syncWakeMode(old, keepAwake = false)
        runCatching { old.stop() }
        runCatching { old.clearMediaItems() }
        runCatching { old.release() }
    }

    @OptIn(UnstableApi::class)
    fun getOrCreatePlayer(): ExoPlayer {
        val existing = exoPlayer
        if (existing != null) return existing

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 30_000,
                /* maxBufferMs = */ 90_000,
                /* bufferForPlaybackMs = */ 1_500,
                /* bufferForPlaybackAfterRebufferMs = */ 3_000
            )
            .build()

        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)

        val player = ExoPlayer.Builder(context, renderersFactory)
            .setLoadControl(loadControl)
            .build()
        syncWakeMode(player, keepAwake = false)
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    bufferingWatchdogJob?.cancel()
                }
                val activePlayback = isPlaying ||
                    (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING)
                syncWakeMode(player, keepAwake = activePlayback)
                _session.update {
                    it.copy(
                        isPlaying = isPlaying,
                        statusNotice = if (isPlaying) null else it.statusNotice
                    )
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val buffering = playbackState == Player.STATE_BUFFERING
                val ended = playbackState == Player.STATE_ENDED
                if (buffering && _session.value.hasActiveMedia && _session.value.localFilePath == null) {
                    startBufferingWatchdog()
                } else {
                    bufferingWatchdogJob?.cancel()
                }
                val activePlayback = !ended && playbackState != Player.STATE_IDLE &&
                    (player.isPlaying || (buffering && player.playWhenReady))
                syncWakeMode(player, keepAwake = activePlayback)

                _session.update {
                    it.copy(
                        isBuffering = buffering,
                        episodeEnded = ended,
                        durationMs = player.duration.coerceAtLeast(0L)
                    )
                }
                if (ended) {
                    persistCurrentProgress(force = true)
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                if (shouldSkipUnsupportedVideoTracks(tracks)) {
                    return
                }
                extractTracks(tracks)
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    _session.update {
                        it.copy(
                            actualVideoWidth = videoSize.width,
                            actualVideoHeight = videoSize.height
                        )
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                bufferingWatchdogJob?.cancel()
                syncWakeMode(player, keepAwake = false)
                val isCodecError = error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
                    error.cause?.javaClass?.simpleName?.contains("MediaCodec", ignoreCase = true) == true
                val activeStream = _session.value.activeStream
                val wasDolbyVision = activeStream?.let(::isDolbyVisionStream) == true ||
                    error.message?.contains("dolby-vision", ignoreCase = true) == true ||
                    error.message?.contains("dvhe", ignoreCase = true) == true
                val was4k = activeStream?.qualityBucket == "4K" ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES
                if (isCodecError) {
                    if (wasDolbyVision || !deviceCaps.supportsDolbyVision) {
                        avoidDolbyVisionThisSession = true
                    }
                    if (was4k && !deviceCaps.supportsHardware4kHevc) {
                        avoid4kHevcThisSession = true
                    }
                    // Recreate ExoPlayer so a crashed MediaCodec stuck in Released state never triggers flush() IllegalStateException on retry
                    resetPlayerSafely()
                }
                advanceToNextWorkingServer(
                    reason = if (isCodecError && wasDolbyVision) {
                        "Dolby Vision not supported on this device"
                    } else if (isCodecError && was4k) {
                        "4K HEVC exceeds device decoder"
                    } else {
                        "Server error (${error.errorCodeName})"
                    },
                    isCodecFailure = isCodecError,
                    avoidDvOverride = isCodecError && wasDolbyVision,
                    avoid4kOverride = isCodecError && was4k
                )
            }
        })
        exoPlayer = player
        _playerFlow.value = player
        startTicker()
        return player
    }

    @OptIn(UnstableApi::class)
    private fun shouldSkipUnsupportedVideoTracks(tracks: Tracks): Boolean {
        val current = _session.value
        if (current.localFilePath != null || current.streams.isEmpty()) return false
        for (group in tracks.groups) {
            if (group.type != C.TRACK_TYPE_VIDEO) continue
            for (i in 0 until group.length) {
                if (!group.isTrackSelected(i)) continue
                val support = group.getTrackSupport(i)
                if (support == C.FORMAT_HANDLED) continue
                val format = group.getTrackFormat(i)
                val mime = format.sampleMimeType.orEmpty().lowercase(Locale.US)
                val codecs = format.codecs.orEmpty().lowercase(Locale.US)
                val isDvTrack = mime == MimeTypes.VIDEO_DOLBY_VISION ||
                    codecs.startsWith("dvhe") || codecs.startsWith("dvh1")
                val isOversizedHevc = mime == MimeTypes.VIDEO_H265 &&
                    (format.width >= 3000 || format.height >= 1700) &&
                    support == C.FORMAT_EXCEEDS_CAPABILITIES &&
                    !deviceCaps.supportsHardware4kHevc
                if ((isDvTrack && !deviceCaps.supportsDolbyVision) || isOversizedHevc) {
                    if (isDvTrack) avoidDolbyVisionThisSession = true
                    if (isOversizedHevc) avoid4kHevcThisSession = true
                    val reason = if (isDvTrack) {
                        "Dolby Vision not supported on this device"
                    } else {
                        "4K HEVC exceeds device decoder"
                    }
                    runCatching { exoPlayer?.stop() }
                    advanceToNextWorkingServer(
                        reason = reason,
                        isCodecFailure = true,
                        avoidDvOverride = isDvTrack,
                        avoid4kOverride = isOversizedHevc
                    )
                    return true
                }
            }
        }
        return false
    }

    /**
     * Netflix/CloudStream instant play: opens player immediately and streams progressive provider
     * results so the first working server begins playing right away while remaining sources load.
     */
    fun resolveAndPlay(
        tmdbId: Int,
        mediaType: String,
        title: String,
        posterPath: String?,
        backdropPath: String?,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null,
        episodeTitle: String? = null,
        seasonEpisodes: List<Episode> = emptyList(),
        seasons: List<SeasonSummary> = emptyList(),
        startPositionMs: Long = 0L,
        providerFilter: String? = null,
        expectedYear: String? = null,
        imdbId: String? = null,
        isAnime: Boolean = false
    ) {
        resolutionJob?.cancel()
        bufferingWatchdogJob?.cancel()
        avoidDolbyVisionThisSession = !deviceCaps.supportsDolbyVision
        avoid4kHevcThisSession = !deviceCaps.supportsHardware4kHevc
        runCatching { exoPlayer?.stop() }
        runCatching { exoPlayer?.clearMediaItems() }

        val initialSeason = seasonNumber ?: if (mediaType == "tv") 1 else null

        // Immediately clear stale streams & decoded tracks synchronously so Episode 1 never leaks into Episode 2+
        _session.value = PlaybackSession(
            tmdbId = tmdbId,
            imdbId = imdbId,
            mediaType = mediaType,
            isAnime = isAnime,
            title = title,
            releaseYear = expectedYear,
            posterPath = posterPath,
            backdropPath = backdropPath,
            seasonNumber = initialSeason,
            episodeNumber = episodeNumber,
            episodeTitle = episodeTitle,
            seasons = seasons,
            seasonEpisodes = seasonEpisodes,
            browsingSeasonNumber = initialSeason ?: 1,
            browsingSeasonEpisodes = seasonEpisodes,
            activeProviderFilter = providerFilter,
            userPinnedStream = false,
            pinnedAudioLabel = null,
            isResolvingStreams = true,
            isStillSearchingProviders = true,
            statusNotice = "Finding verified servers...",
            hasActiveMedia = true,
            resumeTargetMs = startPositionMs
        )

        resolutionJob = scope.launch {
            val settings = settingsStore.settingsFlow.first()
            _session.update { it.copy(playbackSpeed = settings.defaultPlaybackSpeed) }

            ensureMetadataAndSubtitlesLoaded(
                tmdbId = tmdbId,
                mediaType = mediaType,
                targetSeason = initialSeason,
                targetEpisode = episodeNumber,
                existingSeasons = seasons,
                existingEpisodes = seasonEpisodes,
                existingImdbId = imdbId,
                existingYear = expectedYear
            )
            if (mediaType == "tv") {
                observeShowWatchStatus(tmdbId)
            }

            var hasStartedPlayback = false
            var playingStreamUrl: String? = null
            var lastDiagError: String? = null

            val providersArg = providerFilter?.let { listOf(it) }
            streamRepository.observeStreams(
                tmdbId = tmdbId,
                type = mediaType,
                season = initialSeason,
                episode = episodeNumber,
                providers = providersArg,
                expectedTitle = title,
                expectedYear = expectedYear ?: _session.value.releaseYear,
                isAnime = isAnime || _session.value.isAnime
            ).collect { outcome ->
                lastDiagError = outcome.diagnostics.error
                val newStreams = outcome.response.streams
                if (newStreams.isNotEmpty() && !hasStartedPlayback) {
                    hasStartedPlayback = true
                    val pickedIndex = pickBestPlayableStreamIndex(
                        streams = newStreams,
                        excludedIndices = emptySet(),
                        avoidDv = avoidDolbyVisionThisSession,
                        avoid4kHevc = avoid4kHevcThisSession
                    ) ?: 0
                    val firstStream = newStreams[pickedIndex]
                    playingStreamUrl = firstStream.url
                    _session.update {
                        it.copy(
                            isResolvingStreams = false,
                            isStillSearchingProviders = true,
                            streams = newStreams,
                            providerStatus = outcome.response.providerStatus,
                            activeStreamIndex = pickedIndex,
                            failedStreamIndices = emptySet(),
                            statusNotice = "Connected: ${firstStream.resolvedProviderDisplay} · ${firstStream.quality}",
                            errorMessage = null
                        )
                    }
                    loadStreamIntoPlayer(firstStream, startPositionMs, settings.defaultPlaybackSpeed)
                } else if (newStreams.isNotEmpty()) {
                    val currentSession = _session.value
                    val activeUrl = currentSession.activeStream?.url ?: playingStreamUrl
                    val mergedStreams = if (activeUrl != null && newStreams.none { it.url == activeUrl }) {
                        listOfNotNull(currentSession.activeStream) + newStreams
                    } else {
                        newStreams
                    }
                    val preservedIndex = activeUrl
                        ?.let { targetUrl -> mergedStreams.indexOfFirst { it.url == targetUrl } }
                        ?.takeIf { it >= 0 }
                        ?: currentSession.activeStreamIndex.coerceIn(0, mergedStreams.lastIndex)

                    _session.update {
                        it.copy(
                            streams = mergedStreams,
                            providerStatus = outcome.response.providerStatus,
                            activeStreamIndex = preservedIndex
                        )
                    }
                } else {
                    _session.update {
                        it.copy(providerStatus = outcome.response.providerStatus)
                    }
                }
            }

            _session.update { current ->
                if (!hasStartedPlayback && current.streams.isEmpty()) {
                    current.copy(
                        isResolvingStreams = false,
                        isStillSearchingProviders = false,
                        statusNotice = null,
                        errorMessage = lastDiagError ?: "No verified stream available right now across checked providers."
                    )
                } else {
                    current.copy(
                        isResolvingStreams = false,
                        isStillSearchingProviders = false
                    )
                }
            }
        }
    }

    fun retryResolution(providerFilter: String? = _session.value.activeProviderFilter) {
        val s = _session.value
        if (s.tmdbId <= 0) return
        resolveAndPlay(
            tmdbId = s.tmdbId,
            mediaType = s.mediaType,
            title = s.title,
            posterPath = s.posterPath,
            backdropPath = s.backdropPath,
            seasonNumber = s.seasonNumber,
            episodeNumber = s.episodeNumber,
            episodeTitle = s.episodeTitle,
            seasonEpisodes = s.seasonEpisodes,
            seasons = s.seasons,
            startPositionMs = s.positionMs.takeIf { it > 0L } ?: s.resumeTargetMs,
            providerFilter = providerFilter,
            expectedYear = s.releaseYear,
            imdbId = s.imdbId,
            isAnime = s.isAnime
        )
    }

    @OptIn(UnstableApi::class)
    fun playRemote(
        tmdbId: Int,
        mediaType: String,
        title: String,
        posterPath: String?,
        backdropPath: String?,
        streams: List<StreamItem>,
        initialStreamIndex: Int = 0,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null,
        episodeTitle: String? = null,
        seasonEpisodes: List<Episode> = emptyList(),
        seasons: List<SeasonSummary> = emptyList(),
        providerStatus: Map<String, ProviderStatusInfo> = emptyMap(),
        startPositionMs: Long = 0L,
        expectedYear: String? = null,
        imdbId: String? = null,
        isAnime: Boolean = false
    ) {
        if (streams.isEmpty()) return
        resolutionJob?.cancel()
        bufferingWatchdogJob?.cancel()
        val safeIndex = initialStreamIndex.coerceIn(0, streams.lastIndex)
        val chosen = streams[safeIndex]
        val chosenLang = chosen.languages.joinToString(" · ").takeIf { it.isNotBlank() }
        val initialSeason = seasonNumber ?: if (mediaType == "tv") 1 else null
        scope.launch {
            val settings = settingsStore.settingsFlow.first()
            _session.value = PlaybackSession(
                tmdbId = tmdbId,
                imdbId = imdbId,
                mediaType = mediaType,
                isAnime = isAnime,
                title = title,
                releaseYear = expectedYear,
                posterPath = posterPath,
                backdropPath = backdropPath,
                seasonNumber = initialSeason,
                episodeNumber = episodeNumber,
                episodeTitle = episodeTitle,
                seasons = seasons,
                seasonEpisodes = seasonEpisodes,
                browsingSeasonNumber = initialSeason ?: 1,
                browsingSeasonEpisodes = seasonEpisodes,
                streams = streams,
                providerStatus = providerStatus,
                activeStreamIndex = safeIndex,
                userPinnedStream = true,
                pinnedAudioLabel = chosenLang,
                playbackSpeed = settings.defaultPlaybackSpeed,
                hasActiveMedia = true,
                resumeTargetMs = startPositionMs
            )
            ensureMetadataAndSubtitlesLoaded(
                tmdbId = tmdbId,
                mediaType = mediaType,
                targetSeason = initialSeason,
                targetEpisode = episodeNumber,
                existingSeasons = seasons,
                existingEpisodes = seasonEpisodes,
                existingImdbId = imdbId,
                existingYear = expectedYear
            )
            if (mediaType == "tv") {
                observeShowWatchStatus(tmdbId)
            }
            loadStreamIntoPlayer(chosen, startPositionMs, settings.defaultPlaybackSpeed)
        }
    }

    fun selectPlayerSeason(seasonNumber: Int) {
        val tmdbId = _session.value.tmdbId
        if (tmdbId <= 0) return
        _session.update { it.copy(browsingSeasonNumber = seasonNumber, isLoadingEpisodes = true) }
        metadataJob?.cancel()
        metadataJob = scope.launch {
            val apiKey = settingsStore.settingsFlow.first().effectiveTmdbApiKey
            runCatching { tmdbClient.getSeasonDetails(apiKey, tmdbId, seasonNumber) }
                .onSuccess { seasonDetails ->
                    _session.update {
                        it.copy(
                            browsingSeasonNumber = seasonNumber,
                            browsingSeasonEpisodes = seasonDetails.episodes,
                            isLoadingEpisodes = false,
                            seasonEpisodes = if (seasonNumber == it.seasonNumber) seasonDetails.episodes else it.seasonEpisodes
                        )
                    }
                }
                .onFailure {
                    _session.update { it.copy(isLoadingEpisodes = false) }
                }
        }
    }

    private fun ensureMetadataAndSubtitlesLoaded(
        tmdbId: Int,
        mediaType: String,
        targetSeason: Int?,
        targetEpisode: Int?,
        existingSeasons: List<SeasonSummary>,
        existingEpisodes: List<Episode>,
        existingImdbId: String?,
        existingYear: String?
    ) {
        metadataJob?.cancel()
        metadataJob = scope.launch {
            val apiKey = settingsStore.settingsFlow.first().effectiveTmdbApiKey
            var resolvedImdb = existingImdbId
            if (apiKey.isNotBlank() && (resolvedImdb.isNullOrBlank() || existingYear.isNullOrBlank() || (mediaType == "tv" && existingSeasons.isEmpty()))) {
                runCatching { tmdbClient.getDetails(apiKey, mediaType, tmdbId) }
                    .onSuccess { details ->
                        resolvedImdb = details.externalIds?.imdbId ?: resolvedImdb
                        _session.update {
                            it.copy(
                                imdbId = resolvedImdb,
                                isAnime = it.isAnime || details.isAnimationOrAnime,
                                releaseYear = it.releaseYear ?: details.releaseYear,
                                seasons = if (it.seasons.isEmpty()) details.validSeasons else it.seasons
                            )
                        }
                    }
            }
            if (!resolvedImdb.isNullOrBlank()) {
                val subs = streamRepository.getSubtitles(
                    mediaType = mediaType,
                    imdbId = resolvedImdb,
                    season = targetSeason,
                    episode = targetEpisode
                )
                if (subs.isNotEmpty()) {
                    _session.update { it.copy(externalSubtitles = subs) }
                }
            }
            if (apiKey.isNotBlank() && mediaType == "tv" && existingEpisodes.isEmpty() && targetSeason != null) {
                _session.update { it.copy(isLoadingEpisodes = true) }
                runCatching { tmdbClient.getSeasonDetails(apiKey, tmdbId, targetSeason) }
                    .onSuccess { season ->
                        _session.update {
                            it.copy(
                                isLoadingEpisodes = false,
                                seasonEpisodes = season.episodes,
                                browsingSeasonNumber = targetSeason,
                                browsingSeasonEpisodes = season.episodes
                            )
                        }
                    }
                    .onFailure {
                        _session.update { it.copy(isLoadingEpisodes = false) }
                    }
            }
        }
    }

    private fun observeShowWatchStatus(tmdbId: Int) {
        watchObserverJob?.cancel()
        watchObserverJob = scope.launch {
            val profileId = settingsStore.settingsFlow.first().activeProfileId
            watchTracker.observeShowEpisodes(profileId, tmdbId).collect { list ->
                val map = list.associateBy { "S${it.seasonNumber}_E${it.episodeNumber}" }
                _session.update { it.copy(episodeWatchMap = map) }
            }
        }
    }

    fun playLocalFile(
        tmdbId: Int,
        mediaType: String,
        title: String,
        subtitle: String,
        posterPath: String?,
        localFilePath: String,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null
    ) {
        resolutionJob?.cancel()
        val file = File(localFilePath)
        if (!file.exists()) {
            _session.update { it.copy(errorMessage = "Downloaded file not found on device.") }
            return
        }
        val player = getOrCreatePlayer()
        _session.value = PlaybackSession(
            tmdbId = tmdbId,
            mediaType = mediaType,
            title = title,
            posterPath = posterPath,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            episodeTitle = subtitle,
            localFilePath = localFilePath,
            hasActiveMedia = true
        )
        val mediaItem = MediaItem.fromUri(Uri.fromFile(file))
        syncWakeMode(player, keepAwake = true)
        player.setMediaItem(mediaItem)
        player.prepare()
        player.play()
    }

    @OptIn(UnstableApi::class)
    fun switchStream(
        index: Int,
        preservePosition: Boolean = true,
        userPinned: Boolean = true,
        pinnedLanguage: String? = null,
        forcedExternalSubtitle: SubtitleTrack? = null,
        preservePlayState: Boolean = false
    ) {
        val current = _session.value
        val target = current.streams.getOrNull(index) ?: return
        val resumePos = if (preservePosition) {
            exoPlayer?.currentPosition?.takeIf { it > 0L } ?: current.positionMs.takeIf { it > 0L } ?: current.resumeTargetMs
        } else 0L
        val resolvedPinLang = pinnedLanguage ?: target.languages.joinToString(" · ").takeIf { it.isNotBlank() }

        bufferingWatchdogJob?.cancel()
        _session.update {
            it.copy(
                activeStreamIndex = index,
                failedStreamIndices = it.failedStreamIndices - index,
                userPinnedStream = userPinned,
                pinnedAudioLabel = if (userPinned) resolvedPinLang else null,
                activeQualitySelection = target.qualityBucket.takeIf { b -> b != "Other" } ?: "Auto",
                localFilePath = null,
                errorMessage = null,
                selectedExternalSubUrl = forcedExternalSubtitle?.url ?: it.selectedExternalSubUrl,
                statusNotice = "Switching to ${target.resolvedProviderDisplay} · ${target.quality}...",
                episodeEnded = false
            )
        }
        loadStreamIntoPlayer(
            stream = target,
            seekMs = resumePos,
            speed = current.playbackSpeed,
            forcedExternalSubtitle = forcedExternalSubtitle,
            preservePlayState = preservePlayState
        )
    }

    @OptIn(UnstableApi::class)
    fun switchStreamByUrl(
        url: String,
        preservePosition: Boolean = true,
        userPinned: Boolean = true,
        pinnedLanguage: String? = null,
        forcedExternalSubtitle: SubtitleTrack? = null
    ) {
        val idx = _session.value.streams.indexOfFirst { it.url == url }
        if (idx >= 0) {
            switchStream(
                index = idx,
                preservePosition = preservePosition,
                userPinned = userPinned,
                pinnedLanguage = pinnedLanguage,
                forcedExternalSubtitle = forcedExternalSubtitle
            )
        }
    }

    private fun startBufferingWatchdog() {
        bufferingWatchdogJob?.cancel()
        bufferingWatchdogJob = scope.launch {
            delay(12_000L)
            val current = _session.value
            if (current.isBuffering && !current.isPlaying && current.localFilePath == null) {
                advanceToNextWorkingServer("Server timed out")
            }
        }
    }

    private fun advanceToNextWorkingServer(
        reason: String,
        isCodecFailure: Boolean = false,
        avoidDvOverride: Boolean = false,
        avoid4kOverride: Boolean = false
    ) {
        val current = _session.value
        if (current.localFilePath != null || current.streams.isEmpty()) {
            _session.update { it.copy(errorMessage = reason, isBuffering = false) }
            return
        }

        val avoidDv = avoidDolbyVisionThisSession || avoidDvOverride
        val avoid4k = avoid4kHevcThisSession || avoid4kOverride
        val updatedFailed = buildSet {
            addAll(current.failedStreamIndices)
            add(current.activeStreamIndex)
            if (isCodecFailure) {
                current.streams.forEachIndexed { idx, s ->
                    if ((avoidDv && isDolbyVisionStream(s)) || (avoid4k && is4kHevcOrMkvStream(s))) {
                        add(idx)
                    }
                }
            }
        }
        val activeStream = current.activeStream
        val nextIndex = if (current.userPinnedStream) {
            // Stay bound to the selected source/language; never jump to a different language or unrelated server.
            val targetLangs = current.pinnedAudioLabel
                ?.split("·", ",", "/")
                ?.map { it.trim().lowercase(Locale.US) }
                ?.filter { it.isNotBlank() }
                ?.toSet()
                .orEmpty()
            val matchingCandidates = if (targetLangs.isNotEmpty()) {
                current.streams.indices.filter { idx ->
                    val candidate = current.streams[idx]
                    val candLangs = candidate.languages.map { it.trim().lowercase(Locale.US) }.toSet()
                    candidate.provider == activeStream?.provider && candLangs.any { it in targetLangs }
                }
            } else {
                emptyList()
            }
            pickBestPlayableStreamIndex(
                streams = current.streams,
                excludedIndices = updatedFailed,
                avoidDv = avoidDv,
                avoid4kHevc = avoid4k,
                candidateIndices = matchingCandidates
            )
        } else {
            pickBestPlayableStreamIndex(
                streams = current.streams,
                excludedIndices = updatedFailed,
                avoidDv = avoidDv,
                avoid4kHevc = avoid4k
            )
        }

        if (nextIndex != null) {
            val nextStream = current.streams[nextIndex]
            val resumePos = exoPlayer?.currentPosition?.takeIf { it > 0L }
                ?: current.positionMs.takeIf { it > 0L }
                ?: current.resumeTargetMs
            _session.update {
                it.copy(
                    failedStreamIndices = updatedFailed,
                    activeStreamIndex = nextIndex,
                    statusNotice = "$reason · Auto-switching to ${nextStream.resolvedProviderDisplay} (${nextStream.quality})...",
                    errorMessage = null
                )
            }
            loadStreamIntoPlayer(nextStream, resumePos, current.playbackSpeed)
        } else {
            val friendlyError = when {
                isCodecFailure && (avoidDv || avoid4k) ->
                    "Your device decoder does not support Dolby Vision / 4K HEVC for the available source(s). Please choose a 1080p or 720p stream."
                current.userPinnedStream ->
                    "Selected source failed ($reason). Tap Retry or pick another source."
                else ->
                    "All ${current.streams.size} servers failed or timed out."
            }
            _session.update {
                it.copy(
                    failedStreamIndices = updatedFailed,
                    isBuffering = false,
                    statusNotice = null,
                    errorMessage = friendlyError
                )
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun loadStreamIntoPlayer(
        stream: StreamItem,
        seekMs: Long,
        speed: Float,
        forcedExternalSubtitle: SubtitleTrack? = null,
        preservePlayState: Boolean = false
    ) {
        val player = getOrCreatePlayer()
        val shouldPlay = if (preservePlayState) player.playWhenReady else true
        val headers = buildMap {
            put(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            )
            putAll(stream.resolvedHeaders)
        }

        val okHttpFactory = OkHttpDataSource.Factory(httpClient)
            .setDefaultRequestProperties(headers)
        val dataSourceFactory = DefaultDataSource.Factory(context, okHttpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(context)
            .setDataSourceFactory(dataSourceFactory)

        val currentExternalSubs = _session.value.externalSubtitles
        val combinedSubs = buildList {
            forcedExternalSubtitle?.let { add(it) }
            addAll(stream.subtitles.orEmpty())
            // Pre-attach top distinct-language OpenSubtitles tracks (up to 4) for quick toggling
            val seenLangs = mutableSetOf<String>()
            currentExternalSubs.forEach { ext ->
                if (seenLangs.size < 4 && seenLangs.add(ext.lang.lowercase(Locale.US))) {
                    add(ext)
                }
            }
        }.distinctBy { it.url }

        val forcedUrl = forcedExternalSubtitle?.url ?: _session.value.selectedExternalSubUrl
        val subtitleConfigs = combinedSubs.map { sub ->
            val mime = if (sub.url.contains(".vtt", ignoreCase = true)) {
                MimeTypes.TEXT_VTT
            } else {
                MimeTypes.APPLICATION_SUBRIP
            }
            val isForced = forcedUrl != null && sub.url == forcedUrl
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                .setId(sub.url)
                .setMimeType(mime)
                .setLanguage(sub.lang)
                .setLabel(sub.label)
                .setSelectionFlags(if (isForced) C.SELECTION_FLAG_DEFAULT else 0)
                .build()
        }

        val mimeType = when (stream.resolvedType) {
            "hls" -> MimeTypes.APPLICATION_M3U8
            "dash" -> MimeTypes.APPLICATION_MPD
            else -> null
        }

        val mediaItemBuilder = MediaItem.Builder()
            .setUri(Uri.parse(stream.url))
            .setSubtitleConfigurations(subtitleConfigs)
        if (mimeType != null) {
            mediaItemBuilder.setMimeType(mimeType)
        }

        val trackBuilder = player.trackSelectionParameters.buildUpon()
        if (forcedUrl != null) {
            trackBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            trackBuilder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
        } else {
            trackBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        }
        player.trackSelectionParameters = trackBuilder.build()

        val mediaSource = mediaSourceFactory.createMediaSource(mediaItemBuilder.build())
        player.setMediaSource(mediaSource)
        if (seekMs > 0L) {
            player.seekTo(seekMs)
        }
        player.playbackParameters = PlaybackParameters(speed)
        player.playWhenReady = shouldPlay
        player.prepare()
        syncWakeMode(player, keepAwake = shouldPlay)
        if (shouldPlay) {
            player.play()
        }
    }

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (player.isPlaying) player.pause() else player.play()
    }

    fun seekBy(deltaMs: Long) {
        val player = exoPlayer ?: return
        val target = (player.currentPosition + deltaMs).coerceIn(0L, player.duration.coerceAtLeast(0L))
        player.seekTo(target)
        _session.update { it.copy(positionMs = target) }
    }

    fun seekTo(positionMs: Long) {
        val player = exoPlayer ?: return
        val clamped = positionMs.coerceIn(0L, player.duration.coerceAtLeast(0L))
        player.seekTo(clamped)
        _session.update { it.copy(positionMs = clamped) }
    }

    fun setPlaybackSpeed(speed: Float) {
        exoPlayer?.playbackParameters = PlaybackParameters(speed)
        _session.update { it.copy(playbackSpeed = speed) }
    }

    fun setResizeMode(mode: PlayerResizeMode) {
        _session.update { it.copy(resizeMode = mode) }
    }

    fun setQualityFilter(bucket: String) {
        val capHeight = qualityBucketToHeight(bucket)
        exoPlayer?.let { player ->
            val params = player.trackSelectionParameters.buildUpon()
                .setMaxVideoSize(Int.MAX_VALUE, capHeight)
                .build()
            player.trackSelectionParameters = params
        }
        _session.update {
            it.copy(
                qualityFilter = bucket,
                qualityCapHeight = capHeight,
                activeQualitySelection = if (bucket == "All") "Auto" else bucket
            )
        }
    }

    /**
     * Switches video quality instantly with zero re-scraping and zero server hopping:
     * - Adaptive streams (HLS/DASH): locks ExoPlayer onto the exact matching C.TRACK_TYPE_VIDEO track via TrackSelectionOverride.
     * - Single-track streams (MP4/MKV): swaps to a cached stream from the SAME server preserving exact position and play/pause state.
     */
    fun switchQualityInstant(qualityBucket: String) {
        val current = _session.value
        val active = current.activeStream ?: return
        val player = exoPlayer
        val capHeight = qualityBucketToHeight(qualityBucket)

        if (qualityBucket.equals("Auto", ignoreCase = true) || qualityBucket.equals("All", ignoreCase = true)) {
            player?.let { p ->
                val params = p.trackSelectionParameters.buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                    .build()
                p.trackSelectionParameters = params
            }
            _session.update {
                it.copy(
                    activeQualitySelection = "Auto",
                    qualityCapHeight = Int.MAX_VALUE,
                    statusNotice = "Quality: Auto"
                )
            }
            return
        }

        // First: try forcing an exact real C.TRACK_TYPE_VIDEO track via TrackSelectionOverride
        val matchedVideoTrack = findMatchingVideoTrack(current.videoTracks, qualityBucket)
        if (matchedVideoTrack?.trackGroup != null && player != null) {
            val params = player.trackSelectionParameters.buildUpon()
                .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                .setOverrideForType(
                    TrackSelectionOverride(matchedVideoTrack.trackGroup, matchedVideoTrack.trackIndex)
                )
                .build()
            player.trackSelectionParameters = params
            _session.update {
                it.copy(
                    activeQualitySelection = matchedVideoTrack.label,
                    qualityCapHeight = matchedVideoTrack.height,
                    statusNotice = "Locked quality: ${matchedVideoTrack.label}"
                )
            }
            return
        }

        // Fallback for adaptive streams before video track metadata arrives
        if (active.resolvedType == "hls" || active.resolvedType == "dash") {
            player?.let { p ->
                val params = p.trackSelectionParameters.buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    .setMaxVideoSize(Int.MAX_VALUE, capHeight)
                    .build()
                p.trackSelectionParameters = params
            }
            _session.update {
                it.copy(
                    activeQualitySelection = qualityBucket,
                    qualityCapHeight = capHeight,
                    statusNotice = "Quality cap: $qualityBucket"
                )
            }
            return
        }

        // Single-track MP4/MKV: pick cached stream from the exact SAME provider without re-fetching
        val pinnedLang = current.pinnedAudioLabel?.trim()
        val sameServerMatches = current.streams.mapIndexed { idx, s -> idx to s }
            .filter { (idx, s) ->
                s.provider == active.provider &&
                    idx !in current.failedStreamIndices &&
                    (s.qualityBucket.equals(qualityBucket, ignoreCase = true) ||
                        s.quality.contains(qualityBucket, ignoreCase = true))
            }
        val bestMatch = sameServerMatches.firstOrNull { (_, s) ->
            !pinnedLang.isNullOrBlank() && s.languages.any { it.equals(pinnedLang, ignoreCase = true) }
        } ?: sameServerMatches.firstOrNull()

        if (bestMatch != null && bestMatch.first != current.activeStreamIndex) {
            switchStream(
                index = bestMatch.first,
                preservePosition = true,
                userPinned = true,
                pinnedLanguage = current.pinnedAudioLabel,
                preservePlayState = true
            )
            _session.update { it.copy(activeQualitySelection = qualityBucket) }
        } else {
            _session.update {
                it.copy(
                    activeQualitySelection = qualityBucket,
                    qualityCapHeight = capHeight,
                    statusNotice = if (bestMatch != null) "Already playing $qualityBucket" else "No $qualityBucket cached on ${active.resolvedProviderDisplay}"
                )
            }
        }
    }

    private fun findMatchingVideoTrack(tracks: List<VideoTrackOption>, requested: String): VideoTrackOption? {
        if (tracks.isEmpty()) return null
        val exactLabel = tracks.firstOrNull { it.label.equals(requested, ignoreCase = true) }
        if (exactLabel != null) return exactLabel
        val targetHeight = qualityBucketToHeight(requested)
        if (targetHeight == Int.MAX_VALUE) return null
        return tracks.firstOrNull { kotlin.math.abs(it.height - targetHeight) <= 100 }
            ?: tracks.minByOrNull { kotlin.math.abs(it.height - targetHeight) }
    }

    fun selectAudioChip(chip: AudioChipItem) {
        val player = exoPlayer ?: return
        val embedded = chip.trackOption
        if (embedded?.trackGroup != null) {
            val builder = player.trackSelectionParameters.buildUpon()
                .setOverrideForType(TrackSelectionOverride(embedded.trackGroup, embedded.trackIndex))
            embedded.language?.takeIf { it.isNotBlank() }?.let {
                builder.setPreferredAudioLanguage(it)
            }
            player.trackSelectionParameters = builder.build()
            _session.update {
                it.copy(
                    userPinnedStream = true,
                    pinnedAudioLabel = embedded.label,
                    statusNotice = "Audio: ${embedded.label}"
                )
            }
            return
        }
        val targetIdx = chip.targetStreamIndex
        if (targetIdx != null && targetIdx != _session.value.activeStreamIndex) {
            switchStream(
                index = targetIdx,
                preservePosition = true,
                userPinned = true,
                pinnedLanguage = chip.label,
                preservePlayState = true
            )
        }
    }

    /**
     * Switches audio language instantly with zero re-scraping and zero server hopping:
     * - Multi-audio HLS/DASH/MKV: switches embedded ExoPlayer audio TrackSelectionOverride in-place.
     * - Separate single-audio files: swaps to a cached stream from the SAME server preserving exact position and play/pause state.
     */
    fun switchLanguageInstant(languageLabel: String) {
        val current = _session.value
        val active = current.activeStream ?: return
        val player = exoPlayer ?: return
        val targetLower = languageLabel.trim().lowercase(Locale.US)

        val embeddedTrack = current.audioTracks.firstOrNull { track ->
            val labelLower = track.label.lowercase(Locale.US)
            val langLower = track.language.orEmpty().lowercase(Locale.US)
            val mappedLower = mapAudioLanguageName(track.language).lowercase(Locale.US)
            labelLower == targetLower ||
                mappedLower == targetLower ||
                labelLower.contains(targetLower) ||
                targetLower.contains(mappedLower) ||
                (langLower.isNotBlank() && (langLower == targetLower || targetLower.startsWith(langLower)))
        }

        if (embeddedTrack?.trackGroup != null) {
            val builder = player.trackSelectionParameters.buildUpon()
                .setOverrideForType(TrackSelectionOverride(embeddedTrack.trackGroup, embeddedTrack.trackIndex))
            embeddedTrack.language?.takeIf { it.isNotBlank() }?.let {
                builder.setPreferredAudioLanguage(it)
            }
            player.trackSelectionParameters = builder.build()
            _session.update {
                it.copy(
                    userPinnedStream = true,
                    pinnedAudioLabel = embeddedTrack.label,
                    statusNotice = "Audio: ${embeddedTrack.label}"
                )
            }
            return
        }

        // Single-audio MP4/MKV: swap within the SAME server only
        val sameServerLangMatches = current.streams.mapIndexed { idx, s -> idx to s }
            .filter { (idx, s) ->
                s.provider == active.provider &&
                    idx !in current.failedStreamIndices &&
                    (s.languages.any { it.equals(languageLabel, ignoreCase = true) || it.lowercase(Locale.US).contains(targetLower) } ||
                        s.audioInfo?.contains(languageLabel, ignoreCase = true) == true)
            }
        val preferredQuality = current.activeQualitySelection
        val bestMatch = sameServerLangMatches.firstOrNull { (_, s) ->
            preferredQuality != "Auto" && preferredQuality != "All" && s.qualityBucket.equals(preferredQuality, ignoreCase = true)
        } ?: sameServerLangMatches.firstOrNull()

        if (bestMatch != null && bestMatch.first != current.activeStreamIndex) {
            switchStream(
                index = bestMatch.first,
                preservePosition = true,
                userPinned = true,
                pinnedLanguage = languageLabel,
                preservePlayState = true
            )
        } else {
            _session.update {
                it.copy(
                    pinnedAudioLabel = languageLabel,
                    statusNotice = "No separate $languageLabel track on ${active.resolvedProviderDisplay}"
                )
            }
        }
    }

    private fun qualityBucketToHeight(bucket: String): Int = when (bucket) {
        "4K" -> 2160
        "1080p" -> 1080
        "720p" -> 720
        "480p" -> 480
        "360p" -> 360
        else -> Int.MAX_VALUE
    }

    fun setQualityCap(maxHeight: Int) {
        val player = exoPlayer ?: return
        val params = player.trackSelectionParameters.buildUpon()
            .setMaxVideoSize(Int.MAX_VALUE, maxHeight)
            .build()
        player.trackSelectionParameters = params
        _session.update { it.copy(qualityCapHeight = maxHeight) }
    }

    fun applyAudioAndSubtitleSelections(
        audioChoice: AudioChoice?,
        subtitleChoice: SubtitleChoice?,
        disableSubtitles: Boolean
    ) {
        val current = _session.value
        val player = exoPlayer ?: return

        // If user selected a specific audio language stream URL (e.g., HINDI), switch cleanly and pin it
        val targetStreamUrl = audioChoice?.targetStreamUrl
        if (!targetStreamUrl.isNullOrBlank() && targetStreamUrl != current.activeStream?.url) {
            val extSub = if (!disableSubtitles) subtitleChoice?.externalSubtitle else null
            _session.update {
                it.copy(
                    selectedExternalSubUrl = if (disableSubtitles) null else (extSub?.url ?: it.selectedExternalSubUrl)
                )
            }
            switchStreamByUrl(
                url = targetStreamUrl,
                preservePosition = true,
                userPinned = true,
                pinnedLanguage = audioChoice.label,
                forcedExternalSubtitle = extSub
            )
            return
        }

        // If user selected an OpenSubtitles / external track, reload the exact active stream with that subtitle
        if (!disableSubtitles && subtitleChoice?.trackOption == null && subtitleChoice?.externalSubtitle != null) {
            val active = current.activeStream
            if (active != null) {
                val resumePos = player.currentPosition.takeIf { it > 0L } ?: current.positionMs
                _session.update {
                    it.copy(
                        selectedExternalSubUrl = subtitleChoice.externalSubtitle.url,
                        pinnedAudioLabel = audioChoice?.label ?: it.pinnedAudioLabel,
                        statusNotice = "Loading ${subtitleChoice.label} subtitles..."
                    )
                }
                loadStreamIntoPlayer(
                    stream = active,
                    seekMs = resumePos,
                    speed = current.playbackSpeed,
                    forcedExternalSubtitle = subtitleChoice.externalSubtitle
                )
                if (audioChoice?.trackOption?.trackGroup != null) {
                    val b = player.trackSelectionParameters.buildUpon()
                        .setOverrideForType(
                            TrackSelectionOverride(audioChoice.trackOption.trackGroup, audioChoice.trackOption.trackIndex)
                        )
                    player.trackSelectionParameters = b.build()
                }
                return
            }
        }

        val builder = player.trackSelectionParameters.buildUpon()
        if (audioChoice?.trackOption?.trackGroup != null) {
            builder.setOverrideForType(
                TrackSelectionOverride(audioChoice.trackOption.trackGroup, audioChoice.trackOption.trackIndex)
            )
            _session.update {
                it.copy(
                    userPinnedStream = true,
                    pinnedAudioLabel = audioChoice.label
                )
            }
        }
        if (disableSubtitles || subtitleChoice == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            _session.update { it.copy(selectedExternalSubUrl = null) }
        } else if (subtitleChoice.trackOption?.trackGroup != null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.setOverrideForType(
                TrackSelectionOverride(subtitleChoice.trackOption.trackGroup, subtitleChoice.trackOption.trackIndex)
            )
        }
        player.trackSelectionParameters = builder.build()
    }

    fun toggleCurrentEpisodeWatched() {
        val s = _session.value
        val season = s.seasonNumber ?: return
        val ep = s.episodeNumber ?: return
        scope.launch(Dispatchers.IO) {
            val profileId = settingsStore.settingsFlow.first().activeProfileId
            watchTracker.toggleEpisodeWatched(profileId, s.tmdbId, season, ep)
        }
    }

    fun clearError() {
        _session.update { it.copy(errorMessage = null, statusNotice = null) }
    }

    fun stopAndDismiss() {
        resolutionJob?.cancel()
        metadataJob?.cancel()
        watchObserverJob?.cancel()
        bufferingWatchdogJob?.cancel()
        persistCurrentProgress(force = true)
        syncWakeMode(exoPlayer, keepAwake = false)
        runCatching { exoPlayer?.stop() }
        runCatching { exoPlayer?.clearMediaItems() }
        _session.value = PlaybackSession()
    }

    private fun extractTracks(tracks: Tracks) {
        val video = mutableListOf<VideoTrackOption>()
        val audio = mutableListOf<TrackOption>()
        val subs = mutableListOf<TrackOption>()

        tracks.groups.forEachIndexed { gIdx, group ->
            when (group.type) {
                C.TRACK_TYPE_VIDEO -> {
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        if (format.height <= 0) continue
                        val qualityLabel = when {
                            format.height >= 2000 -> "2160p"
                            format.height >= 1000 -> "1080p"
                            format.height >= 700 -> "720p"
                            format.height >= 460 -> "480p"
                            format.height >= 340 -> "360p"
                            else -> "${format.height}p"
                        }
                        video += VideoTrackOption(
                            id = format.id ?: "v_${gIdx}_${i}_${format.height}",
                            width = format.width.coerceAtLeast(0),
                            height = format.height,
                            bitrate = format.bitrate.coerceAtLeast(0),
                            label = qualityLabel,
                            groupIndex = gIdx,
                            trackIndex = i,
                            isSelected = group.isTrackSelected(i),
                            trackGroup = group.mediaTrackGroup
                        )
                    }
                }
                C.TRACK_TYPE_AUDIO -> {
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        val mappedLang = mapAudioLanguageName(format.language)
                        val baseLabel = when {
                            !format.label.isNullOrBlank() && !format.label.equals("und", ignoreCase = true) -> format.label!!
                            mappedLang.isNotBlank() -> mappedLang
                            else -> "Audio ${audio.size + 1}"
                        }
                        val codecAndCh = formatAudioCodecAndChannels(format)
                        val displayLabel = if (codecAndCh.isNotBlank()) "$baseLabel · $codecAndCh" else baseLabel
                        audio += TrackOption(
                            id = format.id ?: "a_${gIdx}_$i",
                            label = displayLabel,
                            language = format.language,
                            groupIndex = gIdx,
                            trackIndex = i,
                            isSelected = group.isTrackSelected(i),
                            trackGroup = group.mediaTrackGroup,
                            detailLabel = codecAndCh.takeIf { it.isNotBlank() }
                        )
                    }
                }
                C.TRACK_TYPE_TEXT -> {
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        val langName = mapAudioLanguageName(format.language).takeIf { it.isNotBlank() }
                        val label = format.label?.takeIf { it.isNotBlank() } ?: langName ?: "Subtitle ${subs.size + 1}"
                        subs += TrackOption(
                            id = format.id ?: "s_${gIdx}_$i",
                            label = label,
                            language = format.language,
                            groupIndex = gIdx,
                            trackIndex = i,
                            isSelected = group.isTrackSelected(i),
                            trackGroup = group.mediaTrackGroup
                        )
                    }
                }
            }
        }

        val sortedVideo = video
            .sortedWith(compareByDescending<VideoTrackOption> { it.height }.thenByDescending { it.bitrate })
            .distinctBy { it.label }

        val selectedVideo = video.firstOrNull { it.isSelected }
        _session.update { current ->
            current.copy(
                videoTracks = sortedVideo,
                audioTracks = audio,
                subtitleTracks = subs,
                actualVideoWidth = if (current.actualVideoWidth > 0) current.actualVideoWidth else (selectedVideo?.width ?: 0),
                actualVideoHeight = if (current.actualVideoHeight > 0) current.actualVideoHeight else (selectedVideo?.height ?: 0)
            )
        }
    }

    private fun mapAudioLanguageName(rawLang: String?): String {
        val code = rawLang?.trim()?.lowercase(Locale.US)?.substringBefore("-")?.substringBefore("_")
            ?.takeIf { it.isNotBlank() && it != "und" && it != "unknown" }
            ?: return ""
        return when (code) {
            "hin", "hi" -> "Hindi"
            "eng", "en" -> "English"
            "ben", "bn" -> "Bengali"
            "tam", "ta" -> "Tamil"
            "tel", "te" -> "Telugu"
            "mal", "ml" -> "Malayalam"
            "kan", "kn" -> "Kannada"
            "mar", "mr" -> "Marathi"
            "pan", "pa" -> "Punjabi"
            "guj", "gu" -> "Gujarati"
            "urd", "ur" -> "Urdu"
            "jpn", "ja" -> "Japanese"
            "kor", "ko" -> "Korean"
            "chi", "zho", "zh" -> "Chinese"
            "spa", "es" -> "Spanish"
            "fra", "fre", "fr" -> "French"
            "deu", "ger", "de" -> "German"
            "ita", "it" -> "Italian"
            "por", "pob", "pt" -> "Portuguese"
            "rus", "ru" -> "Russian"
            "ara", "ar" -> "Arabic"
            "tur", "tr" -> "Turkish"
            "ind", "id" -> "Indonesian"
            "vie", "vi" -> "Vietnamese"
            "tha", "th" -> "Thai"
            else -> Locale(code).displayLanguage
                ?.takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) }
                ?: code.uppercase(Locale.US)
        }
    }

    private fun formatAudioCodecAndChannels(format: Format): String {
        val mime = format.sampleMimeType.orEmpty().lowercase(Locale.US)
        val codecs = format.codecs.orEmpty().lowercase(Locale.US)
        val codecTag = when {
            "eac3" in mime || "ec-3" in codecs -> "EAC3"
            "ac3" in mime || "ac-3" in codecs -> "AC3"
            "dts" in mime || "dts" in codecs -> "DTS"
            "opus" in mime -> "Opus"
            "flac" in mime -> "FLAC"
            "truehd" in mime -> "TrueHD"
            "mp4a" in codecs || "aac" in mime || "mp4a" in mime -> "AAC"
            "mpeg" in mime || "mp3" in mime -> "MP3"
            else -> ""
        }
        val chTag = when (format.channelCount) {
            8 -> "7.1"
            6 -> "5.1"
            2 -> "2.0"
            1 -> "Mono"
            else -> ""
        }
        return listOf(codecTag, chTag).filter { it.isNotBlank() }.joinToString(" ")
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                val player = exoPlayer
                if (player != null && _session.value.hasActiveMedia) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.coerceAtLeast(0L)
                    _session.update { it.copy(positionMs = pos, durationMs = dur) }
                    val now = System.currentTimeMillis()
                    if (player.isPlaying && now - lastSavedAtMs > 5_000L) {
                        lastSavedAtMs = now
                        persistCurrentProgress(force = false)
                    }
                }
                delay(500L)
            }
        }
    }

    private fun persistCurrentProgress(force: Boolean) {
        val s = _session.value
        if (!s.hasActiveMedia || s.tmdbId <= 0) return
        if (!force && s.positionMs < 3_000L) return
        scope.launch(Dispatchers.IO) {
            val profileId = settingsStore.settingsFlow.first().activeProfileId
            watchTracker.savePlaybackProgress(
                profileId = profileId,
                tmdbId = s.tmdbId,
                mediaType = s.mediaType,
                title = s.title,
                posterPath = s.posterPath,
                backdropPath = s.backdropPath,
                positionMs = s.positionMs,
                durationMs = s.durationMs,
                seasonNumber = s.seasonNumber,
                episodeNumber = s.episodeNumber,
                episodeTitle = s.episodeTitle
            )
        }
    }

    companion object {
        private val DOLBY_VISION_REGEX = Regex(
            pattern = """(?:\bdolby[\s._-]*vision\b|\bdovi\b|\bdvhe\b|\bdvh1\b|[\s._\-\[\(]dv[\s._\-\]\)])""",
            option = RegexOption.IGNORE_CASE
        )
    }
}
