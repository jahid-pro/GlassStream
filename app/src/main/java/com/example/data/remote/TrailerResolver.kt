package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class TrailerStreamResult(
    val url: String,
    val isHls: Boolean,
    val matchedTitle: String
)

class TrailerResolver(
    private val httpClient: OkHttpClient
) {
    private val cache = ConcurrentHashMap<String, TrailerStreamResult>()

    private val fastClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    suspend fun resolvePlayableTrailer(
        title: String,
        releaseYear: String?,
        mediaType: String,
        youtubeKey: String?
    ): TrailerStreamResult? = withContext(Dispatchers.IO) {
        val cacheKey = "${mediaType}_${title.lowercase(Locale.US)}_${releaseYear.orEmpty()}_${youtubeKey.orEmpty()}"
        cache[cacheKey]?.let { return@withContext it }

        // 1. Try direct playable stream extraction via InnerTube using TMDb YouTube key (zero YouTube WebView/app redirect)
        if (!youtubeKey.isNullOrBlank()) {
            tryInnerTubeDirect(youtubeKey, title)?.let { result ->
                cache[cacheKey] = result
                return@withContext result
            }
        }

        // 2. Fallback to Dailymotion direct HLS/MP4 stream metadata with strict title matching
        tryDailymotionDirect(title, releaseYear, mediaType)?.let { result ->
            cache[cacheKey] = result
            return@withContext result
        }

        null
    }

    private fun tryInnerTubeDirect(videoId: String, fallbackTitle: String): TrailerStreamResult? {
        val clients = listOf(
            Triple(
                "ANDROID_VR",
                "1.60.19",
                "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
            ),
            Triple(
                "IOS",
                "19.45.4",
                "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1_0 like Mac OS X;)"
            )
        )

        for ((clientName, clientVersion, userAgent) in clients) {
            val payload = JSONObject().apply {
                put("videoId", videoId)
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", clientName)
                        put("clientVersion", clientVersion)
                        put("hl", "en")
                        put("gl", "US")
                    })
                })
            }.toString()

            val result = runCatching {
                val req = Request.Builder()
                    .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                    .post(payload.toRequestBody("application/json".toMediaType()))
                    .header("Content-Type", "application/json")
                    .header("User-Agent", userAgent)
                    .build()

                fastClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val status = json.optJSONObject("playabilityStatus")?.optString("status")
                    if (!status.equals("OK", ignoreCase = true)) return@use null

                    val streamingData = json.optJSONObject("streamingData") ?: return@use null
                    val hlsUrl = streamingData.optString("hlsManifestUrl").takeIf { it.startsWith("http") }
                    if (hlsUrl != null && verifyStreamPlayable(hlsUrl, userAgent)) {
                        val videoTitle = json.optJSONObject("videoDetails")?.optString("title")?.ifBlank { fallbackTitle } ?: fallbackTitle
                        return@use TrailerStreamResult(url = hlsUrl, isHls = true, matchedTitle = videoTitle)
                    }

                    val formats = streamingData.optJSONArray("formats") ?: return@use null
                    var bestUrl: String? = null
                    var bestHeight = -1
                    for (i in 0 until formats.length()) {
                        val f = formats.optJSONObject(i) ?: continue
                        val u = f.optString("url")
                        if (!u.startsWith("http")) continue
                        val h = f.optInt("height", 0)
                        if (h >= bestHeight) {
                            bestHeight = h
                            bestUrl = u
                        }
                    }
                    if (bestUrl != null && verifyStreamPlayable(bestUrl, userAgent)) {
                        val videoTitle = json.optJSONObject("videoDetails")?.optString("title")?.ifBlank { fallbackTitle } ?: fallbackTitle
                        return@use TrailerStreamResult(url = bestUrl, isHls = false, matchedTitle = videoTitle)
                    }
                    null
                }
            }.getOrNull()

            if (result != null) return result
        }
        return null
    }

    private fun tryDailymotionDirect(
        title: String,
        releaseYear: String?,
        mediaType: String
    ): TrailerStreamResult? {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return null
        val yearPart = releaseYear?.trim()?.takeIf { it.length == 4 }

        val queries = buildList {
            if (mediaType == "tv") {
                add("$cleanTitle Season 1 Trailer")
                if (yearPart != null) add("$cleanTitle $yearPart Official Trailer")
                add("$cleanTitle Official Trailer")
                add("$cleanTitle Trailer")
            } else {
                if (yearPart != null) add("$cleanTitle $yearPart Official Trailer")
                add("$cleanTitle Official Trailer")
                if (yearPart != null) add("$cleanTitle $yearPart Trailer")
                add("$cleanTitle Trailer")
            }
        }.distinct()

        val candidates = mutableListOf<Triple<Int, String, String>>()
        val seenIds = mutableSetOf<String>()

        for (query in queries) {
            val url = "https://api.dailymotion.com/videos".toHttpUrl().newBuilder()
                .addQueryParameter("search", query)
                .addQueryParameter("fields", "id,title,duration")
                .addQueryParameter("limit", "10")
                .build()

            runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", MOBILE_UA)
                    .header("Accept", "application/json")
                    .build()
                fastClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("list") ?: return@use
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        val candTitle = obj.optString("title").trim()
                        val duration = obj.optInt("duration", 0)
                        if (id.isBlank() || candTitle.isBlank() || !seenIds.add(id)) continue

                        val score = scoreTrailerCandidate(
                            candidateTitle = candTitle,
                            durationSec = duration,
                            expectedTitle = cleanTitle,
                            releaseYear = yearPart
                        )
                        if (score > 0) {
                            candidates += Triple(score, id, candTitle)
                        }
                    }
                }
            }
            if (candidates.any { it.first >= 80 }) break
        }

        val ranked = candidates.sortedByDescending { it.first }
        for ((_, videoId, matchedTitle) in ranked.take(5)) {
            val stream = fetchDailymotionStreamUrl(videoId, matchedTitle)
            if (stream != null) return stream
        }
        return null
    }

    private fun fetchDailymotionStreamUrl(videoId: String, matchedTitle: String): TrailerStreamResult? {
        return runCatching {
            val req = Request.Builder()
                .url("https://www.dailymotion.com/player/metadata/video/$videoId")
                .header("User-Agent", MOBILE_UA)
                .build()
            fastClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val root = JSONObject(resp.body?.string().orEmpty())
                if (root.has("error") && !root.isNull("error")) return@use null
                val qualities = root.optJSONObject("qualities") ?: return@use null

                val priorityKeys = listOf("auto", "1080", "720", "480", "380", "240")
                for (qKey in priorityKeys) {
                    val arr = qualities.optJSONArray(qKey) ?: continue
                    for (j in 0 until arr.length()) {
                        val entry = arr.optJSONObject(j) ?: continue
                        val streamUrl = entry.optString("url").trim()
                        val type = entry.optString("type").lowercase(Locale.US)
                        if (!streamUrl.startsWith("http")) continue
                        val isHls = type.contains("mpegurl") || streamUrl.contains(".m3u8", ignoreCase = true)
                        if (verifyStreamPlayable(streamUrl, MOBILE_UA)) {
                            return@use TrailerStreamResult(
                                url = streamUrl,
                                isHls = isHls,
                                matchedTitle = root.optString("title").ifBlank { matchedTitle }
                            )
                        }
                    }
                }
                null
            }
        }.getOrNull()
    }

    private fun verifyStreamPlayable(url: String, userAgent: String): Boolean {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Range", "bytes=0-511")
                .build()
            fastClient.newCall(req).execute().use { resp ->
                if (resp.code !in 200..299 && resp.code != 416) return@use false
                val ct = resp.header("Content-Type").orEmpty().lowercase(Locale.US)
                if (ct.contains("text/html")) return@use false
                val sample = resp.body?.string()?.take(256).orEmpty()
                if (sample.contains("<html", ignoreCase = true) || sample.contains("<!doctype", ignoreCase = true)) {
                    return@use false
                }
                true
            }
        }.getOrDefault(false)
    }

    private fun scoreTrailerCandidate(
        candidateTitle: String,
        durationSec: Int,
        expectedTitle: String,
        releaseYear: String?
    ): Int {
        val lower = candidateTitle.lowercase(Locale.US)
        val forbidden = listOf(
            "honest trailer", "reaction", "review", "recap", "explained",
            "parody", "pitch meeting", "full movie", "breakdown", "easter egg", "analysis"
        )
        if (forbidden.any { it in lower }) return -1
        if (durationSec in 1..14 || durationSec > 360) return -1

        val expectedTokens = tokenize(expectedTitle)
        if (expectedTokens.isEmpty()) return -1

        val titleHead = candidateTitle
            .split(Regex("\\b(official|trailer|teaser|tráiler|season\\s*\\d+|s\\d+|promo|hd|1080p|4k)\\b|\\(|\\||\\-|–|:", RegexOption.IGNORE_CASE))
            .firstOrNull().orEmpty()
        val headTokens = tokenize(titleHead)
        val allTokens = tokenize(candidateTitle)

        // All expected words must appear in candidate title
        if (!expectedTokens.all { et -> allTokens.any { it == et } }) return -1

        // Head before "trailer/season" must strictly match expectedTitle (blocks "Who Were We Running From", "Stranger Things Tales From '85")
        val stopWords = setOf("the", "a", "an", "netflix", "mgm", "hbo", "disney", "marvel")
        if (headTokens.isNotEmpty()) {
            val extraHead = headTokens.filter { ht ->
                ht !in expectedTokens && ht !in stopWords && !ht.all { it.isDigit() }
            }
            if (extraHead.isNotEmpty()) return -1
        }

        if (!("trailer" in lower || "teaser" in lower || "tráiler" in lower || "promo" in lower)) {
            return -1
        }

        var score = 40
        if (headTokens == expectedTokens) score += 25
        if ("official trailer" in lower) score += 25
        else if ("trailer" in lower) score += 15
        if ("tráiler" in lower || "español" in lower || "deutsch" in lower || "vf" in lower) score -= 12
        if (releaseYear != null && releaseYear in candidateTitle) score += 15
        if (durationSec in 45..210) score += 10
        return score
    }

    private fun tokenize(input: String): List<String> {
        return input.lowercase(Locale.US)
            .replace(Regex("['’]"), "")
            .split(Regex("[^a-z0-9]+"))
            .filter { it.isNotBlank() }
    }

    companion object {
        private const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}
