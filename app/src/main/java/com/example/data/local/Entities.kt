package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "queue_items")
data class QueueEntity(
    @PrimaryKey(autoGenerate = true) val uid: Long = 0,
    val position: Int,
    val videoId: String,
    val title: String,
    val thumbUrl: String
)

@Entity(tableName = "saved_songs")
data class SavedSongEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val thumbUrl: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_search_results")
data class CachedSearchEntity(
    @PrimaryKey val position: Int,
    val videoId: String,
    val title: String,
    val thumbUrl: String
)
