package com.a1573595.musicplayer.ui.songlist

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import com.a1573595.musicplayer.TestPlayer
import com.a1573595.musicplayer.resources.Res
import com.a1573595.musicplayer.resources.open_project_page
import com.a1573595.musicplayer.resources.search_song
import com.a1573595.musicplayer.testSong
import com.a1573595.musicplayer.testSongs
import com.a1573595.musicplayer.ui.TestTags
import com.a1573595.musicplayer.ui.appTest
import com.a1573595.musicplayer.ui.assertCount
import com.a1573595.musicplayer.ui.bounds
import com.a1573595.musicplayer.ui.node
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SongListScreenTest {
    @Test
    fun beforeLoading_onlyTheSearchBarIsShown() = appTest(TestPlayer(songs = null), onImport = {}) {
        node(TestTags.SearchInput).assertIsDisplayed()
        assertContent()
    }

    @Test
    fun firstLoad_showsTheLoadingDisc_untilItEnds() = appTest(TestPlayer(songs = null)) { test ->
        runOnUiThread { test.startLoading() }
        waitForIdle()
        assertContent(TestTags.SongListLoading)

        runOnUiThread { test.finishLoading(testSongs(2)) }
        waitForIdle()
        assertContent(TestTags.SongList)
    }

    @Test
    fun laterLoads_keepShowingTheList() = appTest { test ->
        runOnUiThread { test.startLoading() }
        waitForIdle()

        assertContent(TestTags.SongList)
    }

    @Test
    fun noSongs_saysSo_withoutAMiniPlayer() = appTest(TestPlayer(emptyList())) {
        assertContent(TestTags.EmptyMessage)
        assertCount(0, TestTags.MiniPlayer)
    }

    @Test
    fun importButtons_existOnlyWhenImportingIsPossible() {
        appTest(TestPlayer(emptyList())) {
            assertCount(0, TestTags.SearchImport)
            assertCount(0, TestTags.EmptyImport)
        }

        var imports = 0
        appTest(TestPlayer(emptyList()), onImport = { imports++ }) {
            node(TestTags.SearchImport).performClick()
            node(TestTags.EmptyImport).performClick()
            assertEquals(2, imports)
        }
    }

    @Test
    fun infoButton_opensTheProjectPage() {
        var opens = 0
        appTest(onOpenProject = { opens++ }) {
            onNodeWithTag(TestTags.SearchInfo)
                .assertContentDescriptionEquals(text(Res.string.open_project_page))
                .performClick()
            assertEquals(1, opens)
        }
    }

    @Test
    fun row_showsNameArtistAndLength() = appTest(TestPlayer(testSongs(2))) {
        onNodeWithTag(TestTags.songItem("Song 2"))
            .assertHasClickAction()
            .assertTextContains("Song 2")
            .assertTextContains("Artist 2")
            .assertTextContains("01:02")
    }

    @Test
    fun hint_isShownOnlyWhileTheSearchIsEmpty() = appTest {
        node(TestTags.SearchHint).assertTextEquals(text(Res.string.search_song))
        node(TestTags.SearchInput).performTextInput("a")
        assertCount(0, TestTags.SearchHint)
    }

    @Test
    fun search_filtersByNameOrArtist_andPlaysTheSongThatWasTapped() =
        appTest(TestPlayer(listOf(testSong(1), testSong(2, "Bravo"), testSong(3, author = "bravo")))) { test ->
            node(TestTags.SearchInput).performTextInput(" BRAVO ")
            assertCount(0, TestTags.songItem("Song 1"))
            assertCount(1, TestTags.songItem("Bravo"))

            node(TestTags.songItem("Song 3")).performClick()

            assertEquals("Song 3", test.currentName)
            assertTrue(test.isPlaying)
        }

    @Test
    fun searchWithoutAMatch_saysSo_andKeepsTheMiniPlayer() = appTest {
        node(TestTags.SearchInput).performTextInput("zzz")
        assertContent(TestTags.NoMatchMessage)
        assertCount(1, TestTags.MiniPlayer)

        node(TestTags.SearchInput).performTextReplacement("")
        assertContent(TestTags.SongList)
    }

    @Test
    fun searchKeyAndSongTap_takeTheFocusFromTheSearch() = appTest {
        node(TestTags.SearchInput).performTextInput("song")
        node(TestTags.SearchInput).assertIsFocused().performImeAction()
        node(TestTags.SearchInput).assertIsNotFocused().performClick()
        node(TestTags.SearchInput).assertIsFocused()

        node(TestTags.songItem("Song 2")).performClick()
        node(TestTags.SearchInput).assertIsNotFocused()
    }

    @Test
    fun reloadedSong_updatesItsRow() = appTest(TestPlayer(listOf(testSong(1), testSong(2)))) { test ->
        runOnUiThread { test.reload(listOf(testSong(1), testSong(2, author = "New artist"))) }
        waitForIdle()

        assertCount(1, TestTags.songItem("Song 2"))
        onNodeWithTag(TestTags.songItem("Song 2")).assertTextContains("New artist")
    }

    @Test
    fun miniPlayer_showsTheFirstSongPaused_beforeAnythingWasPlayed() = appTest {
        node(TestTags.MiniPlayerTitle).assertTextEquals("Song 1")
        node(TestTags.MiniPlayerArtist).assertTextEquals("Artist 1")

        val disc = bounds(TestTags.MiniPlayerDisc)
        val title = bounds(TestTags.MiniPlayerTitle)
        val button = bounds(TestTags.miniPlayerPlayPause(isPlaying = false))
        assertTrue(disc.right <= title.left && title.right <= button.left, "$disc $title $button")
    }

    @Test
    fun miniPlayerButton_playsAndPauses_withoutOpeningThePlayer() = appTest { test ->
        node(TestTags.miniPlayerPlayPause(isPlaying = false)).performClick()
        assertTrue(test.isPlaying)

        node(TestTags.miniPlayerPlayPause(isPlaying = true)).performClick()
        assertFalse(test.isPlaying)
        assertCount(0, TestTags.BackButton)
    }

    @Test
    fun scrolling_hidesBothBars_andScrollingBackShowsThem() = appTest(TestPlayer(testSongs(50))) {
        val search = bounds(TestTags.SearchInput)
        val miniPlayer = bounds(TestTags.MiniPlayer)

        scrollDownTheList()
        assertTrue(bounds(TestTags.SearchInput).bottom <= search.top, "search ${bounds(TestTags.SearchInput)}")
        assertTrue(bounds(TestTags.MiniPlayer).top >= miniPlayer.bottom, "bar ${bounds(TestTags.MiniPlayer)}")

        node(TestTags.SongList).performTouchInput { swipeDown(startY = top + 10f, endY = centerY) }
        waitForIdle()
        assertEquals(search, bounds(TestTags.SearchInput))
        assertEquals(miniPlayer, bounds(TestTags.MiniPlayer))
    }

    @Test
    fun songTap_bringsTheMiniPlayerBack_withoutMovingTheRow() = appTest(TestPlayer(testSongs(50))) {
        val miniPlayer = bounds(TestTags.MiniPlayer)
        scrollDownTheList()
        node(TestTags.SongList).performScrollToIndex(20)
        waitForIdle()
        val row = bounds(TestTags.songItem("Song 22"))
        assertTrue(bounds(TestTags.MiniPlayer).top >= miniPlayer.bottom)

        node(TestTags.songItem("Song 22")).performClick()
        waitForIdle()

        assertEquals(miniPlayer, bounds(TestTags.MiniPlayer))
        assertEquals(row, bounds(TestTags.songItem("Song 22")))
    }

    @Test
    fun shortList_cannotHideTheBars() = appTest {
        val search = bounds(TestTags.SearchInput)
        val miniPlayer = bounds(TestTags.MiniPlayer)

        scrollDownTheList()

        assertEquals(search, bounds(TestTags.SearchInput))
        assertEquals(miniPlayer, bounds(TestTags.MiniPlayer))
    }

    @Test
    fun rowsFallIntoPlaceOneAfterTheOther_onceAfterLoading() = appTest(TestPlayer(songs = null)) { test ->
        mainClock.autoAdvance = false
        runOnUiThread { test.reload(testSongs(3)) }
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        val start = tops()

        mainClock.advanceTimeBy(110)
        val afterFirstDelay = tops()
        assertTrue(afterFirstDelay[0] > start[0], "the first row moves at once")
        assertEquals(start[1], afterFirstDelay[1], "the second row waits")

        mainClock.advanceTimeBy(1_000)
        val end = tops()
        val height = bounds(TestTags.songItem("Song 2")).height
        // From 20% above, and 5% more because the row is 110% of its size.
        assertEquals(end[1] - height * 0.25f, start[1], 1.5f)

        node(TestTags.MiniPlayer).performClick()
        mainClock.advanceTimeBy(1_500)
        node(TestTags.BackButton).performClick()
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        assertEquals(end, tops(), "the rows do not fall again")
    }

    private fun text(resource: StringResource) = runBlocking { getString(resource) }

    /** Starts in the middle, because the mini player covers the lower end of the list. */
    private fun ComposeUiTest.scrollDownTheList() {
        node(TestTags.SongList).performTouchInput { swipeUp(startY = centerY) }
        waitForIdle()
    }

    private fun ComposeUiTest.tops() = (1..3).map { bounds(TestTags.songItem("Song $it")).top }

    /** The area below the search bar shows [expected] and nothing else. */
    private fun ComposeUiTest.assertContent(expected: String? = null) {
        for (tag in listOf(
            TestTags.SongListLoading,
            TestTags.EmptyMessage,
            TestTags.EmptyImport.takeIf { expected != TestTags.EmptyMessage },
            TestTags.NoMatchMessage,
            TestTags.SongList
        )) {
            if (tag != null) assertCount(if (tag == expected) 1 else 0, tag)
        }
    }
}
