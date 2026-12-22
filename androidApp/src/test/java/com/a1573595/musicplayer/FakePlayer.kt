package com.a1573595.musicplayer

import com.a1573595.musicplayer.domain.player.PlaybackCoordinator
import com.a1573595.musicplayer.domain.player.PlaybackEngine
import com.a1573595.musicplayer.domain.player.PlaybackQueue
import com.a1573595.musicplayer.domain.song.Song
import com.a1573595.musicplayer.domain.song.SongRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope

fun createPlayer(
    songs: List<Song> = emptyList(),
    engine: PlaybackEngine = FakePlaybackEngine(),
    songRepository: SongRepository = FakeSongRepository(),
    scope: CoroutineScope = TestScope()
) = PlaybackCoordinator(
    queue = PlaybackQueue(songs),
    engine = engine,
    songRepository = songRepository,
    scope = scope,
    onPlaybackStart = {},
    onPlaybackUnavailable = {}
)

class FakeSongRepository(private val songs: List<Song> = emptyList()) : SongRepository {
    var loadCalls = 0
        private set

    override suspend fun loadSongs(): List<Song> {
        loadCalls++
        return songs
    }
}

class FakePlaybackEngine(override var progress: Int = 0) : PlaybackEngine {
    var openedSong: Song? = null
        private set
    var playCalls = 0
        private set
    var pauseCalls = 0
        private set
    var seekProgress: Int? = null
        private set

    override fun open(song: Song): Boolean {
        openedSong = song
        return true
    }

    override fun play(): Boolean {
        playCalls++
        return true
    }

    override fun seekTo(progress: Int) {
        seekProgress = progress
    }

    override fun pause() {
        pauseCalls++
    }
}
