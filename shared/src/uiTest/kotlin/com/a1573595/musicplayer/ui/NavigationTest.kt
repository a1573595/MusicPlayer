package com.a1573595.musicplayer.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.navigationevent.DirectNavigationEventInput
import com.a1573595.musicplayer.TestPlayer
import com.a1573595.musicplayer.domain.song.Song
import com.a1573595.musicplayer.testSongs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class NavigationTest {
    @Test
    fun withoutSongs_thereIsNoWayIntoThePlayer() = appTest(TestPlayer(emptyList())) {
        assertCount(0, TestTags.MiniPlayer)
        assertCount(0, TestTags.BackButton)
    }

    @Test
    fun miniPlayerOpensThePlayer_andBackReturnsToTheSameList() = appTest(TestPlayer(testSongs(60))) {
        node(TestTags.SearchInput).performTextInput("song")
        node(TestTags.SongList).performScrollToIndex(40)

        node(TestTags.MiniPlayer).performClick()
        waitForIdle()
        node(TestTags.PlayerDisc).assertIsDisplayed()
        assertCount(0, TestTags.MiniPlayer)

        node(TestTags.BackButton).performClick()
        waitForIdle()
        assertCount(0, TestTags.BackButton)
        node(TestTags.SearchInput).assertTextContains("song")
        node(TestTags.songItem("Song 41")).assertIsDisplayed()
    }

    @Test
    fun doubleTapOnTheMiniPlayer_opensOnePlayer() = appTest { test ->
        mainClock.autoAdvance = false
        doubleTap(bounds(TestTags.MiniPlayer).center)
        mainClock.advanceTimeBy(2_000)

        assertOnPlayer()
        assertFalse(test.isPlaying)
        assertEquals("Song 1", test.currentName)

        node(TestTags.BackButton).performClick()
        mainClock.advanceTimeBy(2_000)
        assertOnList()
    }

    @Test
    fun doubleTapOnBack_doesNotReachTheSearchBar() = appTest {
        openPlayer()
        mainClock.autoAdvance = false
        doubleTap(bounds(TestTags.BackButton).center)
        mainClock.advanceTimeBy(2_000)

        assertOnList()
        node(TestTags.SearchInput).assertIsNotFocused()
    }

    @Test
    fun touches_duringATransition_areIgnored() = appTest { test ->
        mainClock.autoAdvance = false
        node(TestTags.MiniPlayer).performClick()
        mainClock.advanceTimeBy(500)
        node(TestTags.playPauseButton(false)).performClick()
        mainClock.advanceTimeBy(2_000)
        assertFalse(test.isPlaying)
        assertOnPlayer()

        node(TestTags.BackButton).performClick()
        mainClock.advanceTimeBy(500)
        node(TestTags.playPauseButton(false)).performClick()
        mainClock.advanceTimeBy(2_000)
        assertFalse(test.isPlaying)
        assertOnList()

        node(TestTags.miniPlayerPlayPause(false)).performClick()
        mainClock.advanceTimeBy(100)
        assertTrue(test.isPlaying, "touches work again afterwards")
    }

    @Test
    fun systemBack_onTheWayToThePlayer_isIgnored() {
        val back = DirectNavigationEventInput()
        appTest(back = back) {
            mainClock.autoAdvance = false
            node(TestTags.MiniPlayer).performClick()
            mainClock.advanceTimeBy(500)
            runOnUiThread { back.backCompleted() }
            mainClock.advanceTimeBy(2_000)
            assertOnPlayer()

            runOnUiThread { back.backCompleted() }
            mainClock.advanceTimeBy(2_000)
            assertOnList()
        }
    }

    @Test
    fun everyHomeRequest_returnsToTheList() {
        var requests by mutableIntStateOf(0)
        appTest(homeRequests = { requests }) {
            repeat(2) {
                openPlayer()
                assertOnPlayer()

                requests++
                waitForIdle()
                assertOnList()
            }
        }
    }

    @Test
    fun songsThatGoAwayWhileThePlayerIsOpen_leaveItOpen_withAWorkingBackButton() = appTest { test ->
        openPlayer()
        runOnUiThread { test.reload(emptyList()) }
        waitForIdle()
        assertOnPlayer()

        node(TestTags.BackButton).assertIsEnabled().performClick()
        waitForIdle()
        assertCount(0, TestTags.BackButton)
        assertCount(1, TestTags.EmptyMessage)
    }

    @Test
    fun restoredPlayer_staysOpen_whenTheFirstLoadFindsSongs() = restoredPlayerTest(testSongs(2)) {
        assertOnPlayer()
    }

    @Test
    fun restoredPlayer_goesBackToTheList_whenTheFirstLoadFindsNothing() = restoredPlayerTest(emptyList()) {
        assertCount(0, TestTags.BackButton)
        assertCount(1, TestTags.EmptyMessage)
    }

    @Test
    fun restoredList_keepsItsPlace_withoutASearch() = restoredListKeepsItsPlace(search = "")

    @Test
    fun restoredList_keepsItsPlaceAndTheSearchText() = restoredListKeepsItsPlace(search = "song")

    private fun restoredListKeepsItsPlace(search: String) = restoredAppTest(
        songs = testSongs(60),
        player = TestPlayer(testSongs(60)),
        leave = {
            node(TestTags.SearchInput).performTextInput(search)
            node(TestTags.SongList).performScrollToIndex(39)
            node(TestTags.songItem("Song 40")).assertIsDisplayed()
        }
    ) {
        node(TestTags.songItem("Song 40")).assertIsDisplayed()
        node(TestTags.SearchInput).assertTextContains(search)
    }

    private fun ComposeUiTest.doubleTap(position: Offset) {
        onRoot().performTouchInput { click(position) }
        mainClock.advanceTimeBy(60)
        onRoot().performTouchInput { click(position) }
    }

    private fun restoredPlayerTest(songs: List<Song>, check: ComposeUiTest.() -> Unit) = restoredAppTest(
        songs = songs,
        leave = { openPlayer() },
        beforeLoading = { assertCount(1, TestTags.BackButton) },
        check = check
    )

    /** Leaves the app, then starts it again with a new player that has loaded nothing yet. */
    private fun restoredAppTest(
        songs: List<Song>,
        player: TestPlayer = TestPlayer(),
        leave: ComposeUiTest.() -> Unit,
        beforeLoading: ComposeUiTest.() -> Unit = {},
        check: ComposeUiTest.() -> Unit
    ) = runComposeUiTest {
        var registry by mutableStateOf(SaveableStateRegistry(null) { true })
        var test by mutableStateOf<TestPlayer?>(player)
        setContent {
            test?.let {
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                    Window(TestWindow(PhonePortrait)) { MusicPlayerApp(it.player, onOpenUrl = {}) }
                }
            }
        }
        leave()

        runOnUiThread {
            registry = SaveableStateRegistry(registry.performSave()) { true }
            test = null
        }
        waitForIdle()
        assertCount(0, TestTags.BackButton)

        val restarted = TestPlayer(songs = null)
        runOnUiThread { test = restarted }
        waitForIdle()
        beforeLoading()

        runOnUiThread { restarted.reload(songs) }
        waitForIdle()
        check()
    }
}
