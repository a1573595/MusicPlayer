package com.a1573595.musicplayer.ui.playsong

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.a1573595.musicplayer.resources.Res
import com.a1573595.musicplayer.resources.back
import com.a1573595.musicplayer.resources.ic_back
import com.a1573595.musicplayer.ui.TestTags
import com.a1573595.musicplayer.ui.VinylDisc
import com.a1573595.musicplayer.ui.screenInsets
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PlaySongScreen(discAngle: () -> Float, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.screenInsets)) {
        VinylDisc(
            angle = discAngle,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.72f)
                .aspectRatio(1f)
                .testTag(TestTags.PlayerDisc)
        )
        IconButton(onClick = onBack, modifier = Modifier.padding(8.dp).testTag(TestTags.BackButton)) {
            Icon(painterResource(Res.drawable.ic_back), contentDescription = stringResource(Res.string.back))
        }
    }
}
