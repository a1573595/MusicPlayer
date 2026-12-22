package com.a1573595.musicplayer.data.song

import com.a1573595.musicplayer.TestFolder
import com.a1573595.musicplayer.domain.song.Song
import kotlinx.coroutines.runBlocking
import platform.Foundation.NSThread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class IosSongRepositoryTest {
    private val folder = TestFolder()
    private val repository = IosSongRepository(ImportedSongFiles(folder.path)) { "unknown" }

    @AfterTest
    fun tearDown() = folder.delete()

    @Test
    fun songs_areOrderedByWhenTheyWereAdded_notByNameOrCreationDate() {
        folder.addSong("b.mp3")
        NSThread.sleepForTimeInterval(1.1)
        folder.addSong("a.mp3", createdAt = 1_577_836_800.0)

        val songs = runBlocking { repository.loadSongs() }

        assertEquals(listOf("file:b.mp3", "file:a.mp3"), songs.map { it.id })
    }

    @Test
    fun songsAddedAtTheSameTime_areOrderedById() {
        val songs = listOf(datedSong("c", 1.0), datedSong("b", 2.0), datedSong("a", 2.0))

        assertEquals(listOf("c", "a", "b"), songs.sortedByAdded().map { it.id })
    }

    private fun datedSong(id: String, addedAt: Double) =
        DatedSong(Song(id, "name", "artist", 1_000L), addedAt)
}
