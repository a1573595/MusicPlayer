package com.a1573595.musicplayer.ui

import android.graphics.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.window.layout.FoldingFeature
import androidx.window.layout.FoldingFeature.Orientation.Companion.HORIZONTAL
import androidx.window.layout.FoldingFeature.Orientation.Companion.VERTICAL
import androidx.window.layout.FoldingFeature.State.Companion.FLAT
import androidx.window.layout.FoldingFeature.State.Companion.HALF_OPENED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FoldTest {
    private val density = Density(3f)

    @Test
    fun halfOpenFold_isMeasuredInDp_evenWithoutWidthOrHeight() {
        assertEquals(
            Fold(DpRect(426.dp, 0.dp, 426.dp, 883.dp), isVertical = true),
            fold(Rect(1278, 0, 1278, 2649), VERTICAL, HALF_OPENED)
        )
        assertEquals(
            Fold(DpRect(0.dp, 441.dp, 852.dp, 441.dp), isVertical = false),
            fold(Rect(0, 1323, 2556, 1323), HORIZONTAL, HALF_OPENED)
        )
    }

    @Test
    fun flatFold_isLeftOut() = assertNull(fold(Rect(1278, 0, 1278, 2649), VERTICAL, FLAT))

    private fun fold(bounds: Rect, orientation: FoldingFeature.Orientation, state: FoldingFeature.State): Fold? {
        val feature = object : FoldingFeature {
            override val bounds = bounds
            override val orientation = orientation
            override val state = state
            override val isSeparating = true
            override val occlusionType = FoldingFeature.OcclusionType.NONE
        }
        return listOf(feature).halfOpenFold(density)
    }
}
