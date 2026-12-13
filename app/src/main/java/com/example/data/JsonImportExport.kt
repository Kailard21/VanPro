package com.example.data

import com.example.model.VideoItem
import com.example.model.YouTubeUtils
import org.json.JSONArray
import org.json.JSONObject
import java.util.Collections
import java.util.IdentityHashMap

object JsonImportExport {

    fun exportSongsToJson(songs: List<VideoItem>): String {
        val array = JSONArray()
        songs.forEach { song ->
            val obj = JSONObject().apply {
                put("videoId", song.videoId)
                put("title", song.title)
                put("thumb", song.thumbUrl)
            }
            array.put(obj)
        }
        return array.toString(2)
    }

    fun importSongsFromJson(rawJson: String): List<VideoItem> {
        val clean = rawJson.removePrefix("\uFEFF").trim()
        if (clean.isEmpty()) return emptyList()

        val root: Any = when {
            clean.startsWith("[") -> JSONArray(clean)
            clean.startsWith("{") -> JSONObject(clean)
            else -> throw IllegalArgumentException("Invalid JSON format")
        }

        val collected = mutableListOf<VideoItem>()
        val visited = Collections.newSetFromMap(IdentityHashMap<Any, Boolean>())
        collectRecursively(root, collected, visited)

        val unique = LinkedHashMap<String, VideoItem>()
        collected.forEach { item ->
            if (!unique.containsKey(item.videoId)) {
                unique[item.videoId] = item
            }
        }
        return unique.values.toList()
    }

    private fun collectRecursively(
        node: Any?,
        collected: MutableList<VideoItem>,
        visited: MutableSet<Any>
    ) {
        if (node == null || node === JSONObject.NULL) return
        if (node is String) {
            normalizeEntry(node)?.let { collected.add(it) }
            return
        }
        if (node !is JSONObject && node !is JSONArray) return
        if (!visited.add(node)) return

        if (node is JSONObject) {
            val direct = normalizeEntry(node)
            if (direct != null) {
                collected.add(direct)
                return
            }

            val priorityKeys = listOf(
                "items", "songs", "tracks", "playlist", "playlists", "queue", "videos", "data", "list"
            )
            priorityKeys.forEach { key ->
                if (node.has(key)) {
                    collectRecursively(node.opt(key), collected, visited)
                }
            }
            val keys = node.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key !in priorityKeys) {
                    val child = node.opt(key)
                    if (child is JSONObject || child is JSONArray) {
                        collectRecursively(child, collected, visited)
                    }
                }
            }
        } else if (node is JSONArray) {
            for (i in 0 until node.length()) {
                collectRecursively(node.opt(i), collected, visited)
            }
        }
    }

    private fun normalizeEntry(raw: Any): VideoItem? {
        if (raw is String) {
            val vid = YouTubeUtils.extractVideoId(raw)
            if (vid.isEmpty()) return null
            return VideoItem(
                videoId = vid,
                title = "Untitled Video",
                thumbUrl = YouTubeUtils.getThumbUrl(vid)
            )
        }
        if (raw !is JSONObject) return null

        val idObj = raw.optJSONObject("id")
        val snippetObj = raw.optJSONObject("snippet")
        val resourceIdObj = snippetObj?.optJSONObject("resourceId")

        val candidate = listOf(
            raw.optString("videoId", ""),
            raw.optString("youtubeId", ""),
            raw.optString("ytId", ""),
            raw.optString("url", ""),
            raw.optString("watchUrl", ""),
            raw.optString("link", ""),
            if (raw.opt("id") is String) raw.optString("id", "") else "",
            idObj?.optString("videoId", "").orEmpty(),
            resourceIdObj?.optString("videoId", "").orEmpty()
        ).firstOrNull { it.isNotBlank() } ?: ""

        val videoId = YouTubeUtils.extractVideoId(candidate)
        if (videoId.isEmpty()) return null

        val title = listOf(
            raw.optString("title", ""),
            raw.optString("name", ""),
            raw.optString("songTitle", ""),
            raw.optString("trackName", ""),
            snippetObj?.optString("title", "").orEmpty()
        ).firstOrNull { it.isNotBlank() }?.trim() ?: "Untitled Video"

        val thumbsObj = snippetObj?.optJSONObject("thumbnails")
        val rawThumb = listOf(
            raw.optString("thumb", ""),
            raw.optString("thumbnail", ""),
            raw.optString("cover", ""),
            raw.optString("image", ""),
            thumbsObj?.optJSONObject("medium")?.optString("url", "").orEmpty(),
            thumbsObj?.optJSONObject("default")?.optString("url", "").orEmpty()
        ).firstOrNull { it.isNotBlank() } ?: ""

        return VideoItem(
            videoId = videoId,
            title = title,
            thumbUrl = YouTubeUtils.getThumbUrl(videoId, rawThumb)
        )
    }
}
