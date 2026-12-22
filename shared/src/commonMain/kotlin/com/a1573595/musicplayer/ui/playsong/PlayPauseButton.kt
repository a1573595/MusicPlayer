package com.a1573595.musicplayer.ui.playsong

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.a1573595.musicplayer.resources.Res
import com.a1573595.musicplayer.resources.pause
import com.a1573595.musicplayer.resources.paused
import com.a1573595.musicplayer.resources.play
import com.a1573595.musicplayer.resources.playing
import org.jetbrains.compose.resources.stringResource

// Corners as fractions of the button. Each half of the triangle becomes one bar.
private val PlayShape = listOf(
    listOf(Offset(0.37f, 0.3f), Offset(0.535f, 0.4f), Offset(0.535f, 0.6f), Offset(0.37f, 0.7f)),
    listOf(Offset(0.535f, 0.4f), Offset(0.7f, 0.5f), Offset(0.7f, 0.5f), Offset(0.535f, 0.6f))
)
private val PauseShape = listOf(
    listOf(Offset(0.34f, 0.3f), Offset(0.45f, 0.3f), Offset(0.45f, 0.7f), Offset(0.34f, 0.7f)),
    listOf(Offset(0.55f, 0.3f), Offset(0.66f, 0.3f), Offset(0.66f, 0.7f), Offset(0.55f, 0.7f))
)

@Composable
internal fun PlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val description = stringResource(if (isPlaying) Res.string.pause else Res.string.play)
    val state = stringResource(if (isPlaying) Res.string.playing else Res.string.paused)

    Box(
        modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = description
                stateDescription = state
            }
    ) {
        PlayPauseIcon(isPlaying, Modifier.fillMaxSize())
    }
}

@Composable
private fun PlayPauseIcon(isPlaying: Boolean, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onPrimaryContainer
    val pauseFraction by animateFloatAsState(if (isPlaying) 1f else 0f, tween(durationMillis = 1000))

    Canvas(modifier) {
        val path = Path()
        PlayShape.zip(PauseShape).forEach { (play, pause) ->
            play.zip(pause).forEachIndexed { index, (start, end) ->
                val corner = lerp(start, end, pauseFraction)
                val x = corner.x * size.width
                val y = corner.y * size.height
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
        }

        drawPath(path, color)
        drawPath(path, color, style = Stroke(size.width * 0.03f, join = StrokeJoin.Round))
    }
}
