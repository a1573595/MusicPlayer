package com.a1573595.musicplayer.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import com.a1573595.musicplayer.ui.theme.MusicPlayerTheme
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class VinylDiscTest {
    @Test
    fun playingDisc_turnsOnceInFourSeconds() = runComposeUiTest {
        var angle = { 0f }
        mainClock.autoAdvance = false
        setContent { angle = rememberDiscAngle(isTurning = true) }

        mainClock.advanceTimeBy(1_000)
        assertAngle(90f, angle())
        mainClock.advanceTimeBy(1_000)
        assertAngle(180f, angle())
        mainClock.advanceTimeBy(2_000)
        assertAngle(0f, angle())
    }

    @Test
    fun pausedDisc_goesOnFromWhereItStopped() = runComposeUiTest {
        var isTurning by mutableStateOf(true)
        var angle = { 0f }
        mainClock.autoAdvance = false
        setContent { angle = rememberDiscAngle(isTurning) }
        mainClock.advanceTimeBy(1_000)

        isTurning = false
        mainClock.advanceTimeBy(500)
        val stopped = angle()
        assertAngle(90f, stopped)
        mainClock.advanceTimeBy(1_000)
        assertEquals(stopped, angle())

        isTurning = true
        mainClock.advanceTimeBy(1_000)
        assertAngle(stopped + 90f, angle())
    }

    @Test
    fun loadingDisc_turnsOnceInFourSeconds() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            // At density 1, one pixel of the arc is about 4 degrees.
            CompositionLocalProvider(LocalDensity provides Density(4f)) {
                MusicPlayerTheme { LoadingDisc() }
            }
        }

        mainClock.advanceTimeBy(1_000)
        assertAngle(90f, drawnAngle())
        mainClock.advanceTimeBy(1_000)
        assertAngle(180f, drawnAngle())
        mainClock.advanceTimeBy(2_000)
        assertAngle(0f, drawnAngle())
    }

    /** Read from the dark arc on the label, whose middle is at the bottom of a disc that has not turned. */
    private fun ComposeUiTest.drawnAngle(): Float {
        val pixels = node(TestTags.SongListLoading).captureToImage().toPixelMap()
        val center = pixels.width / 2f
        val arc = (0 until 360).map { it * PI / 180 }.filter {
            val x = (center + center * 0.25f * cos(it)).roundToInt()
            val y = (center + center * 0.25f * sin(it)).roundToInt()
            pixels[x, y].luminance() < 0.2f
        }
        assertTrue(arc.size in 90..120, "the arc covers ${arc.size} degrees")
        return (atan2(arc.sumOf { sin(it) }, arc.sumOf { cos(it) }) * 180 / PI).toFloat() - 90f
    }

    /** A disc starts to turn up to two frames after the clock, which is 3 degrees. */
    private fun assertAngle(expected: Float, actual: Float) {
        val difference = (actual - expected).mod(360f)
        assertTrue(minOf(difference, 360f - difference) <= 4f, "expected $expected degrees, but was $actual")
    }
}
