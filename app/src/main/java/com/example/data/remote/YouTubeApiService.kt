package com.example.data.remote

import androidx.core.text.HtmlCompat
import com.example.model.VideoItem
import com.example.model.YouTubeUtils
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class YouTubeSearchResponse(
    val nextPageToken: String? = null,
    val items: List<YouTubeSearchItem>? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeSearchItem(
    val id: YouTubeVideoId? = null,
    val snippet: YouTubeSnippet? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeVideoId(
    val videoId: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeSnippet(
    val title: String? = null,
    val thumbnails: YouTubeThumbnails? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeThumbnails(
    val medium: YouTubeThumb? = null,
    val default: YouTubeThumb? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeThumb(
    val url: String? = null
)

interface YouTubeApiService {
    @GET("youtube/v3/search")
    suspend fun searchVideos(
        @Query("part") part: String = "snippet",
        @Query("type") type: String = "video",
        @Query("maxResults") maxResults: Int = 50,
        @Query("q") query: String,
        @Query("pageToken") pageToken: String? = null,
        @Query("key") apiKey: String
    ): Response<YouTubeSearchResponse>
}

data class SearchPageResult(
    val items: List<VideoItem>,
    val nextPageToken: String?
)

class YouTubeRemoteDataSource {
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val apiService: YouTubeApiService = Retrofit.Builder()
        .baseUrl("https://www.googleapis.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(YouTubeApiService::class.java)

    suspend fun searchVideos(
        query: String,
        apiKey: String,
        pageToken: String? = null
    ): Result<SearchPageResult> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.searchVideos(
                query = query,
                pageToken = pageToken,
                apiKey = apiKey
            )
            if (!response.isSuccessful) {
                val errBody = response.errorBody()?.string().orEmpty()
                val errMsg = try {
                    JSONObject(errBody).optJSONObject("error")?.optString("message")
                } catch (_: Exception) {
                    null
                }
                return@withContext Result.failure(
                    IllegalStateException(errMsg?.takeIf { it.isNotBlank() } ?: "HTTP ${response.code()}")
                )
            }

            val body = response.body()
                ?: return@withContext Result.failure(IllegalStateException("Empty response"))

            val videos = body.items.orEmpty().mapNotNull { item ->
                val vid = item.id?.videoId?.trim()
                val snippet = item.snippet
                if (vid.isNullOrBlank() || snippet == null) return@mapNotNull null
                val rawTitle = snippet.title.orEmpty()
                val decodedTitle = HtmlCompat.fromHtml(rawTitle, HtmlCompat.FROM_HTML_MODE_LEGACY)
                    .toString()
                    .trim()
                val thumb = snippet.thumbnails?.medium?.url
                    ?: snippet.thumbnails?.default?.url
                    ?: YouTubeUtils.getThumbUrl(vid)
                VideoItem(
                    videoId = vid,
                    title = decodedTitle.ifBlank { "Untitled" },
                    thumbUrl = YouTubeUtils.getThumbUrl(vid, thumb)
                )
            }

            Result.success(
                SearchPageResult(
                    items = videos,
                    nextPageToken = body.nextPageToken
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&q=$encoded"
            val request = Request.Builder().url(url).get().build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                val raw = response.body?.string().orEmpty().trim()
                if (raw.isEmpty()) return@withContext emptyList()
                val jsonArray = JSONArray(raw)
                val sugArray = jsonArray.optJSONArray(1) ?: return@withContext emptyList()
                buildList {
                    for (i in 0 until minOf(sugArray.length(), 8)) {
                        val s = sugArray.optString(i).trim()
                        if (s.isNotEmpty()) add(s)
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
