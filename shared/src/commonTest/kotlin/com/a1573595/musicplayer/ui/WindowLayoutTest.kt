package com.a1573595.musicplayer.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WindowLayoutTest {
    @Test
    fun oneScreenAtATime_whereTheWindowIsNarrowOrLow() {
        val windows = listOf(
            393 to 852, 448 to 997, 852 to 393, 997 to 448, // phones
            466 to 678, 678 to 466, 475 to 669, // iPhone Duo, closed and split
            420 to 800, 443 to 970, 426 to 883, // Android split screen and folded
            599 to 800, 700 to 479
        )
        for ((width, height) in windows) assertEquals(false, isSideBySide(width, height), "$width x $height")
    }

    @Test
    fun sideBySide_from600By480() {
        val windows = listOf(
            1097 to 527, // a large phone with the smallest display size
            669 to 951, 951 to 669, // iPhone Duo, open
            756 to 1158, 1376 to 1032, 688 to 1032, // iPad
            1280 to 800, 800 to 1280, 640 to 800, // Android tablet
            852 to 883, 883 to 852, // Pixel foldable, open
            600 to 800, 700 to 480
        )
        for ((width, height) in windows) assertEquals(true, isSideBySide(width, height), "$width x $height")
    }

    @Test
    fun list_takesFortyPercent_between280And420() {
        for ((width, list) in listOf(600 to 280, 700 to 280, 900 to 360, 1050 to 420, 1376 to 420)) {
            val layout = layout(width, 800)
            assertEquals(list.dp, layout.listWidth)
            assertEquals((width - list).dp, layout.playerWidth)
        }
    }

    @Test
    fun verticalFold_dividesTheWindow() {
        val wide = layout(951, 669, verticalFold(455f, 495f, 669f))
        assertEquals(455.dp, wide.listWidth)
        assertEquals(456.dp, wide.playerWidth)

        val withoutWidth = layout(852, 883, verticalFold(426f, 426f, 883f))
        assertEquals(426.dp, withoutWidth.listWidth)
        assertEquals(426.dp, withoutWidth.playerWidth)
    }

    @Test
    fun verticalFold_isIgnored_withOneScreenAtATime() =
        assertNull(layout(466, 678, verticalFold(233f, 233f, 678f)).verticalFold)

    @Test
    fun horizontalFold_counts_inBothLayouts_evenWithoutHeight() {
        assertEquals(485.dp, layout(443, 970, horizontalFold(485f, 485f, 443f)).horizontalFold?.top)
        assertEquals(495.dp, layout(669, 951, horizontalFold(455f, 495f, 669f)).horizontalFold?.bottom)
    }

    @Test
    fun foldOutsideTheWindow_isIgnored() {
        val stale = layout(678, 466, playerHeight = 466, fold = verticalFold(182f, 222f, 669f))
        assertNull(stale.verticalFold)

        val folds = listOf(verticalFold(182f, 222f, 951f), verticalFold(640f, 680f, 800f), horizontalFold(780f, 820f, 669f))
        for (fold in folds) {
            val layout = layout(669, 800, fold)
            assertNull(layout.verticalFold, "$fold")
            assertNull(layout.horizontalFold, "$fold")
        }
    }

    @Test
    fun fold_isIgnored_whenThePlayerIsLow() {
        assertNull(layout(443, 500, horizontalFold(250f, 250f, 443f), playerHeight = 479).horizontalFold)
        assertEquals(250.dp, layout(443, 500, horizontalFold(250f, 250f, 443f), playerHeight = 480).horizontalFold?.top)
    }

    private fun isSideBySide(width: Int, height: Int) = layout(width, height).isSideBySide

    private fun layout(width: Int, height: Int, fold: Fold? = null, playerHeight: Int = height) =
        WindowLayout(DpSize(width.dp, height.dp), playerHeight.dp, fold)

    private fun verticalFold(left: Float, right: Float, height: Float) =
        Fold(DpRect(left.dp, 0.dp, right.dp, height.dp), isVertical = true)

    private fun horizontalFold(top: Float, bottom: Float, width: Float) =
        Fold(DpRect(0.dp, top.dp, width.dp, bottom.dp), isVertical = false)
}
