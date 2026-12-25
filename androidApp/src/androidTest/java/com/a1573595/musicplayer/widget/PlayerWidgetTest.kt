package com.a1573595.musicplayer.widget

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Build
import android.os.Parcel
import android.os.SystemClock
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.a1573595.musicplayer.PlayerApplication
import com.a1573595.musicplayer.R
import com.a1573595.musicplayer.TestAudioFile
import com.a1573595.musicplayer.domain.player.PlaybackState
import com.a1573595.musicplayer.domain.song.Song
import com.a1573595.musicplayer.grantE2EPermissions
import com.a1573595.musicplayer.launchActivity
import com.a1573595.musicplayer.mountStorage
import com.a1573595.musicplayer.onMain
import com.a1573595.musicplayer.replaceSongsForE2E
import com.a1573595.musicplayer.serviceRecord
import com.a1573595.musicplayer.stopPlayerServiceForE2E
import com.a1573595.musicplayer.ui.page.songlist.SongListActivity
import com.a1573595.musicplayer.waitUntil
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import kotlin.math.roundToInt

private const val SettleMillis = 1_000L
private const val LongTitle = "沿著海岸線一直走到最後一座燈塔熄滅為止（現場錄音版），再慢慢走回最初出發的那個月台"

private val EnglishLanguages = listOf("en-US", "ja-JP")
private val ChineseLanguages = listOf("zh-TW", "zh-CN", "zh-HK")
private val Buttons = listOf(R.id.widget_previous, R.id.widget_play, R.id.widget_next)

private data class Size(val width: Int, val height: Int)

@RunWith(AndroidJUnit4::class)
class PlayerWidgetTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as PlayerApplication
    private val audioFiles = mutableListOf<TestAudioFile>()
    private val song = Song(id = "1", name = "Song", author = "Artist", duration = 1_000)
    private val hasLayoutPerSize = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    @Before
    fun setUp() {
        instrumentation.grantE2EPermissions()
        instrumentation.mountStorage()
        stopPlaying()
    }

    @After
    fun tearDown() {
        try {
            stopPlaying()
        } finally {
            audioFiles.forEach { it.delete() }
        }
    }

    @Test
    fun states_showTheTitleAndTheButtons() {
        val views = localized("en-US")

        assertContent("Song", "Pause", PlayerWidget.createViews(views, stateOf(song, isPlaying = true)))
        assertContent("Song", "Play", PlayerWidget.createViews(views, stateOf(song)))
        assertContent("No song found", null, PlayerWidget.createViews(views, PlaybackState(songs = emptyList())))
        assertContent("Open the app to load songs", null, PlayerWidget.createViews(views, PlaybackState()))
        assertContent(
            "Open the app to load songs",
            null,
            PlayerWidget.createViews(views, PlaybackState(isLoading = true))
        )
    }

    @Test
    fun texts_areInBothLanguages() {
        for (language in EnglishLanguages) {
            assertTexts(
                language,
                listOf("Previous", "Play", "Next"),
                pause = "Pause",
                noSong = "No song found",
                unread = "Open the app to load songs"
            )
        }
        for (language in ChineseLanguages) {
            assertTexts(
                language,
                listOf("上一首", "播放", "下一首"),
                pause = "暫停",
                noSong = "未找到歌曲",
                unread = "開啟 app 載入歌曲"
            )
        }
    }

    @Test
    fun everySize_keepsTheButtonsWholeAndTheTitleVisible() {
        val rows = listOf(Size(276, 51), Size(318, 59), Size(341, 64), Size(553, 51)) +
            if (hasLayoutPerSize) listOf(Size(180, 51)) else emptyList()
        val stacks =
            listOf(Size(180, 102), Size(203, 102), Size(276, 102), Size(406, 107), Size(672, 108), Size(276, 200))
        val wides = listOf(Size(300, 140), Size(310, 200), Size(390, 200))
        val low = listOf(Size(279, 92), Size(378, 91), Size(378, 92))

        for (fontScale in listOf(1f, 2f)) {
            for (size in rows) assertLayout("row", size, fontScale)
            for (size in stacks) assertLayout("stack", size, fontScale)
            for (size in wides) assertLayout(if (hasLayoutPerSize) "wide" else "stack", size, fontScale)
            for (size in low) assertLayout(if (hasLayoutPerSize) "stack" else "row", size, fontScale)
        }
    }

    /** What the Pixel launcher gives it in landscape, and on the inner screen of a foldable. */
    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.S)
    @Test
    fun lowSizeWithRoomForTwoLines_showsAShortTitleWhole() {
        // The narrowest widget that shows it without an ellipsis, in the normal font and in a larger one.
        val widths = mapOf("琥珀色的月台" to (181 to 212), "Typography Quay" to (212 to 279))

        for (size in listOf(Size(181, 91), Size(212, 92), Size(279, 92), Size(378, 92))) {
            for (fontScale in listOf(1f, 1.3f, 1.5f, 2f)) {
                assertLayout("stack", size, fontScale)
                for ((name, width) in widths) {
                    val widget = render(size, stateOf(song.copy(name = name)), fontScale)
                    assertTrue("$name at $size and $fontScale is cut or covered", widget.showsTheWholeTitle())
                    if (size.width >= if (fontScale == 1f) width.first else width.second) {
                        assertNoEllipsis("$name at $size and $fontScale", widget)
                    }
                }
            }
            for (name in listOf("琥珀色的月台", "Amber Platform", "E2E Charlie")) {
                val title = render(size, stateOf(song.copy(name = name))).title
                assertEquals("$name at $size", 0, title.layout.getEllipsisCount(0))
            }
        }
        val large = render(Size(212, 92), stateOf(song.copy(name = "E2E Charlie")), fontScale = 1.3f).title
        assertEquals(0, large.layout.getEllipsisCount(0))
    }

    /** Such a line is taller than one in a single script. */
    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.S)
    @Test
    fun titleInTwoScripts_isWhole_whereOneLineJustFits() {
        val cases = listOf(
            Size(181, 85) to 1f,
            Size(212, 92) to 1.3f,
            Size(279, 92) to 1.3f,
            Size(378, 92) to 1.3f,
            Size(378, 92) to 2f
        )
        for ((size, fontScale) in cases) {
            assertLayout("stack", size, fontScale)
            val widget = render(size, stateOf(song.copy(name = "琥珀 Groovy 月台")), fontScale)
            assertTrue("$size at $fontScale is cut or covered", widget.showsTheWholeTitle())
            if (size != Size(212, 92)) assertNoEllipsis("$size at $fontScale", widget)
        }
    }

    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.S)
    @Test
    fun preview_showsTheWholeName_atEveryFontSize() {
        for (size in listOf(Size(276, 85), Size(378, 92), Size(438, 92), Size(276, 102), Size(406, 107))) {
            for (fontScale in listOf(1f, 1.3f, 2f)) {
                val preview = render(size, RemoteViews(app.packageName, R.layout.widget_preview), fontScale)
                assertTrue("$size at $fontScale is cut or covered", preview.showsTheWholeTitle())
                assertNoEllipsis("$size at $fontScale", preview)
            }
        }
    }

    @Test
    fun fontAbove130Percent_looksLike130Percent() {
        val sizes = listOf(
            Size(276, 51), Size(553, 51), Size(212, 92), Size(279, 92), Size(378, 93), Size(276, 102), Size(276, 200),
            Size(300, 140), Size(390, 200)
        )
        val states = listOf("Amber Platform", "琥珀色的月台", LongTitle).map { stateOf(song.copy(name = it)) } +
            PlaybackState() + PlaybackState(songs = emptyList())

        for (size in sizes) {
            for (state in states) {
                val expected = render(size, state, fontScale = 1.3f).describe()
                for (fontScale in listOf(1.5f, 2f)) {
                    assertEquals("$size at $fontScale", expected, render(size, state, fontScale).describe())
                }
            }
        }
    }

    /** What the launcher of Android 7 gives it in portrait, where Android 11 and older always take the stack. */
    @SdkSuppress(maxSdkVersion = Build.VERSION_CODES.R)
    @Test
    fun lowStack_showsATitleOfOneLineWhole() {
        for (fontScale in listOf(1f, 1.3f)) {
            for (size in listOf(Size(225, 80), Size(306, 80), Size(306, 177))) {
                assertLayout("stack", size, fontScale, isPortrait = true)
                for (name in listOf("Hangouts Message", "Typography Quay", "琥珀色的月台")) {
                    val widget = render(size, stateOf(song.copy(name = name)), fontScale, isPortrait = true)
                    assertTrue("$name at $size and $fontScale is cut or covered", widget.showsTheWholeTitle())
                    if (size.width > 225 || fontScale == 1f || name != "Hangouts Message") {
                        assertNoEllipsis("$name at $size and $fontScale", widget)
                    }
                }
            }
        }
    }

    @Test
    fun row_hidesTheDisc_onlyWhenItIsNarrow() {
        assertTrue(render(Size(276, 51), stateOf(song)).view(R.id.widget_disc).isShownInWidget())
        if (hasLayoutPerSize) {
            assertFalse(render(Size(180, 51), stateOf(song)).view(R.id.widget_disc).isShownInWidget())
        }
    }

    /** The mockup leaves the label plain and turns the shine 20 degrees, unlike the disc of the notification. */
    @Test
    fun disc_isTheOneOfTheMockup_inEveryLayout() {
        for (size in listOf(Size(276, 51), Size(276, 102), Size(390, 200))) {
            val disc = render(size, stateOf(song)).view(R.id.widget_disc)
            val bitmap = Bitmap.createBitmap(disc.width, disc.height, Bitmap.Config.ARGB_8888)
            onMain { disc.draw(Canvas(bitmap)) }
            val scale = minOf(disc.width, disc.height) / 100.0
            fun color(x: Double, y: Double) = bitmap.getPixel(
                (disc.width / 2 + (x - 50) * scale).toInt(),
                (disc.height / 2 + (y - 50) * scale).toInt()
            )

            assertEquals("$size: the label", app.getColor(R.color.colorAmber), color(50.0, 62.5))
            assertNotEquals("$size: the shine", color(35.2, 9.3), color(64.8, 9.3))
        }
    }

    @Test
    fun longTitle_endsWithAnEllipsis_onTheLinesThatFit() {
        val long = stateOf(song.copy(name = LongTitle))

        assertLines(1, render(Size(276, 51), long))
        assertLines(1, render(Size(276, 102), long))
        if (hasLayoutPerSize) {
            assertLines(2, render(Size(276, 200), long))
            assertLines(2, render(Size(300, 140), long))
            assertLines(2, render(Size(390, 200), long))
        }
    }

    @Test
    fun openAppText_isWhole_whenTheFontIsLargest() {
        val sizes = listOf(Size(276, 102), Size(276, 200), Size(300, 140), Size(390, 200))

        for (size in sizes) {
            val title = render(size, PlaybackState(), fontScale = 2f, language = "zh-TW").title

            assertEquals("$size", 0, title.layout.getEllipsisCount(title.layout.lineCount - 1))
            assertTrue("$size: a line is hidden", title.showsItsLastLine())
        }
    }

    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.S)
    @Test
    fun openAppText_isWhole_inANarrowWidget() {
        val smallest = Size(180, 51)
        for (size in listOf(smallest, Size(187, 88), Size(181, 91), Size(212, 92))) {
            for (fontScale in listOf(1f, 1.15f, 1.3f, 1.5f, 2f)) {
                for (language in listOf("en-US", "zh-TW")) {
                    val title = render(size, PlaybackState(), fontScale, language).title
                    val name = "$language, $size at $fontScale"

                    // With a larger font the English text, and in the smallest size the Chinese one, may be cut short.
                    if (fontScale == 1f || (language == "zh-TW" && size != smallest)) {
                        assertEquals(name, 0, title.layout.getEllipsisCount(title.layout.lineCount - 1))
                    }
                    assertTrue("$name: a line is hidden", title.showsItsLastLine())
                }
            }
            val expected = render(size, PlaybackState(), fontScale = 1.3f).describe()
            for (fontScale in listOf(1.5f, 2f)) {
                assertEquals("$size at $fontScale", expected, render(size, PlaybackState(), fontScale).describe())
            }
        }
    }

    /** Android refuses a widget of about 1 MB by crashing the app. */
    @Test
    fun veryLongTitle_isCut() {
        val views = PlayerWidget.createViews(app, stateOf(song.copy(name = "a".repeat(600_000))))

        val parcel = Parcel.obtain()
        views.writeToParcel(parcel, 0)
        val size = parcel.dataSize()
        parcel.recycle()
        assertTrue("$size bytes", size < 100_000)
    }

    @Test
    fun provider_isPrivate_andHasAPreview() {
        val component = ComponentName(app, PlayerWidget::class.java)
        assertFalse(app.packageManager.getReceiverInfo(component, 0).exported)

        val info = AppWidgetManager.getInstance(app).installedProviders.single { it.provider == component }
        assertEquals("MusicPlayer", info.loadLabel(app.packageManager))
        assertNotEquals(0, info.previewImage)
        assertNotEquals(0, info.initialLayout)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            assertNotEquals(0, info.previewLayout)
            assertEquals(app.getString(R.string.widget_description), info.loadDescription(app).toString())
        }
    }

    @Test
    fun buttons_ofEveryLayout_startFromTheSongShownLast() {
        val (first, second, third) = openThreeSongs()
        val expected = mapOf(
            R.id.widget_previous to first,
            R.id.widget_play to second,
            R.id.widget_next to third
        )
        val sizes = listOf(Size(276, 51), Size(276, 102), Size(390, 200))

        for (size in sizes) {
            for ((button, song) in expected) {
                app.replaceSongsForE2E(null)
                PlayerWidget.createViews(app, stateOf(first))
                val widget = render(size, stateOf(second))

                onMain { assertTrue(widget.view(button).performClick()) }

                waitUntil("${app.resources.getResourceEntryName(button)} at $size to play ${song.name}") {
                    app.player.state.value.let { it.isPlaying && it.currentSong?.id == song.id }
                }
                stopPlaying()
            }
        }
    }

    private fun assertContent(title: String, playDescription: String?, views: RemoteViews) {
        val widget = render(Size(276, 102), views)

        assertEquals(title, widget.title.text.toString())
        for (button in Buttons) assertEquals(title, playDescription != null, widget.view(button).isShownInWidget())
        if (playDescription != null) {
            assertEquals(playDescription, widget.view(R.id.widget_play).contentDescription.toString())
        }
        assertNull(widget.view(R.id.widget_disc).contentDescription)
    }

    private fun assertTexts(
        language: String,
        buttons: List<String>,
        pause: String,
        noSong: String,
        unread: String
    ) {
        val context = localized(language)
        fun widget(state: PlaybackState) = render(Size(276, 102), PlayerWidget.createViews(context, state))

        val paused = widget(stateOf(song))
        assertEquals(language, buttons, Buttons.map { paused.view(it).contentDescription.toString() })
        val playing = widget(stateOf(song, isPlaying = true))
        assertEquals(language, pause, playing.view(R.id.widget_play).contentDescription.toString())
        assertEquals(language, noSong, widget(PlaybackState(songs = emptyList())).title.text.toString())
        assertEquals(language, unread, widget(PlaybackState()).title.text.toString())
    }

    private fun assertLayout(
        expected: String,
        size: Size,
        fontScale: Float,
        isPortrait: Boolean = size.height >= 100
    ) {
        val name = "$size at $fontScale"
        val widget = render(size, stateOf(song.copy(name = LongTitle)), fontScale, isPortrait = isPortrait)
        val density = app.resources.displayMetrics.density
        val title = widget.title.boundsIn(widget)
        val disc = widget.view(R.id.widget_disc).boundsIn(widget)
        val buttons = Buttons.map { widget.view(it).boundsIn(widget) }

        for (button in buttons) {
            assertTrue("$name: $button is cut", button.left >= 0 && button.right <= widget.width)
            assertTrue("$name: $button is cut", button.top >= 0 && button.bottom <= widget.height)
            assertTrue("$name: $button is narrow", button.width() / density > 47.5)
            assertTrue("$name: $button is low", button.height() / density > 47.5)
        }
        assertTrue("$name: the buttons overlap", buttons.zipWithNext().all { (start, end) -> start.right <= end.left })
        assertTrue("$name: no room for the title", title.width() > 0)
        assertTrue("$name: the title is cut", widget.title.showsItsLastLine())

        val actual = when {
            title.right <= buttons.first().left -> "row"
            disc.bottom <= buttons.first().top -> "stack"
            disc.right <= buttons.first().left && title.bottom <= buttons.first().top -> "wide"
            else -> "overlapping"
        }
        assertEquals(name, expected, actual)
    }

    private fun assertLines(expected: Int, widget: View) {
        val layout = widget.title.layout

        assertEquals(expected, layout.lineCount)
        assertTrue("it is not cut", layout.getEllipsisCount(expected - 1) > 0)
        assertTrue("the last line is hidden", widget.title.showsItsLastLine())
    }

    private fun TextView.showsItsLastLine(): Boolean {
        val line = layout.lineCount - 1
        val ink = Rect()
        paint.getTextBounds(text.toString(), layout.getLineStart(line), layout.getLineVisibleEnd(line), ink)
        return layout.getLineBaseline(line) + ink.bottom <= height
    }

    /** Compares it with one whose title is drawn last and without any clipping. It does not notice an ellipsis. */
    private fun View.showsTheWholeTitle(): Boolean = onMain {
        val shown = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        draw(Canvas(shown))

        val whole = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(whole)
        val bounds = title.boundsIn(this)
        title.visibility = View.INVISIBLE
        draw(canvas)
        title.visibility = View.VISIBLE
        canvas.translate(
            (bounds.left + title.totalPaddingLeft).toFloat(),
            (bounds.top + title.totalPaddingTop).toFloat()
        )
        title.layout.draw(canvas)

        shown.sameAs(whole)
    }

    private fun assertNoEllipsis(name: String, widget: View) {
        val layout = widget.title.layout

        assertEquals("$name ends with an ellipsis", 0, layout.getEllipsisCount(layout.lineCount - 1))
    }

    private fun View.describe(): String {
        val layout = title.layout
        val lines = (0 until layout.lineCount).map { layout.getLineVisibleEnd(it) to layout.getEllipsisCount(it) }
        val views = (Buttons + R.id.widget_disc + R.id.widget_title).map { view(it) }
        return "${title.textSize} $lines " + views.map { if (it.isShownInWidget()) it.boundsIn(this) else null }
    }

    private val View.title get() = findViewById<TextView>(R.id.widget_title)

    private fun View.view(id: Int): View = findViewById(id)

    private fun View.boundsIn(widget: View) = Rect(0, 0, width, height).also {
        (widget as ViewGroup).offsetDescendantRectToMyCoords(this, it)
    }

    private fun View.isShownInWidget(): Boolean {
        val parent = parent as? View
        return visibility == View.VISIBLE && (parent == null || parent.isShownInWidget())
    }

    private fun stateOf(song: Song, isPlaying: Boolean = false) =
        PlaybackState(songs = listOf(song), currentSong = song, isPlaying = isPlaying)

    private fun render(
        size: Size,
        state: PlaybackState,
        fontScale: Float = 1f,
        language: String = "en-US",
        isPortrait: Boolean = size.height >= 100
    ) = render(size, PlayerWidget.createViews(localized(language, fontScale), state), fontScale, isPortrait)

    /** Draws it the way the launcher does, which has its own language and lets Android choose the layout. */
    private fun render(
        size: Size,
        views: RemoteViews,
        fontScale: Float = 1f,
        isPortrait: Boolean = size.height >= 100
    ): View = onMain {
        val launcher = app.createConfigurationContext(
            Configuration(app.resources.configuration).apply {
                setLocale(Locale.forLanguageTag("fr-FR"))
                this.fontScale = fontScale
                orientation =
                    if (isPortrait) Configuration.ORIENTATION_PORTRAIT else Configuration.ORIENTATION_LANDSCAPE
            }
        )
        val widget: ViewGroup = if (hasLayoutPerSize) {
            AppWidgetHostView(launcher).apply { updateAppWidget(views) }
        } else {
            FrameLayout(launcher).apply { addView(views.apply(launcher, this)) }
        }
        val density = app.resources.displayMetrics.density
        val width = (size.width * density).roundToInt()
        val height = (size.height * density).roundToInt()
        // The host only knows its size after the first pass, and then puts another layout in.
        repeat(2) {
            widget.measure(
                MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
            )
            widget.layout(0, 0, width, height)
        }
        widget
    }

    private fun localized(language: String, fontScale: Float = 1f): Context =
        app.createConfigurationContext(
            Configuration(app.resources.configuration).apply {
                setLocale(Locale.forLanguageTag(language))
                this.fontScale = fontScale
            }
        )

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
}
