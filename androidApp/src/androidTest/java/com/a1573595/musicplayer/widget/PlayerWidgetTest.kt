package com.a1573595.musicplayer.widget

import android.os.SystemClock
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.a1573595.musicplayer.PlayerApplication
import com.a1573595.musicplayer.R
import com.a1573595.musicplayer.TestAudioFile
import com.a1573595.musicplayer.domain.player.PlaybackState
import com.a1573595.musicplayer.domain.song.Song
import com.a1573595.musicplayer.grantE2EPermissions
import com.a1573595.musicplayer.launchActivity
import com.a1573595.musicplayer.replaceSongsForE2E
import com.a1573595.musicplayer.serviceRecord
import com.a1573595.musicplayer.stopPlayerServiceForE2E
import com.a1573595.musicplayer.ui.page.songlist.SongListActivity
import com.a1573595.musicplayer.waitUntil
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val SettleMillis = 1_000L

@RunWith(AndroidJUnit4::class)
class PlayerWidgetTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as PlayerApplication
    private val audioFiles = mutableListOf<TestAudioFile>()

    @Before
    fun setUp() {
        instrumentation.grantE2EPermissions()
        stopPlaying()
    }

    @After
    fun tearDown() {
        stopPlaying()
        audioFiles.forEach { it.delete() }
    }

    @Test
    fun buttons_ofEveryLayout_startFromTheSongShownLast() {
        val (first, second, third) = openThreeSongs()

        val expected = mapOf(
            R.id.widget_previous to first,
            R.id.widget_play to second,
            R.id.widget_next to third
        )

        for (layout in listOf("stack")) {
            for ((button, song) in expected) {
                app.replaceSongsForE2E(null)
                PlayerWidget.createViews(app, stateOf(first))
                val content = layoutsOf(PlayerWidget.createViews(app, stateOf(second))).getValue(layout)

                onMain { assertTrue(content.findViewById<View>(button).performClick()) }

                waitUntil("${app.resources.getResourceEntryName(button)} of $layout to play ${song.name}") {
                    app.player.state.value.let { it.isPlaying && it.currentSong?.id == song.id }
                }
                stopPlaying()
            }
        }
    }

    private fun layoutsOf(views: RemoteViews): Map<String, View> =
        mapOf("stack" to onMain { views.apply(app, FrameLayout(app)) })

    private fun stateOf(song: Song) = PlaybackState(songs = listOf(song), currentSong = song)

    private fun openThreeSongs(): List<Song> {
        val titles = listOf("First", "Second", "Third").map { name ->
            TestAudioFile.insert(app, "$name ${System.currentTimeMillis()}", durationSeconds = 60)
                .also { audioFiles += it }
                .title
        }
        instrumentation.launchActivity(SongListActivity::class.java)
        waitUntil("the songs to be listed") { titles == listedSongs(titles).map { it.name } }
        SystemClock.sleep(SettleMillis)
        return listedSongs(titles)
    }

    private fun listedSongs(titles: List<String>) =
        app.player.state.value.songs.orEmpty().filter { it.name in titles }

    private fun stopPlaying() {
        app.stopPlayerServiceForE2E()
        waitUntil("the service to stop") { serviceRecord().isEmpty() }
    }

    private fun <T> onMain(action: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(action) }
        return checkNotNull(result).getOrThrow()
    }
}
