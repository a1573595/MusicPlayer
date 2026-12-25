package com.a1573595.musicplayer.ui.songlist

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.a1573595.musicplayer.TestPlayer
import com.a1573595.musicplayer.resources.Res
import com.a1573595.musicplayer.resources.information
import com.a1573595.musicplayer.resources.open_project_page
import com.a1573595.musicplayer.resources.privacy_policy
import com.a1573595.musicplayer.resources.search_song
import com.a1573595.musicplayer.testSong
import com.a1573595.musicplayer.testSongs
import com.a1573595.musicplayer.ui.PhonePortrait
import com.a1573595.musicplayer.ui.TestTags
import com.a1573595.musicplayer.ui.TestWindow
import com.a1573595.musicplayer.ui.WindowTag
import com.a1573595.musicplayer.ui.appTest
import com.a1573595.musicplayer.ui.assertCount
import com.a1573595.musicplayer.ui.bounds
import com.a1573595.musicplayer.ui.node
import com.a1573595.musicplayer.ui.openPlayer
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
    fun infoButton_opensAMenuBelowIt_withTheProjectPageAndThePrivacyPolicy() {
        val opened = mutableListOf<String>()
        appTest(onOpenUrl = { opened += it }) {
            for ((tag, label) in listOf(
                TestTags.InfoProject to Res.string.open_project_page,
                TestTags.InfoPrivacy to Res.string.privacy_policy
            )) {
                onNodeWithTag(TestTags.SearchInfo)
                    .assertContentDescriptionEquals(text(Res.string.information))
                    .performClick()
                val button = boundsOnScreen(TestTags.SearchInfo)
                assertTrue(boundsOnScreen(TestTags.InfoProject).top >= button.bottom, "$button")
                assertTrue(boundsOnScreen(TestTags.InfoPrivacy).top > boundsOnScreen(TestTags.InfoProject).top)

                onNodeWithTag(tag).assertTextEquals(text(label)).performClick()
                waitForIdle()
                assertCount(0, tag)
            }
            assertEquals(
                listOf(
                    "https://github.com/a1573595/MusicPlayer",
                    "https://github.com/a1573595/MusicPlayer/blob/master/PRIVACY.md"
                ),
                opened
            )
        }
    }

    @Test
    fun doubleTapOnAMenuItem_opensThePageOnce_andPlaysNothing() {
        var opens = 0
        appTest(onOpenUrl = { opens++ }) { test ->
            for (tag in listOf(TestTags.InfoProject, TestTags.InfoPrivacy)) {
                opens = 0
                node(TestTags.SearchInfo).performClick()
                waitForIdle()

                doubleClick(tag)

                assertEquals(1, opens, tag)
                assertCount(0, tag)
                assertFalse(test.isPlaying)
            }
        }
    }

    @Test
    fun doubleTapOnTheInfoButton_closesTheMenuAgain_andOpensNothing() {
        var opens = 0
        appTest(onOpenUrl = { opens++ }) {
            doubleClick(TestTags.SearchInfo)

            assertCount(0, TestTags.InfoProject)
            assertEquals(0, opens)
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
    fun longTitleAndArtist_areShownTo200Characters_andFoundByTheirEnd() {
        val (name, author) = listOf("n", "a").map { it.repeat(200) }
        val songs = listOf(testSong(1, "$name title end", "$author artist end"), testSong(2))
        appTest(TestPlayer(songs)) {
            for (end in listOf("title end", "artist end")) {
                node(TestTags.SearchInput).performTextReplacement(end)
                assertCount(0, TestTags.songItem("Song 2"))
                onNodeWithTag(TestTags.songItem(name)).assertTextEquals(name, author, "01:01")
            }
            node(TestTags.MiniPlayerTitle).assertTextEquals(name)
            node(TestTags.MiniPlayerArtist).assertTextEquals(author)

            openPlayer()
            node(TestTags.TrackTitle).assertTextEquals(name)
        }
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
    fun clearedSearch_returnsToTheTopOfTheList() {
        for (size in listOf(PhonePortrait, DpSize(700.dp, 900.dp))) {
            appTest(TestPlayer(testSongs(50)), size) {
                val top = bounds(TestTags.songItem("Song 1"))

                for (search in listOf("song 30", "song", "zzz")) {
                    node(TestTags.SearchInput).performTextReplacement(search)
                    if (search == "song") node(TestTags.SongList).performScrollToIndex(30)
                    waitForIdle()

                    node(TestTags.SearchInput).performTextReplacement("")
                    waitForIdle()
                    assertCount(1, TestTags.songItem("Song 1"))
                    assertEquals(top, bounds(TestTags.songItem("Song 1")), "$size $search")
                }
            }
        }
    }

    @Test
    fun shorterSearch_keepsTheSongInView() = appTest(TestPlayer(testSongs(50))) {
        node(TestTags.SearchInput).performTextReplacement("song 30")
        node(TestTags.SearchInput).performTextReplacement("song")

        node(TestTags.songItem("Song 30")).assertIsDisplayed()
    }

    @Test
    fun shorterSearch_keepsTheSongInView_farDownInALongList() {
        for (size in listOf(PhonePortrait, DpSize(700.dp, 900.dp))) {
            appTest(TestPlayer(testSongs(2_000)), size) {
                node(TestTags.SearchInput).performTextReplacement("song 1500")
                val top = bounds(TestTags.songItem("Song 1500"))

                for (search in listOf("song 1", "song")) {
                    node(TestTags.SearchInput).performTextReplacement(search)
                    waitForIdle()
                    assertCount(1, TestTags.songItem("Song 1500"))
                    assertEquals(top, bounds(TestTags.songItem("Song 1500")), "$size $search")
                }

                node(TestTags.SearchInput).performTextReplacement("")
                waitForIdle()
                assertCount(1, TestTags.songItem("Song 1"))
                assertEquals(top, bounds(TestTags.songItem("Song 1")), "$size")
            }
        }
    }

    @Test
    fun searchThatDropsTheSongInView_startsAtItsFirstResult_andShowsTheBars() {
        // Fewer results than the songs above the one in view, and more.
        val searches = listOf(Triple(1_500, "song 19", "Song 19"), Triple(300, "9", "Song 9"))
        for (size in listOf(PhonePortrait, DpSize(700.dp, 900.dp))) {
            for ((index, search, first) in searches) appTest(TestPlayer(testSongs(2_000)), size) {
                val top = bounds(TestTags.songItem("Song 1"))
                val searchInput = bounds(TestTags.SearchInput)
                val miniPlayer = if (size == PhonePortrait) bounds(TestTags.MiniPlayer) else null
                scrollDownTheList()
                node(TestTags.SongList).performScrollToIndex(index)
                waitForIdle()
                assertTrue(bounds(TestTags.SearchInput).bottom <= searchInput.top, "$size $search")

                node(TestTags.SearchInput).performTextReplacement(search)
                waitForIdle()

                assertCount(1, TestTags.songItem(first))
                assertEquals(top, bounds(TestTags.songItem(first)), "$size $search")
                assertEquals(searchInput, bounds(TestTags.SearchInput), "$size $search")
                if (miniPlayer != null) assertEquals(miniPlayer, bounds(TestTags.MiniPlayer), search)
            }
        }
    }

    @Test
    fun searchClearedWhileTheBarsAreHidden_showsThem_atTheTopOfTheList() = appTest(TestPlayer(testSongs(50))) {
        val top = bounds(TestTags.songItem("Song 1"))
        val searchInput = bounds(TestTags.SearchInput)
        val miniPlayer = bounds(TestTags.MiniPlayer)
        node(TestTags.SearchInput).performTextReplacement("song")
        scrollDownTheList()

        node(TestTags.SearchInput).performTextReplacement("")
        waitForIdle()

        assertEquals(top, bounds(TestTags.songItem("Song 1")))
        assertEquals(searchInput, bounds(TestTags.SearchInput))
        assertEquals(miniPlayer, bounds(TestTags.MiniPlayer))
    }

    @Test
    fun searchKeyAndSongTap_takeTheFocusFromTheSearch()= appTest {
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
    fun hiddenBars_comeBackToStay_whenTheSearchLeavesTooLittleToScroll() {
        for (search in listOf("zzz", "song 30")) {
            appTest(TestPlayer(testSongs(50))) {
                val searchInput = bounds(TestTags.SearchInput)
                val miniPlayer = bounds(TestTags.MiniPlayer)
                scrollDownTheList()

                for (text in listOf(search, "")) {
                    node(TestTags.SearchInput).performTextReplacement(text)
                    waitForIdle()
                    assertEquals(searchInput, bounds(TestTags.SearchInput), "$search, then $text")
                    assertEquals(miniPlayer, bounds(TestTags.MiniPlayer), "$search, then $text")
                }
            }
        }
    }

    @Test
    fun hiddenBars_comeBack_whenTooFewSongsAreLeft() {
        for (count in listOf(0, 3)) {
            appTest(TestPlayer(testSongs(50))) { test ->
                val searchInput = bounds(TestTags.SearchInput)
                val miniPlayer = bounds(TestTags.MiniPlayer)
                scrollDownTheList()

                runOnUiThread { test.reload(testSongs(count)) }
                waitForIdle()
                assertEquals(searchInput, bounds(TestTags.SearchInput), "$count songs")
                if (count > 0) assertEquals(miniPlayer, bounds(TestTags.MiniPlayer), "$count songs")
            }
        }
    }

    @Test
    fun listSlightlyTooTall_scrollsToItsWholeLastSong_andStaysThere() = slightlyTooTallList { missing ->
        val searchInput = bounds(TestTags.SearchInput)
        val miniPlayer = bounds(TestTags.MiniPlayer)

        repeat(2) {
            scrollDownTheList()
            val last = bounds(TestTags.songItem("Song 10"))
            assertTrue(last.bottom <= miniPlayer.top, "$missing dp: $last $miniPlayer")
            assertTrue(bounds(TestTags.SearchInput).bottom <= searchInput.top, "$missing dp")
            assertEquals(miniPlayer, bounds(TestTags.MiniPlayer), "$missing dp")
        }

        node(TestTags.SongList).performTouchInput { swipeDown(startY = top + 10f, endY = centerY) }
        waitForIdle()
        assertEquals(searchInput, bounds(TestTags.SearchInput), "$missing dp")
    }

    @Test
    fun listSlightlyTooTall_movesTheSearchBarOnlyWithTheFinger() = slightlyTooTallList { missing ->
        for (direction in listOf(-1, 1)) {
            val tops = mutableListOf(bounds(TestTags.SearchInput).top)
            node(TestTags.SongList).performTouchInput { down(center) }
            // Less than the height of the search bar: a held overscroll never lets Android come to rest.
            repeat(20) {
                node(TestTags.SongList).performTouchInput { moveBy(Offset(0f, direction * 3.dp.toPx())) }
                tops += bounds(TestTags.SearchInput).top
            }
            node(TestTags.SongList).performTouchInput { up() }
            tops += bounds(TestTags.SearchInput).top

            assertTrue(tops.first() != tops.last(), "$missing dp $tops")
            assertEquals(tops.sortedBy { it * direction }, tops, "$missing dp")
        }
    }

    /** Runs [test] for lists that miss a few dp, all of them less than the height of the search bar. */
    private fun slightlyTooTallList(test: ComposeUiTest.(missing: Int) -> Unit) {
        val window = TestWindow(DpSize(400.dp, 900.dp))
        appTest(TestPlayer(testSongs(10)), window = window) {
            val dp = bounds(WindowTag).width / 400
            val rows = (bounds(TestTags.songItem("Song 2")).top - bounds(TestTags.songItem("Song 1")).top) * 10
            val needed = (bounds(TestTags.SongList).top + rows + bounds(TestTags.MiniPlayer).height) / dp

            for (missing in listOf(4, 32, 60)) {
                runOnUiThread { window.size = DpSize(400.dp, needed.dp - missing.dp) }
                waitForIdle()
                test(missing)
            }
        }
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

    private fun ComposeUiTest.doubleClick(tag: String) {
        mainClock.autoAdvance = false
        node(tag).performClick()
        mainClock.advanceTimeBy(60)
        node(tag).performClick()
        mainClock.advanceTimeBy(2_000)
        mainClock.autoAdvance = true
    }

    /** A menu can be a window of its own, so its position in the window says nothing about the button. */
    private fun ComposeUiTest.boundsOnScreen(tag: String) = node(tag).fetchSemanticsNode().let {
        Rect(it.positionOnScreen, it.size.toSize())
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
