package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TubeQueueDao {
    @Query("SELECT * FROM queue_items ORDER BY position ASC")
    fun observeQueue(): Flow<List<QueueEntity>>

    @Query("SELECT * FROM queue_items ORDER BY position ASC")
    suspend fun getQueueSnapshot(): List<QueueEntity>

    @Query("DELETE FROM queue_items")
    suspend fun clearAllQueue()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueueItems(items: List<QueueEntity>)

    @Transaction
    suspend fun replaceQueue(items: List<QueueEntity>) {
        clearAllQueue()
        if (items.isNotEmpty()) {
            insertQueueItems(items)
        }
    }

    @Query("SELECT * FROM saved_songs ORDER BY addedAt ASC")
    fun observeSavedSongs(): Flow<List<SavedSongEntity>>

    @Query("SELECT * FROM saved_songs ORDER BY addedAt ASC")
    suspend fun getSavedSongsSnapshot(): List<SavedSongEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSavedSongIfNew(song: SavedSongEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSavedSongsIfNew(songs: List<SavedSongEntity>): List<Long>

    @Query("DELETE FROM saved_songs WHERE videoId = :videoId")
    suspend fun deleteSavedSong(videoId: String)

    @Query("SELECT * FROM cached_search_results ORDER BY position ASC")
    fun observeCachedSearch(): Flow<List<CachedSearchEntity>>

    @Query("DELETE FROM cached_search_results")
    suspend fun clearCachedSearch()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCachedSearch(items: List<CachedSearchEntity>)

    @Transaction
    suspend fun replaceCachedSearch(items: List<CachedSearchEntity>) {
        clearCachedSearch()
        if (items.isNotEmpty()) {
            insertCachedSearch(items)
        }
    }
}
