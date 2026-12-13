package com.example.data

import com.example.BuildConfig
import com.example.data.local.CachedSearchEntity
import com.example.data.local.QueueEntity
import com.example.data.local.SavedSongEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.TubeQueueDao
import com.example.data.local.UserPreferences
import com.example.data.remote.SearchPageResult
import com.example.data.remote.YouTubeRemoteDataSource
import com.example.model.AppLanguage
import com.example.model.VideoItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TubeQueueRepository(
    private val dao: TubeQueueDao,
    private val settingsDataStore: SettingsDataStore,
    private val remoteDataSource: YouTubeRemoteDataSource
) {
    val queueFlow: Flow<List<VideoItem>> = dao.observeQueue().map { list ->
        list.map { VideoItem(it.videoId, it.title, it.thumbUrl) }
    }

    val savedSongsFlow: Flow<List<VideoItem>> = dao.observeSavedSongs().map { list ->
        list.map { VideoItem(it.videoId, it.title, it.thumbUrl) }
    }

    val cachedSearchFlow: Flow<List<VideoItem>> = dao.observeCachedSearch().map { list ->
        list.map { VideoItem(it.videoId, it.title, it.thumbUrl) }
    }

    val preferencesFlow: Flow<UserPreferences> = settingsDataStore.preferencesFlow

    suspend fun getPreferencesSnapshot(): UserPreferences = settingsDataStore.getSnapshot()

    suspend fun getQueueSnapshot(): List<VideoItem> =
        dao.getQueueSnapshot().map { VideoItem(it.videoId, it.title, it.thumbUrl) }

    suspend fun getSavedSongsSnapshot(): List<VideoItem> =
        dao.getSavedSongsSnapshot().map { VideoItem(it.videoId, it.title, it.thumbUrl) }

    suspend fun replaceQueue(items: List<VideoItem>) {
        dao.replaceQueue(
            items.mapIndexed { idx, item ->
                QueueEntity(
                    position = idx,
                    videoId = item.videoId,
                    title = item.title,
                    thumbUrl = item.thumbUrl
                )
            }
        )
    }

    suspend fun saveSongToLibraryIfNew(item: VideoItem) {
        dao.insertSavedSongIfNew(
            SavedSongEntity(
                videoId = item.videoId,
                title = item.title,
                thumbUrl = item.thumbUrl
            )
        )
    }

    suspend fun importSongsToLibrary(items: List<VideoItem>): Int {
        val baseTime = System.currentTimeMillis()
        val entities = items.mapIndexed { index, item ->
            SavedSongEntity(
                videoId = item.videoId,
                title = item.title,
                thumbUrl = item.thumbUrl,
                addedAt = baseTime + index
            )
        }
        val results = dao.insertSavedSongsIfNew(entities)
        return results.count { it != -1L }
    }

    suspend fun deleteSavedSong(videoId: String) {
        dao.deleteSavedSong(videoId)
    }

    suspend fun replaceCachedSearch(items: List<VideoItem>) {
        dao.replaceCachedSearch(
            items.mapIndexed { idx, item ->
                CachedSearchEntity(
                    position = idx,
                    videoId = item.videoId,
                    title = item.title,
                    thumbUrl = item.thumbUrl
                )
            }
        )
    }

    suspend fun setLightTheme(isLight: Boolean) = settingsDataStore.setLightTheme(isLight)

    suspend fun setLanguage(language: AppLanguage) = settingsDataStore.setLanguage(language)

    suspend fun setCustomApiKey(apiKey: String) = settingsDataStore.setCustomApiKey(apiKey)

    suspend fun setCurrentQueueIndex(index: Int) = settingsDataStore.setCurrentQueueIndex(index)

    suspend fun setResumeTimeSeconds(seconds: Float) = settingsDataStore.setResumeTimeSeconds(seconds)

    suspend fun setLastQuery(query: String) = settingsDataStore.setLastQuery(query)

    fun resolveEffectiveApiKey(customKey: String): String {
        val cleanCustom = customKey.trim()
        if (cleanCustom.isNotEmpty()) return cleanCustom
        val buildKey = BuildConfig.YOUTUBE_API_KEY.trim()
        if (buildKey.isNotEmpty() && buildKey != "YOUR_YOUTUBE_API_KEY") return buildKey
        return ""
    }

    suspend fun searchVideos(
        query: String,
        apiKey: String,
        pageToken: String? = null
    ): Result<SearchPageResult> = remoteDataSource.searchVideos(query, apiKey, pageToken)

    suspend fun fetchSuggestions(query: String): List<String> =
        remoteDataSource.fetchSuggestions(query)
}
