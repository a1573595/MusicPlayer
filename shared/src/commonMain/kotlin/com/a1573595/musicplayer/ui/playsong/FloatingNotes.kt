package com.a1573595.musicplayer.ui.playsong

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.a1573595.musicplayer.resources.Res
import com.a1573595.musicplayer.resources.ic_note_double
import com.a1573595.musicplayer.resources.ic_note_single
import com.a1573595.musicplayer.ui.TestTags
import com.a1573595.musicplayer.ui.theme.LocalVinylColors
import org.jetbrains.compose.resources.painterResource
import kotlin.random.Random

private const val NoteIntervalMillis = 700L
private const val NoteFlightMillis = 4000

private class FloatingNote(val isDouble: Boolean) {
    private val control1 = Offset(Random.nextFloat(), Random.nextFloat())
    private val control2 = Offset(Random.nextFloat() / 2, Random.nextFloat() / 2)
    private val end = Offset(Random.nextFloat(), 0f)

    fun at(fraction: Float, start: Offset, area: IntSize): Offset {
        val rest = 1f - fraction
        val curve = control1 * (3f * fraction * rest * rest) +
            control2 * (3f * fraction * fraction * rest) +
            end * (fraction * fraction * fraction)
        return start * (rest * rest * rest) + Offset(curve.x * area.width, curve.y * area.height)
    }
}

@Composable
internal fun FloatingNotes(
    isActive: Boolean,
    origin: () -> Offset,
    modifier: Modifier = Modifier,
    isNextDouble: () -> Boolean = Random::nextBoolean
) {
    val notes = remember { mutableStateListOf<FloatingNote>() }
    var area by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(isActive) {
        while (isActive) {
            notes += FloatingNote(isNextDouble())
            delayToFrame(NoteIntervalMillis)
        }
    }

    Box(modifier.fillMaxSize().onSizeChanged { area = it }, contentAlignment = AbsoluteAlignment.TopLeft) {
        notes.forEach { note ->
            key(note) {
                Note(note, origin, { area }, onEnd = { notes -= note })
            }
        }
    }
}

@Composable
private fun Note(note: FloatingNote, origin: () -> Offset, area: () -> IntSize, onEnd: () -> Unit) {
    val fraction = remember { Animatable(0f) }
    val start = remember { origin() }

    LaunchedEffect(Unit) {
        fraction.animateTo(1f, tween(NoteFlightMillis, easing = FastOutSlowInEasing))
        onEnd()
    }

    Icon(
        painter = painterResource(if (note.isDouble) Res.drawable.ic_note_double else Res.drawable.ic_note_single),
        contentDescription = null,
        tint = LocalVinylColors.current.note,
        modifier = Modifier
            .size(28.dp)
            .graphicsLayer {
                val position = note.at(fraction.value, start, area())
                translationX = position.x - size.width / 2
                translationY = position.y - size.height / 2
                alpha = 1f - fraction.value
            }
            .testTag(TestTags.note(note.isDouble))
    )
}
