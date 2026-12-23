package com.a1573595.musicplayer

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import platform.Foundation.NSNotificationCenter
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIApplicationWillResignActiveNotification
import kotlin.test.Test
import kotlin.test.assertEquals

class SongReloadTest {
    private val center = NSNotificationCenter()

    @Test
    fun everyReturnFromTheBackground_readsTheSongsAgain() {
        val test = observedPlayer(TestPlayer(testSongs(2)))

        repeat(3) { leaveAndReturn() }

        assertEquals(1 + 3, test.loads)
    }

    @Test
    fun systemDialogsAndPickers_doNotReadTheSongsAgain() {
        val test = observedPlayer(TestPlayer(testSongs(2)))

        post(UIApplicationWillResignActiveNotification)
        post(UIApplicationDidBecomeActiveNotification)

        assertEquals(1, test.loads)
    }

    @Test
    fun openingTheApp_doesNotReadTheSongsAgain() {
        val test = observedPlayer(TestPlayer(testSongs(2)))

        post(UIApplicationWillEnterForegroundNotification)

        assertEquals(1, test.loads)
    }

    @Test
    fun returnBeforeTheFirstReadingEnds_doesNotReadTheSongs() {
        val test = observedPlayer(TestPlayer(songs = null))

        leaveAndReturn()
        assertEquals(0, test.loads)

        test.startLoading()
        leaveAndReturn()
        assertEquals(1, test.loads)

        test.finishLoading(testSongs(2))
        leaveAndReturn()
        assertEquals(2, test.loads)
    }

    @Test
    fun songsReadInTheBackground_areReadAgainWhenTheAppFirstOpens() {
        val test = observedPlayer(TestPlayer(testSongs(2)), isInBackground = true)

        post(UIApplicationWillEnterForegroundNotification)
        assertEquals(2, test.loads)

        post(UIApplicationWillEnterForegroundNotification)
        assertEquals(2, test.loads)
    }

    private fun observedPlayer(test: TestPlayer, isInBackground: Boolean = false) = test.also {
        reloadSongsOnReturn(it.player, CoroutineScope(Dispatchers.Unconfined), center) { isInBackground }
    }

    private fun leaveAndReturn() {
        post(UIApplicationDidEnterBackgroundNotification)
        post(UIApplicationWillEnterForegroundNotification)
    }

    private fun post(name: String?) = center.postNotificationName(name!!, null)
}
