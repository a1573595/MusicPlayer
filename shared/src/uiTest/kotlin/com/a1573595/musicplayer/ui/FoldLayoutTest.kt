package com.a1573595.musicplayer.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.a1573595.musicplayer.TestPlayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class FoldLayoutTest {
    private val controls = listOf(
        TestTags.TrackTitle,
        TestTags.SeekBar,
        TestTags.TrackProgress,
        TestTags.repeatButton(false),
        TestTags.PreviousButton,
        TestTags.playPauseButton(false),
        TestTags.NextButton,
        TestTags.randomButton(false)
    )

    @Test
    fun verticalFold_liesBetweenTheListAndThePlayer() =
        verticalFoldTest(DpSize(951.dp, 669.dp), left = 455.dp, right = 495.dp)

    @Test
    fun verticalFoldWithoutWidth_dividesTheListAndThePlayer() =
        verticalFoldTest(DpSize(852.dp, 883.dp), left = 426.dp, right = 426.dp)

    private fun verticalFoldTest(size: DpSize, left: Dp, right: Dp) {
        val window = TestWindow(size, Fold(DpRect(left, 0.dp, right, size.height), isVertical = true))
        appTest(window = window) {
            assertSideBySide()
            for (tag in listOf(TestTags.SearchInfo, TestTags.songItem("Song 1"))) {
                assertTrue(dpBounds(tag, window).right <= left + Rounding, tag)
            }
            for (tag in controls + TestTags.PlayerDisc) {
                assertTrue(dpBounds(tag, window).left >= right - Rounding, tag)
            }

            runOnUiThread { window.fold = null }
            waitForIdle()
            assertTrue(dpBounds(TestTags.songItem("Song 1"), window).right < left - 10.dp)
        }
    }

    @Test
    fun horizontalFoldWithoutHeight_dividesTheDiscAndTheControls() {
        val window = TestWindow(DpSize(443.dp, 970.dp), horizontalFold(485.dp, 485.dp, 443.dp))
        appTest(window = window) {
            openPlayer()
            assertDividedBy(window)
        }
    }

    @Test
    fun horizontalFold_dividesThePlayer_besideTheList() {
        val window = TestWindow(DpSize(669.dp, 951.dp), horizontalFold(455.dp, 495.dp, 669.dp))
        appTest(window = window) {
            assertSideBySide()
            assertDividedBy(window)
        }
    }

    @Test
    fun doubleFontSize_keepsTheControlsBelowAHorizontalFold() {
        val window = TestWindow(DpSize(443.dp, 970.dp), horizontalFold(485.dp, 485.dp, 443.dp))
        appTest(window = window, fontScale = 2f) {
            openPlayer()
            assertDividedBy(window)
        }
    }

    private fun ComposeUiTest.assertDividedBy(window: TestWindow) {
        val fold = window.fold!!.bounds
        val disc = dpBounds(TestTags.PlayerDisc, window)
        assertTrue(disc.top >= 0.dp && disc.bottom <= fold.top + Rounding, "$disc")
        for (tag in controls) {
            val bounds = dpBounds(tag, window)
            assertTrue(bounds.top >= fold.bottom - Rounding && bounds.bottom <= window.size.height, "$tag $bounds")
        }
    }

    @Test
    fun emptyMessage_staysAboveAHorizontalFold() {
        for (size in listOf(DpSize(443.dp, 700.dp), DpSize(669.dp, 700.dp))) {
            val window = TestWindow(size, horizontalFold(350.dp, 390.dp, size.width))
            appTest(TestPlayer(emptyList()), window = window, onImport = {}) {
                assertTrue(dpBounds(TestTags.EmptyImport, window).bottom <= 350.dp + Rounding, "$size")
            }
        }
    }

    @Test
    fun foldLeftOverFromAnotherWindow_changesNothing() {
        val window = TestWindow(DpSize(678.dp, 466.dp))
        appTest(window = window) {
            openPlayer()
            val before = (controls + TestTags.PlayerDisc).map { bounds(it) }

            runOnUiThread {
                window.fold = Fold(DpRect(182.dp, 0.dp, 222.dp, 669.dp), isVertical = true)
            }
            waitForIdle()
            assertEquals(before, (controls + TestTags.PlayerDisc).map { bounds(it) })
        }
    }

    private fun horizontalFold(top: Dp, bottom: Dp, width: Dp) =
        Fold(DpRect(0.dp, top, width, bottom), isVertical = false)

    private companion object {
        val Rounding = 1.dp
    }
}
