package com.a1573595.musicplayer.ui

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
internal fun Modifier.grooveBackground(): Modifier {
    val colorScheme = MaterialTheme.colorScheme

    return background(colorScheme.background)
        .clipToBounds()
        .drawBehind {
            val grooveCenter = Offset(size.width * 0.86f, size.height * 0.9f)
            val stroke = Stroke(1.5.dp.toPx())
            var radius = 90.dp.toPx()

            while (radius < size.maxDimension * 1.25f) {
                drawCircle(colorScheme.onBackground, radius, grooveCenter, alpha = 0.06f, style = stroke)
                radius += 46.dp.toPx()
            }
        }
}
