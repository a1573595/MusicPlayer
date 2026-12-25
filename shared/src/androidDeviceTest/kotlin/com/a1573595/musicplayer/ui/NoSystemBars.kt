package com.a1573595.musicplayer.ui

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsCompat.Type

/**
 * Hides the system bars and the cutout from the content. Consuming them is not enough, because the app reads their
 * height to choose its layout, and at the lower density of a test it is too many dp.
 */
@Composable
internal fun NoSystemBars() {
    val view = LocalView.current

    DisposableEffect(view) {
        val parent = view.parent as View
        ViewCompat.setOnApplyWindowInsetsListener(parent) { _, insets ->
            WindowInsetsCompat.Builder(insets).setInsets(Type.systemBars() or Type.displayCutout(), Insets.NONE).build()
        }
        parent.requestApplyInsets()
        onDispose { ViewCompat.setOnApplyWindowInsetsListener(parent, null) }
    }
}
