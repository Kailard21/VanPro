package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.JsonImportExport
import com.example.model.VideoItem
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("TubeQueue", appName)
    }

    @Test
    fun `jsonImportExport roundTrips and parses nested structures`() {
        val sample = listOf(
            VideoItem("dQw4w9WgXcQ", "Sample Song", "https://i.ytimg.com/vi/dQw4w9WgXcQ/mqdefault.jpg")
        )
        val exported = JsonImportExport.exportSongsToJson(sample)
        val imported = JsonImportExport.importSongsFromJson(exported)
        assertEquals(sample, imported)

        val nested = """{"playlists":[{"songs":[{"url":"https://youtu.be/abcDEF12345","name":"Nested Track"}]}]}"""
        val nestedImported = JsonImportExport.importSongsFromJson(nested)
        assertEquals(1, nestedImported.size)
        assertEquals("abcDEF12345", nestedImported.first().videoId)
        assertEquals("Nested Track", nestedImported.first().title)
    }
}
