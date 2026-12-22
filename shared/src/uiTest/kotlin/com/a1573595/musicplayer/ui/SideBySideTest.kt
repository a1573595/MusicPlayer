package com.a1573595.musicplayer.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.a1573595.musicplayer.TestPlayer
import com.a1573595.musicplayer.testSongs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val Wide = DpSize(900.dp, 800.dp)

@OptIn(ExperimentalTestApi::class)
class SideBySideTest {
    @Test
    fun wideWindow_showsTheListAndThePlayer_withTheFirstSongPaused() {
        val hidden = mutableListOf<Boolean>()
        appTest(size = Wide, onStatusBarHidden = { hidden += it }) { test ->
            assertSideBySide()
            node(TestTags.songItem("Song 1")).assertIsDisplayed()
            node(TestTags.TrackTitle).assertTextEquals("Song 1")
            node(TestTags.TrackProgress).assertTextEquals("00:00")
            node(TestTags.TrackDuration).assertTextEquals("01:01")
            assertCount(1, TestTags.playPauseButton(false))
            assertFalse(test.isPlaying)
            assertEquals(listOf(false), hidden)

            mainClock.autoAdvance = false
            node(TestTags.playPauseButton(false)).performClick()
            mainClock.advanceTimeBy(100)
            assertTrue(test.isPlaying)
            assertEquals("Song 1", test.currentName)
        }
    }

    @Test
    fun list_takesTheLeftPart_andThePlayerTheRest() {
        val window = TestWindow(Wide)
        appTest(window = window) {
            assertTrue(dpBounds(TestTags.songItem("Song 1"), window).right in 359.dp..360.dp)

            val disc = dpBounds(TestTags.PlayerDisc, window)
            assertEquals(630f, (disc.left.value + disc.right.value) / 2, 1f, "in the middle of the player")
            assertTrue(disc.bottom <= dpBounds(TestTags.TrackTitle, window).top)
        }
    }

    @Test
    fun tappedSong_playsInThePlayer_andHidesTheKeyboard() = appTest(size = Wide) { test ->
        node(TestTags.SearchInput).performClick()
        node(TestTags.SearchInput).assertIsFocused()

        mainClock.autoAdvance = false
        node(TestTags.songItem("Song 2")).performClick()
        mainClock.advanceTimeBy(2_000)

        assertTrue(test.isPlaying)
        assertSideBySide()
        node(TestTags.TrackTitle).assertTextEquals("Song 2")
        node(TestTags.SearchInput).assertIsNotFocused()
    }

    @Test
    fun search_changesOnlyTheList() = appTest(size = Wide) { test ->
        runOnUiThread { test.player.play(1) }
        runOnUiThread { test.player.pause() }
        node(TestTags.SearchInput).performTextInput("song 1")
        waitForIdle()

        assertCount(1, TestTags.songItem("Song 1"))
        assertCount(0, TestTags.songItem("Song 2"))
        node(TestTags.TrackTitle).assertTextEquals("Song 2")
    }

    @Test
    fun withoutSongs_thePlayerIsDisabled() = appTest(TestPlayer(emptyList()), size = Wide) { test ->
        assertSideBySide()
        assertCount(1, TestTags.EmptyMessage)
        assertCount(0, TestTags.TrackTitle)
        node(TestTags.TrackDuration).assertTextEquals("00:00")

        val buttons = listOf(
            TestTags.repeatButton(false),
            TestTags.PreviousButton,
            TestTags.playPauseButton(false),
            TestTags.NextButton,
            TestTags.randomButton(false)
        )
        for (tag in buttons) node(tag).assertIsNotEnabled()

        runOnUiThread { test.reload(testSongs(1)) }
        waitForIdle()
        for (tag in buttons) node(tag).assertIsEnabled()
    }
}
