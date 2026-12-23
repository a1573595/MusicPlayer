package com.a1573595.musicplayer.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import com.a1573595.musicplayer.TestPlayer
import com.a1573595.musicplayer.testSongs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val Narrow = DpSize(400.dp, 800.dp)
private val Wide = DpSize(700.dp, 900.dp)

@OptIn(ExperimentalTestApi::class)
class WindowChangeTest {
    private val window = TestWindow(Narrow, room = Wide)
    private val back = DirectNavigationEventInput()

    @Test
    fun list_keepsItsPlaceAndTheSearchText() = keepsThePlace(search = "song")

    @Test
    fun list_keepsItsPlace_withoutASearch() = keepsThePlace(search = "")

    private fun keepsThePlace(search: String) = changeTest(TestPlayer(testSongs(60))) {
        node(TestTags.SearchInput).performTextInput(search)
        node(TestTags.SongList).performScrollToIndex(39)

        for (size in listOf(Wide, Narrow)) {
            resize(size)
            node(TestTags.songItem("Song 40")).assertIsDisplayed()
            node(TestTags.SearchInput).assertTextContains(search)
        }
        assertOnList()
    }

    @Test
    fun list_stillScrollsToBothEnds() = changeTest(TestPlayer(testSongs(30))) {
        for (size in listOf(Wide, Narrow, Wide, Narrow)) {
            resize(size)

            repeat(5) {
                node(TestTags.SongList).performTouchInput { swipeUp(startY = centerY) }
                mainClock.advanceTimeBy(2_000)
            }
            node(TestTags.songItem("Song 30")).assertIsDisplayed()

            repeat(5) {
                node(TestTags.SongList).performTouchInput { swipeDown(endY = centerY) }
                mainClock.advanceTimeBy(2_000)
            }
            node(TestTags.songItem("Song 1")).assertIsDisplayed()
        }
    }

    @Test
    fun search_stillFiltersTheList() =changeTest(TestPlayer(testSongs(30))) {
        for ((size, song) in listOf(Wide to "Song 29", Narrow to "Song 28", Wide to "Song 27")) {
            resize(size)
            node(TestTags.SearchInput).performTextReplacement(song)
            mainClock.advanceTimeBy(500)
            node(TestTags.songItem(song)).assertIsDisplayed()
            assertCount(0, TestTags.songItem("Song 1"))
        }
    }

    @Test
    fun search_losesTheFocusOnEveryChange_andKeepsItsText() = changeTest(TestPlayer(testSongs(30))) {
        val fold = Fold(DpRect(0.dp, 450.dp, 700.dp, 450.dp), isVertical = false)
        val changes = listOf(
            "wide" to { window.size = Wide },
            "half open" to { window.fold = fold },
            "flat" to { window.fold = null },
            "lower" to { window.size = DpSize(Wide.width, 600.dp) },
            "narrow" to { window.size = Narrow },
            "narrow and lower" to { window.size = DpSize(Narrow.width, 700.dp) }
        )
        for ((name, change) in changes) {
            node(TestTags.SearchInput).performTextReplacement(name)
            mainClock.advanceTimeBy(1_000)
            node(TestTags.SearchInput).assertIsFocused()

            runOnUiThread(change)
            mainClock.advanceTimeBy(1_000)
            node(TestTags.SearchInput).assertIsNotFocused().assertTextContains(name)
        }
    }

    @Test
    fun search_keepsTheFocus_whenTheKeyboardShrinksTheContent() = changeTest(TestPlayer(testSongs(30))) {
        for (size in listOf(Narrow, Wide)) {
            resize(size)
            node(TestTags.SearchInput).performTextReplacement("song")
            mainClock.advanceTimeBy(1_000)

            for (height in listOf(450.dp, 350.dp, 0.dp)) {
                runOnUiThread { window.keyboard = height }
                mainClock.advanceTimeBy(1_000)
                node(TestTags.SearchInput).assertIsFocused().assertTextContains("song")
            }
        }
    }

    @Test
    fun windowThatGrowsWithoutANotice_becomesSideBySide_andClosesTheKeyboard() = changeTest(TestPlayer(testSongs(30))) {
        resize(DpSize(700.dp, 430.dp))
        runOnUiThread { window.oldSize = window.size }

        for (height in listOf(630.dp, 700.dp)) {
            node(TestTags.SearchInput).performTextReplacement("song")
            mainClock.advanceTimeBy(1_000)
            node(TestTags.SearchInput).assertIsFocused()

            resize(DpSize(700.dp, height))
            assertSideBySide()
            node(TestTags.SearchInput).assertIsNotFocused().assertTextContains("song")
        }
    }

    @Test
    fun searchBar_stillHidesOnScroll()=changeTest(TestPlayer(testSongs(60))) {
        for (size in listOf(Wide, Narrow, Wide)) {
            resize(size)
            val search = bounds(TestTags.SearchInput)

            node(TestTags.SongList).performTouchInput { swipeUp(startY = centerY) }
            mainClock.advanceTimeBy(2_000)
            assertTrue(bounds(TestTags.SearchInput).bottom <= search.top, "$size ${bounds(TestTags.SearchInput)}")

            node(TestTags.SongList).performTouchInput { swipeDown() }
            mainClock.advanceTimeBy(2_000)
            assertEquals(search, bounds(TestTags.SearchInput), "$size")
        }
    }

    @Test
    fun player_isStillOpenAfterwards() = changeTest {
        openPlayer()

        resize(Wide)
        assertSideBySide()
        resize(Narrow)
        assertOnPlayer()
    }

    @Test
    fun windowThatStartsWide_becomesTheList() {
        window.size = Wide
        changeTest {
            assertSideBySide()
            resize(Narrow)
            assertOnList()
        }
    }

    @Test
    fun onTheWayToThePlayer_itBecomesThePlayer_thatReactsAtOnce() = changeTest {
        node(TestTags.MiniPlayer).performClick()
        mainClock.advanceTimeBy(500)

        resize(Wide)
        assertSideBySide()
        resize(Narrow)
        assertOnPlayer()

        node(TestTags.BackButton).performClick()
        mainClock.advanceTimeBy(2_000)
        assertOnList()
    }

    @Test
    fun onTheWayBack_itBecomesTheList_thatReactsAtOnce() = changeTest { test ->
        openPlayer()
        node(TestTags.BackButton).performClick()
        mainClock.advanceTimeBy(500)

        resize(Wide)
        assertSideBySide()
        node(TestTags.playPauseButton(false)).performClick()
        mainClock.advanceTimeBy(100)
        assertEquals(true, test.isPlaying)

        resize(Narrow)
        assertOnList()
        node(TestTags.MiniPlayer).performClick()
        mainClock.advanceTimeBy(2_000)
        assertOnPlayer()
    }

    @Test
    fun heldBackGesture_isGivenUp() = changeTest {
        openPlayer()
        runOnUiThread {
            back.backStarted(event(0f))
            back.backProgressed(event(0.5f))
        }
        mainClock.advanceTimeBy(200)

        resize(Wide)
        assertSideBySide()
        runOnUiThread { back.backCompleted() }
        mainClock.advanceTimeBy(200)
        resize(Narrow)
        assertOnPlayer()

        node(TestTags.BackButton).performClick()
        mainClock.advanceTimeBy(2_000)
        assertOnList()
    }

    @Test
    fun draggedPosition_isGivenUp_andTheTimeGoesOn() = changeTest { test ->
        openPlayer()
        test.engine.progress = 5
        runOnUiThread { test.player.play() }
        mainClock.advanceTimeBy(100)
        val seekBar = bounds(TestTags.SeekBar)
        onRoot().performTouchInput { down(Offset(seekBar.left + seekBar.width / 4, seekBar.center.y)) }
        for (step in 1..10) {
            mainClock.advanceTimeByFrame()
            onRoot().performTouchInput {
                moveTo(Offset(seekBar.left + seekBar.width * (0.25f + 0.05f * step), seekBar.center.y))
            }
        }
        mainClock.advanceTimeBy(100)
        node(TestTags.TrackProgress).assert(!hasText("00:05"))

        resize(Wide)
        onRoot().performTouchInput { up() }
        mainClock.advanceTimeBy(600)
        assertEquals(5, test.engine.progress)
        node(TestTags.TrackProgress).assertTextEquals("00:05")

        test.engine.progress = 6
        mainClock.advanceTimeBy(600)
        node(TestTags.TrackProgress).assertTextEquals("00:06")
    }

    @Test
    fun homeRequest_whileSideBySide_leadsToTheList() {
        var requests by mutableIntStateOf(0)
        changeTest(homeRequests = { requests }) {
            openPlayer()
            resize(Wide)
            runOnUiThread { requests++ }
            mainClock.advanceTimeBy(100)
            assertSideBySide()

            resize(Narrow)
            assertOnList()
        }
    }

    @Test
    fun systemBack_whileSideBySide_changesNothingUnseen() = changeTest {
        openPlayer()
        resize(Wide)
        runOnUiThread { back.backCompleted() }
        mainClock.advanceTimeBy(100)

        resize(Narrow)
        assertOnPlayer()
    }

    @Test
    fun statusBar_isHiddenOnlyWhileThePlayerIsAlone() {
        val hidden = mutableListOf<Boolean>()
        changeTest(onStatusBarHidden = { hidden += it }) {
            openPlayer()
            resize(Wide)
            resize(Narrow)
            assertEquals(listOf(false, true, false, true), hidden)
        }
    }

    /** With a stopped clock, so that a change can happen halfway through an animation. */
    private fun changeTest(
        player: TestPlayer = TestPlayer(),
        homeRequests: () -> Int = { 0 },
        onStatusBarHidden: (Boolean) -> Unit = {},
        test: ComposeUiTest.(TestPlayer) -> Unit
    ) = appTest(
        player,
        window = window,
        back = back,
        homeRequests = homeRequests,
        onStatusBarHidden = onStatusBarHidden
    ) {
        mainClock.autoAdvance = false
        mainClock.advanceTimeBy(3_000)
        test(it)
    }

    private fun ComposeUiTest.openPlayer() {
        node(TestTags.MiniPlayer).performClick()
        mainClock.advanceTimeBy(2_000)
        assertOnPlayer()
    }

    private fun ComposeUiTest.resize(size: DpSize) {
        runOnUiThread { window.size = size }
        mainClock.advanceTimeBy(100)
    }

    private fun event(progress: Float) = NavigationEvent(
        touchX = progress * 400f,
        touchY = 400f,
        progress = progress,
        swipeEdge = NavigationEvent.EDGE_LEFT
    )
}
