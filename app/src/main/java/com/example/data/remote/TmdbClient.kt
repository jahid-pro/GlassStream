package com.example.data.remote

import com.example.data.model.Genre
import com.example.data.model.GenreListResponse
import com.example.data.model.MediaDetails
import com.example.data.model.MediaSummary
import com.example.data.model.PaginatedResponse
import com.example.data.model.PersonDetails
import com.example.data.model.SeasonDetails
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

class TmdbApiException(val code: Int, message: String) : IOException(message)

class TmdbClient(private val httpClient: OkHttpClient) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val memoryCache = ConcurrentHashMap<String, Pair<Long, String>>()
    private val cacheTtlMs = 5 * 60 * 1000L

    fun clearCache() {
        memoryCache.clear()
    }

    private suspend inline fun <reified T> get(
        apiKey: String,
        path: String,
        params: Map<String, String> = emptyMap(),
        useCache: Boolean = true
    ): T = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            throw TmdbApiException(401, "TMDb API key is not configured.")
        }
        val urlBuilder = "https://api.themoviedb.org/3$path".toHttpUrl().newBuilder()
        // Strictly pass api_key as query parameter per TMDb v3 spec (never Bearer header)
        urlBuilder.addQueryParameter("api_key", apiKey)
        params.forEach { (k, v) ->
            if (v.isNotBlank()) urlBuilder.addQueryParameter(k, v)
        }
        val finalUrl = urlBuilder.build().toString()

        if (useCache) {
            val cached = memoryCache[finalUrl]
            if (cached != null && System.currentTimeMillis() - cached.first < cacheTtlMs) {
                return@withContext json.decodeFromString<T>(cached.second)
            }
        }

        val request = Request.Builder()
            .url(finalUrl)
            .get()
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw TmdbApiException(
                    resp.code,
                    "TMDb HTTP ${resp.code}: ${body.take(180)}"
                )
            }
            if (useCache) {
                memoryCache[finalUrl] = System.currentTimeMillis() to body
            }
            json.decodeFromString<T>(body)
        }
    }

    suspend fun getTrending(apiKey: String): List<MediaSummary> =
        get<PaginatedResponse<MediaSummary>>(apiKey, "/trending/all/day")
            .results.filter { it.resolvedMediaType == "movie" || it.resolvedMediaType == "tv" }

    suspend fun getPopularMovies(apiKey: String): List<MediaSummary> =
        get<PaginatedResponse<MediaSummary>>(apiKey, "/movie/popular")
            .results.map { it.copy(mediaType = "movie") }

    suspend fun getPopularTvAndCartoons(apiKey: String): List<MediaSummary> {
        val popularTv = get<PaginatedResponse<MediaSummary>>(apiKey, "/tv/popular")
            .results.map { it.copy(mediaType = "tv") }
        val cartoons = get<PaginatedResponse<MediaSummary>>(
            apiKey,
            "/discover/tv",
            mapOf("with_genres" to "16", "sort_by" to "popularity.desc")
        ).results.map { it.copy(mediaType = "tv") }
        return (cartoons.take(8) + popularTv).distinctBy { it.id }
    }

    suspend fun getTopRated(apiKey: String): List<MediaSummary> =
        get<PaginatedResponse<MediaSummary>>(apiKey, "/movie/top_rated")
            .results.map { it.copy(mediaType = "movie") }

    suspend fun getUpcoming(apiKey: String): List<MediaSummary> =
        get<PaginatedResponse<MediaSummary>>(apiKey, "/movie/upcoming")
            .results.map { it.copy(mediaType = "movie") }

    suspend fun getGenres(apiKey: String): List<Genre> {
        val movieGenres = get<GenreListResponse>(apiKey, "/genre/movie/list").genres
        val tvGenres = get<GenreListResponse>(apiKey, "/genre/tv/list").genres
        return (movieGenres + tvGenres).distinctBy { it.id }.sortedBy { it.name }
    }

    suspend fun discover(
        apiKey: String,
        type: String,
        genreId: Int? = null,
        year: String? = null,
        minRating: Float? = null,
        language: String? = null,
        includeKidsOnly: Boolean = false
    ): List<MediaSummary> {
        val endpoint = if (type == "tv") "/discover/tv" else "/discover/movie"
        val params = buildMap {
            put("sort_by", "popularity.desc")
            if (genreId != null) put("with_genres", genreId.toString())
            if (!year.isNullOrBlank()) {
                if (type == "tv") put("first_air_date_year", year)
                else put("primary_release_year", year)
            }
            if (minRating != null && minRating > 0f) {
                put("vote_average.gte", minRating.toString())
                put("vote_count.gte", "50")
            }
            if (!language.isNullOrBlank()) put("with_original_language", language)
            if (includeKidsOnly) {
                put("certification_country", "US")
                put("certification.lte", "PG")
                put("include_adult", "false")
            }
        }
        return get<PaginatedResponse<MediaSummary>>(apiKey, endpoint, params)
            .results.map { it.copy(mediaType = type) }
    }

    suspend fun searchMulti(apiKey: String, query: String): List<MediaSummary> =
        get<PaginatedResponse<MediaSummary>>(
            apiKey,
            "/search/multi",
            mapOf("query" to query, "include_adult" to "false"),
            useCache = false
        ).results.filter { it.mediaType == "movie" || it.mediaType == "tv" }

    suspend fun getDetails(apiKey: String, type: String, tmdbId: Int): MediaDetails {
        val append = if (type == "tv") {
            "credits,aggregate_credits,videos,images,similar,external_ids,content_ratings"
        } else {
            "credits,videos,images,similar,external_ids,release_dates"
        }
        return get(
            apiKey,
            "/$type/$tmdbId",
            mapOf("append_to_response" to append)
        )
    }

    suspend fun getSeasonDetails(apiKey: String, tvId: Int, seasonNumber: Int): SeasonDetails =
        get(apiKey, "/tv/$tvId/season/$seasonNumber")

    suspend fun getPersonDetails(apiKey: String, personId: Int): PersonDetails =
        get(
            apiKey,
            "/person/$personId",
            mapOf("append_to_response" to "combined_credits")
        )
}
