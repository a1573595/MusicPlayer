package com.a1573595.musicplayer.ui.playsong

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.a1573595.musicplayer.domain.player.PlaybackCoordinator
import com.a1573595.musicplayer.domain.player.PlaybackState
import com.a1573595.musicplayer.resources.Res
import com.a1573595.musicplayer.resources.back
import com.a1573595.musicplayer.resources.ic_back
import com.a1573595.musicplayer.ui.TestTags
import com.a1573595.musicplayer.ui.VinylDisc
import com.a1573595.musicplayer.ui.screenInsets
import com.a1573595.musicplayer.ui.sharedDisc
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PlaySongScreen(
    player: PlaybackCoordinator,
    state: PlaybackState,
    discAngle: () -> Float,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isVisible = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    var pane by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var disc by remember { mutableStateOf<LayoutCoordinates?>(null) }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.screenInsets)
            .onPlaced { pane = it }
    ) {
        val placedDisc = Modifier.aspectRatio(1f).onPlaced { disc = it }

        if (maxHeight >= 480.dp) {
            val discSize = min(min(maxWidth * 0.72f, maxHeight * 0.44f), 480.dp)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxSize().padding(top = 56.dp)
            ) {
                PlayerDisc(
                    angle = discAngle,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .sizeIn(maxWidth = discSize, maxHeight = discSize)
                        .then(placedDisc)
                )
                Controls(player, state, isVisible)
            }
        } else {
            val discSize = min(maxWidth * 0.45f, maxHeight) - 48.dp

            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxWidth(0.45f).fillMaxHeight().padding(start = 32.dp)
                ) {
                    PlayerDisc(
                        angle = discAngle,
                        modifier = Modifier
                            .sizeIn(maxWidth = discSize, maxHeight = discSize)
                            .then(placedDisc)
                    )
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Controls(player, state, isVisible)
                }
            }
        }

        IconButton(onClick = onBack, modifier = Modifier.padding(8.dp).testTag(TestTags.BackButton)) {
            Icon(painterResource(Res.drawable.ic_back), contentDescription = stringResource(Res.string.back))
        }
        FloatingHearts(
            isActive = state.isPlaying && isVisible,
            origin = {
                val source = disc?.takeIf { it.isAttached }
                source?.let {
                    pane?.localPositionOf(it, Offset(it.size.width * 0.89f, it.size.height * 0.89f))
                } ?: Offset.Zero
            }
        )
    }
}

@Composable
private fun PlayerDisc(angle: () -> Float, modifier: Modifier = Modifier) {
    VinylDisc(angle, modifier.sharedDisc().testTag(TestTags.PlayerDisc))
}

@Composable
private fun Controls(player: PlaybackCoordinator, state: PlaybackState, isVisible: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 480.dp).fillMaxWidth()
    ) {
        PlaySongTrackInfo(player, state, isVisible)
        PlaySongControls(player, state, Modifier.padding(top = 2.dp))
    }
}
