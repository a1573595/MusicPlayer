package com.a1573595.musicplayer.ui.playsong

import androidx.compose.runtime.withFrameMillis
import kotlinx.coroutines.delay

/**
 * Waits for [millis] and then for a frame, so that a loop stands still in the background. iOS does not recompose there,
 * so nothing would cancel the loop's effect.
 */
internal suspend fun delayToFrame(millis: Long) {
    delay(millis)
    withFrameMillis {}
}
