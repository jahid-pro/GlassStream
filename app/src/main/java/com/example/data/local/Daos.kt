package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY isGuest ASC, name ASC")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ProfileEntity)

    @Query("DELETE FROM profiles WHERE id = :id AND isGuest = 0")
    suspend fun deleteById(id: String)
}

@Dao
interface WatchProgressDao {
    @Query("SELECT * FROM watch_progress WHERE profileId = :profileId ORDER BY updatedAt DESC")
    fun observeContinueWatching(profileId: String): Flow<List<WatchProgressEntity>>

    @Query("SELECT * FROM watch_progress WHERE key = :key LIMIT 1")
    suspend fun getByKey(key: String): WatchProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WatchProgressEntity)

    @Query("DELETE FROM watch_progress WHERE key = :key")
    suspend fun deleteByKey(key: String)
}

@Dao
interface EpisodeWatchDao {
    @Query("SELECT * FROM episode_watch WHERE profileId = :profileId AND tmdbId = :tmdbId")
    fun observeShowEpisodes(profileId: String, tmdbId: Int): Flow<List<EpisodeWatchEntity>>

    @Query("SELECT * FROM episode_watch WHERE key = :key LIMIT 1")
    suspend fun getByKey(key: String): EpisodeWatchEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: EpisodeWatchEntity)
}

@Dao
interface LibraryDao {
    @Query("SELECT * FROM library_entries WHERE profileId = :profileId ORDER BY updatedAt DESC")
    fun observeForProfile(profileId: String): Flow<List<LibraryEntryEntity>>

    @Query("SELECT * FROM library_entries WHERE key = :key LIMIT 1")
    fun observeEntry(key: String): Flow<LibraryEntryEntity?>

    @Query("SELECT * FROM library_entries WHERE key = :key LIMIT 1")
    suspend fun getEntry(key: String): LibraryEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: LibraryEntryEntity)

    @Query("DELETE FROM library_entries WHERE key = :key")
    suspend fun deleteByKey(key: String)
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads WHERE profileId = :profileId ORDER BY createdAt DESC")
    fun observeDownloads(profileId: String): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(download: DownloadEntity)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface RecentSearchDao {
    @Query("SELECT * FROM recent_searches ORDER BY timestamp DESC LIMIT 12")
    fun observeRecent(): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: RecentSearchEntity)

    @Query("DELETE FROM recent_searches WHERE query = :query")
    suspend fun delete(query: String)

    @Query("DELETE FROM recent_searches")
    suspend fun clearAll()
}
