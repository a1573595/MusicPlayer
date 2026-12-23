package com.a1573595.musicplayer.domain.player

import com.a1573595.musicplayer.domain.song.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackQueueTest {
    private val songs = listOf(
        Song(id = "1", name = "One", author = "A", duration = 1000),
        Song(id = "2", name = "Two", author = "B", duration = 2000),
        Song(id = "3", name = "Three", author = "C", duration = 3000)
    )

    @Test
    fun play_returnsNullForEmptyQueue() {
        val queue = PlaybackQueue()

        assertNull(queue.play())
        assertEquals(0, queue.currentIndex)
    }

    @Test
    fun next_wrapsToFirstSong() {
        val queue = PlaybackQueue(songs = songs, currentIndex = 2)

        assertEquals(songs[0], queue.next())
        assertEquals(0, queue.currentIndex)
    }

    @Test
    fun previous_wrapsToLastSong() {
        val queue = PlaybackQueue(songs = songs, currentIndex = 0)

        assertEquals(songs[2], queue.previous())
        assertEquals(2, queue.currentIndex)
    }

    @Test
    fun complete_replaysCurrentSongWhenRepeatIsEnabled() {
        val queue = PlaybackQueue(songs = songs, currentIndex = 1, isRepeat = true)

        assertEquals(songs[1], queue.complete())
        assertEquals(1, queue.currentIndex)
    }

    @Test
    fun randomNext_usesInjectedRandomIndex() {
        val queue = PlaybackQueue(
            songs = songs,
            currentIndex = 0,
            isRandom = true,
            randomIndex = { 2 }
        )

        assertEquals(songs[2], queue.next())
        assertEquals(2, queue.currentIndex)
    }

    @Test
    fun replaceSongs_keepsCurrentIndexWhenStillInRange() {
        val queue = PlaybackQueue(songs = songs, currentIndex = 1)

        queue.replaceSongs(listOf(songs[0], songs[1]))

        assertEquals(songs[1], queue.currentSong())
        assertEquals(listOf(songs[0], songs[1]), queue.songs())
    }

    @Test
    fun replaceSongs_normalizesCurrentIndexWhenNewListIsShorter() {
        val queue = PlaybackQueue(songs = songs, currentIndex = 2)

        queue.replaceSongs(listOf(songs[0], songs[1]))

        assertEquals(songs[0], queue.currentSong())
        assertEquals(0, queue.currentIndex)
    }

    @Test
    fun replaceSongs_followsCurrentSongToItsNewPosition() {
        val queue = PlaybackQueue(songs = songs, currentIndex = 1)
        val renamed = songs[1].copy(name = "Two renamed")

        queue.replaceSongs(listOf(renamed, songs[2]))

        assertEquals(renamed, queue.currentSong())
        assertEquals(songs[2], queue.next())
    }

    @Test
    fun replaceSongs_movesToNextRemainingSongWhenCurrentIsGone() {
        val fourth = Song(id = "4", name = "Four", author = "D", duration = 4000)
        val queue = PlaybackQueue(songs = songs + fourth, currentIndex = 2)

        queue.replaceSongs(listOf(songs[1], fourth))

        assertEquals(fourth, queue.currentSong())
    }

    @Test
    fun replaceSongs_withNoSongsLeavesNoCurrentSong() {
        val queue = PlaybackQueue(songs = songs, currentIndex = 1)

        queue.replaceSongs(emptyList())

        assertNull(queue.currentSong())
        assertEquals(0, queue.currentIndex)
    }

    @Test
    fun select_movesToTheSongWithTheId() {
        val queue = PlaybackQueue(songs = songs)

        queue.select("3")

        assertEquals(songs[2], queue.currentSong())
        assertEquals(songs[0], queue.next())
    }

    @Test
    fun select_withAnUnknownIdStaysOnTheCurrentSong() {
        val queue = PlaybackQueue(songs = songs, currentIndex = 1)

        queue.select("gone")

        assertEquals(songs[1], queue.currentSong())
    }

    @Test
    fun addIfAbsent_addsNewSongOnlyOnce() {
        val queue = PlaybackQueue(songs = listOf(songs[0]))

        assertTrue(queue.addIfAbsent(songs[1]))
        assertFalse(queue.addIfAbsent(songs[1]))
        assertEquals(listOf(songs[0], songs[1]), queue.songs())
    }

    @Test
    fun addIfAbsent_updatesASongWhoseDetailsChanged() {
        val queue = PlaybackQueue(songs = songs, currentIndex = 1)
        val renamed = songs[1].copy(name = "Renamed")

        assertFalse(queue.addIfAbsent(renamed))
        assertEquals(listOf(songs[0], renamed, songs[2]), queue.songs())
        assertEquals(renamed, queue.currentSong())
    }

    @Test
    fun removeCurrent_movesToNextSongAtSameIndex() {
        val queue = PlaybackQueue(songs = songs, currentIndex = 1)

        assertEquals(songs[2], queue.removeCurrent())
        assertEquals(1, queue.currentIndex)
        assertEquals(listOf(songs[0], songs[2]), queue.songs())
    }

    @Test
    fun removeCurrent_returnsNullWhenRemovingLastSong() {
        val queue = PlaybackQueue(songs = listOf(songs[0]))

        assertNull(queue.removeCurrent())
        assertEquals(0, queue.currentIndex)
        assertTrue(queue.songs().isEmpty())
    }
}
