package com.a1573595.musicplayer

import androidx.compose.runtime.getValue
import androidx.compose.ui.window.ComposeUIViewController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.a1573595.musicplayer.ui.MusicPlayerApp
import com.a1573595.musicplayer.ui.ProjectUrl
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController

fun MainViewController(onStatusBarHidden: (Boolean) -> Unit): UIViewController {
    if (player.state.value.songs == null) player.reloadSongs()

    return ComposeUIViewController {
        val message by appMessage.collectAsStateWithLifecycle()

        MusicPlayerApp(
            player = player,
            onOpenProject = { openUrl(ProjectUrl) },
            message = message,
            onMessageShown = { appMessage.value = null },
            onStatusBarHidden = onStatusBarHidden
        )
    }
}

private fun openUrl(url: String) {
    UIApplication.sharedApplication.openURL(NSURL(string = url), emptyMap<Any?, Any>(), null)
}
