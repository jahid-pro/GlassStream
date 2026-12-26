package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val avatarKey: String,
    val accentIndex: Int = 0,
    val isKids: Boolean = false,
    val pinCode: String? = null,
    val isGuest: Boolean = false
)

@Entity(tableName = "watch_progress")
data class WatchProgressEntity(
    @PrimaryKey val key: String, // "${profileId}_${mediaType}_${tmdbId}"
    val profileId: String,
    val tmdbId: Int,
    val mediaType: String,
    val title: String,
    val posterPath: String?,
    val backdropPath: String?,
    val positionMs: Long,
    val durationMs: Long,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val episodeTitle: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "episode_watch")
data class EpisodeWatchEntity(
    @PrimaryKey val key: String, // "${profileId}_${tmdbId}_S${seasonNumber}_E${episodeNumber}"
    val profileId: String,
    val tmdbId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val positionMs: Long,
    val durationMs: Long,
    val watched: Boolean,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "library_entries")
data class LibraryEntryEntity(
    @PrimaryKey val key: String, // "${profileId}_${mediaType}_${tmdbId}"
    val profileId: String,
    val tmdbId: Int,
    val mediaType: String,
    val title: String,
    val posterPath: String?,
    val voteAverage: Double,
    val releaseYear: String,
    val status: String, // WATCHING, PLAN_TO_WATCH, COMPLETED
    val liked: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val tmdbId: Int,
    val mediaType: String,
    val title: String,
    val subtitle: String,
    val posterPath: String?,
    val streamUrl: String,
    val headersJson: String,
    val localFilePath: String,
    val quality: String,
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val status: String, // QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey val query: String,
    val timestamp: Long = System.currentTimeMillis()
)
