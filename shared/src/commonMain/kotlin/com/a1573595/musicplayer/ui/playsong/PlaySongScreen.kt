package com.a1573595.musicplayer.ui.playsong

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.min
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.a1573595.musicplayer.domain.player.PlaybackCoordinator
import com.a1573595.musicplayer.domain.player.PlaybackState
import com.a1573595.musicplayer.resources.Res
import com.a1573595.musicplayer.resources.back
import com.a1573595.musicplayer.resources.ic_back
import com.a1573595.musicplayer.ui.StackedPlayerMinHeight
import com.a1573595.musicplayer.ui.TestTags
import com.a1573595.musicplayer.ui.VinylDisc
import com.a1573595.musicplayer.ui.sharedDisc
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val MaxDiscSize = 480.dp

/** Leaves the controls, in 55% of the width, enough for five buttons and their margins. */
private val BesideDiscMinWidth = 560.dp

/**
 * @param insets what the content keeps clear of, on the sides where the screen touches the window's edge.
 * @param fold a horizontal fold. The disc stays above it and the controls below.
 * @param onBack null where there is nothing to go back to, which removes the back button.
 */
@Composable
internal fun PlaySongScreen(
    player: PlaybackCoordinator,
    state: PlaybackState,
    discAngle: () -> Float,
    insets: WindowInsets,
    fold: DpRect?,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isVisible = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    var pane by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var placedDisc by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val disc = @Composable { maxSize: Dp, discModifier: Modifier ->
        VinylDisc(
            angle = discAngle,
            modifier = discModifier
                .sizeIn(maxWidth = maxSize, maxHeight = maxSize)
                .aspectRatio(1f)
                .onPlaced { placedDisc = it }
                .sharedDisc()
                .testTag(TestTags.PlayerDisc)
        )
    }
    val controls = @Composable { Controls(player, state, isVisible) }

    Box(modifier.fillMaxSize()) {
        if (fold != null) {
            FoldedPlayer(fold, insets, disc, controls)
        } else {
            FlatPlayer(topSpace = if (onBack != null) 56.dp else 16.dp, insets, disc, controls)
        }

        Box(Modifier.fillMaxSize().windowInsetsPadding(insets).onPlaced { pane = it }) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.padding(8.dp).testTag(TestTags.BackButton)
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_back),
                        contentDescription = stringResource(Res.string.back)
                    )
                }
            }
            FloatingHearts(
                isActive = state.isPlaying && isVisible,
                origin = {
                    val source = placedDisc?.takeIf { it.isAttached }
                    source?.let {
                        pane?.localPositionOf(it, Offset(it.size.width * 0.89f, it.size.height * 0.89f))
                    } ?: Offset.Zero
                }
            )
        }
    }
}

@Composable
private fun FlatPlayer(
    topSpace: Dp,
    insets: WindowInsets,
    disc: @Composable (maxSize: Dp, modifier: Modifier) -> Unit,
    controls: @Composable () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(insets)) {
        if (maxHeight >= StackedPlayerMinHeight || maxWidth < BesideDiscMinWidth) {
            val discSize = min(min(maxWidth * 0.72f, maxHeight * 0.44f), MaxDiscSize)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxSize().padding(top = topSpace)
            ) {
                disc(discSize, Modifier.weight(1f, fill = false))
                controls()
            }
        } else {
            val discSize = min(maxWidth * 0.45f, maxHeight) - 48.dp

            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxWidth(0.45f).fillMaxHeight().padding(start = 32.dp)
                ) {
                    disc(discSize, Modifier)
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    controls()
                }
            }
        }
    }
}

@Composable
private fun FoldedPlayer(
    fold: DpRect,
    insets: WindowInsets,
    disc: @Composable (maxSize: Dp, modifier: Modifier) -> Unit,
    controls: @Composable () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(fold.top)
                .windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
        ) {
            disc(min(min(maxWidth * 0.72f, maxHeight - 40.dp), MaxDiscSize), Modifier)
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = fold.height)
                .windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
        ) {
            controls()
        }
    }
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
