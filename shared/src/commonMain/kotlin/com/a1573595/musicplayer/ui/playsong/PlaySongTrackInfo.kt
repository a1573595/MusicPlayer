package com.a1573595.musicplayer.ui.playsong

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.a1573595.musicplayer.common.format.TimeFormatter
import com.a1573595.musicplayer.common.format.toSystemText
import com.a1573595.musicplayer.domain.player.PlaybackCoordinator
import com.a1573595.musicplayer.domain.player.PlaybackState
import com.a1573595.musicplayer.resources.Res
import com.a1573595.musicplayer.resources.playback_position
import com.a1573595.musicplayer.ui.TestTags
import com.a1573595.musicplayer.ui.sharedTitle
import org.jetbrains.compose.resources.stringResource

private const val ProgressPollMillis = 500L

@Composable
internal fun PlaySongTrackInfo(
    player: PlaybackCoordinator,
    state: PlaybackState,
    isVisible: Boolean,
    modifier: Modifier = Modifier
) {
    val song = state.currentSong
    val duration = song?.duration ?: 0L
    var progress by remember { mutableIntStateOf(player.progress()) }
    var isDragging by remember { mutableStateOf(false) }

    // The player does not announce its position.
    LaunchedEffect(player, state, isVisible, isDragging) {
        if (!isVisible || isDragging) return@LaunchedEffect
        do {
            progress = player.progress()
            delayToFrame(ProgressPollMillis)
        } while (state.isPlaying)
    }

    Column(modifier) {
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxWidth().heightIn(min = 38.dp)
        ) {
            if (song != null) {
                Text(
                    text = song.name.toSystemText(),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    modifier = Modifier.sharedTitle().testTag(TestTags.TrackTitle)
                )
            }
        }
        Box {
            SeekBar(
                progress = progress,
                max = (duration / 1000).toInt(),
                enabled = song != null,
                onDrag = {
                    isDragging = true
                    progress = it
                },
                onDragEnd = {
                    player.seekTo(progress)
                    isDragging = false
                }
            )
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(top = 36.dp)
            ) {
                TimeText(progress * 1000L, Modifier.testTag(TestTags.TrackProgress))
                TimeText(duration, Modifier.testTag(TestTags.TrackDuration))
            }
        }
    }
}

@Composable
private fun TimeText(millis: Long, modifier: Modifier = Modifier) {
    Text(
        text = TimeFormatter.timeMillisToTime(millis),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeekBar(
    progress: Int,
    max: Int,
    enabled: Boolean,
    onDrag: (Int) -> Unit,
    onDragEnd: () -> Unit
) {
    val description = stringResource(Res.string.playback_position)
    val trackColor = MaterialTheme.colorScheme.outline
    val accent = MaterialTheme.colorScheme.primary
    val slider = remember(max) { SliderState(trackRange = 0f..max.coerceAtLeast(1).toFloat()) }
    slider.value = progress.toFloat()
    // For screen readers: up to 20 moves of at least a second. Without steps, iOS moves to the end at once.
    val steps = (max - 1).coerceIn(1, 19)

    Slider(
        state = slider,
        onValueChange = { onDrag(it.toInt()) },
        onValueChangeFinished = onDragEnd,
        enabled = enabled,
        // Drawn, because background() adds semantics, which makes the name a stop of its own in TalkBack.
        thumb = { Box(Modifier.size(18.dp).drawBehind { drawCircle(accent) }) },
        track = {
            Box(
                Modifier.fillMaxWidth().drawBehind {
                    val width = 4.dp.toPx()
                    val filled = size.width * it.coercedValueAsFraction
                    val isRtl = layoutDirection == LayoutDirection.Rtl
                    val start = if (isRtl) size.width else 0f
                    val end = if (isRtl) size.width - filled else filled
                    drawLine(trackColor, Offset(0f, center.y), Offset(size.width, center.y), width, StrokeCap.Round)
                    drawLine(accent, Offset(start, center.y), Offset(end, center.y), width, StrokeCap.Round)
                }
            )
        },
        modifier = Modifier
            .semantics {
                contentDescription = description
                stateDescription = TimeFormatter.timeMillisToTime(progress * 1000L)
                progressBarRangeInfo = ProgressBarRangeInfo(progress.toFloat(), slider.trackRange, steps)
            }
            .testTag(TestTags.SeekBar)
    )
}
