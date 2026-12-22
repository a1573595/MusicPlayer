package com.a1573595.musicplayer.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp

/** Below this height the player puts the disc beside the controls. */
internal val StackedPlayerMinHeight = 480.dp

/** A half-open hinge. On many devices its [bounds] have no width or no height, and it still counts. */
data class Fold(val bounds: DpRect, val isVertical: Boolean)

/**
 * @param size the whole window, with the system bars and without regard to the keyboard.
 * @param playerHeight what the system bars leave of the height.
 */
internal class WindowLayout(size: DpSize, playerHeight: Dp, fold: Fold?) {
    // While a device changes its posture, the fold can still have the place it had in the last window.
    private val usableFold = fold?.takeIf { playerHeight >= StackedPlayerMinHeight && it.bounds.isInside(size) }

    val isSideBySide = size.width >= 600.dp && size.height >= 480.dp
    val verticalFold = usableFold?.takeIf { it.isVertical && isSideBySide }?.bounds
    val horizontalFold = usableFold?.takeUnless { it.isVertical }?.bounds
    val listWidth = verticalFold?.left ?: (size.width * 0.4f).coerceIn(280.dp, 420.dp)
    val playerWidth = size.width - (verticalFold?.right ?: listWidth)
}

private fun DpRect.isInside(size: DpSize): Boolean {
    val rounding = 1.dp
    return left >= -rounding && top >= -rounding &&
        right <= size.width + rounding && bottom <= size.height + rounding
}
