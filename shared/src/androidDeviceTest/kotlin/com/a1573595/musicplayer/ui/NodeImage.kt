package com.a1573595.musicplayer.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.unit.roundToIntRect
import androidx.test.platform.app.InstrumentationRegistry

/** Draws the window again, because `captureToImage` needs Android 8. */
internal fun SemanticsNodeInteraction.image(): ImageBitmap {
    val node = fetchSemanticsNode()
    val bounds = node.boundsInWindow.roundToIntRect()
    val bitmap = Bitmap.createBitmap(bounds.width, bounds.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap).apply { translate(-bounds.left.toFloat(), -bounds.top.toFloat()) }

    InstrumentationRegistry.getInstrumentation().runOnMainSync {
        (node.root as ViewRootForTest).view.rootView.draw(canvas)
    }
    return bitmap.asImageBitmap()
}
