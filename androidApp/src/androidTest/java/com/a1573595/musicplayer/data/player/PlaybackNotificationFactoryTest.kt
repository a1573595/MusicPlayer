package com.a1573595.musicplayer.data.player

import android.app.Notification
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.Parcel
import android.view.View
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.a1573595.musicplayer.E2E_WAIT_TIMEOUT_MILLIS
import com.a1573595.musicplayer.R
import com.a1573595.musicplayer.domain.song.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

private val EnglishLanguages = listOf("en-US", "ja-JP")
private val ChineseLanguages = listOf("zh-TW", "zh-CN", "zh-HK")

@RunWith(AndroidJUnit4::class)
class PlaybackNotificationFactoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val song = Song(id = "1", name = "Song", author = "Artist", duration = 1_000)

    @Test
    fun buttons_areDescribedInBothLanguages() {
        for (language in EnglishLanguages) {
            assertButtons(language, isPlaying = false, listOf("Previous", "Play", "Next", "Close player"))
            assertButtons(language, isPlaying = true, listOf("Previous", "Pause", "Next", "Close player"))
        }
        for (language in ChineseLanguages) {
            assertButtons(language, isPlaying = false, listOf("上一首", "播放", "下一首", "關閉播放器"))
            assertButtons(language, isPlaying = true, listOf("上一首", "暫停", "下一首", "關閉播放器"))
        }
    }

    /** The system still shows the old buttons for a moment after an update. */
    @Test
    fun buttons_workAfterTheNotificationIsUpdated() {
        val factory = PlaybackNotificationFactory(context)
        val actions = mapOf(
            R.id.img_previous to PlayerService.NOTIFICATION_PREVIOUS,
            R.id.img_play to PlayerService.NOTIFICATION_PLAY,
            R.id.img_next to PlayerService.NOTIFICATION_NEXT,
            R.id.img_cancel to PlayerService.NOTIFICATION_CANCEL
        )
        val received = LinkedBlockingQueue<String>()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = received.put(intent.action)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter().apply { actions.values.forEach(::addAction) },
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        try {
            val content = drawnBySystem(factory.create(song, isPlaying = true))
            factory.create(song, isPlaying = false)

            for ((button, action) in actions) {
                InstrumentationRegistry.getInstrumentation().runOnMainSync {
                    content.findViewById<View>(button).performClick()
                }
                assertEquals(action, received.poll(E2E_WAIT_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS))
            }
        } finally {
            context.unregisterReceiver(receiver)
        }
    }

    /** Android refuses a notification of about 1 MB by crashing the app. */
    @Test
    fun veryLongTitleAndArtist_areCut() {
        val long = "a".repeat(600_000)
        val notification = PlaybackNotificationFactory(context)
            .create(song.copy(name = long, author = long), isPlaying = true)

        val parcel = Parcel.obtain()
        notification.writeToParcel(parcel, 0)
        val size = parcel.dataSize()
        parcel.recycle()
        assertTrue("$size bytes", size < 50_000)
        assertEquals("a".repeat(200), notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals("a".repeat(200), notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
    }

    @Test
    @SdkSuppress(minSdkVersion = 26)
    fun channel_isNamedInBothLanguages() {
        for (language in EnglishLanguages) assertChannel(language, "Music", "Music player")
        for (language in ChineseLanguages) assertChannel(language, "音樂", "音樂播放器")
    }

    private fun assertButtons(language: String, isPlaying: Boolean, expected: List<String>) {
        val content = drawnBySystem(PlaybackNotificationFactory(localized(language)).create(song, isPlaying))

        val descriptions = listOf(R.id.img_previous, R.id.img_play, R.id.img_next, R.id.img_cancel)
            .map { content.findViewById<View>(it).contentDescription?.toString() }
        assertEquals(language, expected, descriptions)
    }

    /** The system draws the notification, in its own language. */
    private fun drawnBySystem(notification: Notification): View {
        val system = localized("fr-FR")
        @Suppress("DEPRECATION")
        return notification.bigContentView.apply(system, FrameLayout(system))
    }

    private fun assertChannel(language: String, name: String, description: String) {
        PlaybackNotificationFactory(localized(language)).createNotificationChannel()

        val channel = context.getSystemService(NotificationManager::class.java)
            .getNotificationChannel(PlayerService.CHANNEL_ID_MUSIC)
        assertEquals(language, name, channel.name)
        assertEquals(language, description, channel.description)
    }

    private fun localized(language: String): Context =
        context.createConfigurationContext(
            Configuration(context.resources.configuration).apply {
                setLocale(Locale.forLanguageTag(language))
            }
        )
}
