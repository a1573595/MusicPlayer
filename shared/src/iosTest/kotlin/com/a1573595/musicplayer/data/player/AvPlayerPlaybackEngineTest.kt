package com.a1573595.musicplayer.data.player

import com.a1573595.musicplayer.TestFolder
import com.a1573595.musicplayer.data.song.ImportedSongFiles
import com.a1573595.musicplayer.domain.song.Song
import kotlinx.coroutines.MainScope
import platform.Foundation.NSURL
import platform.MediaPlayer.MPMediaItemPropertyTitle
import platform.MediaPlayer.MPNowPlayingInfoCenter
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** This test process cannot play sound, so playback itself is tested by iosAppTests. */
class AvPlayerPlaybackEngineTest {
    private val folder = TestFolder()
    private val engine = AvPlayerPlaybackEngine(MainScope(), ImportedSongFiles(folder.path)::urlOf) {}

    @AfterTest
    fun tearDown() = folder.delete()

    @Test
    fun playableFile_opens() {
        folder.addSong("a.mp3")

        assertTrue(engine.open(song("file:a.mp3")))
    }

    @Test
    fun filesThatCannotPlay_doNotOpen() {
        folder.addNoise("noise.mp3")
        folder.addNoise("noise.wav")

        for (id in listOf("file:noise.mp3", "file:noise.wav", "file:missing.mp3", "library:7")) {
            assertFalse(engine.open(song(id)), id)
        }
    }

    @Test
    fun libraryAddressThatLeadsNowhere_doesNotOpen() {
        val engine = AvPlayerPlaybackEngine(MainScope(), { NSURL(string = "ipod-library://item/item.mp3?id=7") }) {}

        assertFalse(engine.open(song("library:7")))
    }

    @Test
    fun songThatDoesNotOpen_isNotShownAsPlaying() {
        folder.addSong("a.mp3")
        engine.open(song("file:a.mp3", name = "A"))
        engine.open(song("file:missing.mp3", name = "Missing"))

        engine.seekTo(1)

        assertEquals("A", MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo?.get(MPMediaItemPropertyTitle))
    }

    @Test
    fun playWithoutAnOpenedSong_isRefused() {
        assertFalse(engine.play())
    }

    @Test
    fun progress_beforePlaying_isWhereItWillStart() {
        engine.progress = 12

        assertEquals(12, engine.progress)
    }

    private fun song(id: String, name: String = "name") = Song(id, name, "author", 1_000L)
}
