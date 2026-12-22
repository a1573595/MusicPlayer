package com.a1573595.musicplayer.data.song

import com.a1573595.musicplayer.TestFolder
import com.a1573595.musicplayer.domain.song.Song
import platform.Foundation.NSFileManager
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ImportedSongFilesTest {
    private val folder = TestFolder()
    private val files = ImportedSongFiles(folder.path)

    @AfterTest
    fun tearDown() = folder.delete()

    @Test
    fun taggedFile_usesItsTags() {
        folder.addSong("a.mp3", title = "琥珀色的月台", artist = "北窗電台", seconds = 20)

        val song = songs().single()

        assertEquals("file:a.mp3", song.id)
        assertEquals("琥珀色的月台", song.name)
        assertEquals("北窗電台", song.author)
        assertTrue(song.duration in 20_000L..20_100L, "duration is ${song.duration}")
    }

    @Test
    fun untaggedFile_usesFileNameAndUnknownArtist() {
        folder.addSong("My song.v2.mp3")

        assertEquals("My song.v2" to "unknown", songs().single().let { it.name to it.author })
    }

    @Test
    fun blankTags_countAsMissing() {
        folder.addSong("a.mp3", title = " ", artist = "")

        assertEquals("a" to "unknown", songs().single().let { it.name to it.author })
    }

    @Test
    fun subfolders_areIncluded_andKeptInTheId() {
        folder.createFolder("Album/Disc 1")
        folder.addSong("Album/Disc 1/a.mp3")

        assertEquals("file:Album/Disc 1/a.mp3", songs().single().id)
    }

    @Test
    fun unplayableFiles_areNotListed_andNotDeleted() {
        folder.addSong("good.mp3")
        for (seed in 1..20) folder.addNoise("noise $seed.mp3", seed)
        folder.addNoise("noise.wav")
        folder.addNoise("notes.txt")

        assertEquals(listOf("file:good.mp3"), songs().map { it.id })
        assertTrue(NSFileManager.defaultManager.fileExistsAtPath("${folder.path}/noise 1.mp3"))
    }

    @Test
    fun filesDeletedInTheFilesApp_areNotListed() {
        folder.createFolder(".Trash")
        folder.addSong(".Trash/a.mp3")

        assertEquals(emptyList(), songs())
    }

    @Test
    fun missingFolder_hasNoSongs() {
        assertEquals(emptyList(), ImportedSongFiles("${folder.path}/missing").songs("unknown"))
    }

    @Test
    fun urlOf_findsTheFile_onlyForImportedSongs() {
        assertEquals("${folder.path}/Album/a b.mp3", files.urlOf(song("file:Album/a b.mp3"))?.path)
        assertNull(files.urlOf(song("library:7")))
    }

    private fun songs() = files.songs("unknown").map { it.song }

    private fun song(id: String) = Song(id, "name", "author", 1_000L)
}
