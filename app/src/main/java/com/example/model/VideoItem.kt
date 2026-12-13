package com.example.model

data class VideoItem(
    val videoId: String,
    val title: String,
    val thumbUrl: String
)

enum class AppLanguage(val code: String, val nativeLabel: String) {
    TH("th", "ไทย"),
    EN("en", "English"),
    LO("lo", "ພາສາລາວ");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: TH
    }
}

object YouTubeUtils {
    private val ID_REGEX = Regex("^[a-zA-Z0-9_-]{11}$")
    private val URL_PATTERNS = listOf(
        Regex("(?:youtube\\.com/watch\\?v=|youtube\\.com/embed/|youtube\\.com/v/|youtube\\.com/shorts/|youtu\\.be/)([a-zA-Z0-9_-]{11})"),
        Regex("[?&]v=([a-zA-Z0-9_-]{11})")
    )

    fun extractVideoId(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim()
        if (ID_REGEX.matches(trimmed)) return trimmed
        for (pattern in URL_PATTERNS) {
            val match = pattern.find(trimmed)
            val id = match?.groupValues?.getOrNull(1)
            if (!id.isNullOrBlank()) return id
        }
        return ""
    }

    fun getThumbUrl(videoId: String, thumb: String? = null): String {
        val cleanThumb = thumb?.trim()
        if (!cleanThumb.isNullOrEmpty()) return cleanThumb
        return "https://i.ytimg.com/vi/$videoId/mqdefault.jpg"
    }
}
