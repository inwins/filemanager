package io.github.inwins.filebrowser

import io.github.inwins.filebrowser.data.FileItem
import io.github.inwins.filebrowser.data.SortField
import io.github.inwins.filebrowser.data.SortOrder
import io.github.inwins.filebrowser.data.SortSpec
import io.github.inwins.filebrowser.data.sameItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileItemTest {
    private fun item(name: String, dir: Boolean = false, size: Long = 0, modified: Long = 0): FileItem =
        FileItem(path = "/tmp/$name", name = name, isDirectory = dir, size = size, lastModified = modified)

    @Test
    fun detectsFileKinds() {
        assertTrue(item("photo.JPG").isImage)
        assertTrue(item("movie.mp4").isVideo)
        assertTrue(item("song.flac").isAudio)
        assertTrue(item("archive.zip").isArchive)
        assertTrue(item("app.apk").isApk)
        assertTrue(item("notes.md").isText)
        assertFalse(item("folder", dir = true).isImage)
    }

    @Test
    fun sortPutsFoldersFirst() {        val items = listOf(
            item("b.txt", size = 20),
            item("a", dir = true),
            item("c.txt", size = 10),
        )
        val sorted = io.github.inwins.filebrowser.data.FileOps.sort(items, SortSpec(SortField.NAME, SortOrder.ASC))
        assertEquals(listOf("a", "b.txt", "c.txt"), sorted.map { it.name })

        val bySize = io.github.inwins.filebrowser.data.FileOps.sort(items, SortSpec(SortField.SIZE, SortOrder.ASC))
        assertEquals("a", bySize.first().name)
        assertEquals(listOf("c.txt", "b.txt"), bySize.drop(1).map { it.name })
    }

    @Test
    fun sameItemUsesStableIdentity() {
        val base = FileItem(path = "/music/a.mp3", name = "a.mp3", isDirectory = false, size = 4, lastModified = 10)
        assertTrue(base.sameItem(base.copy()))
        assertFalse(base.sameItem(base.copy(path = "/music/b.mp3")))

        val uri1 = FileItem(path = "", name = "song.mp3", isDirectory = false, size = 4, lastModified = 10, contentUri = "content://1")
        val uri2 = uri1.copy(contentUri = "content://2")
        assertFalse(uri1.sameItem(uri2))
        assertTrue(uri1.sameItem(uri1.copy(name = "renamed.mp3")))

        val stream1 = FileItem(path = "", name = "s", isDirectory = false, size = 0, lastModified = 0, streamCacheKey = "key1")
        val stream2 = stream1.copy(streamCacheKey = "key2")
        assertFalse(stream1.sameItem(stream2))
        assertTrue(stream1.sameItem(stream1.copy()))

        val url1 = FileItem(path = "", name = "u", isDirectory = false, size = 0, lastModified = 0, streamUrl = "http://127.0.0.1/a")
        assertFalse(url1.sameItem(url1.copy(streamUrl = "http://127.0.0.1/b")))
        assertTrue(url1.sameItem(url1.copy()))

        val plain1 = FileItem(path = "", name = "p", isDirectory = false, size = 7, lastModified = 3)
        assertTrue(plain1.sameItem(plain1.copy()))
        assertFalse(plain1.sameItem(plain1.copy(lastModified = 4)))
    }
}
