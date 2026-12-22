package com.a1573595.musicplayer.ui.playsong

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.a1573595.musicplayer.domain.player.PlaybackCoordinator
import com.a1573595.musicplayer.domain.player.PlaybackState
import com.a1573595.musicplayer.resources.Res
import com.a1573595.musicplayer.resources.ic_next
import com.a1573595.musicplayer.resources.ic_random
import com.a1573595.musicplayer.resources.ic_repeat
import com.a1573595.musicplayer.resources.next
import com.a1573595.musicplayer.resources.previous
import com.a1573595.musicplayer.resources.random
import com.a1573595.musicplayer.resources.random_off
import com.a1573595.musicplayer.resources.random_on
import com.a1573595.musicplayer.resources.repeat
import com.a1573595.musicplayer.resources.repeat_off
import com.a1573595.musicplayer.resources.repeat_on
import com.a1573595.musicplayer.ui.TestTags
import com.a1573595.musicplayer.ui.sharedPlayButton
import com.a1573595.musicplayer.ui.theme.InactiveControlAlpha
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PlaySongControls(
    player: PlaybackCoordinator,
    state: PlaybackState,
    modifier: Modifier = Modifier
) {
    val hasSong = state.currentSong != null

    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.widthIn(max = 352.dp).fillMaxWidth()
    ) {
        ToggleButton(
            icon = Res.drawable.ic_repeat,
            description = Res.string.repeat,
            stateDescription = if (state.isRepeat) Res.string.repeat_on else Res.string.repeat_off,
            isOn = state.isRepeat,
            enabled = hasSong,
            onClick = player::toggleRepeat,
            modifier = Modifier.testTag(TestTags.repeatButton(state.isRepeat))
        )
        SkipButton(
            description = Res.string.previous,
            isForward = false,
            enabled = hasSong,
            onClick = player::skipToPrevious,
            modifier = Modifier.testTag(TestTags.PreviousButton)
        )
        PlayPauseButton(
            isPlaying = state.isPlaying,
            enabled = hasSong,
            onClick = player::togglePlay,
            modifier = Modifier
                .sharedPlayButton()
                .size(64.dp)
                .testTag(TestTags.playPauseButton(state.isPlaying))
        )
        SkipButton(
            description = Res.string.next,
            isForward = true,
            enabled = hasSong,
            onClick = player::skipToNext,
            modifier = Modifier.testTag(TestTags.NextButton)
        )
        ToggleButton(
            icon = Res.drawable.ic_random,
            description = Res.string.random,
            stateDescription = if (state.isRandom) Res.string.random_on else Res.string.random_off,
            isOn = state.isRandom,
            enabled = hasSong,
            onClick = player::toggleRandom,
            modifier = Modifier.testTag(TestTags.randomButton(state.isRandom))
        )
    }
}

@Composable
private fun ToggleButton(
    icon: DrawableResource,
    description: StringResource,
    stateDescription: StringResource,
    isOn: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val descriptionText = stringResource(description)
    val stateText = stringResource(stateDescription)
    val accent = MaterialTheme.colorScheme.primary

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .toggleable(value = isOn, enabled = enabled, role = Role.Checkbox, onValueChange = { onClick() })
            .semantics {
                contentDescription = descriptionText
                this.stateDescription = stateText
            }
            .drawBehind {
                if (isOn) drawCircle(accent, 2.5.dp.toPx(), center + Offset(0f, 19.dp.toPx()))
            }
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = if (isOn) accent else MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.alpha(if (isOn) 1f else InactiveControlAlpha)
        )
    }
}

@Composable
private fun SkipButton(
    description: StringResource,
    isForward: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val scale = remember { Animatable(1f) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button) {
                onClick()
                scope.launch {
                    scale.animateTo(1.2f, tween(durationMillis = 200))
                    scale.animateTo(1f, tween(durationMillis = 200))
                }
            }
    ) {
        Icon(
            painter = painterResource(Res.drawable.ic_next),
            contentDescription = stringResource(description),
            modifier = Modifier.graphicsLayer {
                scaleX = if (isForward) scale.value else -scale.value
                scaleY = scale.value
            }
        )
    }
}
