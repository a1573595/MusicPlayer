package com.a1573595.musicplayer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeUIViewController
import com.a1573595.musicplayer.ui.LoadingDisc
import com.a1573595.musicplayer.ui.grooveBackground
import com.a1573595.musicplayer.ui.theme.MusicPlayerTheme
import platform.UIKit.UIViewController

fun MainViewController(): UIViewController = ComposeUIViewController {
    MusicPlayerTheme {
        Box(Modifier.fillMaxSize().grooveBackground(), contentAlignment = Alignment.Center) {
            LoadingDisc()
        }
    }
}
