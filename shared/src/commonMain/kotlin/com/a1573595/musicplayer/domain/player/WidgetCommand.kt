package com.a1573595.musicplayer.domain.player

import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

enum class WidgetCommand { Play, Pause, Previous, Next }

/**
 * Returns once the command has taken effect. Playback that has not started 5 seconds after a song was opened is paused.
 *
 * @param shownSongId the song on the widget, which counts as the current one while no songs are read.
 * @return false only when the songs were read for this command and there are none.
 */
suspend fun PlaybackCoordinator.runWidgetCommand(command: WidgetCommand, shownSongId: String?): Boolean =
    // Swift calls without a dispatcher, and the timeout would then resume on a background thread.
    withContext(scope.coroutineContext.minusKey(Job)) {
        // The command that searches for a song holds the lock until the search ends.
        if (isSearching && command != WidgetCommand.Play) pause()

        widgetCommands.withLock {
            if (state.value.songs.isNullOrEmpty()) {
                reloadSongs(shownSongId)
                if (state.first { it.songs != null && !it.isLoading }.songs.isNullOrEmpty()) return@withLock false
            }

            when (command) {
                WidgetCommand.Play -> if (!state.value.isPlaying) play()
                WidgetCommand.Pause -> if (state.value.isPlaying) pause()
                WidgetCommand.Previous -> skipToPrevious()
                WidgetCommand.Next -> skipToNext()
            }

            if (command != WidgetCommand.Pause && awaitSearch()) {
                withTimeoutOrNull(5.seconds) { state.first { it.isPlaying || it.songs.isNullOrEmpty() } } ?: pause()
            }
            true
        }
    }
