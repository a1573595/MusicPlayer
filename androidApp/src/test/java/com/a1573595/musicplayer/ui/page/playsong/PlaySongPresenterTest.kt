package com.a1573595.musicplayer.ui.page.playsong

import android.content.Context
import android.view.View
import com.a1573595.musicplayer.FakePlaybackEngine
import com.a1573595.musicplayer.createPlayer
import com.a1573595.musicplayer.domain.player.EngineEvent
import com.a1573595.musicplayer.domain.song.Song
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PlaySongPresenterTest {
    private val song = Song(id = "1", name = "Hello", author = "Adele", duration = 1000)

    @Test
    fun setPlayer_fetchesCurrentSongState() {
        val view = RecordingPlaySongView()
        val player = createPlayer(listOf(song), FakePlaybackEngine(progress = 7))
        player.onEngineEvent(EngineEvent.Started)

        PlaySongPresenter(view).setPlayer(player)

        assertThat(view.updatedSongState).isEqualTo(Triple(song, true, 7))
        assertThat(view.repeatStates).containsExactly(false)
        assertThat(view.randomStates).containsExactly(false)
    }

    @Test
    fun setPlayer_fetchesCurrentPlaybackModes() {
        val view = RecordingPlaySongView()
        val player = createPlayer(listOf(song)).apply {
            toggleRepeat()
            toggleRandom()
        }

        PlaySongPresenter(view).setPlayer(player)

        assertThat(view.repeatStates).containsExactly(true)
        assertThat(view.randomStates).containsExactly(true)
    }

    @Test
    fun updateRepeatAndRandom_togglePlaybackMode() {
        val view = RecordingPlaySongView()
        val player = createPlayer(listOf(song))
        val presenter = PlaySongPresenter(view)
        presenter.setPlayer(player)

        assertThat(presenter.updateRepeat()).isTrue()
        assertThat(player.state.value.isRepeat).isTrue()
        assertThat(presenter.updateRandom()).isTrue()
        assertThat(player.state.value.isRandom).isTrue()
    }

    @Test
    fun controls_delegateToPlayer() {
        val nextSong = Song(id = "2", name = "Beat It", author = "Michael Jackson", duration = 2000)
        val engine = FakePlaybackEngine()
        val player = createPlayer(listOf(song, nextSong), engine)
        val presenter = PlaySongPresenter(RecordingPlaySongView())
        presenter.setPlayer(player)

        presenter.onSongPlay()
        player.onEngineEvent(EngineEvent.Started)
        presenter.seekTo(10)
        presenter.onSongPlay()

        assertThat(engine.playCalls).isEqualTo(1)
        assertThat(engine.pauseCalls).isEqualTo(1)
        assertThat(engine.seekProgress).isEqualTo(10)

        presenter.skipToNext()
        assertThat(engine.openedSong).isEqualTo(nextSong)

        presenter.skipToPrevious()
        assertThat(engine.openedSong).isEqualTo(song)
    }

    private class RecordingPlaySongView : PlaySongView {
        var updatedSongState: Triple<Song, Boolean, Int>? = null
        val repeatStates = mutableListOf<Boolean>()
        val randomStates = mutableListOf<Boolean>()

        override fun updateSongState(song: Song, isPlaying: Boolean, progress: Int) {
            updatedSongState = Triple(song, isPlaying, progress)
        }

        override fun showRepeat(isRepeat: Boolean) {
            repeatStates += isRepeat
        }

        override fun showRandom(isRandom: Boolean) {
            randomStates += isRandom
        }

        override fun isActive(): Boolean = true

        override fun context(): Context {
            error("Context should not be used in this test")
        }

        override fun showToast(msg: String) = Unit

        override fun showSnackBar(v: View, msg: String) = Unit
    }
}
