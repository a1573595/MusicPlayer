package com.a1573595.musicplayer.domain.player

import com.a1573595.musicplayer.domain.song.Song
import com.a1573595.musicplayer.domain.song.SongRepository
import kotlinx.coroutines.delay

internal class RecordingCallbacks {
    var startPlaybackCalls = 0
        private set
    var unavailableCalls = 0
        private set

    fun onPlaybackStart() {
        startPlaybackCalls++
    }

    fun onPlaybackUnavailable() {
        unavailableCalls++
    }
}

/** @param duration how long each reading takes, in milliseconds. */
internal class FakeSongRepository(loads: List<List<Song>>, private val duration: Long = 0) : SongRepository {
    private val remainingLoads = ArrayDeque(loads)
    var calls = 0
        private set

    override suspend fun loadSongs(): List<Song> {
        calls++
        val songs = remainingLoads.removeFirst()
        delay(duration)
        return songs
    }
}

internal class FakePlaybackEngine(
    override var progress: Int = 0,
    private val canPlay: Boolean = true,
    var missingSongIds: Set<String> = emptySet(),
    private val positionAtPause: Int? = null,
    private val onPlay: () -> Unit = {}
) : PlaybackEngine {
    var openedSong: Song? = null
        private set
    var openCalls = 0
        private set
    var playCalls = 0
        private set
    var pauseCalls = 0
        private set
    var seekCalls = 0
        private set
    var seekProgress: Int? = null
        private set

    override fun open(song: Song): Boolean {
        openCalls++
        openedSong = song.takeUnless { it.id in missingSongIds }
        return openedSong != null
    }

    override fun play(): Boolean {
        playCalls++
        onPlay()
        return canPlay
    }

    override fun seekTo(progress: Int) {
        seekCalls++
        seekProgress = progress
    }

    override fun pause() {
        pauseCalls++
        if (positionAtPause != null) progress = positionAtPause
    }
}
