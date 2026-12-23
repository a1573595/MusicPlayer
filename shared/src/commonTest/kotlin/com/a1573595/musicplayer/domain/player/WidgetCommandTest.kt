package com.a1573595.musicplayer.domain.player

import com.a1573595.musicplayer.domain.song.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WidgetCommandTest {
    private val songs = listOf(
        Song(id = "1", name = "One", author = "A", duration = 1000),
        Song(id = "2", name = "Two", author = "B", duration = 2000),
        Song(id = "3", name = "Three", author = "C", duration = 3000)
    )
    private val callbacks = RecordingCallbacks()

    @Test
    fun play_beforeAnyReading_playsTheShownSongWithoutPassingTheFirst() = runTest {
        val engine = startingEngine(progress = 12)
        val player = createPlayer(engine)
        val states = mutableListOf<PlaybackState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { player.state.toList(states) }

        assertTrue(player.runWidgetCommand(WidgetCommand.Play, "3"))

        assertEquals(PlaybackState(songs = songs, currentSong = songs[2], isPlaying = true), player.state.value)
        assertEquals(songs[2], engine.openedSong)
        assertEquals(0, engine.progress)
        assertEquals(listOf(null, songs[2]), states.map { it.currentSong }.distinct())
    }

    @Test
    fun pause_beforeAnyReading_showsTheSameSongPaused() = runTest {
        val engine = startingEngine()
        val player = createPlayer(engine)

        assertTrue(player.runWidgetCommand(WidgetCommand.Pause, "2"))

        assertEquals(PlaybackState(songs = songs, currentSong = songs[1]), player.state.value)
        assertEquals(0, engine.playCalls)
    }

    @Test
    fun nextAndPrevious_beforeAnyReading_startFromTheShownSong() = runTest {
        for ((command, shown) in listOf(WidgetCommand.Next to "2", WidgetCommand.Previous to "1")) {
            val player = createPlayer()

            assertTrue(player.runWidgetCommand(command, shown))

            assertEquals(songs[2], player.state.value.currentSong, "$command")
            assertTrue(player.state.value.isPlaying, "$command")
        }
    }

    @Test
    fun openingTheAppDuringTheReading_stillPlaysTheShownSong_andForgetsItAfterwards() = runTest {
        val player = createPlayer(loads = 3, loadDuration = 100)

        val command = async { player.runWidgetCommand(WidgetCommand.Play, "3") }
        advanceTimeBy(50)
        player.reloadSongs()
        advanceTimeBy(100)
        assertFalse(command.isCompleted, "returned before the second reading ended")

        assertTrue(command.await())
        assertEquals(songs[2], player.state.value.currentSong)
        assertTrue(player.state.value.isPlaying)

        player.play(position = 0)
        player.pause()
        player.reloadSongs()
        advanceUntilIdle()
        assertEquals(songs[0], player.state.value.currentSong)
    }

    @Test
    fun shownSongThatIsGone_isReplacedByTheFirst() = runTest {
        for ((command, expected) in listOf(
            WidgetCommand.Play to songs[0],
            WidgetCommand.Next to songs[1],
            WidgetCommand.Previous to songs[2]
        )) {
            for (shown in listOf("gone", null)) {
                val player = createPlayer()

                assertTrue(player.runWidgetCommand(command, shown))

                assertEquals(expected, player.state.value.currentSong, "$command $shown")
                assertTrue(player.state.value.isPlaying, "$command $shown")
            }
        }
    }

    @Test
    fun readingThatFindsNothing_returnsFalseAndReportsNothing() = runTest {
        val engine = startingEngine()
        val player = createPlayer(engine, repository = FakeSongRepository(listOf(emptyList())))

        assertFalse(player.runWidgetCommand(WidgetCommand.Play, "1"))

        assertEquals(PlaybackState(songs = emptyList()), player.state.value)
        assertEquals(0, engine.playCalls)
        assertEquals(0, callbacks.unavailableCalls)
    }

    @Test
    fun songsThatAllFailToOpen_returnTrueBecauseThePlayerReportsThem() = runTest {
        val engine = FakePlaybackEngine(missingSongIds = setOf("1", "2", "3"))
        val player = createPlayer(engine, PlaybackQueue(songs))

        assertTrue(player.runWidgetCommand(WidgetCommand.Play, "1"))

        assertEquals(PlaybackState(songs = emptyList()), player.state.value)
        assertEquals(1, callbacks.unavailableCalls)
        assertEquals(0, currentTime)
    }

    @Test
    fun nextTwice_skipsTwoSongsAfterOneReading() = runTest {
        for (millisBetween in listOf(0L, 50L)) {
            val repository = FakeSongRepository(List(2) { songs }, duration = 100)
            val player = createPlayer(repository = repository)

            launch { player.runWidgetCommand(WidgetCommand.Next, "1") }
            advanceTimeBy(millisBetween)
            launch { player.runWidgetCommand(WidgetCommand.Next, "1") }
            advanceUntilIdle()

            assertEquals(songs[2], player.state.value.currentSong, "$millisBetween ms between")
            assertEquals(1, repository.calls, "$millisBetween ms between")
        }
    }

    @Test
    fun play_whilePlaying_changesNothing() = runTest {
        val engine = startingEngine()
        val player = createPlayer(engine, PlaybackQueue(songs))
        player.play()
        engine.progress = 30

        assertTrue(player.runWidgetCommand(WidgetCommand.Play, "1"))

        assertTrue(player.state.value.isPlaying)
        assertEquals(1, engine.playCalls)
        assertEquals(30, engine.progress)
    }

    @Test
    fun pause_whilePlaying_pauses() = runTest {
        val engine = startingEngine()
        val player = createPlayer(engine, PlaybackQueue(songs))
        player.play()

        assertTrue(player.runWidgetCommand(WidgetCommand.Pause, "1"))

        assertFalse(player.state.value.isPlaying)
        assertEquals(1, engine.pauseCalls)
    }

    @Test
    fun playbackThatDoesNotStart_isPausedAfterFiveSeconds() = runTest {
        val engine = FakePlaybackEngine()
        val player = createPlayer(engine, PlaybackQueue(songs))

        assertTrue(player.runWidgetCommand(WidgetCommand.Play, "1"))

        assertEquals(5_000, currentTime)
        assertEquals(1, engine.playCalls)
        assertEquals(1, engine.pauseCalls)
    }

    @Test
    fun callerWithoutADispatcher_isServedWhereThePlayerRuns() = runTest {
        val engine = FakePlaybackEngine()
        val player = createPlayer(engine, PlaybackQueue(songs))

        val command = launch(Dispatchers.Unconfined) { player.runWidgetCommand(WidgetCommand.Play, "1") }
        advanceTimeBy(5_000)
        runCurrent()

        assertTrue(command.isCompleted, "waits on another clock, so it would resume on another thread")
        assertEquals(1, engine.pauseCalls)
    }

    private lateinit var player: PlaybackCoordinator

    private fun startingEngine(progress: Int = 0) =
        FakePlaybackEngine(progress) { player.onEngineEvent(EngineEvent.Started) }

    private fun TestScope.createPlayer(
        engine: FakePlaybackEngine = startingEngine(),
        queue: PlaybackQueue = PlaybackQueue(),
        loads: Int = 1,
        loadDuration: Long = 0,
        repository: FakeSongRepository = FakeSongRepository(List(loads) { songs }, loadDuration)
    ) = PlaybackCoordinator(
        queue = queue,
        engine = engine,
        songRepository = repository,
        scope = this,
        onPlaybackStart = callbacks::onPlaybackStart,
        onPlaybackUnavailable = callbacks::onPlaybackUnavailable
    ).also { player = it }
}
