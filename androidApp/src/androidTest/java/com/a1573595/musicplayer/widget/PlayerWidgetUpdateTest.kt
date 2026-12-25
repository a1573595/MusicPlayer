package com.a1573595.musicplayer.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.a1573595.musicplayer.E2E_WAIT_TIMEOUT_MILLIS
import com.a1573595.musicplayer.PlayerApplication
import com.a1573595.musicplayer.R
import com.a1573595.musicplayer.TestAudioFile
import com.a1573595.musicplayer.beforeStorageIsMounted
import com.a1573595.musicplayer.domain.song.Song
import com.a1573595.musicplayer.grantE2EPermissions
import com.a1573595.musicplayer.mountStorage
import com.a1573595.musicplayer.newSongsLockForE2E
import com.a1573595.musicplayer.notifyOfAllSongs
import com.a1573595.musicplayer.onMain
import com.a1573595.musicplayer.replaceSongsForE2E
import com.a1573595.musicplayer.shell
import com.a1573595.musicplayer.stopPlayerServiceForE2E
import com.a1573595.musicplayer.waitUntil
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val HostId = 24
private const val SettleMillis = 2_000L

/** Holds a real widget, so what is checked is what Android delivers to a launcher. */
@RunWith(AndroidJUnit4::class)
class PlayerWidgetUpdateTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as PlayerApplication
    private val audioFiles = mutableListOf<TestAudioFile>()
    private val shown = mutableListOf<String>()
    private val host = RecordingHost(app) { shown += it }
    private val play = app.getString(R.string.play)
    private val pause = app.getString(R.string.pause)
    private val openApp = "${app.getString(R.string.widget_open_app)}, no buttons"
    private val noSong = "${app.getString(R.string.no_song_found)}, no buttons"

    @Before
    fun setUp() {
        instrumentation.grantE2EPermissions()
        instrumentation.mountStorage()
        instrumentation.shell("appwidget grantbind --package ${app.packageName} --user 0")
        app.stopPlayerServiceForE2E()
    }

    @After
    fun tearDown() {
        try {
            app.stopPlayerServiceForE2E()
        } finally {
            audioFiles.forEach { it.delete() }
            onMain { host.deleteHost() }
            instrumentation.shell("appwidget revokebind --package ${app.packageName} --user 0")
        }
    }

    @Test
    fun playPauseSkipAndEmptyList_changeTheWidget() {
        val (first, second) = listOnlyOurSongs()
        addWidget()
        waitUntilShown("$first, $play")

        onMain { app.player.play() }
        waitUntilShown("$first, $pause")
        onMain { app.player.pause() }
        waitUntilShown("$first, $play")
        onMain { app.player.skipToNext() }
        waitUntilShown("$second, $pause")
        onMain { app.player.pause() }
        app.replaceSongsForE2E(emptyList())
        waitUntilShown(noSong)
    }

    @Test
    fun mountedCard_whenNoSongWasFound_showsTheFirstSong() {
        val (first) = readTwoSongs()
        SystemClock.sleep(SettleMillis)
        addWidget()
        app.replaceSongsForE2E(emptyList())
        waitUntilShown(noSong)

        instrumentation.notifyOfAllSongs()

        waitUntilShown("$first, $play")
        assertEquals(first, app.player.state.value.currentSong?.name)
    }

    /** New views would lose a tap that is under way. */
    @Test
    fun update_keepsTheViews() {
        val (first) = listOnlyOurSongs()
        val widget = addWidget()
        waitUntilShown("$first, $play")
        val before = onMain { widget.findViewById<View>(R.id.widget_title) }

        onMain { app.player.play() }

        waitUntilShown("$first, $pause")
        assertSame(before, onMain { widget.findViewById<View>(R.id.widget_title) })
    }

    @Test
    fun songsThatAreNotReadYet_leaveTheWidgetAlone() {
        val (first) = readTwoSongs()
        addWidget()
        waitUntilShown("$first, $play")
        SystemClock.sleep(SettleMillis)
        val before = onMain { shown.toList() }

        app.replaceSongsForE2E(null)

        SystemClock.sleep(SettleMillis)
        assertEquals(before, onMain { shown.toList() })
    }

    @Test
    fun addedBeforeTheSongsAreRead_asksToOpenTheApp_thenShowsTheFirstSong() {
        val (first) = readTwoSongs()
        forgetSongs()

        addWidget()

        waitUntilShown("$first, $play")
        assertEquals(listOf(openApp, "$first, $play"), onMain { shown.distinct() })
    }

    @Test
    fun updatedBeforeTheStorageIsMounted_asksToOpenTheApp_thenShowsTheFirstSong() {
        val (first) = readTwoSongs()
        forgetSongs()

        instrumentation.beforeStorageIsMounted {
            addWidget()
            waitUntilShown(openApp)
            SystemClock.sleep(SettleMillis)
            assertEquals(listOf(openApp), onMain { shown.distinct() })
        }

        waitUntilShown("$first, $play")
        assertEquals(listOf(openApp, "$first, $play"), onMain { shown.distinct() })
    }

    @Test
    fun notifiedOfASongBeforeTheSongsAreRead_asksToOpenTheApp_thenShowsTheFirstSong() {
        val (first) = readTwoSongs()
        forgetSongs()
        app.contentResolver.notifyChange(audioFiles.last().uri, null)
        SystemClock.sleep(SettleMillis)

        addWidget()

        waitUntilShown("$first, $play")
        assertEquals(listOf(openApp, "$first, $play"), onMain { shown.distinct() })
    }

    private fun readTwoSongs(): List<String> {
        val titles = listOf("First", "Second").map { name ->
            TestAudioFile.insert(app, "$name ${System.currentTimeMillis()}", durationSeconds = 60)
                .also { audioFiles += it }
                .title
        }
        onMain { app.player.reloadSongs() }
        waitUntil("the two songs to be read") { !app.player.state.value.isLoading && titles.all(::isRead) }
        val songs = app.player.state.value.songs.orEmpty().take(2)
        onMain { app.player.reloadSongs(songs.first().id) }
        waitUntil("the first song to be the current one") { !app.player.state.value.isLoading }
        return songs.map { it.name }
    }

    /** The songs of the device can be too short for a test that plays, and belong to the user. */
    private fun listOnlyOurSongs(): List<String> {
        readTwoSongs()
        SystemClock.sleep(SettleMillis)
        val titles = audioFiles.map { it.title }
        val songs = app.player.state.value.songs.orEmpty().filter { it.name in titles }
        app.replaceSongsForE2E(songs)
        return songs.map { it.name }
    }

    /** Without the lock, a new song that the app is adding could end up in the list that it has not read yet. */
    private fun forgetSongs() {
        app.replaceSongsForE2E(listOf(Song("other", "Other", "Artist", 1_000)))
        runBlocking {
            withTimeout(E2E_WAIT_TIMEOUT_MILLIS) {
                app.newSongsLockForE2E().withLock { app.replaceSongsForE2E(null) }
            }
        }
    }

    private fun isRead(title: String) = app.player.state.value.songs.orEmpty().any { it.name == title }

    private fun addWidget() = onMain {
        host.startListening()
        val manager = AppWidgetManager.getInstance(app)
        val id = host.allocateAppWidgetId()
        assertTrue(manager.bindAppWidgetIdIfAllowed(id, ComponentName(app, PlayerWidget::class.java)))
        host.createView(app, id, manager.getAppWidgetInfo(id))
    }

    private fun waitUntilShown(content: String) =
        waitUntil("the widget to show $content") { onMain { shown.lastOrNull() } == content }
}

private class RecordingHost(context: Context, private val onShow: (String) -> Unit) : AppWidgetHost(context, HostId) {
    override fun onCreateView(context: Context, id: Int, info: AppWidgetProviderInfo?): AppWidgetHostView =
        object : AppWidgetHostView(context) {
            override fun updateAppWidget(views: RemoteViews?) {
                super.updateAppWidget(views)
                // Without views it shows the initial layout.
                if (views != null) onShow(content())
            }
        }

    private fun View.content(): String {
        val buttons = findViewById<View>(R.id.widget_buttons)
        val play = findViewById<View>(R.id.widget_play)

        return findViewById<TextView>(R.id.widget_title).text.toString() + ", " +
            if (buttons.visibility == View.VISIBLE) play.contentDescription else "no buttons"
    }
}
