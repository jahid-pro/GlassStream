package com.example.data.repository

import com.example.data.local.AppDatabase
import com.example.data.local.EpisodeWatchEntity
import com.example.data.local.LibraryEntryEntity
import com.example.data.local.ProfileEntity
import com.example.data.local.RecentSearchEntity
import com.example.data.local.WatchProgressEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

object LibraryStatus {
    const val WATCHING = "WATCHING"
    const val PLAN_TO_WATCH = "PLAN_TO_WATCH"
    const val COMPLETED = "COMPLETED"
}

class WatchTrackerRepository(private val db: AppDatabase) {
    private val profileDao = db.profileDao()
    private val watchDao = db.watchProgressDao()
    private val episodeDao = db.episodeWatchDao()
    private val libraryDao = db.libraryDao()
    private val searchDao = db.recentSearchDao()

    fun observeProfiles(): Flow<List<ProfileEntity>> = profileDao.observeAll()

    suspend fun ensureDefaultProfiles() {
        val existing = profileDao.observeAll().first()
        if (existing.isEmpty()) {
            profileDao.upsert(
                ProfileEntity(
                    id = "default_main",
                    name = "Jahid",
                    avatarKey = "nebula",
                    accentIndex = 0,
                    isKids = false,
                    isGuest = false
                )
            )
            profileDao.upsert(
                ProfileEntity(
                    id = "default_kids",
                    name = "Kids",
                    avatarKey = "kids",
                    accentIndex = 3,
                    isKids = true,
                    isGuest = false
                )
            )
            profileDao.upsert(
                ProfileEntity(
                    id = "guest",
                    name = "Guest",
                    avatarKey = "guest",
                    accentIndex = 1,
                    isKids = false,
                    isGuest = true
                )
            )
        }
    }

    suspend fun saveProfile(profile: ProfileEntity) = profileDao.upsert(profile)

    suspend fun deleteProfile(profileId: String) = profileDao.deleteById(profileId)

    fun observeContinueWatching(profileId: String): Flow<List<WatchProgressEntity>> =
        watchDao.observeContinueWatching(profileId)

    suspend fun getProgress(profileId: String, mediaType: String, tmdbId: Int): WatchProgressEntity? =
        watchDao.getByKey("${profileId}_${mediaType}_${tmdbId}")

    suspend fun savePlaybackProgress(
        profileId: String,
        tmdbId: Int,
        mediaType: String,
        title: String,
        posterPath: String?,
        backdropPath: String?,
        positionMs: Long,
        durationMs: Long,
        seasonNumber: Int?,
        episodeNumber: Int?,
        episodeTitle: String?
    ) {
        val key = "${profileId}_${mediaType}_${tmdbId}"
        watchDao.upsert(
            WatchProgressEntity(
                key = key,
                profileId = profileId,
                tmdbId = tmdbId,
                mediaType = mediaType,
                title = title,
                posterPath = posterPath,
                backdropPath = backdropPath,
                positionMs = positionMs,
                durationMs = durationMs,
                seasonNumber = seasonNumber,
                episodeNumber = episodeNumber,
                episodeTitle = episodeTitle,
                updatedAt = System.currentTimeMillis()
            )
        )

        val ratio = if (durationMs > 0) positionMs.toFloat() / durationMs.toFloat() else 0f
        if (mediaType == "tv" && seasonNumber != null && episodeNumber != null) {
            val epKey = "${profileId}_${tmdbId}_S${seasonNumber}_E${episodeNumber}"
            val prev = episodeDao.getByKey(epKey)
            episodeDao.upsert(
                EpisodeWatchEntity(
                    key = epKey,
                    profileId = profileId,
                    tmdbId = tmdbId,
                    seasonNumber = seasonNumber,
                    episodeNumber = episodeNumber,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    watched = (prev?.watched == true) || ratio >= 0.88f,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

        // Auto-track as WATCHING or COMPLETED in library
        val libKey = "${profileId}_${mediaType}_${tmdbId}"
        val existingLib = libraryDao.getEntry(libKey)
        if (existingLib != null) {
            val nextStatus = if (mediaType == "movie" && ratio >= 0.90f) LibraryStatus.COMPLETED else LibraryStatus.WATCHING
            if (existingLib.status != LibraryStatus.COMPLETED) {
                libraryDao.upsert(existingLib.copy(status = nextStatus, updatedAt = System.currentTimeMillis()))
            }
        } else if (positionMs > 10_000L) {
            libraryDao.upsert(
                LibraryEntryEntity(
                    key = libKey,
                    profileId = profileId,
                    tmdbId = tmdbId,
                    mediaType = mediaType,
                    title = title,
                    posterPath = posterPath,
                    voteAverage = 0.0,
                    releaseYear = "",
                    status = if (mediaType == "movie" && ratio >= 0.90f) LibraryStatus.COMPLETED else LibraryStatus.WATCHING,
                    liked = false
                )
            )
        }
    }

    suspend fun removeContinueWatching(key: String) = watchDao.deleteByKey(key)

    fun observeShowEpisodes(profileId: String, tmdbId: Int): Flow<List<EpisodeWatchEntity>> =
        episodeDao.observeShowEpisodes(profileId, tmdbId)

    suspend fun toggleEpisodeWatched(
        profileId: String,
        tmdbId: Int,
        seasonNumber: Int,
        episodeNumber: Int
    ) {
        val key = "${profileId}_${tmdbId}_S${seasonNumber}_E${episodeNumber}"
        val existing = episodeDao.getByKey(key)
        episodeDao.upsert(
            EpisodeWatchEntity(
                key = key,
                profileId = profileId,
                tmdbId = tmdbId,
                seasonNumber = seasonNumber,
                episodeNumber = episodeNumber,
                positionMs = if (existing?.watched == true) 0L else existing?.durationMs ?: 0L,
                durationMs = existing?.durationMs ?: 0L,
                watched = !(existing?.watched ?: false),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    fun observeLibrary(profileId: String): Flow<List<LibraryEntryEntity>> =
        libraryDao.observeForProfile(profileId)

    fun observeLibraryEntry(profileId: String, mediaType: String, tmdbId: Int): Flow<LibraryEntryEntity?> =
        libraryDao.observeEntry("${profileId}_${mediaType}_${tmdbId}")

    suspend fun setLibraryStatus(
        profileId: String,
        tmdbId: Int,
        mediaType: String,
        title: String,
        posterPath: String?,
        voteAverage: Double,
        releaseYear: String,
        status: String
    ) {
        val key = "${profileId}_${mediaType}_${tmdbId}"
        val existing = libraryDao.getEntry(key)
        libraryDao.upsert(
            LibraryEntryEntity(
                key = key,
                profileId = profileId,
                tmdbId = tmdbId,
                mediaType = mediaType,
                title = title,
                posterPath = posterPath,
                voteAverage = voteAverage,
                releaseYear = releaseYear,
                status = status,
                liked = existing?.liked ?: false,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleLike(
        profileId: String,
        tmdbId: Int,
        mediaType: String,
        title: String,
        posterPath: String?,
        voteAverage: Double,
        releaseYear: String
    ) {
        val key = "${profileId}_${mediaType}_${tmdbId}"
        val existing = libraryDao.getEntry(key)
        libraryDao.upsert(
            LibraryEntryEntity(
                key = key,
                profileId = profileId,
                tmdbId = tmdbId,
                mediaType = mediaType,
                title = title,
                posterPath = posterPath,
                voteAverage = voteAverage,
                releaseYear = releaseYear,
                status = existing?.status ?: LibraryStatus.PLAN_TO_WATCH,
                liked = !(existing?.liked ?: false),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun removeFromLibrary(key: String) = libraryDao.deleteByKey(key)

    fun observeRecentSearches(): Flow<List<RecentSearchEntity>> = searchDao.observeRecent()

    suspend fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            searchDao.upsert(RecentSearchEntity(query = trimmed))
        }
    }

    suspend fun deleteRecentSearch(query: String) = searchDao.delete(query)

    suspend fun clearRecentSearches() = searchDao.clearAll()
}
