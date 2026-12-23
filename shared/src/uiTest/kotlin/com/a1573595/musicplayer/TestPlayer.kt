package com.a1573595.musicplayer

import com.a1573595.musicplayer.domain.player.EngineEvent
import com.a1573595.musicplayer.domain.player.PlaybackCoordinator
import com.a1573595.musicplayer.domain.player.PlaybackEngine
import com.a1573595.musicplayer.domain.player.PlaybackQueue
import com.a1573595.musicplayer.domain.song.Song
import com.a1573595.musicplayer.domain.song.SongRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/** The real player on top of an engine that starts at once and a library the test controls. */
internal class TestPlayer(songs: List<Song>? = testSongs(3)) {
    private var library = CompletableDeferred<List<Song>>()

    /** How often the songs were read. */
    var loads = 0
        private set

    val engine = TestEngine { player.onEngineEvent(it) }

    val player: PlaybackCoordinator = PlaybackCoordinator(
        queue = PlaybackQueue(),
        engine = engine,
        songRepository = object : SongRepository {
            override suspend fun loadSongs(): List<Song> {
                loads++
                return library.await()
            }
        },
        scope = CoroutineScope(Dispatchers.Unconfined),
        onPlaybackStart = {},
        onPlaybackUnavailable = {}
    )

    val currentName get() = player.state.value.currentSong?.name
    val isPlaying get() = player.state.value.isPlaying

    init {
        if (songs != null) reload(songs)
    }

    fun startLoading() {
        library = CompletableDeferred()
        player.reloadSongs()
    }

    fun finishLoading(songs: List<Song>) {
        library.complete(songs)
    }

    fun reload(songs: List<Song>) {
        startLoading()
        finishLoading(songs)
    }
}

internal class TestEngine(private val onEvent: (EngineEvent) -> Unit) : PlaybackEngine {
    /** How often the app asked for the position. */
    var progressReads = 0
        private set

    override var progress = 0
        get() = field.also { progressReads++ }

    override fun open(song: Song) = true

    override fun play(): Boolean {
        onEvent(EngineEvent.Started)
        return true
    }

    override fun seekTo(progress: Int) {
        this.progress = progress
    }

    override fun pause() = Unit
}

internal fun testSong(number: Int, name: String = "Song $number", author: String = "Artist $number") =
    Song(id = "file:$number", name = name, author = author, duration = 60_000L + number * 1_000L)

internal fun testSongs(count: Int): List<Song> = (1..count).map { testSong(it) }
