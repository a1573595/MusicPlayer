package com.a1573595.musicplayer.ui.page.songlist

import android.content.Context
import android.view.View
import com.a1573595.musicplayer.FakePlaybackEngine
import com.a1573595.musicplayer.FakeSongRepository
import com.a1573595.musicplayer.createPlayer
import com.a1573595.musicplayer.domain.player.EngineEvent
import com.a1573595.musicplayer.domain.player.PlaybackCoordinator
import com.a1573595.musicplayer.domain.song.Song
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SongListPresenterTest {
    private val songs = listOf(
        Song(id = "1", name = "Hello", author = "Adele", duration = 1000),
        Song(id = "2", name = "Beat It", author = "Michael Jackson", duration = 2000),
        Song(id = "3", name = "Nothing Else Matters", author = "Metallica", duration = 3000)
    )

    @Test
    fun setPlayer_loadsSongsAndRendersList() = runTest {
        val view = RecordingSongListView()
        val repository = FakeSongRepository(songs)
        val player = createPlayer(songRepository = repository, scope = this)

        startPresenter(view, player)

        assertThat(repository.loadCalls).isEqualTo(1)
        assertThat(view.loadingEvents).containsExactly("show", "stop").inOrder()
        assertThat(view.renderedSongs).containsExactlyElementsIn(songs).inOrder()
        assertThat(view.updatedSongState).isEqualTo(songs.first() to false)
    }

    @Test
    fun setPlayer_loadsSongsWithInitialFilterKey() = runTest {
        val view = RecordingSongListView()
        val repository = FakeSongRepository(songs)
        val player = createPlayer(songRepository = repository, scope = this)

        startPresenter(view, player, initialFilterKey = "metal")

        assertThat(repository.loadCalls).isEqualTo(1)
        assertThat(view.loadingEvents).containsExactly("show", "stop").inOrder()
        assertThat(view.renderedSongs).containsExactly(songs[2])
    }

    @Test
    fun setPlayer_whenNewlyOpenedAndNotPlaying_reloadsWithoutLoadingAnimation() = runTest {
        val view = RecordingSongListView()
        val repository = FakeSongRepository(songs)
        val player = createPlayer(songs.take(1), songRepository = repository, scope = this)

        startPresenter(view, player)

        assertThat(repository.loadCalls).isEqualTo(1)
        assertThat(view.loadingEvents).isEmpty()
        assertThat(view.renderedSongs).containsExactlyElementsIn(songs).inOrder()
    }

    @Test
    fun setPlayer_whenRecreatedOrPlaying_keepsLoadedSongs() = runTest {
        val view = RecordingSongListView()
        val repository = FakeSongRepository(songs)
        val player = createPlayer(songs, songRepository = repository, scope = this)

        startPresenter(view, player, isNewlyOpened = false)
        player.onEngineEvent(EngineEvent.Started)
        startPresenter(view, player, isNewlyOpened = true)

        assertThat(repository.loadCalls).isEqualTo(0)
        assertThat(view.renderedSongs).containsExactlyElementsIn(songs).inOrder()
        assertThat(view.updatedSongState).isEqualTo(songs.first() to true)
    }

    @Test
    fun filterSong_rendersFilteredSongsAndClickPlaysOriginalPosition() = runTest {
        val view = RecordingSongListView()
        val engine = FakePlaybackEngine()
        val player = createPlayer(songs, engine, scope = this)
        val presenter = startPresenter(view, player, isNewlyOpened = false)

        presenter.filterSong("metal")
        advanceUntilIdle()
        presenter.onSongClick(0)

        assertThat(view.renderedSongs).containsExactly(songs[2])
        assertThat(view.songClickCalls).isEqualTo(1)
        assertThat(engine.openedSong).isEqualTo(songs[2])
        assertThat(engine.playCalls).isEqualTo(1)
    }

    @Test
    fun onSongPlay_togglesPlayPause() = runTest {
        val engine = FakePlaybackEngine()
        val player = createPlayer(songs, engine, scope = this)
        val presenter = startPresenter(RecordingSongListView(), player, isNewlyOpened = false)

        presenter.onSongPlay()
        player.onEngineEvent(EngineEvent.Started)
        presenter.onSongPlay()

        assertThat(engine.playCalls).isEqualTo(1)
        assertThat(engine.pauseCalls).isEqualTo(1)
    }

    private fun TestScope.startPresenter(
        view: SongListView,
        player: PlaybackCoordinator,
        isNewlyOpened: Boolean = true,
        initialFilterKey: String = ""
    ): SongListPresenter {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val presenter = SongListPresenter(
            view = view,
            scope = TestScope(dispatcher),
            mainDispatcher = dispatcher
        )
        presenter.setPlayer(player, isNewlyOpened, initialFilterKey)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            player.state.collect { presenter.updateState() }
        }
        advanceUntilIdle()

        return presenter
    }

    private class RecordingSongListView : SongListView {
        val loadingEvents = mutableListOf<String>()
        val renderedSongs = mutableListOf<Song>()
        var updatedSongState: Pair<Song, Boolean>? = null
        var songClickCalls = 0

        override fun showLoading() {
            loadingEvents += "show"
        }

        override fun stopLoading() {
            loadingEvents += "stop"
        }

        override fun renderSongs(songs: List<Song>) {
            renderedSongs.clear()
            renderedSongs += songs
        }

        override fun updateSongState(song: Song, isPlaying: Boolean) {
            updatedSongState = song to isPlaying
        }

        override fun onSongClick() {
            songClickCalls++
        }

        override fun isActive(): Boolean = true

        override fun context(): Context {
            error("Context should not be used in this test")
        }

        override fun showToast(msg: String) = Unit

        override fun showSnackBar(v: View, msg: String) = Unit
    }
}
