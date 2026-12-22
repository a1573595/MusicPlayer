package com.a1573595.musicplayer.ui.songlist

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

private const val RowMillis = 400
private const val RowDelayMillis = 120
private const val AnimatedRows = 20
private const val TotalMillis = RowMillis + RowDelayMillis * AnimatedRows

/** Rows drop into place one after the other, once, when the first songs arrive. */
internal class ListEntrance(isDone: Boolean) {
    private val elapsed = Animatable(if (isDone) TotalMillis.toFloat() else 0f)

    suspend fun run() {
        elapsed.animateTo(TotalMillis.toFloat(), tween(TotalMillis, easing = LinearEasing))
    }

    fun fractionOf(row: Int): Float =
        ((elapsed.value - row.coerceIn(0, AnimatedRows) * RowDelayMillis) / RowMillis).coerceIn(0f, 1f)
}

@Composable
internal fun rememberListEntrance(hasSongs: Boolean): ListEntrance {
    var isDone by rememberSaveable { mutableStateOf(false) }
    val entrance = remember { ListEntrance(isDone) }

    LaunchedEffect(hasSongs) {
        if (hasSongs) {
            isDone = true
            entrance.run()
        }
    }
    return entrance
}
