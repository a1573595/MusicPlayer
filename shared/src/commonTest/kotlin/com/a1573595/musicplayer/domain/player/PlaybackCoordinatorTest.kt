package com.a1573595.musicplayer.domain.player

import com.a1573595.musicplayer.domain.song.Song
import com.a1573595.musicplayer.domain.song.SongRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackCoordinatorTest {
    private val songs = listOf(
        Song(id = "1", name = "One", author = "A", duration = 1000),
        Song(id = "2", name = "Two", author = "B", duration = 2000),
        Song(id = "3", name = "Three", author = "C", duration = 3000)
    )
    private val fourthSong = Song(id = "4", name = "Four", author = "D", duration = 4000)

    @Test
    fun play_withEmptyQueue_reportsUnavailable() {
        val engine = FakePlaybackEngine()
        val callbacks = RecordingCallbacks()
        val coordinator = createCoordinator(engine = engine, callbacks = callbacks)

        coordinator.play()

        assertEquals(1, callbacks.unavailableCalls)
        assertEquals(0, engine.progress)
        assertEquals(0, engine.playCalls)
    }

    @Test
    fun play_withSong_startsPlaybackAndDelegatesToEngine() {
        val engine = FakePlaybackEngine(progress = 12)
        val callbacks = RecordingCallbacks()
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs, currentIndex = 0),
            engine = engine,
            callbacks = callbacks
        )

        coordinator.play(position = 1)

        assertEquals(songs[1], coordinator.state.value.currentSong)
        assertEquals(0, engine.progress)
        assertEquals(1, engine.playCalls)
        assertEquals(1, callbacks.startPlaybackCalls)
        assertEquals(0, callbacks.unavailableCalls)
    }

    @Test
    fun play_samePositionDoesNotResetProgress() {
        val engine = FakePlaybackEngine(progress = 12)
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs, currentIndex = 1),
            engine = engine
        )

        coordinator.play(position = 1)

        assertEquals(12, engine.progress)
        assertEquals(1, engine.playCalls)
    }

    @Test
    fun skipToNext_advancesQueueAndResetsProgress() {
        val engine = FakePlaybackEngine(progress = 12)
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs, currentIndex = 0),
            engine = engine
        )

        coordinator.skipToNext()

        assertEquals(songs[1], coordinator.state.value.currentSong)
        assertEquals(0, engine.progress)
        assertEquals(1, engine.playCalls)
    }

    @Test
    fun skipToPrevious_wrapsQueueAndResetsProgress() {
        val engine = FakePlaybackEngine(progress = 12)
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs, currentIndex = 0),
            engine = engine
        )

        coordinator.skipToPrevious()

        assertEquals(songs[2], coordinator.state.value.currentSong)
        assertEquals(0, engine.progress)
        assertEquals(1, engine.playCalls)
    }

    @Test
    fun seekTo_whenPlayingDelegatesToEngine() {
        val engine = FakePlaybackEngine()
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs),
            engine = engine
        )
        coordinator.onEngineEvent(EngineEvent.Started)

        coordinator.seekTo(42)

        assertEquals(1, engine.seekCalls)
        assertEquals(42, engine.seekProgress)
    }

    @Test
    fun seekTo_whenPausedStoresProgressAndStartsPlayback() {
        val engine = FakePlaybackEngine()
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs),
            engine = engine
        )

        coordinator.seekTo(42)

        assertEquals(42, engine.progress)
        assertEquals(1, engine.playCalls)
    }

    @Test
    fun pause_clearsPlayingStateAndDelegatesToEngine() {
        val engine = FakePlaybackEngine()
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs),
            engine = engine
        )
        coordinator.onEngineEvent(EngineEvent.Started)

        coordinator.pause()

        assertFalse(coordinator.state.value.isPlaying)
        assertEquals(1, engine.pauseCalls)
    }

    @Test
    fun togglePlay_playsWhenPausedAndPausesWhenPlaying() {
        val engine = FakePlaybackEngine()
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs),
            engine = engine
        )

        coordinator.togglePlay()
        coordinator.onEngineEvent(EngineEvent.Started)
        coordinator.togglePlay()

        assertEquals(1, engine.playCalls)
        assertEquals(1, engine.pauseCalls)
    }

    @Test
    fun enginePlayPauseEvents_updateState() {
        val coordinator = createCoordinator()

        coordinator.onEngineEvent(EngineEvent.Started)
        assertTrue(coordinator.state.value.isPlaying)

        coordinator.onEngineEvent(EngineEvent.Paused)
        assertFalse(coordinator.state.value.isPlaying)
    }

    @Test
    fun engineStopped_stopsOnTheSameSong() {
        val engine = FakePlaybackEngine()
        val callbacks = RecordingCallbacks()
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs, currentIndex = 1),
            engine = engine,
            callbacks = callbacks
        )
        coordinator.onEngineEvent(EngineEvent.Started)

        coordinator.onEngineEvent(EngineEvent.Stopped)

        assertEquals(PlaybackState(songs = songs, currentSong = songs[1]), coordinator.state.value)
        assertEquals(0, engine.playCalls)
        assertEquals(0, callbacks.unavailableCalls)
    }

    @Test
    fun initialState_hasNothingLoadedAndEverythingOff() {
        assertEquals(PlaybackState(), createCoordinator().state.value)
    }

    @Test
    fun repeatRandomAndPlaying_changeIndependently() {
        val coordinator = createCoordinator(queue = PlaybackQueue(songs = songs))
        val initial = PlaybackState(songs = songs, currentSong = songs[0])

        coordinator.toggleRepeat()
        assertEquals(initial.copy(isRepeat = true), coordinator.state.value)

        coordinator.toggleRandom()
        assertEquals(initial.copy(isRepeat = true, isRandom = true), coordinator.state.value)

        coordinator.onEngineEvent(EngineEvent.Started)
        coordinator.toggleRepeat()
        assertEquals(initial.copy(isPlaying = true, isRandom = true), coordinator.state.value)

        coordinator.toggleRandom()
        assertEquals(initial.copy(isPlaying = true), coordinator.state.value)
    }

    @Test
    fun complete_withRepeatReplaysCurrentSong() {
        val engine = FakePlaybackEngine(progress = 12)
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs, currentIndex = 1, isRepeat = true),
            engine = engine
        )

        coordinator.onEngineEvent(EngineEvent.Completed)

        assertEquals(songs[1], coordinator.state.value.currentSong)
        assertEquals(0, engine.progress)
        assertEquals(1, engine.playCalls)
    }

    @Test
    fun complete_withoutRepeatPlaysNextSong() {
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs, currentIndex = 1)
        )

        coordinator.onEngineEvent(EngineEvent.Completed)

        assertEquals(songs[2], coordinator.state.value.currentSong)
    }

    @Test
    fun complete_changesSongWithoutReportingAPause() = runTest {
        val coordinator = createCoordinator(queue = PlaybackQueue(songs = songs))
        coordinator.onEngineEvent(EngineEvent.Started)
        val states = mutableListOf<PlaybackState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            coordinator.state.toList(states)
        }

        coordinator.onEngineEvent(EngineEvent.Completed)
        coordinator.onEngineEvent(EngineEvent.Started)

        val playing = PlaybackState(songs = songs, currentSong = songs[0], isPlaying = true)
        assertEquals(listOf(playing, playing.copy(currentSong = songs[1])), states)
    }

    @Test
    fun play_whenAudioCannotOpen_removesCurrentAndTriesNextSong() {
        val engine = FakePlaybackEngine(missingSongIds = setOf("1"))
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs, currentIndex = 0),
            engine = engine
        )

        coordinator.play()

        assertEquals(listOf(songs[1], songs[2]), coordinator.state.value.songs)
        assertEquals(songs[1], coordinator.state.value.currentSong)
        assertEquals(1, engine.playCalls)
    }

    @Test
    fun play_whenAudioCannotOpen_startsNextSongFromTheBeginning() {
        val engine = FakePlaybackEngine(progress = 30, missingSongIds = setOf("1"))
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs, currentIndex = 0),
            engine = engine
        )

        coordinator.play()

        assertEquals(songs[1], engine.openedSong)
        assertEquals(0, engine.progress)
    }

    @Test
    fun play_whenNothingCanOpen_reportsUnavailableOnce() {
        val engine = FakePlaybackEngine(missingSongIds = setOf("1", "2", "3"))
        val callbacks = RecordingCallbacks()
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs),
            engine = engine,
            callbacks = callbacks
        )

        coordinator.play()

        assertEquals(PlaybackState(songs = emptyList()), coordinator.state.value)
        assertEquals(0, callbacks.startPlaybackCalls)
        assertEquals(1, callbacks.unavailableCalls)
    }

    @Test
    fun play_whenOpenedSongCannotPlay_stopsAndReportsUnavailable() {
        val callbacks = RecordingCallbacks()
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs),
            engine = FakePlaybackEngine(progress = 12, canPlay = false),
            callbacks = callbacks
        )

        coordinator.play()

        assertEquals(PlaybackState(songs = songs, currentSong = songs[0]), coordinator.state.value)
        assertEquals(0, coordinator.progress())
        assertEquals(1, callbacks.unavailableCalls)
    }

    @Test
    fun engineFailed_removesSongAndPlaysNextFromTheBeginning() {
        val engine = FakePlaybackEngine(missingSongIds = setOf("1"))
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs),
            engine = engine
        )
        coordinator.play()
        engine.progress = 5

        coordinator.onEngineEvent(EngineEvent.Failed)

        assertEquals(songs[2], engine.openedSong)
        assertEquals(0, engine.progress)
        assertEquals(2, engine.playCalls)
        assertEquals(listOf(songs[2]), coordinator.state.value.songs)
    }

    @Test
    fun engineFailed_forEverySong_reportsUnavailableOnce() {
        val callbacks = RecordingCallbacks()
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs),
            callbacks = callbacks
        )
        coordinator.play()

        repeat(songs.size) { coordinator.onEngineEvent(EngineEvent.Failed) }

        assertEquals(PlaybackState(songs = emptyList()), coordinator.state.value)
        assertEquals(1, callbacks.unavailableCalls)
    }

    @Test
    fun addIfAbsent_appendsNewSongToState() {
        val coordinator = createCoordinator(queue = PlaybackQueue(songs = songs))

        assertTrue(coordinator.addIfAbsent(fourthSong))
        assertFalse(coordinator.addIfAbsent(fourthSong))

        assertEquals(songs + fourthSong, coordinator.state.value.songs)
    }

    @Test
    fun reloadSongs_reportsLoadingThenSongs() = runTest {
        val coordinator = createCoordinator(loads = listOf(songs))

        coordinator.reloadSongs()
        assertEquals(PlaybackState(isLoading = true), coordinator.state.value)

        advanceUntilIdle()
        assertEquals(PlaybackState(songs = songs, currentSong = songs[0]), coordinator.state.value)
    }

    @Test
    fun reloadSongs_withNothingFound_isLoadedAndEmpty() = runTest {
        val callbacks = RecordingCallbacks()
        val coordinator = createCoordinator(loads = listOf(emptyList()), callbacks = callbacks)

        coordinator.reloadSongs()
        advanceUntilIdle()

        assertEquals(PlaybackState(songs = emptyList()), coordinator.state.value)
        assertEquals(0, callbacks.unavailableCalls)
    }

    @Test
    fun reloadSongs_keepsPlayingCurrentSongWhenItRemains() = runTest {
        val engine = FakePlaybackEngine()
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs, currentIndex = 1),
            engine = engine,
            loads = listOf(listOf(songs[1], songs[2]))
        )
        coordinator.play()
        coordinator.onEngineEvent(EngineEvent.Started)
        engine.progress = 30

        coordinator.reloadSongs()
        advanceUntilIdle()

        assertEquals(songs[1], coordinator.state.value.currentSong)
        assertTrue(coordinator.state.value.isPlaying)
        assertEquals(30, engine.progress)
        assertEquals(1, engine.playCalls)

        coordinator.skipToNext()
        assertEquals(songs[2], coordinator.state.value.currentSong)
    }

    @Test
    fun reloadSongs_whilePlayingARemovedSong_playsTheNextRemainingOne() = runTest {
        val engine = FakePlaybackEngine()
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs + fourthSong, currentIndex = 2),
            engine = engine,
            loads = listOf(listOf(songs[1], fourthSong))
        )
        coordinator.play()
        coordinator.onEngineEvent(EngineEvent.Started)
        engine.progress = 30

        coordinator.reloadSongs()
        advanceUntilIdle()

        assertEquals(fourthSong, coordinator.state.value.currentSong)
        assertEquals(fourthSong, engine.openedSong)
        assertEquals(0, engine.progress)
        assertEquals(2, engine.playCalls)
    }

    @Test
    fun reloadSongs_whilePausedOnARemovedSong_staysPausedAtTheBeginning() = runTest {
        val engine = FakePlaybackEngine(progress = 30)
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = songs, currentIndex = 1),
            engine = engine,
            loads = listOf(listOf(songs[0], songs[2]))
        )

        coordinator.reloadSongs()
        advanceUntilIdle()

        assertEquals(songs[2], coordinator.state.value.currentSong)
        assertFalse(coordinator.state.value.isPlaying)
        assertEquals(0, engine.progress)
        assertEquals(0, engine.playCalls)
    }

    @Test
    fun reloadSongs_whenPlayingAndNothingRemains_stopsAndReportsOnce() = runTest {
        val engine = FakePlaybackEngine()
        val callbacks = RecordingCallbacks()
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = listOf(songs[0])),
            engine = engine,
            callbacks = callbacks,
            loads = listOf(emptyList(), emptyList())
        )
        coordinator.play()
        coordinator.onEngineEvent(EngineEvent.Started)

        coordinator.reloadSongs()
        advanceUntilIdle()
        coordinator.reloadSongs()
        advanceUntilIdle()

        assertEquals(PlaybackState(songs = emptyList()), coordinator.state.value)
        assertEquals(1, engine.pauseCalls)
        assertEquals(1, callbacks.unavailableCalls)
    }

    @Test
    fun reloadSongs_whenPausedAndNothingRemains_reportsNothing() = runTest {
        val callbacks = RecordingCallbacks()
        val coordinator = createCoordinator(
            queue = PlaybackQueue(songs = listOf(songs[0])),
            callbacks = callbacks,
            loads = listOf(emptyList())
        )

        coordinator.reloadSongs()
        advanceUntilIdle()

        assertNull(coordinator.state.value.currentSong)
        assertEquals(0, callbacks.unavailableCalls)
    }

    @Test
    fun reloadSongs_whenOverlapping_onlyTheLastResultApplies() = runTest {
        val loads = ArrayDeque(listOf(200L to songs.take(1), 50L to songs.take(2)))
        val coordinator = createCoordinator(
            songRepository = object : SongRepository {
                override suspend fun loadSongs(): List<Song> {
                    val (duration, result) = loads.removeFirst()
                    delay(duration)
                    return result
                }
            }
        )

        coordinator.reloadSongs()
        runCurrent()
        coordinator.reloadSongs()
        advanceUntilIdle()

        assertEquals(songs.take(2), coordinator.state.value.songs)
        assertFalse(coordinator.state.value.isLoading)
    }

    private fun TestScope.createCoordinator(
        queue: PlaybackQueue = PlaybackQueue(),
        engine: FakePlaybackEngine = FakePlaybackEngine(),
        callbacks: RecordingCallbacks = RecordingCallbacks(),
        loads: List<List<Song>> = emptyList(),
        songRepository: SongRepository = FakeSongRepository(loads)
    ) = createCoordinator(queue, engine, callbacks, songRepository, this)

    private fun createCoordinator(
        queue: PlaybackQueue = PlaybackQueue(),
        engine: FakePlaybackEngine = FakePlaybackEngine(),
        callbacks: RecordingCallbacks = RecordingCallbacks(),
        songRepository: SongRepository = FakeSongRepository(emptyList()),
        scope: CoroutineScope = TestScope()
    ) = PlaybackCoordinator(
        queue = queue,
        engine = engine,
        songRepository = songRepository,
        scope = scope,
        onPlaybackStart = callbacks::onPlaybackStart,
        onPlaybackUnavailable = callbacks::onPlaybackUnavailable
    )

    private class RecordingCallbacks {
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

    private class FakeSongRepository(loads: List<List<Song>>) : SongRepository {
        private val remainingLoads = ArrayDeque(loads)

        override suspend fun loadSongs(): List<Song> = remainingLoads.removeFirst()
    }

    private class FakePlaybackEngine(
        override var progress: Int = 0,
        private val canPlay: Boolean = true,
        private val missingSongIds: Set<String> = emptySet()
    ) : PlaybackEngine {
        var openedSong: Song? = null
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
            openedSong = song.takeUnless { it.id in missingSongIds }
            return openedSong != null
        }

        override fun play(): Boolean {
            playCalls++
            return canPlay
        }

        override fun seekTo(progress: Int) {
            seekCalls++
            seekProgress = progress
        }

        override fun pause() {
            pauseCalls++
        }
    }
}
