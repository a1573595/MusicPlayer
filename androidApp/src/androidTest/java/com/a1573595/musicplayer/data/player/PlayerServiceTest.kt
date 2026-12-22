package com.a1573595.musicplayer.data.player

import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME
import android.app.NotificationManager
import android.content.Context
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.a1573595.musicplayer.E2E_TEST_TIMEOUT_MILLIS
import com.a1573595.musicplayer.PlayerApplication
import com.a1573595.musicplayer.TestAudioFile
import com.a1573595.musicplayer.domain.song.Song
import com.a1573595.musicplayer.e2ePermissions
import com.a1573595.musicplayer.launchActivity
import com.a1573595.musicplayer.stopPlayerServiceForE2E
import com.a1573595.musicplayer.ui.page.songlist.SongListActivity
import com.a1573595.musicplayer.waitUntil
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayerServiceTest {
    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(*e2ePermissions())

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as PlayerApplication
    private val state get() = app.player.state.value
    private val audioFiles = mutableListOf<TestAudioFile>()

    private lateinit var activity: SongListActivity

    @Before
    fun setUp() {
        app.stopPlayerServiceForE2E()
        waitUntil("the previous service to stop") { serviceRecord().isEmpty() }
    }

    @After
    fun tearDown() {
        onMain { activity.finish() }
        app.stopPlayerServiceForE2E()
        audioFiles.forEach { it.delete() }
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
        assertEquals(null, notificationTitle())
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
        val first = insertSong("First", durationSeconds = 4)
        val second = insertSong("Second", durationSeconds = 60)
        openSongList()
        onMain { play(first) }
        waitUntilPlaying(first)

        instrumentation.uiAutomation.performGlobalAction(GLOBAL_ACTION_HOME)

        waitUntilPlaying(second)
        assertTrue(serviceRecord().contains("isForeground=true"))
        assertEquals("1", serviceRecord().substringAfter("lastStartId=").takeWhile(Char::isDigit))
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

    private fun openSongList() {
        activity = instrumentation.launchActivity(SongListActivity::class.java)
        waitUntil("the song list to load") { state.songs != null && !state.isLoading }
    }

    private fun play(song: Song) {
        val position = state.songs.orEmpty().indexOfFirst { it.id == song.id }
        assertTrue("${song.name} must be in the list", position >= 0)
        app.player.play(position)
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

    private fun serviceRecord(): String {
        val output = instrumentation.uiAutomation.executeShellCommand(
            "dumpsys activity services ${app.packageName}/${PlayerService::class.java.name}"
        )

        return ParcelFileDescriptor.AutoCloseInputStream(output)
            .bufferedReader()
            .use { it.readText() }
            .takeIf { it.contains("ServiceRecord{") }
            .orEmpty()
    }

    private companion object {
        const val SETTLE_MILLIS = 1_000L
    }
}
