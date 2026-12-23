package com.a1573595.musicplayer

import com.a1573595.musicplayer.data.song.IosSongRepository
import com.a1573595.musicplayer.domain.player.PlaybackCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationState
import platform.UIKit.UIApplicationWillEnterForegroundNotification

/** Asks for the music library first, so that the list stays blank behind the question. */
internal suspend fun loadSongsForTheFirstTime(player: PlaybackCoordinator, songRepository: IosSongRepository) {
    val hasNewAnswer = songRepository.requestLibraryAccess()
    val state = player.state.value

    if (hasNewAnswer || (state.songs == null && !state.isLoading)) player.reloadSongs()
}

/**
 * Reads the songs again each time the app comes back from the background, once they were read at all.
 * System dialogs, pickers and Control Center do not send the app there.
 */
internal fun reloadSongsOnReturn(
    player: PlaybackCoordinator,
    scope: CoroutineScope,
    center: NSNotificationCenter = NSNotificationCenter.defaultCenter,
    isInBackground: () -> Boolean = {
        UIApplication.sharedApplication.applicationState == UIApplicationState.UIApplicationStateBackground
    }
) {
    fun observe(name: String?, action: () -> Unit) {
        center.addObserverForName(name, null, NSOperationQueue.mainQueue) { action() }
    }

    scope.launch {
        player.state.first { it.songs != null }

        // Opening the app also sends "will enter foreground".
        var wasInBackground = isInBackground()
        observe(UIApplicationDidEnterBackgroundNotification) { wasInBackground = true }
        observe(UIApplicationWillEnterForegroundNotification) {
            if (wasInBackground) player.reloadSongs()
            wasInBackground = false
        }
    }
}
