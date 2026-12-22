package com.a1573595.musicplayer.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.a1573595.musicplayer.resources.Res
import com.a1573595.musicplayer.resources.loading_songs
import com.a1573595.musicplayer.ui.theme.LocalVinylColors
import org.jetbrains.compose.resources.stringResource

/** [angle] is in degrees and is read while drawing, so a spinning disc does not recompose. */
@Composable
internal fun VinylDisc(angle: () -> Float, modifier: Modifier = Modifier) {
    val colors = LocalVinylColors.current
    val label = MaterialTheme.colorScheme.primaryContainer
    val onLabel = MaterialTheme.colorScheme.onPrimaryContainer

    Canvas(modifier) {
        val radius = size.minDimension / 2
        val rimWidth = (radius / 110).coerceAtLeast(1.dp.toPx())

        drawCircle(colors.disc, radius)
        drawCircle(colors.rim, radius - rimWidth / 2, style = Stroke(rimWidth))

        val grooveAlpha = ((radius.toDp() - 24.dp) / 16.dp).coerceIn(0f, 1f)
        if (grooveAlpha > 0f) {
            for (step in 0..7) {
                drawCircle(
                    color = colors.groove,
                    radius = radius * (0.46f + 0.07f * step),
                    alpha = grooveAlpha,
                    style = Stroke(1.dp.toPx())
                )
            }
        }

        rotate(angle()) {
            val shineWidth = (radius * 0.035f).coerceAtLeast(1.dp.toPx())
            for (start in listOf(-108.8f, 71.2f)) {
                drawArcAt(colors.shine.copy(alpha = 0.75f), radius * 0.87f, start, 37.6f, shineWidth)
            }

            drawCircle(label, radius * 0.34f)
            drawArcAt(
                color = onLabel,
                radius = radius * 0.25f,
                startAngle = 36.9f,
                sweepAngle = 106.2f,
                width = (radius * 0.025f).coerceAtLeast(1.dp.toPx())
            )
        }

        drawCircle(colors.disc, (radius * 0.055f).coerceAtLeast(2.dp.toPx()))
    }
}

/** One turn a second. It stops where it is, and goes on from there. */
@Composable
internal fun rememberDiscAngle(isTurning: Boolean): () -> Float {
    val angle = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isTurning) {
        if (!isTurning) return@LaunchedEffect

        val start = angle.floatValue
        val startMillis = withInfiniteAnimationFrameMillis { it }
        while (true) {
            withInfiniteAnimationFrameMillis {
                angle.floatValue = (start + (it - startMillis) % 1000 * 0.36f) % 360f
            }
        }
    }
    return angle::floatValue
}

@Composable
internal fun LoadingDisc(modifier: Modifier = Modifier) {
    val angle = rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 750, easing = LinearEasing))
    )
    val description = stringResource(Res.string.loading_songs)

    VinylDisc(
        angle = { angle.value },
        modifier = modifier
            .size(128.dp)
            .testTag(TestTags.SongListLoading)
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            }
    )
}

private fun DrawScope.drawArcAt(
    color: Color,
    radius: Float,
    startAngle: Float,
    sweepAngle: Float,
    width: Float
) = drawArc(
    color = color,
    startAngle = startAngle,
    sweepAngle = sweepAngle,
    useCenter = false,
    topLeft = center - Offset(radius, radius),
    size = Size(radius * 2, radius * 2),
    style = Stroke(width, cap = StrokeCap.Round)
)
