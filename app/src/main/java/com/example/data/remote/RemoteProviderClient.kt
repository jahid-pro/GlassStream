package com.example.data.remote

import com.example.data.model.BehaviorHints
import com.example.data.model.HealthResponse
import com.example.data.model.NuvioManifest
import com.example.data.model.NuvioProviderEntry
import com.example.data.model.ProviderStatusInfo
import com.example.data.model.ProxyHeaders
import com.example.data.model.StreamItem
import com.example.data.model.StreamResponse
import com.example.data.model.SubtitleTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class RemoteCallDiagnostics(
    val url: String,
    val httpCode: Int,
    val latencyMs: Long,
    val error: String? = null
)

class RemoteProviderClient(
    private val httpClient: OkHttpClient,
    private val jsRunner: NuvioJsRunner
) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val probeClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .connectTimeout(3500, TimeUnit.MILLISECONDS)
            .readTimeout(3500, TimeUnit.MILLISECONDS)
            .callTimeout(4500, TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val manifestCache = ConcurrentHashMap<String, Pair<Long, NuvioManifest>>()
    private val scriptCache = ConcurrentHashMap<String, Pair<Long, String>>()
    private val manifestTtlMs = 10 * 60 * 1000L
    private val scriptTtlMs = 30 * 60 * 1000L

    fun clearCaches() {
        manifestCache.clear()
        scriptCache.clear()
    }

    private val animeOnlyProviderIds = setOf(
        "anizone", "reanime", "animeworld", "animesalt", "anizen",
        "anikage", "anikoto", "animesky", "topcartoons", "toonstream"
    )

    private val priorityOrder = listOf(
        "tungtube", "vidrock", "vegamovies", "rogmovies", "gokuhd",
        "hdplay4u", "vegaplay", "play4u", "flixtrz",
        "castle", "moviebox", "4khdhub", "hdhub4u", "desiflix",
        "dahmermovies", "dahmermovies-tv", "toonstream", "topcartoons",
        "anizone", "animeworld", "animesalt", "animesky", "anizen",
        "anikage", "anikoto", "reanime", "movix-vf", "torrentio"
    )

    suspend fun fetchHealth(baseUrl: String, authToken: String): Pair<HealthResponse?, RemoteCallDiagnostics> =
        withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            val cleanBase = baseUrl.trim().trimEnd('/')
            val manifest = fetchManifest(cleanBase, authToken)
            if (manifest != null) {
                val enabled = manifest.providers.filter { it.enabled }
                val latency = System.currentTimeMillis() - start
                return@withContext HealthResponse(
                    ok = true,
                    service = manifest.name.ifBlank { "CB Provider Repo" },
                    authConfigured = authToken.isNotBlank(),
                    totalSupportedProviders = manifest.providers.size,
                    installedProvidersCount = enabled.size,
                    installedProviders = enabled.map { it.id },
                    timestamp = manifest.version
                ) to RemoteCallDiagnostics("$cleanBase/manifest.json", 200, latency, null)
            }

            val url = "$cleanBase/health"
            try {
                val reqBuilder = Request.Builder().url(url).get()
                if (authToken.isNotBlank()) {
                    reqBuilder.header("Authorization", "Bearer $authToken")
                    reqBuilder.header("x-api-key", authToken)
                }
                httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    val latency = System.currentTimeMillis() - start
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext null to RemoteCallDiagnostics(url, resp.code, latency, "HTTP ${resp.code}")
                    }
                    val parsed = json.decodeFromString<HealthResponse>(body)
                    parsed to RemoteCallDiagnostics(url, resp.code, latency, null)
                }
            } catch (e: Exception) {
                val latency = System.currentTimeMillis() - start
                null to RemoteCallDiagnostics(url, 0, latency, e.message ?: "Connection failed")
            }
        }

    fun streamProgressively(
        baseUrl: String,
        authToken: String,
        tmdbId: Int,
        type: String,
        season: Int?,
        episode: Int?,
        providers: List<String>,
        expectedTitle: String? = null,
        expectedYear: String? = null,
        isAnime: Boolean = false
    ): Flow<Pair<StreamResponse, RemoteCallDiagnostics>> = flow {
        val start = System.currentTimeMillis()
        val cleanBase = baseUrl.trim().trimEnd('/')

        val manifest = fetchManifest(cleanBase, authToken)
        if (manifest == null) {
            emit(
                StreamResponse(
                    tmdbId = tmdbId.toString(),
                    type = type,
                    season = season,
                    episode = episode,
                    count = 0,
                    providerStatus = mapOf(
                        "local_server" to ProviderStatusInfo("error", 0, "Local provider server unavailable. Restart it in Settings.")
                    )
                ) to RemoteCallDiagnostics(
                    "$cleanBase/manifest.json",
                    0,
                    System.currentTimeMillis() - start,
                    "Local provider server manifest unavailable"
                )
            )
            return@flow
        }

        val targetEntries = selectMatchingProviders(manifest.providers, type, providers, isAnime)
        if (targetEntries.isEmpty()) {
            emit(
                StreamResponse(
                    tmdbId = tmdbId.toString(),
                    type = type,
                    season = season,
                    episode = episode,
                    count = 0,
                    providerStatus = mapOf("manifest" to ProviderStatusInfo("empty", 0, "No enabled providers for $type"))
                ) to RemoteCallDiagnostics("$cleanBase/manifest.json", 200, System.currentTimeMillis() - start, null)
            )
            return@flow
        }

        val verifiedPool = linkedMapOf<String, StreamItem>()
        val aggregatedStatus = linkedMapOf<String, ProviderStatusInfo>()

        val batches = mutableListOf<List<NuvioProviderEntry>>()
        if (targetEntries.size <= 6) {
            batches += targetEntries
        } else {
            batches += targetEntries.take(6)
            batches += targetEntries.drop(6).chunked(7)
        }

        for (batch in batches) {
            val batchResults = coroutineScope {
                batch.map { entry ->
                    async(Dispatchers.IO) {
                        runSingleNuvioProvider(
                            cleanBase = cleanBase,
                            authToken = authToken,
                            entry = entry,
                            tmdbId = tmdbId,
                            mediaType = type,
                            season = season,
                            episode = episode,
                            expectedTitle = expectedTitle,
                            expectedYear = expectedYear
                        )
                    }
                }.awaitAll()
            }

            val newCandidates = mutableListOf<StreamItem>()
            for ((entryId, statusInfo, items) in batchResults) {
                aggregatedStatus[entryId] = statusInfo
                for (item in items) {
                    if (!verifiedPool.containsKey(item.url)) {
                        newCandidates += item
                    }
                }
            }

            val verifiedBatch = verifyStreamsConcurrently(newCandidates)
            for (item in verifiedBatch) {
                verifiedPool[item.url] = item
            }

            val currentList = verifiedPool.values.toList()
            val snapshot = StreamResponse(
                tmdbId = tmdbId.toString(),
                type = type,
                season = season,
                episode = episode,
                count = currentList.size,
                providerStatus = aggregatedStatus.toMap(),
                streams = currentList
            )
            val latency = System.currentTimeMillis() - start
            emit(snapshot to RemoteCallDiagnostics("$cleanBase/manifest.json", 200, latency, null))
        }
    }.flowOn(Dispatchers.IO)

    suspend fun fetchStreams(
        baseUrl: String,
        authToken: String,
        tmdbId: Int,
        type: String,
        season: Int?,
        episode: Int?,
        providers: List<String>,
        expectedTitle: String? = null,
        expectedYear: String? = null,
        isAnime: Boolean = false
    ): Pair<StreamResponse?, RemoteCallDiagnostics> {
        var latest: Pair<StreamResponse, RemoteCallDiagnostics>? = null
        streamProgressively(
            baseUrl = baseUrl,
            authToken = authToken,
            tmdbId = tmdbId,
            type = type,
            season = season,
            episode = episode,
            providers = providers,
            expectedTitle = expectedTitle,
            expectedYear = expectedYear,
            isAnime = isAnime
        ).collect {
            latest = it
        }
        return latest?.let { it.first to it.second }
            ?: (null to RemoteCallDiagnostics(baseUrl, 0, 0L, "No response"))
    }

    /**
     * Fetches real multi-language subtitles from OpenSubtitles v3 addon endpoint using IMDb ID.
     */
    suspend fun fetchOpenSubtitles(
        mediaType: String,
        imdbId: String?,
        season: Int?,
        episode: Int?
    ): List<SubtitleTrack> = withContext(Dispatchers.IO) {
        val cleanImdb = imdbId?.trim()?.takeIf { it.startsWith("tt") } ?: return@withContext emptyList()
        val url = if (mediaType == "tv" && season != null && episode != null) {
            "https://opensubtitles-v3.strem.io/subtitles/series/$cleanImdb:$season:$episode.json"
        } else {
            "https://opensubtitles-v3.strem.io/subtitles/movie/$cleanImdb.json"
        }
        runCatching {
            val req = Request.Builder().url(url).get().build()
            probeClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val body = resp.body?.string().orEmpty()
                val root = JSONObject(body)
                val arr = root.optJSONArray("subtitles") ?: return@runCatching emptyList()
                val byLang = linkedMapOf<String, MutableList<SubtitleTrack>>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val subUrl = obj.optString("url").trim()
                    if (!subUrl.startsWith("http", ignoreCase = true)) continue
                    val rawLang = obj.optString("lang").trim().lowercase().ifBlank { "eng" }
                    val displayLang = mapIso3Language(rawLang)
                    val release = obj.optString("releaseFormat").trim().takeIf { it.isNotBlank() }
                    val fileName = obj.optString("subtitleFileName").trim()
                    val isHi = Regex("\\bHI\\b", RegexOption.IGNORE_CASE).containsMatchIn(fileName)
                    val suffix = buildList {
                        if (isHi) add("HI")
                        if (release != null) add(release)
                    }.joinToString(" · ")
                    val label = if (suffix.isNotBlank()) "$displayLang ($suffix)" else displayLang
                    val bucket = byLang.getOrPut(rawLang) { mutableListOf() }
                    if (bucket.size < 2) {
                        bucket += SubtitleTrack(url = subUrl, lang = rawLang, label = label)
                    }
                }
                // Prioritize English & Hindi first, then other languages (max 24 clean entries)
                val priorityLangs = listOf("eng", "hin", "ben", "spa", "fra", "ara", "jpn", "kor", "deu", "por", "ita", "rus")
                val ordered = mutableListOf<SubtitleTrack>()
                for (p in priorityLangs) {
                    byLang.remove(p)?.let { ordered.addAll(it) }
                }
                byLang.values.forEach { ordered.addAll(it) }
                ordered.take(24)
            }
        }.getOrDefault(emptyList())
    }

    private suspend fun verifyStreamsConcurrently(candidates: List<StreamItem>): List<StreamItem> =
        coroutineScope {
            if (candidates.isEmpty()) return@coroutineScope emptyList()
            candidates.map { item ->
                async(Dispatchers.IO) {
                    verifySingleStream(item)
                }
            }.awaitAll().filterNotNull()
        }

    private fun verifySingleStream(item: StreamItem): StreamItem? {
        val lowerUrl = item.url.lowercase(Locale.US)
        if (!lowerUrl.startsWith("http://") && !lowerUrl.startsWith("https://")) return null
        if (
            lowerUrl.contains("/slowdown") ||
            lowerUrl.contains("spammy") ||
            lowerUrl.contains("captcha") ||
            lowerUrl.contains("www.google.com")
        ) return null

        val urlLooksLikeDirectMedia = lowerUrl.contains(".m3u8") ||
            lowerUrl.contains(".mpd") ||
            lowerUrl.contains(".mp4") ||
            lowerUrl.contains(".mkv")

        return try {
            val reqBuilder = Request.Builder()
                .url(item.url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                )
                .header("Range", "bytes=0-1023")
            item.resolvedHeaders.forEach { (k, v) ->
                if (k.isNotBlank() && v.isNotBlank()) reqBuilder.header(k, v)
            }

            probeClient.newCall(reqBuilder.build()).execute().use { resp ->
                val code = resp.code
                val finalUrl = resp.request.url.toString().lowercase(Locale.US)
                val contentType = resp.header("Content-Type").orEmpty().lowercase(Locale.US)

                // Reject error pages, bot traps, and HTML redirects
                if (
                    "www.google.com" in finalUrl ||
                    "/slowdown" in finalUrl ||
                    "captcha" in finalUrl ||
                    "challenge" in finalUrl ||
                    contentType.contains("text/html") ||
                    contentType.contains("application/xhtml")
                ) {
                    return null
                }

                // Strictly reject HTTP 4xx/5xx error pages so ExoPlayer never stalls on HTML error responses
                if (code !in 200..299 && code != 206) {
                    return null
                }

                val isMediaContentType = contentType.contains("video/") ||
                    contentType.contains("application/octet-stream") ||
                    contentType.contains("mpegurl") ||
                    contentType.contains("dash+xml") ||
                    contentType.contains("matroska")

                if (isMediaContentType) {
                    return item.copy(verified = true)
                }

                val bodySample = resp.body?.string()?.take(512).orEmpty()
                val isHtmlBody = bodySample.contains("<!doctype html", ignoreCase = true) ||
                    bodySample.contains("<html", ignoreCase = true) ||
                    bodySample.contains("captcha", ignoreCase = true)
                if (isHtmlBody) return null

                val looksLikePlaylist = bodySample.contains("#EXTM3U") || bodySample.contains("<MPD")
                if (looksLikePlaylist || urlLooksLikeDirectMedia && !contentType.contains("text/")) {
                    item.copy(verified = true)
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun matchesTargetContent(
        item: StreamItem,
        expectedTitle: String?,
        expectedYear: String?,
        mediaType: String,
        season: Int?,
        episode: Int?
    ): Boolean {
        val rawBlob = listOfNotNull(item.rawName, item.title, item.description, item.serverName, item.url)
            .joinToString(" ")
        val lowerBlob = rawBlob.lowercase(Locale.US)

        // 1. Reject known spam/error/placeholder entries
        if ("spammy ip" in lowerBlob || "/slowdown" in lowerBlob || "not found" in lowerBlob) {
            return false
        }

        // 2. Parse ALL standard TV episode formats strictly
        val seRegex = Regex("\\bS(\\d{1,2})[\\s._-]*E(\\d{1,3})\\b", RegexOption.IGNORE_CASE)
        val xFormatRegex = Regex("\\b(\\d{1,2})x(\\d{1,3})\\b", RegexOption.IGNORE_CASE)
        val epWordRegex = Regex("\\b(?:episode|ep)[\\s._-]*(\\d{1,3})\\b", RegexOption.IGNORE_CASE)
        val seasonWordRegex = Regex("\\b(?:season[\\s._-]*(\\d{1,2})|S(\\d{1,2}))\\b", RegexOption.IGNORE_CASE)
        val standaloneERegex = Regex("(?:^|[\\s._\\-/(\\[])E(\\d{1,3})(?=[\\s._\\-/\\])]|$)", RegexOption.IGNORE_CASE)

        val seMatches = seRegex.findAll(rawBlob).toList()
        val xMatches = xFormatRegex.findAll(rawBlob).toList()
        val epWordMatches = epWordRegex.findAll(rawBlob).toList()
        val seasonMatches = seasonWordRegex.findAll(rawBlob).toList()

        // Never allow TV episode streams to match a movie
        if (mediaType == "movie" && (seMatches.isNotEmpty() || xMatches.isNotEmpty())) {
            return false
        }

        if (mediaType == "tv" && season != null && episode != null) {
            val foundPairs = buildList {
                seMatches.forEach { m ->
                    val s = m.groupValues[1].toIntOrNull()
                    val e = m.groupValues[2].toIntOrNull()
                    if (s != null && e != null) add(s to e)
                }
                xMatches.forEach { m ->
                    val s = m.groupValues[1].toIntOrNull()
                    val e = m.groupValues[2].toIntOrNull()
                    if (s != null && e != null) add(s to e)
                }
            }

            if (foundPairs.isNotEmpty()) {
                // Must match the exact requested (season, episode); reject e.g. S01E01 when S01E02 requested
                if (foundPairs.none { (s, e) -> s == season && e == episode }) {
                    return false
                }
            } else {
                // Check explicit season tokens
                val foundSeasons = seasonMatches.mapNotNull { m ->
                    m.groupValues[1].toIntOrNull() ?: m.groupValues[2].toIntOrNull()
                }
                if (foundSeasons.isNotEmpty() && season !in foundSeasons) {
                    return false
                }

                // Check Episode XX / Ep XX / Ep.XX
                val foundEpNums = epWordMatches.mapNotNull { it.groupValues[1].toIntOrNull() }.toMutableList()
                // Standalone E02 when paired with a season folder/token
                if (foundEpNums.isEmpty() && foundSeasons.isNotEmpty()) {
                    standaloneERegex.findAll(rawBlob).forEach { m ->
                        m.groupValues[1].toIntOrNull()?.let { foundEpNums += it }
                    }
                }

                if (foundEpNums.isNotEmpty() && episode !in foundEpNums) {
                    return false
                }

                // Reject generic full-season/pack labels that do not explicitly contain the requested episode
                val looksLikeSeasonPack = Regex("\\b(?:complete\\s+season|season\\s+pack|all\\s+episodes)\\b", RegexOption.IGNORE_CASE)
                    .containsMatchIn(rawBlob)
                if (looksLikeSeasonPack && episode !in foundEpNums) {
                    return false
                }
            }
        }

        // 3. Verify Title EXACTLY (no loose substring contains matching!)
        val target = expectedTitle?.trim()?.takeIf { it.isNotBlank() } ?: return false
        val editionMetadataWords = setOf(
            "extended", "remastered", "anniversary", "edition", "uncut", "unrated",
            "directors", "director", "cut", "complete", "series", "season", "us", "uk",
            "multi", "dual", "audio", "hindi", "english", "bengali", "tamil", "telugu",
            "malayalam", "japanese", "korean", "spanish", "french", "dub", "dubbed",
            "sub", "subbed", "esub", "esubs", "hdr", "hdr10", "dv", "uhd", "fhd", "hd",
            "sd", "web", "dl", "webdl", "webrip", "bluray", "brrip", "bdrip", "hdrip",
            "hdtv", "hevc", "x265", "x264", "h265", "h264", "avc", "aac", "ac3", "eac3",
            "dts", "atmos", "ddp", "dd", "imax", "nf", "amzn", "dsnp", "atvp", "max",
            "hmax", "hls", "mp4", "mkv", "m3u8", "mpd", "server", "mirror", "link", "stream",
            "direct", "fast", "auto", "play", "vid", "file", "movie", "movies", "tv", "show"
        )

        val normalizedTargetWords = tokenizeTitle(target)
        if (normalizedTargetWords.isEmpty()) return false
        val targetTitleWords = normalizedTargetWords.filter { it !in editionMetadataWords }.ifEmpty { normalizedTargetWords }

        val headerSource = item.rawName?.takeIf { it.isNotBlank() }
            ?: item.title?.takeIf { it.isNotBlank() }
            ?: ""

        // If header contains explicit cinema marker "🎬 <Title> (<Year>) • ...", verify it strictly
        val cinemaMatch = Regex("🎬\\s*([^•\\[📄\\n]+)").find(headerSource)
        if (cinemaMatch != null) {
            val cinemaRaw = cinemaMatch.groupValues[1]
                .replace(Regex("\\(\\d{4}\\)"), " ")
                .trim()
            val cinemaWords = tokenizeTitle(cinemaRaw)
                .filter { it !in editionMetadataWords && !it.matches(Regex("\\d+p")) }
            if (cinemaWords.isEmpty() || cinemaWords != targetTitleWords) {
                return false
            }
        }

        // Verify actual release filename (after 📄) or primary title
        val filePart = extractReleaseFileName(headerSource) ?: item.title?.takeIf { it.isNotBlank() } ?: ""
        if (filePart.isBlank()) {
            return false
        }

        val beforeMarker = filePart
            .split(
                Regex(
                    "\\bS\\d{1,2}[\\s._-]*E\\d{1,3}\\b" +
                        "|\\b\\d{1,2}x\\d{1,3}\\b" +
                        "|\\b(?:episode|ep)[\\s._-]*\\d{1,3}\\b" +
                        "|\\bseason[\\s._-]*\\d{1,2}\\b" +
                        "|\\(\\d{4}\\)" +
                        "|\\b(?:19|20)\\d{2}\\b" +
                        "|\\b(?:2160p|1080p|720p|480p|360p|4k|uhd|fhd|web[-.]?dl|webrip|bluray|brrip|hdrip|hdtv|hevc|x265|x264|h\\.?265|h\\.?264)\\b",
                    RegexOption.IGNORE_CASE
                )
            )
            .firstOrNull()
            .orEmpty()

        val headWords = tokenizeTitle(beforeMarker)
            .filter { it !in editionMetadataWords && !it.matches(Regex("\\d+p")) && !it.matches(Regex("s\\d{1,2}e\\d{1,3}")) }

        // If header/filename contains NO verifiable title words at all, reject it
        if (headWords.isEmpty()) {
            return false
        }

        // Require EXACT ordered match with ZERO extra non-metadata title words
        // (e.g. target ["from"] MUST reject ["from", "dusk", "till", "dawn"] and ["far", "from", "home"])
        if (headWords != targetTitleWords) {
            return false
        }

        // 4. Enforce strict year validation when expectedYear is available
        val expYearInt = expectedYear?.trim()?.take(4)?.toIntOrNull()
        if (expYearInt != null) {
            val yearsInTitle = Regex("\\b((?:19|20)\\d{2})\\b").findAll(headerSource.ifBlank { filePart })
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .filter { it !in listOf(1080, 2160) }
                .toList()
            if (yearsInTitle.isNotEmpty()) {
                val matchesYear = if (mediaType == "tv") {
                    yearsInTitle.any { it in expYearInt..(expYearInt + 12) }
                } else {
                    yearsInTitle.any { kotlin.math.abs(it - expYearInt) <= 1 }
                }
                if (!matchesYear) return false
            }
        }

        return true
    }

    private fun tokenizeTitle(input: String): List<String> {
        return input
            .lowercase(Locale.US)
            .replace(Regex("['’]"), "")
            .split(Regex("[^a-z0-9]+"))
            .filter { it.isNotBlank() }
    }

    private fun selectMatchingProviders(
        allEntries: List<NuvioProviderEntry>,
        mediaType: String,
        requestedIds: List<String>,
        isAnime: Boolean = false
    ): List<NuvioProviderEntry> {
        val enabled = allEntries.filter { it.enabled && it.filename.isNotBlank() }
        val filtered = if (requestedIds.isNotEmpty()) {
            val wanted = requestedIds.map { it.lowercase() }.toSet()
            enabled.filter { it.id.lowercase() in wanted }
        } else {
            enabled.filter { entry ->
                val isAnimeEntry = entry.id.lowercase() in animeOnlyProviderIds ||
                    entry.supportedTypes.any { it.equals("anime", ignoreCase = true) }
                if (!isAnime && isAnimeEntry) {
                    return@filter false
                }
                entry.supportedTypes.isEmpty() ||
                    entry.supportedTypes.any { it.equals(mediaType, ignoreCase = true) } ||
                    (isAnime && mediaType == "tv" && entry.supportedTypes.any { it.equals("anime", ignoreCase = true) })
            }
        }
        return filtered.sortedBy { entry ->
            val idx = priorityOrder.indexOf(entry.id.lowercase())
            if (idx >= 0) idx else 100
        }
    }

    private suspend fun runSingleNuvioProvider(
        cleanBase: String,
        authToken: String,
        entry: NuvioProviderEntry,
        tmdbId: Int,
        mediaType: String,
        season: Int?,
        episode: Int?,
        expectedTitle: String?,
        expectedYear: String?
    ): Triple<String, ProviderStatusInfo, List<StreamItem>> {
        val script = fetchProviderScript(cleanBase, authToken, entry.filename)
            ?: return Triple(entry.id, ProviderStatusInfo("error", 0, "Failed to load ${entry.filename}"), emptyList())

        val rawJson = runCatching {
            jsRunner.executeProvider(
                providerId = entry.id,
                scriptSource = script,
                tmdbId = tmdbId,
                mediaType = mediaType,
                season = season,
                episode = episode,
                timeoutMs = 16_000L
            )
        }.getOrElse { err ->
            return Triple(entry.id, ProviderStatusInfo("error", 0, err.message ?: "JS error"), emptyList())
        }

        return runCatching {
            val root = JSONObject(rawJson)
            val ok = root.optBoolean("ok", false)
            val err = root.optString("error").takeIf { it.isNotBlank() }
            val arr = root.optJSONArray("streams") ?: JSONArray()
            val items = mutableListOf<StreamItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val parsed = parseNuvioStreamObject(obj, entry) ?: continue
                if (matchesTargetContent(parsed, expectedTitle, expectedYear, mediaType, season, episode)) {
                    items += parsed
                }
            }
            val status = when {
                items.isNotEmpty() -> ProviderStatusInfo("ok", items.size, null)
                ok -> ProviderStatusInfo("empty", 0, null)
                else -> ProviderStatusInfo("error", 0, err ?: "Provider error")
            }
            Triple(entry.id, status, items)
        }.getOrElse { parseErr ->
            Triple(entry.id, ProviderStatusInfo("error", 0, parseErr.message), emptyList())
        }
    }

    private fun fetchManifest(cleanBase: String, authToken: String): NuvioManifest? {
        val now = System.currentTimeMillis()
        val cached = manifestCache[cleanBase]
        if (cached != null && now - cached.first < manifestTtlMs) {
            return cached.second
        }
        return runCatching {
            val reqBuilder = Request.Builder().url("$cleanBase/manifest.json").get()
            if (authToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $authToken")
                reqBuilder.header("x-api-key", authToken)
            }
            val primary = httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                val parsed = json.decodeFromString<NuvioManifest>(body)
                if (parsed.providers.isNotEmpty()) parsed else null
            } ?: return@runCatching null

            // Additive merge of isolated /nuvio/manifest.json entries (never overwrites cb-providers)
            val supplemental = fetchSupplementalNuvioProviders(cleanBase, authToken)
            val merged = if (supplemental.isNotEmpty()) {
                val existingIds = primary.providers.map { it.id.lowercase(Locale.US) }.toSet()
                val additions = supplemental.filter { it.id.lowercase(Locale.US) !in existingIds }
                primary.copy(providers = primary.providers + additions)
            } else {
                primary
            }
            manifestCache[cleanBase] = now to merged
            merged
        }.getOrNull()
    }

    private val supplementalNamespaces = listOf("nuvio", "aio", "michat", "streamline", "valora", "dflix")

    private fun fetchSupplementalNuvioProviders(cleanBase: String, authToken: String): List<NuvioProviderEntry> {
        val collected = mutableListOf<NuvioProviderEntry>()
        val seenIds = mutableSetOf<String>()
        for (namespace in supplementalNamespaces) {
            val entries = runCatching {
                val reqBuilder = Request.Builder().url("$cleanBase/$namespace/manifest.json").get()
                if (authToken.isNotBlank()) {
                    reqBuilder.header("Authorization", "Bearer $authToken")
                    reqBuilder.header("x-api-key", authToken)
                }
                httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching emptyList()
                    val body = resp.body?.string().orEmpty()
                    json.decodeFromString<NuvioManifest>(body).providers
                }
            }.getOrDefault(emptyList())
            for (entry in entries) {
                val key = entry.id.lowercase(Locale.US)
                if (seenIds.add(key)) {
                    collected += entry
                }
            }
        }
        return collected
    }

    private fun fetchProviderScript(cleanBase: String, authToken: String, filename: String): String? {
        val cleanFile = filename.trimStart('/')
        val url = "$cleanBase/$cleanFile"
        val now = System.currentTimeMillis()
        val cached = scriptCache[url]
        if (cached != null && now - cached.first < scriptTtlMs) {
            return cached.second
        }
        return runCatching {
            val reqBuilder = Request.Builder().url(url).get()
            if (authToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $authToken")
                reqBuilder.header("x-api-key", authToken)
            }
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string().orEmpty()
                if (body.isNotBlank()) {
                    scriptCache[url] = now to body
                    body
                } else null
            }
        }.getOrNull()
    }



    private fun parseNuvioStreamObject(obj: JSONObject, entry: NuvioProviderEntry): StreamItem? {
        val url = obj.optString("url").trim()
        if (!url.startsWith("http", ignoreCase = true)) return null

        val rawName = obj.optString("name").trim()
        val rawTitle = obj.optString("title").trim()
        val rawDesc = obj.optString("description").trim()
        val combinedMeta = listOf(rawName, rawTitle, rawDesc).filter { it.isNotBlank() }.joinToString(" ")

        val directHeaders = mutableMapOf<String, String>()
        obj.optJSONObject("headers")?.let { hObj ->
            val keys = hObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = hObj.optString(k)
                if (v.isNotBlank()) directHeaders[k] = v
            }
        }
        val proxyReq = mutableMapOf<String, String>()
        obj.optJSONObject("behaviorHints")?.optJSONObject("proxyHeaders")?.optJSONObject("request")?.let { pObj ->
            val keys = pObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = pObj.optString(k)
                if (v.isNotBlank()) proxyReq[k] = v
            }
        }

        val subtitlesList = mutableListOf<SubtitleTrack>()
        obj.optJSONArray("subtitles")?.let { subsArr ->
            for (j in 0 until subsArr.length()) {
                val sObj = subsArr.optJSONObject(j) ?: continue
                val subUrl = sObj.optString("url").trim()
                if (subUrl.startsWith("http", ignoreCase = true)) {
                    val lang = sObj.optString("lang").ifBlank { "en" }
                    val label = sObj.optString("label").ifBlank { lang.uppercase() }
                    subtitlesList += SubtitleTrack(url = subUrl, lang = lang, label = label)
                }
            }
        }

        val explicitQuality = obj.optString("quality").trim()
        // Preserve original quality string from source; only infer if completely absent
        val quality = explicitQuality.ifBlank { parseQualityFallback(combinedMeta) }
        val codec = parseCodec(combinedMeta)
        val audioInfo = parseAudioInfo(combinedMeta)
        val languages = parseLanguagesPreservingOriginal(combinedMeta, obj, entry.contentLanguage)
        val explicitSize = obj.optString("size").trim()
        val size = explicitSize.takeIf { it.isNotBlank() } ?: parseSizePreservingOriginal(combinedMeta)
        val explicitServer = obj.optString("server").trim().takeIf { it.isNotBlank() }
            ?: obj.optString("serverName").trim().takeIf { it.isNotBlank() }
            ?: parseServerLabel(combinedMeta)
            ?: entry.name.ifBlank { entry.id }

        val rawType = obj.optString("type").trim().takeIf { it.isNotBlank() }
            ?: when {
                url.contains(".m3u8", ignoreCase = true) -> "hls"
                url.contains(".mpd", ignoreCase = true) -> "dash"
                url.contains(".mkv", ignoreCase = true) -> "mkv"
                else -> "mp4"
            }

        return StreamItem(
            provider = entry.id,
            serverName = explicitServer,
            url = url,
            type = rawType,
            quality = quality,
            headers = directHeaders.takeIf { it.isNotEmpty() },
            behaviorHints = if (proxyReq.isNotEmpty()) BehaviorHints(ProxyHeaders(proxyReq)) else null,
            subtitles = subtitlesList.takeIf { it.isNotEmpty() },
            size = size,
            downloadable = rawType.equals("mp4", true) || rawType.equals("mkv", true) || rawType.equals("hls", true),
            title = rawTitle.ifBlank { rawName }.takeIf { it.isNotBlank() },
            rawName = rawName.takeIf { it.isNotBlank() },
            description = rawDesc.takeIf { it.isNotBlank() },
            codec = codec,
            audioInfo = audioInfo,
            languages = languages,
            providerName = entry.name.ifBlank { entry.id },
            providerLogo = entry.logo
        )
    }

    private fun parseQualityFallback(text: String): String {
        return Regex("\\b(2160p?|4K|UHD|1080p?|FHD|720p?|HD|480p?|360p?)\\b", RegexOption.IGNORE_CASE)
            .find(text)
            ?.groupValues
            ?.getOrNull(1)
            ?: "Auto"
    }

    private fun parseCodec(text: String): String? {
        val tags = mutableListOf<String>()
        Regex("\\b(WEB[-.]?DL|BluRay|BrRip|BDRip|WEBRip|HDRip|WEB-RIP)\\b", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.let { tags += it }
        Regex("\\b(HEVC|x265|H\\.?265|x264|H\\.?264|AVC)\\b", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.let { tags += it }
        Regex("\\b(Dolby Vision|DV|HDR10\\+?|IMAX)\\b", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.let { tags += it }
        return tags.distinct().takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    private fun parseAudioInfo(text: String): String? {
        val tags = mutableListOf<String>()
        Regex("\\b(Dolby Atmos|Atmos|DD\\+?\\s*5\\.1|EAC3|AC3|DTS|AAC)\\b", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.let { tags += it }
        Regex("\\b(Dual[- ]?Audio|Multi[- ]?Audio)\\b", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.let { tags += it }
        return tags.distinct().takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    private fun parseLanguagesPreservingOriginal(
        text: String,
        obj: JSONObject,
        fallbackCodes: List<String>
    ): List<String> {
        val found = mutableListOf<String>()
        // 1. Check explicit language/languages field on JSON object first
        obj.optString("language").trim().takeIf { it.isNotBlank() }?.let { found += it }
        obj.optJSONArray("languages")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optString(i).trim().takeIf { it.isNotBlank() }?.let { found += it }
            }
        }
        // 2. Capture exact original casing of language tokens (e.g. "HINDI", "Hindi Dub", "Japanese", "English")
        val regex = Regex(
            "\\b(English(?:\\s+Dub)?|ENG|Hindi(?:\\s+Dub)?|HIN|Japanese|JPN|Tamil|TAM|Telugu|TEL|Malayalam|Korean|Spanish|Latino|French|VF|Bengali|Russian|German)\\b",
            RegexOption.IGNORE_CASE
        )
        regex.findAll(text).forEach { match ->
            val raw = match.groupValues[1].trim()
            if (raw.isNotBlank() && found.none { it.equals(raw, ignoreCase = true) }) {
                found += raw
            }
        }
        if (found.isEmpty()) {
            fallbackCodes.forEach { code ->
                if (code.isNotBlank()) found += code
            }
        }
        return found.distinctBy { it.lowercase(Locale.US) }
    }

    private fun parseSizePreservingOriginal(text: String): String? {
        return Regex("(\\d+(?:\\.\\d+)?\\s*(?:GB|MB|TB))", RegexOption.IGNORE_CASE)
            .find(text)
            ?.groupValues
            ?.getOrNull(1)
    }

    private fun parseServerLabel(text: String): String? {
        val tagMatch = Regex("🏷️\\s*([^•🔗\\n]+)").find(text)?.groupValues?.getOrNull(1)?.trim()
        if (!tagMatch.isNullOrBlank()) return tagMatch
        return null
    }

    private fun extractReleaseFileName(text: String): String? {
        val fileMatch = Regex("📄\\s*([^🌐📦💎🏷️🔗\\n]+)").find(text)?.groupValues?.getOrNull(1)?.trim()
        return fileMatch?.takeIf { it.isNotBlank() }
    }

    private fun mapIso3Language(code: String): String = when (code) {
        "eng", "en" -> "English"
        "hin", "hi" -> "Hindi"
        "ben", "bn" -> "Bengali"
        "spa", "spn", "spl", "es" -> "Spanish"
        "fra", "fre", "fr" -> "French"
        "ara", "ar" -> "Arabic"
        "jpn", "ja" -> "Japanese"
        "kor", "ko" -> "Korean"
        "deu", "ger", "de" -> "German"
        "por", "pob", "pt" -> "Portuguese"
        "ita", "it" -> "Italian"
        "rus", "ru" -> "Russian"
        "tur", "tr" -> "Turkish"
        "ind", "id" -> "Indonesian"
        "vie", "vi" -> "Vietnamese"
        "tam", "ta" -> "Tamil"
        "tel", "te" -> "Telugu"
        else -> Locale(code).displayLanguage.takeIf { it.isNotBlank() } ?: code.uppercase()
    }
}
