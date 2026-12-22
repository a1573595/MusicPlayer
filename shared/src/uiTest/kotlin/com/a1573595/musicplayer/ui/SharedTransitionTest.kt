package com.a1573595.musicplayer.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import com.a1573595.musicplayer.TestPlayer
import com.a1573595.musicplayer.testSong
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val LongName = "A very long song title that has to scroll in both places because it never fits"

@OptIn(ExperimentalTestApi::class)
class SharedTransitionTest {
    private val inList =
        listOf(TestTags.MiniPlayerDisc, TestTags.MiniPlayerTitle, TestTags.miniPlayerPlayPause(false))
    private val inPlayer = listOf(TestTags.PlayerDisc, TestTags.TrackTitle, TestTags.playPauseButton(false))
    private val notShared = listOf(TestTags.TrackProgress, TestTags.TrackDuration, TestTags.SeekBar)

    @Test
    fun discTitleAndPlayButton_moveBothWays_inPortrait() = movesBothWays(PhonePortrait)

    @Test
    fun discTitleAndPlayButton_moveBothWays_inLandscape() = movesBothWays(PhoneLandscape)

    private fun movesBothWays(size: DpSize) = appTest(size = size) {
        mainClock.autoAdvance = false
        mainClock.advanceTimeBy(2_000)
        val list = visibleBounds(inList)

        node(TestTags.MiniPlayer).performClick()
        mainClock.advanceTimeBy(500)
        val forward = visibleBounds(inPlayer)
        val fixed = visibleBounds(notShared)
        mainClock.advanceTimeBy(1_500)
        val player = visibleBounds(inPlayer)
        assertAllBetween(list, forward, player)
        assertEquals(visibleBounds(notShared), fixed, "time and seek bar stay in place")
        assertEquals(0.75f, fractionOf(list[0], forward[0], player[0]), 0.05f, "decelerates over a second")

        node(TestTags.BackButton).performClick()
        mainClock.advanceTimeBy(500)
        assertAllBetween(player, visibleBounds(inPlayer), list)
        mainClock.advanceTimeBy(1_500)
        assertOnList()
        assertEquals(list, visibleBounds(inList))
    }

    @Test
    fun backGesture_followsTheFinger_andReturnsWhenCancelled() = gestureTest {
        val player = visibleBounds(inPlayer)

        startGesture(0.25f)
        val quarter = visibleBounds(inPlayer)
        progressGesture(0.5f)
        val half = visibleBounds(inPlayer)
        for (index in inPlayer.indices) {
            val distances = listOf(player, quarter, half).map { it[index].distanceTo(player[index]) }
            assertTrue(distances[1] > 1f && distances[2] > distances[1] + 1f, "${inPlayer[index]} $distances")
        }

        runOnUiThread { back.backCancelled() }
        mainClock.advanceTimeBy(2_000)
        assertOnPlayer()
        assertEquals(player, visibleBounds(inPlayer))
    }

    @Test
    fun backGesture_returnsToTheListWhenCompleted() = gestureTest {
        startGesture(0.5f)
        runOnUiThread { back.backCompleted() }
        mainClock.advanceTimeBy(2_000)

        assertOnList()
    }

    @Test
    fun heldGesture_showsTheTitleOnce_andFullyOpaque() = gestureTest {
        val opaque = strongestContrast(node(TestTags.TrackTitle).captureToImage())
        startGesture(0f)

        for (progress in listOf(0.05f, 0.15f, 0.25f, 0.5f)) {
            progressGesture(progress)
            val contrast = strongestContrast(node(TestTags.MiniPlayerTitle).captureToImage())
            assertEquals(opaque, contrast, 0.02f, "at $progress")
        }
    }

    @Test
    fun heldGesture_keepsTheDiscTurning_whilePlaying() = gestureTest(isPlaying = true) {
        startGesture(0.5f)
        val disc = pixels(TestTags.MiniPlayerDisc)
        mainClock.advanceTimeBy(250)

        assertFalse(disc.contentEquals(pixels(TestTags.MiniPlayerDisc)))
    }

    @Test
    fun heldGesture_keepsALongTitleStill_untilItEnds() =
        gestureTest(TestPlayer(listOf(testSong(1, LongName)))) {
            startGesture(0.5f)
            val title = pixels(TestTags.MiniPlayerTitle)
            mainClock.advanceTimeBy(3_000)
            assertContentEquals(title, pixels(TestTags.MiniPlayerTitle))

            runOnUiThread { back.backCancelled() }
            mainClock.advanceTimeBy(2_000)
            val settled = pixels(TestTags.TrackTitle)
            mainClock.advanceTimeBy(3_000)
            assertFalse(settled.contentEquals(pixels(TestTags.TrackTitle)), "the title scrolls again")
        }

    @Test
    fun backGesture_onTheWayToThePlayer_returnsToAListThatReactsAtOnce() {
        val back = DirectNavigationEventInput()
        appTest(back = back, blocksBack = false) {
            mainClock.autoAdvance = false
            node(TestTags.MiniPlayer).performClick()
            mainClock.advanceTimeBy(500)

            Gesture(this, back).startGesture(0.5f)
            runOnUiThread { back.backCompleted() }
            mainClock.advanceTimeBy(2_000)
            assertOnList()

            node(TestTags.MiniPlayer).performClick()
            mainClock.advanceTimeBy(2_000)
            assertOnPlayer()
        }
    }

    private class Gesture(test: ComposeUiTest, val back: DirectNavigationEventInput) : ComposeUiTest by test {
        fun startGesture(progress: Float) {
            runOnUiThread { back.backStarted(event(0f)) }
            mainClock.advanceTimeBy(100)
            progressGesture(progress)
        }

        fun progressGesture(progress: Float) {
            runOnUiThread { back.backProgressed(event(progress)) }
            mainClock.advanceTimeBy(100)
        }

        private fun event(progress: Float) = NavigationEvent(
            touchX = progress * 402f,
            touchY = 400f,
            progress = progress,
            swipeEdge = NavigationEvent.EDGE_LEFT
        )
    }

    /** Starts on the player, with the clock stopped. */
    private fun gestureTest(
        player: TestPlayer = TestPlayer(),
        isPlaying: Boolean = false,
        test: Gesture.() -> Unit
    ) {
        val back = DirectNavigationEventInput()
        appTest(player, back = back) {
            mainClock.autoAdvance = false
            if (isPlaying) runOnUiThread { player.player.play() }
            node(TestTags.MiniPlayer).performClick()
            mainClock.advanceTimeBy(2_000)
            assertOnPlayer()

            Gesture(this, back).test()
        }
    }

    private fun ComposeUiTest.visibleBounds(tags: List<String>): List<Rect> =
        tags.map { node(it).fetchSemanticsNode().boundsInRoot }

    private fun ComposeUiTest.pixels(tag: String): IntArray =
        node(tag).captureToImage().run { IntArray(width * height).also { readPixels(it) } }

    private fun assertAllBetween(start: List<Rect>, middle: List<Rect>, end: List<Rect>) {
        for (index in inPlayer.indices) {
            val edges = start[index].edges().zip(end[index].edges()).zip(middle[index].edges())
                .filter { (ends, _) -> abs(ends.first - ends.second) > 2f }
            assertTrue(edges.size >= 2, "${inPlayer[index]} ends where it starts")
            for ((ends, edge) in edges) {
                val isBetween = edge > minOf(ends.first, ends.second) && edge < maxOf(ends.first, ends.second)
                assertTrue(isBetween, "${inPlayer[index]} ${start[index]} ${middle[index]} ${end[index]}")
            }
        }
    }

    private fun fractionOf(start: Rect, middle: Rect, end: Rect) = (middle.top - start.top) / (end.top - start.top)

    private fun Rect.edges() = listOf(left, top, right, bottom)

    private fun Rect.distanceTo(other: Rect) = edges().zip(other.edges()).maxOf { (a, b) -> abs(a - b) }

    private fun strongestContrast(image: ImageBitmap): Float {
        val pixels = image.toPixelMap()
        val levels = (0 until image.height).flatMap { y ->
            (0 until image.width).map { x -> pixels[x, y].luminance() }
        }
        return levels.max() - levels.min()
    }
}
