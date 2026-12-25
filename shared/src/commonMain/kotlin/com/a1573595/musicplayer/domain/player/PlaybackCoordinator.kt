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
import kotlinx.coroutines.yield

/** Opening one took 10 ms on a busy Android 7 emulator, and the main thread should be free every 100 ms. */
private const val SongsPerTurn = 5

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

    /** Looks for a song that can be opened. Until it ends, the state keeps the song and the list from before. */
    private var searchJob: Job? = null
    private var isSearchPaused = false
    internal val isSearching get() = searchJob != null
    internal val widgetCommands = Mutex()

    private val _state = MutableStateFlow(createState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    fun progress(): Int = engine.progress

    fun play() = playCurrentSong()

    fun play(position: Int) {
        val previousIndex = queue.currentIndex
        if (isSearching) {
            // The position is one in the shown list, which still has the songs that could not be opened.
            state.value.songs?.getOrNull(position)?.let { queue.select(it.id) }
        } else {
            queue.play(position)
        }

        if (queue.currentIndex != previousIndex) {
            engine.progress = 0
        }

        playCurrentSong()
    }

    fun pause() {
        val wasSearching = stopSearch(isPause = true)
        isPlaying = false
        engine.pause()
        if (wasSearching) engine.progress = 0
        publishState()
    }

    fun togglePlay() {
        if (isPlaying) pause() else play()
    }

    fun seekTo(progress: Int) {
        if (isPlaying) {
            engine.seekTo(progress)
        } else if (!isSearching) {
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
        // Then it was the song before that ended, and the next one is being searched for already.
        if (isSearching && event in listOf(EngineEvent.Completed, EngineEvent.Stopped, EngineEvent.Failed)) return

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
                if (stopSearch(isPause = true)) engine.progress = 0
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
        val wasSearching = stopSearch()
        val previousSong = queue.currentSong()
        queue.replaceSongs(songs)
        songIdToSelect?.let(queue::select)
        songIdToSelect = null

        if (wasSearching || queue.currentSong()?.id != previousSong?.id) {
            if (wasSearching || isPlaying) {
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

    /** Decides at once in most cases. When many songs cannot be opened, it goes on in [searchJob]. */
    private fun playCurrentSong() {
        if (stopSearch()) engine.progress = 0
        isSearchPaused = false
        if (playFirstOfNextSongs()) return

        // Android only lets the app start its service now, because it can be in the background when a song is found.
        onPlaybackStart()
        searchJob = scope.launch {
            do {
                yield()
                engine.progress = 0
            } while (!playFirstOfNextSongs())
        }
    }

    /** Returns false when none of the next [SongsPerTurn] songs can be opened and there are more. */
    private fun playFirstOfNextSongs(): Boolean {
        var removed = 0
        while (queue.currentSong()?.let(engine::open) == false) {
            removeCurrentSong()
            if (++removed >= SongsPerTurn && queue.currentSong() != null) return false
        }

        searchJob = null
        playOpenedSong()
        return true
    }

    /** Leaves the queue without the songs that could not be opened, and does not publish that. */
    private fun stopSearch(isPause: Boolean = false): Boolean {
        val job = searchJob ?: return false
        searchJob = null
        isSearchPaused = isPause
        job.cancel()
        return true
    }

    /** Returns false when the search was paused, and at once when there is none. */
    suspend fun awaitSearch(): Boolean {
        if (searchJob == null) return true

        while (true) (searchJob ?: break).join()
        return !isSearchPaused
    }

    private fun playOpenedSong() {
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
        val shown = _state.value
        val state = createState()
        _state.value = if (isSearching) state.copy(songs = shown.songs, currentSong = shown.currentSong) else state
    }
}
