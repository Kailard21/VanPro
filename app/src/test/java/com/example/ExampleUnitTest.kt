package com.example

import com.example.model.YouTubeUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun extractVideoId_handlesUrlsAndIds() {
        assertEquals("dQw4w9WgXcQ", YouTubeUtils.extractVideoId("dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTubeUtils.extractVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=12s"))
        assertEquals("dQw4w9WgXcQ", YouTubeUtils.extractVideoId("https://youtu.be/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTubeUtils.extractVideoId("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
    }
}
