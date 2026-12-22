package com.a1573595.musicplayer.ui

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.DisplayFeature
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker

/** The hinge of [activity]'s window while the device is half open. */
@Composable
fun halfOpenFold(activity: Activity): Fold? {
    val layouts = remember(activity) { WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity) }
    val layout by layouts.collectAsStateWithLifecycle(initialValue = null)

    return layout?.displayFeatures?.halfOpenFold(LocalDensity.current)
}

internal fun List<DisplayFeature>.halfOpenFold(density: Density): Fold? {
    val feature = filterIsInstance<FoldingFeature>()
        .firstOrNull { it.state == FoldingFeature.State.HALF_OPENED } ?: return null
    val bounds = with(density) {
        DpRect(
            left = feature.bounds.left.toDp(),
            top = feature.bounds.top.toDp(),
            right = feature.bounds.right.toDp(),
            bottom = feature.bounds.bottom.toDp()
        )
    }

    return Fold(bounds, isVertical = feature.orientation == FoldingFeature.Orientation.VERTICAL)
}
