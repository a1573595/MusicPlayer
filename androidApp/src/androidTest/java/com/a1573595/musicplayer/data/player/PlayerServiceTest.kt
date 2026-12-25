package com.a1573595.musicplayer.data.player

import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME
import android.app.ActivityManager
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.a1573595.musicplayer.E2E_TEST_TIMEOUT_MILLIS
import com.a1573595.musicplayer.PlayerApplication
import com.a1573595.musicplayer.R
import com.a1573595.musicplayer.TestAudioFile
import com.a1573595.musicplayer.addAllNewSongsForE2E
import com.a1573595.musicplayer.domain.player.PlaybackCoordinator
import com.a1573595.musicplayer.domain.player.WidgetCommand
import com.a1573595.musicplayer.domain.song.Song
import com.a1573595.musicplayer.grantE2EPermissions
import com.a1573595.musicplayer.launchActivity
import com.a1573595.musicplayer.mountStorage
import com.a1573595.musicplayer.newSongsLockForE2E
import com.a1573595.musicplayer.notifyOfAllSongs
import com.a1573595.musicplayer.queueForE2E
import com.a1573595.musicplayer.replaceSongsForE2E
import com.a1573595.musicplayer.serviceRecord
import com.a1573595.musicplayer.stopPlayerServiceForE2E
import com.a1573595.musicplayer.ui.page.songlist.SongListActivity
import com.a1573595.musicplayer.waitUntil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class PlayerServiceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as PlayerApplication
    private val state get() = app.player.state.value
    private val audioFiles = mutableListOf<TestAudioFile>()

    private lateinit var activity: SongListActivity

    @Before
    fun setUp() {
        instrumentation.grantE2EPermissions()
        instrumentation.mountStorage()
        app.stopPlayerServiceForE2E()
        waitUntil("the previous service to stop") { serviceRecord().isEmpty() }
    }

    @After
    fun tearDown() {
        try {
            if (::activity.isInitialized) onMain { activity.finish() }
            app.stopPlayerServiceForE2E()
        } finally {
            audioFiles.forEach { it.delete() }
        }
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun play_whenOpenedSongCannotPlay_stopsServiceWithoutCrash() {
        val song = insertSong("Unplayable", content = ByteArray(0))
        openSongList()

        onMain {
            app.player.addIfAbsent(song)
            play(song)
        }

        assertFalse(state.isPlaying)
        assertFalse(app.serviceWanted.value)
        waitUntil("the service to stop") { serviceRecord().isEmpty() }
        waitUntil("the notification to go away") { notificationTitle() == null }
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun play_rightAfterCancel_keepsServiceInForeground() {
        val song = insertSong("Cancelled", durationSeconds = 60)
        openSongList()
        onMain { play(song) }
        waitUntilPlaying(song)

        onMain {
            app.player.pause()
            app.serviceWanted.value = false
            app.player.play()
        }

        waitUntilPlaying(song)
        SystemClock.sleep(SETTLE_MILLIS)
        assertTrue(state.isPlaying)
        assertTrue(serviceRecord().contains("isForeground=true"))
        assertEquals(song.name, notificationTitle())
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun songCompletedInBackground_playsNextWithoutRestartingService() {
        val first = insertSong("First", durationSeconds = 8)
        val second = insertSong("Second", durationSeconds = 60)
        openSongList()
        onMain { play(first) }
        waitUntilPlaying(first)

        instrumentation.uiAutomation.performGlobalAction(GLOBAL_ACTION_HOME)
        waitUntil("the app to stop") { !activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) }
        assertEquals(first.id, state.currentSong?.id)

        waitUntilPlaying(second)
        assertTrue(serviceRecord().contains("isForeground=true"))
        assertEquals("1", lastStartId())
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun pause_justBeforeTheSongEnds_staysPaused_thenPlaysOnIntoTheNextSong() {
        val song = insertSong("Ending", durationSeconds = ENDING_SECONDS)
        val next = insertSong("Next", durationSeconds = 60)
        openSongList()

        pauseWhen(song, "the last fifth of a second") { it.currentPosition >= it.duration - 200 }

        assertStaysPaused(song)
        onMain {
            app.player.play()
            assertEquals(song.id, state.currentSong?.id)
        }
        waitUntilPlaying(next)
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun pause_asTheSongEnds_staysPaused_thenPlaysFromWhereTheUserSeeks() {
        val song = insertSong("Ending", durationSeconds = ENDING_SECONDS)
        insertSong("Next", durationSeconds = 60)
        openSongList()

        pauseWhen(song, "the end") { !it.isPlaying }

        assertStaysPaused(song)
        onMain { app.player.seekTo(1) }
        waitUntilPlaying(song)
        waitUntil("the song to play on") { app.player.progress() in 2..4 }
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun pause_asTheRepeatedSongEnds_staysPaused_thenRepeatsIt() {
        val song = insertSong("Ending", durationSeconds = ENDING_SECONDS)
        insertSong("Next", durationSeconds = 60)
        openSongList()
        onMain { app.player.toggleRepeat() }

        pauseWhen(song, "the end") { !it.isPlaying }

        assertStaysPaused(song)
        onMain { app.player.play() }
        waitUntil("the song to start again") { state.isPlaying && app.player.progress() in 1..3 }
        assertEquals(song.id, state.currentSong?.id)
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun mountedCard_addsItsSongs_andTheSongPlaysOn() {
        val cardSong = insertSong("Card")
        val song = insertSong("Playing", durationSeconds = 60)
        openSongList()
        SystemClock.sleep(SETTLE_MILLIS)
        app.replaceSongsForE2E(state.songs.orEmpty().filter { it.id != cardSong.id })
        onMain {
            app.player.toggleRepeat()
            app.player.toggleRandom()
            play(song)
            app.player.seekTo(20)
        }
        waitUntilPlaying(song)

        instrumentation.notifyOfAllSongs()

        waitUntil("the song of the card") { state.songs.orEmpty().any { it.id == cardSong.id } }
        assertEquals(song.id, state.currentSong?.id)
        assertTrue(state.isPlaying && state.isRepeat && state.isRandom)
        assertTrue(app.player.progress() >= 20)
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun mountedCard_whenThePlayingSongIsDeleted_addsItsSongs_andTheSongPlaysOn() {
        insertSong("Next")
        val cardSong = insertSong("Card")
        val song = insertSong("Playing", durationSeconds = 60)
        openSongList()
        SystemClock.sleep(SETTLE_MILLIS)
        app.replaceSongsForE2E(state.songs.orEmpty().filter { it.id != cardSong.id })
        onMain {
            play(song)
            app.player.seekTo(20)
        }
        waitUntilPlaying(song)
        audioFiles.removeAt(audioFiles.lastIndex).delete()

        instrumentation.notifyOfAllSongs()

        waitUntil("the song of the card") { state.songs.orEmpty().any { it.id == cardSong.id } }
        SystemClock.sleep(SETTLE_MILLIS)
        assertEquals(song.id, state.currentSong?.id)
        assertTrue(state.isPlaying)
        val progress = app.player.progress()
        assertTrue(progress >= 20)
        waitUntil("the song to play on") { app.player.progress() > progress }
        assertEquals(cardSong.id, state.songs.orEmpty().last().id)
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun mountedCard_whileSongsAreTried_addsBackTheOnesThatWereRemoved() =
        mountedCardAddsBackRemovedSongs { tryASong, readTheCard ->
            tryASong()
            readTheCard()
        }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun mountedCard_justBeforeSongsAreTried_addsBackTheOnesThatWereRemoved() =
        mountedCardAddsBackRemovedSongs { tryASong, readTheCard ->
            readTheCard()
            tryASong()
        }

    private fun mountedCardAddsBackRemovedSongs(onMount: (tryASong: () -> Unit, readTheCard: () -> Unit) -> Unit) {
        val song = insertSong("Playing", durationSeconds = 60)
        val cardSong = insertSong("Card")
        openSongList()
        SystemClock.sleep(SETTLE_MILLIS)
        val missing = unopenableSongs(2_000)
        app.replaceSongsForE2E(missing + cardSong + song)
        val queue = app.queueForE2E()

        onMain {
            onMount(
                {
                    app.player.play(position = 0)
                    // As if the search had come by while the card was still away.
                    queue.select(cardSong.id)
                    queue.removeCurrent()
                    queue.select(missing[missing.size / 2].id)
                },
                app::addAllNewSongsForE2E
            )
        }

        waitUntilPlaying(song)
        waitUntil("the song of the card") { state.songs.orEmpty().any { it.id == cardSong.id } }
        SystemClock.sleep(SETTLE_MILLIS)
        assertEquals(song.id, state.currentSong?.id)
        assertTrue(state.isPlaying)
    }

    /** Android 7 gives the songs of a card new ids each time the card is put back. */
    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun cardIsPutBack_whilePaused_listsItsSongsOnce() {
        val cardSong = insertSong("Card")
        openSongList()
        SystemClock.sleep(SETTLE_MILLIS)
        val ids = state.songs.orEmpty().map { it.id }
        replaceId(cardSong)

        instrumentation.notifyOfAllSongs()

        waitUntil("the song of the card") { state.songs.orEmpty().any { it.id == cardSong.id } }
        assertEquals(ids, state.songs.orEmpty().map { it.id })
        assertFalse(state.isPlaying)
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun cardIsPutBack_whileAnotherSongPlays_listsItsSongsOnce_andTheSongPlaysOn() {
        val cardSong = insertSong("Card")
        val song = insertSong("Playing", durationSeconds = 60)
        openSongList()
        SystemClock.sleep(SETTLE_MILLIS)
        val ids = state.songs.orEmpty().map { it.id }
        replaceId(cardSong)
        onMain {
            play(song)
            app.player.seekTo(20)
        }
        waitUntilPlaying(song)

        instrumentation.notifyOfAllSongs()

        waitUntil("the song of the card") { state.songs.orEmpty().any { it.id == cardSong.id } }
        assertEquals(ids, state.songs.orEmpty().map { it.id })
        assertEquals(song.id, state.currentSong?.id)
        assertTrue(state.isPlaying)
        assertTrue(app.player.progress() >= 20)
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun widgetPlay_whenNoSongsAreRead_playsTheShownSong() {
        val (_, shown) = openThreeSongsAndForgetThem()

        onMain { startFromWidget(WidgetCommand.Play, shown) }

        waitUntilPlaying(shown)
        assertTrue(serviceRecord().contains("isForeground=true"))
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun widgetPause_whenNothingPlays_stopsTheServiceAgain() {
        val (_, shown) = openThreeSongsAndForgetThem()

        onMain { startFromWidget(WidgetCommand.Pause, shown) }

        waitUntil("the shown song to be the current one") { state.currentSong?.id == shown.id }
        waitUntil("the service to stop") { serviceRecord().isEmpty() }
        assertFalse(state.isPlaying)
        assertFalse(app.serviceWanted.value)
        assertEquals(null, notificationTitle())
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun widgetNext_rightAfterPause_keepsServiceInForeground() {
        val (_, shown, next) = openThreeSongsAndForgetThem()

        onMain {
            startFromWidget(WidgetCommand.Pause, shown)
            startFromWidget(WidgetCommand.Next, shown)
        }

        waitUntilPlaying(next)
        SystemClock.sleep(SETTLE_MILLIS)
        assertTrue(state.isPlaying)
        assertTrue(serviceRecord().contains("isForeground=true"))
        assertEquals(next.name, notificationTitle())
        assertEquals("only the widget may start the service", "2", lastStartId())
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun widgetPause_twice_stopsTheServiceAgain() {
        val (_, shown) = openThreeSongsAndForgetThem()

        onMain { repeat(2) { startFromWidget(WidgetCommand.Pause, shown) } }

        waitUntil("the shown song to be the current one") { state.currentSong?.id == shown.id }
        waitUntil("the service to stop") { serviceRecord().isEmpty() }
        assertFalse(app.serviceWanted.value)
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun notificationButtons_whileTheWidgetWaitsForTheSongs_doNotCancelIt() {
        val (_, shown) = openThreeSongsAndForgetThem()
        val buttons = listOf(
            PlayerService.NOTIFICATION_PREVIOUS,
            PlayerService.NOTIFICATION_PLAY,
            PlayerService.NOTIFICATION_NEXT
        )

        whileTheWidgetWaits(shown) {
            for (button in buttons) {
                tapInNotification(button)
                assertTrue(button, app.serviceWanted.value)
            }
        }

        waitUntilPlaying(shown)
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun notificationCancel_whileTheWidgetWaitsForTheSongs_stopsTheService() {
        val (_, shown) = openThreeSongsAndForgetThem()

        whileTheWidgetWaits(shown) {
            tapInNotification(PlayerService.NOTIFICATION_CANCEL)
            waitUntil("the service to stop") { serviceRecord().isEmpty() }
        }

        SystemClock.sleep(SETTLE_MILLIS)
        assertFalse(state.isPlaying)
        assertEquals(null, notificationTitle())
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun swipingTheAppAway_whileTheWidgetWaitsForTheSongs_doesNotCancelIt() {
        val (_, shown) = openThreeSongsAndForgetThem()

        whileTheWidgetWaits(shown) {
            swipeTheAppAway()
            assertTrue(app.serviceWanted.value)
        }

        waitUntilPlaying(shown)
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun swipingTheAppAway_whilePaused_stopsTheService() {
        val (_, shown) = openThreeSongsAndForgetThem()
        onMain { startFromWidget(WidgetCommand.Play, shown) }
        waitUntilPlaying(shown)
        onMain { app.player.pause() }

        swipeTheAppAway()

        waitUntil("the service to stop") { serviceRecord().isEmpty() }
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun swipingTheAppAway_whileSongsCannotBeOpened_playsNoneAndStopsTheService() {
        val song = insertSong("Openable", durationSeconds = 60)
        openSongList()
        SystemClock.sleep(SETTLE_MILLIS)
        app.replaceSongsForE2E(unopenableSongs(5_000) + song)
        onMain { app.player.play(position = 0) }

        swipeTheAppAway()

        waitUntil("the service to stop") { serviceRecord().isEmpty() }
        runBlocking(Dispatchers.Main) { app.player.awaitSearch() }
        SystemClock.sleep(SETTLE_MILLIS)
        assertFalse(state.isPlaying)
        assertTrue("All songs were tried before the app was closed", state.songs.orEmpty().size > 1)
        assertTrue(serviceRecord().isEmpty())
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun widgetPlay_afterSwipingTheAppAwayWhileSongsCannotBeOpened_playsInTheForegroundService() {
        val song = insertSong("Openable", durationSeconds = 60)
        openSongList()
        SystemClock.sleep(SETTLE_MILLIS)
        app.replaceSongsForE2E(unopenableSongs(3_000) + song)
        onMain { app.player.play(position = 0) }
        swipeTheAppAway()
        waitUntil("the service to stop") { serviceRecord().isEmpty() }
        val shown = checkNotNull(state.currentSong)
        assertTrue("All songs were tried before the app was closed", shown.id != song.id)

        onMain { startFromWidget(WidgetCommand.Play, shown) }

        waitUntilPlaying(song)
        SystemClock.sleep(SETTLE_MILLIS)
        assertTrue(state.isPlaying)
        assertTrue(app.serviceWanted.value)
        assertTrue(serviceRecord().contains("isForeground=true"))
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun widgetPlay_inTheBackground_whenManySongsCannotBeOpened_playsTheNextOneInTheForegroundService() {
        val song = insertSong("Openable", durationSeconds = 60)
        openSongList()
        SystemClock.sleep(SETTLE_MILLIS)
        val songs = unopenableSongs(2_000) + song
        app.replaceSongsForE2E(emptyList())
        app.replaceSongsForE2E(songs)
        swipeTheAppAway()

        onMain { startFromWidget(WidgetCommand.Play, songs.first()) }

        waitUntilPlaying(song)
        assertEquals(listOf(song.id), state.songs.orEmpty().map { it.id })
        assertTrue(serviceRecord().contains("isForeground=true"))
        assertEquals("1", lastStartId())
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun notificationCancel_afterTheAppIsSwipedAway_stopsTheService() {
        val (_, shown) = openThreeSongsAndForgetThem()
        onMain { startFromWidget(WidgetCommand.Play, shown) }
        waitUntilPlaying(shown)
        swipeTheAppAway()
        assertTrue(state.isPlaying)

        tapInNotification(PlayerService.NOTIFICATION_CANCEL)

        waitUntil("the service to stop") { serviceRecord().isEmpty() }
    }

    @Test(timeout = 2 * TOAST_QUEUE_MILLIS)
    fun widgetPlay_whenEveryFileIsDeleted_showsOneMessage() {
        val songs = openThreeSongs()
        audioFiles.forEach { it.delete() }
        audioFiles.clear()
        SystemClock.sleep(SETTLE_MILLIS)
        val newSongs = app.newSongsLockForE2E()
        runBlocking { newSongs.lock() }
        app.replaceSongsForE2E(songs)
        val message = app.getString(R.string.no_song_found)
        var messages = 0
        instrumentation.uiAutomation.setOnAccessibilityEventListener {
            if (it.eventType == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED && message in it.text.map(Any::toString)) {
                messages++
            }
        }

        try {
            onMain { startFromWidget(WidgetCommand.Play, songs[1]) }

            waitUntil("the message", TOAST_QUEUE_MILLIS) { messages > 0 }
            waitUntil("the service to stop") { serviceRecord().isEmpty() }
            SystemClock.sleep(TOAST_MILLIS)
            assertEquals(1, messages)
            assertEquals(emptyList<Song>(), state.songs)
        } finally {
            newSongs.unlock()
            instrumentation.uiAutomation.setOnAccessibilityEventListener(null)
        }
    }

    private fun openThreeSongsAndForgetThem(): List<Song> =
        openThreeSongs().also { app.replaceSongsForE2E(null) }

    private fun openThreeSongs(): List<Song> {
        val songs = listOf("First", "Second", "Third").map { insertSong(it, durationSeconds = 60) }
        openSongList()
        waitUntil("the songs to be listed") { state.songs.orEmpty().map { it.id }.containsAll(songs.map { it.id }) }
        SystemClock.sleep(SETTLE_MILLIS)
        return songs
    }

    private fun startFromWidget(command: WidgetCommand, shown: Song) {
        val intent = Intent(app, PlayerService::class.java)
            .setAction(command.name)
            .putExtra(PlayerService.EXTRA_SHOWN_SONG_ID, shown.id)
        ContextCompat.startForegroundService(app, intent)
    }

    /** Holds the widget's Play back before it reads the songs, for as long as [action] takes. */
    private fun whileTheWidgetWaits(shown: Song, action: () -> Unit) {
        val commands = PlaybackCoordinator::class.java.getDeclaredField("widgetCommands")
            .apply { isAccessible = true }
            .get(app.player) as Mutex
        assertTrue(commands.tryLock())

        try {
            onMain { startFromWidget(WidgetCommand.Play, shown) }
            waitUntil("the service to run") { serviceRecord().contains("isForeground=true") }
            action()
        } finally {
            onMain { commands.unlock() }
        }
    }

    private fun tapInNotification(action: String) {
        val received = CountDownLatch(1)
        val last = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) = received.countDown()
        }
        app.sendOrderedBroadcast(Intent(action).setPackage(app.packageName), null, last, null, 0, null, null)

        assertTrue("$action was not received", received.await(E2E_TEST_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS))
    }

    private fun swipeTheAppAway() {
        val manager = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        manager.appTasks.forEach { it.finishAndRemoveTask() }

        waitUntil("the app to close") { activity.isDestroyed }
        SystemClock.sleep(SETTLE_MILLIS)
    }

    private fun insertSong(
        name: String,
        durationSeconds: Int = 1,
        content: ByteArray? = null
    ): Song {
        val title = "$name ${System.currentTimeMillis()}"
        val file = if (content == null) {
            TestAudioFile.insert(app, title, durationSeconds = durationSeconds)
        } else {
            TestAudioFile.insert(app, title, content = content)
        }
        audioFiles += file

        return Song(
            id = checkNotNull(file.uri.lastPathSegment),
            name = file.title,
            author = "E2E Test Artist",
            duration = durationSeconds * 1000L
        )
    }

    private fun unopenableSongs(count: Int) = List(count) { Song("missing$it", "Missing $it", "Artist", 1_000) }

    private fun openSongList() {
        activity = instrumentation.launchActivity(SongListActivity::class.java)
        waitUntil("the song list to load") { state.songs != null && !state.isLoading }
    }

    private fun replaceId(song: Song) =
        app.replaceSongsForE2E(state.songs.orEmpty().map { if (it.id == song.id) it.copy(id = "old") else it })

    private fun play(song: Song) {
        val position = state.songs.orEmpty().indexOfFirst { it.id == song.id }
        assertTrue("${song.name} must be in the list", position >= 0)
        app.player.play(position)
    }

    /** Holds the main thread, so MediaPlayer can only report the end of the song after the pause. */
    private fun pauseWhen(song: Song, moment: String, condition: (MediaPlayer) -> Boolean) {
        val engine = PlaybackCoordinator::class.java.getDeclaredField("engine")
            .apply { isAccessible = true }
            .get(app.player)
        val mediaPlayer = MediaPlayerPlaybackEngine::class.java.getDeclaredField("mediaPlayer")
            .apply { isAccessible = true }
            .get(engine) as MediaPlayer
        onMain { play(song) }
        waitUntilPlaying(song)

        onMain {
            app.player.seekTo(ENDING_SECONDS - 2)
            waitUntil(moment) { condition(mediaPlayer) }
            app.player.pause()
        }
    }

    private fun assertStaysPaused(song: Song) {
        val progress = app.player.progress()
        SystemClock.sleep(2 * SETTLE_MILLIS)

        assertFalse(state.isPlaying)
        assertEquals(song.id, state.currentSong?.id)
        assertEquals(song.name, notificationTitle())
        assertEquals(progress, app.player.progress())
        assertTrue("stopped at $progress s", progress in ENDING_SECONDS - 1..ENDING_SECONDS)
    }

    private fun waitUntilPlaying(song: Song) {
        waitUntil("${song.name} to play in the notification") {
            state.isPlaying && state.currentSong?.id == song.id && notificationTitle() == song.name
        }
    }

    private fun onMain(action: () -> Unit) = instrumentation.runOnMainSync(action)

    private fun notificationTitle(): String? {
        val notificationManager =
            app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        return notificationManager.activeNotifications
            .firstOrNull { it.id == PlayerService.NOTIFICATION_ID_MUSIC }
            ?.notification?.extras?.getString(NotificationCompat.EXTRA_TITLE)
    }

    private fun lastStartId() = serviceRecord().substringAfter("lastStartId=").takeWhile(Char::isDigit)

    private companion object {
        const val SETTLE_MILLIS = 1_000L
        const val ENDING_SECONDS = 20
        const val TOAST_MILLIS = 4_000L

        /** Android shows one message at a time, and every inserted song brings one of its own. */
        const val TOAST_QUEUE_MILLIS = 60_000L
    }
}
