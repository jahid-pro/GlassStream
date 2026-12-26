package com.example.data.model

import kotlinx.serialization.Serializable

@Serializable
data class SubtitleTrack(
    val url: String,
    val lang: String = "en",
    val label: String = "English"
)

@Serializable
data class ProxyHeaders(
    val request: Map<String, String> = emptyMap()
)

@Serializable
data class BehaviorHints(
    val proxyHeaders: ProxyHeaders? = null
)

@Serializable
data class StreamItem(
    val provider: String,
    val serverName: String? = null,
    val url: String,
    val type: String? = null,
    val quality: String = "Auto",
    val headers: Map<String, String>? = null,
    val behaviorHints: BehaviorHints? = null,
    val subtitles: List<SubtitleTrack>? = null,
    val size: String? = null,
    val downloadable: Boolean? = null,
    val title: String? = null,
    val rawName: String? = null,
    val description: String? = null,
    val codec: String? = null,
    val audioInfo: String? = null,
    val languages: List<String> = emptyList(),
    val providerName: String? = null,
    val providerLogo: String? = null,
    val verified: Boolean = false
) {
    val resolvedServerLabel: String
        get() = serverName?.takeIf { it.isNotBlank() }
            ?: providerName?.takeIf { it.isNotBlank() }
            ?: provider

    val resolvedProviderDisplay: String
        get() = providerName?.takeIf { it.isNotBlank() } ?: provider

    val originalHeaderText: String
        get() = rawName?.takeIf { it.isNotBlank() }
            ?: title?.takeIf { it.isNotBlank() }
            ?: description?.takeIf { it.isNotBlank() }
            ?: resolvedServerLabel

    val compactSizeBadge: String?
        get() {
            val s = size?.trim()?.takeIf { it.isNotBlank() } ?: return null
            if (s.length <= 24) return s
            return Regex("(\\d+(?:\\.\\d+)?\\s*(?:GB|MB|TB|gb|mb|tb))")
                .find(s)
                ?.groupValues
                ?.getOrNull(1)
        }

    val qualityBucket: String
        get() {
            val q = quality.lowercase()
            return when {
                "2160" in q || "4k" in q || "uhd" in q -> "4K"
                "1080" in q || "fhd" in q -> "1080p"
                "720" in q || "hd" in q -> "720p"
                "480" in q || "sd" in q -> "480p"
                "360" in q -> "360p"
                else -> "Other"
            }
        }

    val resolvedType: String
        get() = type?.lowercase()?.takeIf { it.isNotBlank() }
            ?: when {
                url.contains(".m3u8", ignoreCase = true) -> "hls"
                url.contains(".mpd", ignoreCase = true) -> "dash"
                url.contains(".mkv", ignoreCase = true) -> "mkv"
                else -> "mp4"
            }

    val resolvedHeaders: Map<String, String>
        get() = buildMap {
            behaviorHints?.proxyHeaders?.request?.let { putAll(it) }
            headers?.let { putAll(it) }
        }

    val isDownloadable: Boolean
        get() = downloadable == true || resolvedType == "mp4" || resolvedType == "mkv" || resolvedType == "hls"
}

data class IndexedStreamItem(
    val originalIndex: Int,
    val stream: StreamItem
)

data class ServerStreamGroup(
    val providerId: String,
    val displayName: String,
    val items: List<IndexedStreamItem>,
    val qualities: List<String>,
    val languages: List<String>,
    val hasAdaptiveMultiTrack: Boolean
) {
    fun findBestMatch(quality: String?, language: String?): IndexedStreamItem? {
        val qFiltered = if (!quality.isNullOrBlank() && quality != "All" && quality != "Auto") {
            items.filter { it.stream.qualityBucket.equals(quality, ignoreCase = true) }
        } else items
        val pool = qFiltered.ifEmpty { items }
        if (!language.isNullOrBlank()) {
            val langExact = pool.firstOrNull { indexed ->
                indexed.stream.languages.any { it.equals(language, ignoreCase = true) } ||
                    indexed.stream.audioInfo?.contains(language, ignoreCase = true) == true
            }
            if (langExact != null) return langExact
        }
        return pool.firstOrNull() ?: items.firstOrNull()
    }
}

private val QualityDisplayOrder = listOf("4K", "1080p", "720p", "480p", "360p")

fun List<StreamItem>.groupByServer(): List<ServerStreamGroup> {
    if (isEmpty()) return emptyList()
    return mapIndexed { idx, stream -> IndexedStreamItem(idx, stream) }
        .groupBy { it.stream.provider.ifBlank { it.stream.resolvedProviderDisplay } }
        .map { (providerId, indexedItems) ->
            val displayName = indexedItems.first().stream.resolvedProviderDisplay
            val presentBuckets = indexedItems.map { it.stream.qualityBucket }.toSet()
            val hasAdaptive = indexedItems.any { it.stream.resolvedType == "hls" || it.stream.resolvedType == "dash" }
            val qualities = QualityDisplayOrder.filter { q ->
                q in presentBuckets || (hasAdaptive && q != "4K")
            }.ifEmpty {
                if ("Other" in presentBuckets) listOf("Auto") else QualityDisplayOrder.filter { it in presentBuckets }
            }
            val languages = indexedItems
                .flatMap { indexed ->
                    val s = indexed.stream
                    buildList {
                        addAll(s.languages.filter { it.isNotBlank() })
                        s.audioInfo?.takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
                .distinctBy { it.trim().lowercase() }
            ServerStreamGroup(
                providerId = providerId,
                displayName = displayName,
                items = indexedItems,
                qualities = qualities,
                languages = languages,
                hasAdaptiveMultiTrack = hasAdaptive
            )
        }
}

@Serializable
data class ProviderStatusInfo(
    val status: String = "ok",
    val count: Int = 0,
    val error: String? = null
)

@Serializable
data class StreamResponse(
    val tmdbId: String = "",
    val type: String = "movie",
    val season: Int? = null,
    val episode: Int? = null,
    val count: Int = 0,
    val providerStatus: Map<String, ProviderStatusInfo> = emptyMap(),
    val streams: List<StreamItem> = emptyList()
)

@Serializable
data class HealthResponse(
    val ok: Boolean = false,
    val service: String = "",
    val authConfigured: Boolean = false,
    val totalSupportedProviders: Int = 0,
    val installedProvidersCount: Int = 0,
    val installedProviders: List<String> = emptyList(),
    val timestamp: String = ""
)

@Serializable
data class NuvioProviderEntry(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val version: String = "1.0.0",
    val supportedTypes: List<String> = emptyList(),
    val filename: String = "",
    val enabled: Boolean = true,
    val formats: List<String> = emptyList(),
    val logo: String? = null,
    val contentLanguage: List<String> = emptyList(),
    val category: String = "general",
    val maxResolution: String? = null,
    val tags: List<String> = emptyList()
)

@Serializable
data class NuvioManifest(
    val manifestVersion: Int = 1,
    val name: String = "",
    val version: String = "",
    val providers: List<NuvioProviderEntry> = emptyList()
)

data class ProviderModuleMeta(
    val id: String,
    val displayName: String,
    val categoryTag: String,
    val logoUrl: String? = null
)

object ProviderCatalog {
    val allProviders = listOf(
        ProviderModuleMeta("hdplay4u", "HDPlay4U", "Multi-Server"),
        ProviderModuleMeta("vegaplay", "VegaPlay", "Dual Audio"),
        ProviderModuleMeta("play4u", "Play4U", "Multi-Lang"),
        ProviderModuleMeta("flixtrz", "Flixtrz", "1080p HLS"),
        ProviderModuleMeta("tungtube", "TungTube", "4K Direct"),
        ProviderModuleMeta("vidrock", "VidRock", "Multi-Audio"),
        ProviderModuleMeta("4khdhub", "4KHDHub", "4K Movies & TV"),
        ProviderModuleMeta("hdhub4u", "HDHub4U", "Dual Audio"),
        ProviderModuleMeta("vegamovies", "VegaMovies", "Dual Audio"),
        ProviderModuleMeta("castle", "Castle", "Movies & TV"),
        ProviderModuleMeta("moviebox", "MovieBox", "HLS & MP4"),
        ProviderModuleMeta("torrentio", "Torrentio", "4K HDR"),
        ProviderModuleMeta("dahmermovies", "DahmerMovies", "Direct"),
        ProviderModuleMeta("dahmermovies-tv", "DahmerMovies TV", "4K TV"),
        ProviderModuleMeta("desiflix", "DesiFlix", "Hindi & Regional"),
        ProviderModuleMeta("rogmovies", "RogMovies", "Hindi & English"),
        ProviderModuleMeta("gokuhd", "GokuHD", "Multi-Lang"),
        ProviderModuleMeta("toonstream", "ToonStream", "Cartoons & Anime"),
        ProviderModuleMeta("topcartoons", "TopCartoons", "Cartoons"),
        ProviderModuleMeta("anizone", "AniZone", "Anime"),
        ProviderModuleMeta("animeworld", "AnimeWorld", "Anime"),
        ProviderModuleMeta("animesalt", "AnimeSalt", "Anime"),
        ProviderModuleMeta("animesky", "AnimeSky", "Anime"),
        ProviderModuleMeta("anizen", "AniZen", "Anime"),
        ProviderModuleMeta("anikage", "AniKage", "Anime"),
        ProviderModuleMeta("anikoto", "AniKoto", "Anime"),
        ProviderModuleMeta("reanime", "ReAnime", "Anime"),
        ProviderModuleMeta("movix-vf", "Movix VF", "Regional"),
        ProviderModuleMeta("moviesdrive", "MoviesDrive", "4K & Direct")
    )
}
