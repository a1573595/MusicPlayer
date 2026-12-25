package com.a1573595.musicplayer.domain.player

import com.a1573595.musicplayer.domain.song.Song
import com.a1573595.musicplayer.domain.song.SongRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

/** Not thread-safe: call it, and run [scope], on the main thread only. */
class PlaybackCoordinator(
    private val queue: PlaybackQueue,
    private val engine: PlaybackEngine,
    private val songRepository: SongRepository,
    internal val scope: CoroutineScope,
    private val onPlaybackStart: () -> Unit,
    private val onPlaybackUnavailable: () -> Unit
) {
    private var isLoaded = queue.songs().isNotEmpty()
    private var isLoading = false
    private var isPlaying = false
    private var loadJob: Job? = null
    private var songIdToSelect: String? = null
    internal val widgetCommands = Mutex()

    private val _state = MutableStateFlow(createState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    fun progress(): Int = engine.progress

    fun play(position: Int = queue.currentIndex) {
        val previousIndex = queue.currentIndex
        queue.play(position)

        if (queue.currentIndex != previousIndex) {
            engine.progress = 0
        }

        playCurrentSong()
    }

    fun pause() {
        isPlaying = false
        engine.pause()
        publishState()
    }

    fun togglePlay() {
        if (isPlaying) pause() else play()
    }

    fun seekTo(progress: Int) {
        if (isPlaying) {
            engine.seekTo(progress)
        } else {
            engine.progress = progress
            play()
        }
    }

    fun skipToNext() = skip { queue.next() }

    fun skipToPrevious() = skip { queue.previous() }

    fun toggleRepeat() {
        queue.isRepeat = !queue.isRepeat
        publishState()
    }

    fun toggleRandom() {
        queue.isRandom = !queue.isRandom
        publishState()
    }

    fun addIfAbsent(song: Song): Boolean = queue.addIfAbsent(song).also { publishState() }

    fun reloadSongs() {
        loadJob?.cancel()
        isLoading = true
        publishState()

        loadJob = scope.launch {
            val songs = songRepository.loadSongs()
            isLoaded = true
            isLoading = false
            replaceSongs(songs)
        }
    }

    /** Makes this song the current one when a reading finishes, even if [reloadSongs] restarts it before that. */
    fun reloadSongs(selectedId: String?) {
        songIdToSelect = selectedId
        reloadSongs()
    }

    fun onEngineEvent(event: EngineEvent) {
        when (event) {
            EngineEvent.Completed -> {
                engine.progress = 0

                if (queue.isRepeat) play() else skipToNext()
            }

            EngineEvent.Started -> {
                isPlaying = true
                publishState()
            }

            EngineEvent.Paused, EngineEvent.Stopped -> {
                isPlaying = false
                publishState()
            }

            EngineEvent.Failed -> {
                removeCurrentSong()
                playCurrentSong()
            }
        }
    }

    private fun replaceSongs(songs: List<Song>) {
        val previousSong = queue.currentSong()
        queue.replaceSongs(songs)
        songIdToSelect?.let(queue::select)
        songIdToSelect = null

        if (queue.currentSong()?.id != previousSong?.id) {
            if (isPlaying) {
                engine.progress = 0
                playCurrentSong()
            } else {
                engine.pause()
                engine.progress = 0
            }
        }
        publishState()
    }

    private fun skip(select: () -> Unit) {
        select()
        engine.progress = 0
        playCurrentSong()
    }

    private fun playCurrentSong() {
        while (queue.currentSong()?.let(engine::open) == false) {
            removeCurrentSong()
        }

        if (queue.currentSong() == null) {
            notifyPlaybackUnavailable()
            return
        }

        publishState()
        onPlaybackStart()

        if (!engine.play()) {
            notifyPlaybackUnavailable()
        }
    }

    private fun removeCurrentSong() {
        queue.removeCurrent()
        engine.progress = 0
    }

    private fun notifyPlaybackUnavailable() {
        isPlaying = false
        engine.pause()
        engine.progress = 0
        publishState()
        onPlaybackUnavailable()
    }

    private fun createState() = PlaybackState(
        songs = if (isLoaded) queue.songs() else null,
        isLoading = isLoading,
        currentSong = queue.currentSong(),
        isPlaying = isPlaying,
        isRepeat = queue.isRepeat,
        isRandom = queue.isRandom
    )

    private fun publishState() {
        _state.value = createState()
    }
}
