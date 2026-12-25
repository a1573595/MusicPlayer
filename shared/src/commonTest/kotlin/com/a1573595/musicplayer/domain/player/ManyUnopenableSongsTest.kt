package com.a1573595.musicplayer.domain.player

import com.a1573595.musicplayer.domain.song.Song
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The first and the last song can be opened, and none of the others. */
@OptIn(ExperimentalCoroutinesApi::class)
class ManyUnopenableSongsTest {
    private val songs = (0 until 2_000).map { Song(id = "$it", name = "Song $it", author = "", duration = 60_000) }
    private val callbacks = RecordingCallbacks()
    private val states = mutableListOf<PlaybackState>()
    private lateinit var player: PlaybackCoordinator
    private lateinit var engine: FakePlaybackEngine
    private var onPlay: () -> Unit = { player.onEngineEvent(EngineEvent.Started) }

    @Test
    fun otherWorkRunsInBetween_andTheListChangesOnce() = playerTest(currentIndex = 1) {
        var mostAtOnce = 0
        backgroundScope.launch {
            while (true) {
                val before = engine.openCalls
                yield()
                mostAtOnce = maxOf(mostAtOnce, engine.openCalls - before)
            }
        }

        player.play()
        assertTrue(engine.openCalls <= 10, "${engine.openCalls} songs before play() returned")
        advanceUntilIdle()

        assertTrue(mostAtOnce <= 10, "$mostAtOnce songs at once")
        assertEquals(songs.last(), engine.openedSong)
        assertEquals(1, engine.playCalls)
        assertEquals(0, engine.progress)
        val found = PlaybackState(songs = listOf(songs.first(), songs.last()), currentSong = songs.last())
        assertEquals(
            listOf(PlaybackState(songs = songs, currentSong = songs[1]), found, found.copy(isPlaying = true)),
            states
        )
    }

    @Test
    fun whenNoneOpens_itIsReportedOnce_andTheListIsEmpty() =
        playerTest(currentIndex = 1, missingSongIds = songs.map { it.id }.toSet()) {
            player.play()
            assertEquals(0, callbacks.unavailableCalls)
            advanceUntilIdle()

            assertEquals(PlaybackState(songs = emptyList()), states.last())
            assertEquals(2, states.size)
            assertEquals(1, callbacks.unavailableCalls)
            assertEquals(0, engine.playCalls)
        }

    @Test
    fun theEngineFails_andTheNextSongsCannotBeOpened() = playerTest(currentIndex = 1, missingSongIds = emptySet()) {
        player.play()
        engine.missingSongIds = unopenableIds

        player.onEngineEvent(EngineEvent.Failed)
        assertTrue(engine.openCalls <= 10)
        advanceUntilIdle()

        assertEquals(songs.last(), player.state.value.currentSong)
        assertTrue(player.state.value.isPlaying)
    }

    @Test
    fun pause_endsTheSearch_andTheNextPlayStartsAtTheBeginning() = playerTest {
        player.play()
        whileSearching { player.skipToNext() to { player.pause() } }

        val opened = engine.openCalls
        assertFalse(player.state.value.isPlaying)
        assertTrue(opened < 100, "$opened")
        assertEquals(1, engine.playCalls)
        assertEquals(0, engine.progress)
        assertEquals(player.state.value.songs!![1], player.state.value.currentSong)

        player.play()
        advanceUntilIdle()
        assertEquals(songs.last(), player.state.value.currentSong)
        assertEquals(0, engine.progress)
    }

    @Test
    fun anotherSong_isTheOneThatWasTappedInTheShownList() = playerTest {
        engine.missingSongIds = unopenableIds - "1500"
        player.play()
        whileSearching { player.skipToNext() to { player.play(position = 1_500) } }

        assertEquals(songs[1_500], player.state.value.currentSong)
        assertEquals(songs[1_500], engine.openedSong)
        assertEquals(2, engine.playCalls)
        assertTrue(engine.openCalls < 100, "${engine.openCalls}")
    }

    @Test
    fun previous_goesBackAtOnce() = playerTest(currentIndex = 1) {
        whileSearching { player.play() to { player.skipToPrevious() } }

        assertEquals(songs.first(), player.state.value.currentSong)
        assertEquals(1, engine.playCalls)
        assertTrue(engine.openCalls < 100, "${engine.openCalls}")
    }

    @Test
    fun newList_isSearchedInsteadOfTheOldOne() {
        val newList = songs.take(1_000) + songs.last()
        for (songsAreBack in listOf(false, true)) {
            playerTest(currentIndex = 1, loads = listOf(newList)) {
                whileSearching {
                    player.play() to {
                        if (songsAreBack) engine.missingSongIds = emptySet()
                        player.reloadSongs()
                    }
                }

                val state = player.state.value
                if (songsAreBack) {
                    assertEquals(newList, state.songs)
                    assertTrue(state.currentSong!!.id.toInt() in 1..100, "${state.currentSong}")
                } else {
                    // Those that were tried before the reading are back, and not tried again.
                    assertTrue(state.songs!!.size < 100, "${state.songs.size}")
                    assertEquals(songs.last(), state.currentSong)
                }
                assertTrue(state.isPlaying)
                assertEquals(1, engine.playCalls)
            }
        }
    }

    @Test
    fun songThatStillPlays_canEndWithoutChangingTheResult() {
        for (event in listOf(EngineEvent.Completed, EngineEvent.Failed, EngineEvent.Stopped)) playerTest {
            player.play()
            whileSearching { player.skipToNext() to { player.onEngineEvent(event) } }

            assertEquals(listOf(songs.first(), songs.last()), player.state.value.songs, "$event")
            assertEquals(songs.last(), player.state.value.currentSong, "$event")
            assertTrue(player.state.value.isPlaying, "$event")
            assertEquals(2, engine.playCalls, "$event")
        }
    }

    @Test
    fun songThatStillPlays_canEnd_andNoOtherIsFound() {
        listOf(EngineEvent.Completed, EngineEvent.Failed, EngineEvent.Stopped).forEachIndexed { index, event ->
            playerTest {
                player.play()
                engine.missingSongIds = unopenableIds + setOf("0", "1999")
                whileSearching { player.skipToNext() to { player.onEngineEvent(event) } }

                assertEquals(PlaybackState(songs = emptyList()), player.state.value, "$event")
                assertEquals(index + 1, callbacks.unavailableCalls, "$event")
            }
        }
    }

    @Test
    fun pauseBySystem_endsTheSearch() = playerTest {
        player.play()
        whileSearching { player.skipToNext() to { player.onEngineEvent(EngineEvent.Paused) } }

        assertFalse(player.state.value.isPlaying)
        assertEquals(1, engine.playCalls)
        assertEquals(0, engine.progress)
    }

    @Test
    fun shownSongAndList_stayUntilTheSearchEnds() = playerTest {
        player.play()
        whileSearching {
            player.skipToNext() to {
                player.toggleRandom()
                player.seekTo(40)
                player.addIfAbsent(Song(id = "new", name = "New", author = "", duration = 1_000))
            }
        }

        assertEquals(listOf(songs.first(), songs.last()), states.map { it.currentSong }.distinct())
        assertEquals(listOf(2_000, 3), states.map { it.songs!!.size }.distinct())
        assertTrue(player.state.value.isRandom)
        assertEquals(0, engine.progress)
    }

    @Test
    fun seekingInThePausedSong_doesNotDisturbTheSearch() = playerTest(currentIndex = 1) {
        whileSearching { player.play() to { player.seekTo(40) } }

        assertEquals(songs.last(), player.state.value.currentSong)
        assertEquals(0, engine.progress)
        assertEquals(1, engine.playCalls)
    }

    @Test
    fun widget_waitsForTheEndOfTheSearch_beforeItCountsFiveSeconds() = runTest {
        createPlayer(currentIndex = 1, scope = CoroutineScope(SlowDispatcher(StandardTestDispatcher(testScheduler))))

        assertTrue(player.runWidgetCommand(WidgetCommand.Play, "1"))

        assertTrue(currentTime > 5_000, "$currentTime ms are too few for this test")
        assertEquals(songs.last(), player.state.value.currentSong)
        assertTrue(player.state.value.isPlaying)
    }

    @Test
    fun widgetCommand_duringTheSearchOfAnother_isNotKeptWaiting() {
        for (command in listOf(WidgetCommand.Pause, WidgetCommand.Previous)) playerTest {
            player.play()
            val first = async { player.runWidgetCommand(WidgetCommand.Next, "0") }
            repeat(3) { yield() }

            assertTrue(player.runWidgetCommand(command, "0"))

            assertTrue(engine.openCalls < 100, "$command ${engine.openCalls}")
            assertEquals(command != WidgetCommand.Pause, player.state.value.isPlaying, "$command")
            assertTrue(first.await())
            assertEquals(0, currentTime, "$command")
        }
    }

    @Test
    fun widgetCommand_afterAPausedSearch_returnsOnceItsOwnSongPlays() = playerTest(currentIndex = 1) {
        startsAfterASecond()
        whileSearching { player.play() to { player.pause() } }

        assertTrue(player.runWidgetCommand(WidgetCommand.Play, "1"))

        assertTrue(player.state.value.isPlaying)
        assertEquals(songs.last(), player.state.value.currentSong)
    }

    @Test
    fun widgetNext_thatSearchesAfterThePlayBeforeIt_returnsOnceItsOwnSongPlays() = playerTest(currentIndex = 1) {
        startsAfterASecond()
        val play = async { player.runWidgetCommand(WidgetCommand.Play, "1") }
        repeat(3) { yield() }

        assertTrue(player.runWidgetCommand(WidgetCommand.Next, "1"))

        assertTrue(play.await())
        assertTrue(player.state.value.isPlaying)
        assertEquals(songs.last(), player.state.value.currentSong)
    }

    @Test
    fun widgetCommand_returnsOnceTheSongPlays_thatWasTappedDuringItsSearch() = playerTest(currentIndex = 1) {
        startsAfterASecond()
        val command = async { player.runWidgetCommand(WidgetCommand.Play, "1") }
        repeat(3) { yield() }
        player.play(position = 0)

        assertTrue(command.await())
        assertTrue(player.state.value.isPlaying)
        assertEquals(songs.first(), player.state.value.currentSong)
    }

    private val unopenableIds =songs.map { it.id }.toSet() - setOf("0", "1999")

    private fun TestScope.startsAfterASecond() {
        onPlay = {
            launch {
                delay(1_000)
                player.onEngineEvent(EngineEvent.Started)
            }
        }
    }

    /** Runs the first action, and the second one in the middle of the search that the first one starts. */
    private fun TestScope.whileSearching(actions: () -> Pair<Unit, () -> Unit>) {
        val (_, action) = actions()
        launch {
            repeat(3) { yield() }
            action()
        }
        advanceUntilIdle()
    }

    private fun playerTest(
        currentIndex: Int = 0,
        missingSongIds: Set<String> = unopenableIds,
        loads: List<List<Song>> = emptyList(),
        test: suspend TestScope.() -> Unit
    ) = runTest {
        createPlayer(currentIndex, this, missingSongIds, loads)
        states.clear()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { player.state.toList(states) }
        test()
    }

    private fun createPlayer(
        currentIndex: Int,
        scope: CoroutineScope,
        missingSongIds: Set<String> = unopenableIds,
        loads: List<List<Song>> = emptyList()
    ) {
        engine = FakePlaybackEngine(missingSongIds = missingSongIds, positionAtPause = 12) { onPlay() }
        player = PlaybackCoordinator(
            queue = PlaybackQueue(songs, currentIndex),
            engine = engine,
            songRepository = FakeSongRepository(loads),
            scope = scope,
            onPlaybackStart = callbacks::onPlaybackStart,
            onPlaybackUnavailable = callbacks::onPlaybackUnavailable
        )
    }

    /** Takes 20 ms for each turn, as a busy main thread does. */
    @OptIn(InternalCoroutinesApi::class)
    private class SlowDispatcher(private val dispatcher: TestDispatcher) :
        CoroutineDispatcher(), Delay by dispatcher as Delay {
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            invokeOnTimeout(20, block, context)
        }
    }
}
