package com.a1573595.musicplayer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.uikit.LocalUIViewController
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeUIViewController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.a1573595.musicplayer.ui.Fold
import com.a1573595.musicplayer.ui.MusicPlayerApp
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController

private var fold by mutableStateOf<Fold?>(null)

/** Tells the UI where the hinge is while the device is half open, in points from the window's corner. */
fun showFold(left: Double, top: Double, right: Double, bottom: Double) {
    fold = Fold(DpRect(left.dp, top.dp, right.dp, bottom.dp), isVertical = bottom - top > right - left)
}

fun removeFold() {
    fold = null
}

fun MainViewController(onStatusBarHidden: (Boolean) -> Unit): UIViewController = ComposeUIViewController {
    val message by appMessage.collectAsStateWithLifecycle()
    val screen = LocalUIViewController.current
    // The widget can launch the app in the background, which builds this screen but never starts it.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { loadSongsForTheFirstTime() }

    MusicPlayerApp(
        player = player,
        onOpenUrl = ::openUrl,
        fold = fold,
        onImport = { songImporter.open(screen) },
        message = message,
        onMessageShown = { appMessage.value = null },
        onStatusBarHidden = onStatusBarHidden
    )
}

private fun openUrl(url: String) {
    UIApplication.sharedApplication.openURL(NSURL(string = url), emptyMap<Any?, Any>(), null)
}
