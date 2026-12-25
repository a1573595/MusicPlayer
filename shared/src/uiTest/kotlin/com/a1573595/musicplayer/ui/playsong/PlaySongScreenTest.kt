package com.a1573595.musicplayer.ui.playsong

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.a1573595.musicplayer.TestPlayer
import com.a1573595.musicplayer.resources.Res
import com.a1573595.musicplayer.resources.back
import com.a1573595.musicplayer.resources.next
import com.a1573595.musicplayer.resources.pause
import com.a1573595.musicplayer.resources.paused
import com.a1573595.musicplayer.resources.play
import com.a1573595.musicplayer.resources.playback_position
import com.a1573595.musicplayer.resources.playing
import com.a1573595.musicplayer.resources.previous
import com.a1573595.musicplayer.resources.random
import com.a1573595.musicplayer.resources.random_off
import com.a1573595.musicplayer.resources.random_on
import com.a1573595.musicplayer.resources.repeat
import com.a1573595.musicplayer.resources.repeat_off
import com.a1573595.musicplayer.resources.repeat_on
import com.a1573595.musicplayer.testSong
import com.a1573595.musicplayer.testSongs
import com.a1573595.musicplayer.ui.PhoneLandscape
import com.a1573595.musicplayer.ui.PhonePortrait
import com.a1573595.musicplayer.ui.TestTags
import com.a1573595.musicplayer.ui.WindowTag
import com.a1573595.musicplayer.ui.appTest
import com.a1573595.musicplayer.ui.assertCount
import com.a1573595.musicplayer.ui.bounds
import com.a1573595.musicplayer.ui.image
import com.a1573595.musicplayer.ui.openPlayer
import com.a1573595.musicplayer.ui.theme.MusicPlayerTheme
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PlaySongScreenTest {
    private val buttonRow = listOf(
        TestTags.repeatButton(false),
        TestTags.PreviousButton,
        TestTags.playPauseButton(false),
        TestTags.NextButton,
        TestTags.randomButton(false)
    )

    @Test
    fun portrait_putsTheDiscAboveTheControls() = appTest(size = PhonePortrait) {
        openPlayer()

        assertTrue(bounds(TestTags.PlayerDisc).bottom <= bounds(TestTags.TrackTitle).top)
        assertControlsAreWholeAndInOrder(PhonePortrait)
    }

    @Test
    fun landscape_putsTheDiscLeftOfTheControls() = appTest(size = PhoneLandscape) {
        openPlayer()

        assertTrue(bounds(TestTags.PlayerDisc).right <= bounds(TestTags.SeekBar).left)
        assertControlsAreWholeAndInOrder(PhoneLandscape)
    }

    @Test
    fun doubleFontSize_keepsEveryControlWhole_onAPhone() = largeFontKeepsEveryControlWhole(PhonePortrait, 2f)

    @Test
    fun doubleFontSize_keepsEveryControlWhole_inASmallSquareWindow() =
        largeFontKeepsEveryControlWhole(DpSize(600.dp, 480.dp), 2f)

    @Test
    fun evenLargerFont_shrinksTheDisc_beforeAnyControl() =
        largeFontKeepsEveryControlWhole(DpSize(400.dp, 440.dp), 3f, shrinksDisc = true)

    @Test
    fun windowTooNarrowForTheDiscBesideTheControls_keepsEveryControlWhole() {
        val size = DpSize(400.dp, 440.dp)
        appTest(size = size) {
            openPlayer()
            assertControlsAreWholeAndInOrder(size)
        }
    }

    private fun largeFontKeepsEveryControlWhole(size: DpSize, fontScale: Float, shrinksDisc: Boolean = false) {
        val isSideBySide = size.width >= 600.dp
        var normalTime = Rect.Zero
        var normalDisc = Rect.Zero
        appTest(size = size) {
            if (!isSideBySide) openPlayer()
            normalTime = bounds(TestTags.TrackProgress)
            normalDisc = bounds(TestTags.PlayerDisc)
        }
        appTest(size = size, fontScale = fontScale) {
            if (!isSideBySide) openPlayer()

            assertControlsAreWholeAndInOrder(size)
            val disc = bounds(TestTags.PlayerDisc)
            assertTrue(disc.bottom <= bounds(TestTags.TrackTitle).top)
            if (shrinksDisc) assertTrue(disc.height < normalDisc.height - 1f, "$disc $normalDisc")
            assertTrue(bounds(TestTags.TrackProgress).height > normalTime.height * fontScale * 0.9f,"the time is cut")
        }
    }

    private fun ComposeUiTest.assertControlsAreWholeAndInOrder(size: DpSize) {
        val window = bounds(WindowTag)
        val dp = window.width / size.width.value
        val row = buttonRow.map { bounds(it) }
        val title = bounds(TestTags.TrackTitle)
        val time = bounds(TestTags.TrackProgress)

        for ((left, right) in row.zipWithNext()) assertTrue(left.right <= right.left, "$left $right")
        for (button in row) {
            assertEquals(button, button.intersect(window), "a button leaves the window")
            assertTrue(button.minDimension > 47.5f * dp, "$button")
            assertTrue(time.bottom <= button.top, "$time $button")
        }
        assertEquals(64f, row[2].width / dp, 0.5f, "the play button is squeezed")
        assertEquals(title, title.intersect(window), "the title leaves the window")
        assertTrue(title.bottom <= time.top, "$title $time")
    }

    @Test
    fun screenShowsTheCurrentSong_itsPosition_andTheModes() {
        val test = TestPlayer()
        test.engine.progress = 7
        test.player.toggleRepeat()

        appTest(test) {
            openPlayer()

            onNodeWithTag(TestTags.TrackTitle).assertTextEquals("Song 1")
            onNodeWithTag(TestTags.TrackProgress).assertTextEquals("00:07")
            onNodeWithTag(TestTags.TrackDuration).assertTextEquals("01:01")
            onNodeWithTag(TestTags.BackButton).assertDescription(Res.string.back)
            onNodeWithTag(TestTags.SeekBar).assertDescription(Res.string.playback_position)
            onNodeWithTag(TestTags.PreviousButton).assertDescription(Res.string.previous)
            onNodeWithTag(TestTags.NextButton).assertDescription(Res.string.next)
            onNodeWithTag(TestTags.repeatButton(true)).assertIsOn()
                .assertDescription(Res.string.repeat, state = Res.string.repeat_on)
            onNodeWithTag(TestTags.randomButton(false)).assertIsOff()
                .assertDescription(Res.string.random, state = Res.string.random_off)
            onNodeWithTag(TestTags.playPauseButton(false))
                .assertDescription(Res.string.play, state = Res.string.paused)
        }
    }

    @Test
    fun buttons_controlThePlayer_andShowTheNewState() = appTest { test ->
        openPlayer()
        mainClock.autoAdvance = false

        press(TestTags.NextButton)
        onNodeWithTag(TestTags.TrackTitle).assertTextEquals("Song 2")
        onNodeWithTag(TestTags.TrackDuration).assertTextEquals("01:02")
        onNodeWithTag(TestTags.playPauseButton(true))
            .assertDescription(Res.string.pause, state = Res.string.playing)

        press(TestTags.PreviousButton)
        onNodeWithTag(TestTags.TrackTitle).assertTextEquals("Song 1")

        press(TestTags.playPauseButton(true))
        assertFalse(test.isPlaying)
        press(TestTags.playPauseButton(false))
        assertTrue(test.isPlaying)

        press(TestTags.repeatButton(false))
        onNodeWithTag(TestTags.repeatButton(true)).assertIsOn()
        press(TestTags.randomButton(false))
        onNodeWithTag(TestTags.randomButton(true)).assertIsOn()
            .assertDescription(Res.string.random, state = Res.string.random_on)
        press(TestTags.repeatButton(true))
        onNodeWithTag(TestTags.repeatButton(false)).assertIsOff()
            .assertDescription(Res.string.repeat, state = Res.string.repeat_off)
    }

    /** For a stopped clock, which the notes need: while a song plays they never let it come to rest. */
    private fun ComposeUiTest.press(tag: String) {
        onNodeWithTag(tag).performClick()
        mainClock.advanceTimeBy(100)
    }

    @Test
    fun shownPosition_followsThePlayer_withinHalfASecond() = appTest { test ->
        openPlayer()
        mainClock.autoAdvance = false
        runOnUiThread { test.player.play() }
        mainClock.advanceTimeBy(100)

        for ((position, text) in listOf(10 to "00:10", 0 to "00:00")) {
            test.engine.progress = position
            mainClock.advanceTimeBy(550)
            onNodeWithTag(TestTags.TrackProgress).assertTextEquals(text)
        }
    }

    @Test
    fun dragging_showsTheFinger_andSeeksOnlyWhenItLeaves() = appTest { test ->
        openPlayer()
        runOnUiThread { test.player.play() }
        test.engine.progress = 5
        mainClock.autoAdvance = false
        mainClock.advanceTimeBy(100)

        val seekBar = onNodeWithTag(TestTags.SeekBar)
        seekBar.performTouchInput {
            down(Offset(centerX / 10, centerY))
        }
        for (step in 2..10) {
            mainClock.advanceTimeByFrame()
            seekBar.performTouchInput { moveTo(Offset(centerX * step / 10, centerY)) }
        }
        mainClock.advanceTimeBy(1_000)
        val shown = onNodeWithTag(TestTags.TrackProgress).fetchSemanticsNode()
            .config[SemanticsProperties.Text].single().text
        assertTrue(shown in "00:20".."00:30", shown)
        assertEquals(5, test.engine.progress)

        seekBar.performTouchInput { up() }
        repeat(4) {
            mainClock.advanceTimeByFrame()
            onNodeWithTag(TestTags.TrackProgress).assertTextEquals(shown)
        }
        assertEquals(shown, "00:${test.engine.progress}")
    }

    @Test
    fun seekingWhilePaused_startsPlayingFromThere() = appTest { test ->
        openPlayer()
        mainClock.autoAdvance = false

        onNodeWithTag(TestTags.SeekBar).performTouchInput { click() }
        mainClock.advanceTimeBy(100)

        assertEquals(30, test.engine.progress)
        assertTrue(test.isPlaying)
    }

    @Test
    fun seekBar_isOneStopForAScreenReader_thatSaysItsNameAndTheShownTime() = appTest { test ->
        test.engine.progress = 7
        openPlayer()

        onNodeWithTag(TestTags.SeekBar, useUnmergedTree = true)
            .assertDescription(Res.string.playback_position)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "00:07"))
            .onChildren().assertCountEquals(0)
    }

    @Test
    fun seekBar_movesForAScreenReader_byAPartOfTheSong_andAtLeastASecond() {
        val songs = listOf(61 to 19, 5 to 4)
        appTest(TestPlayer(songs.map { (seconds) -> testSong(seconds).copy(duration = seconds * 1_000L) })) { test ->
            openPlayer()
            mainClock.autoAdvance = false

            for ((seconds, steps) in songs) {
                val seekBar = onNodeWithTag(TestTags.SeekBar)
                val range = seekBar.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
                assertEquals(0f..seconds.toFloat(), range.range)
                assertEquals(steps, range.steps)

                seekBar.performSemanticsAction(SemanticsActions.SetProgress) { it(3f) }
                mainClock.advanceTimeBy(100)
                assertEquals(3, test.engine.progress)
                onNodeWithTag(TestTags.TrackProgress).assertTextEquals("00:03")
                press(TestTags.NextButton)
            }
        }
    }

    @Test
    fun withoutASong_everythingButBackIsDisabled() = appTest { test ->
        openPlayer()
        runOnUiThread { test.reload(emptyList()) }
        waitForIdle()

        assertCount(0, TestTags.TrackTitle)
        onNodeWithTag(TestTags.TrackProgress).assertTextEquals("00:00")
        onNodeWithTag(TestTags.TrackDuration).assertTextEquals("00:00")
        for (tag in buttonRow + TestTags.SeekBar) onNodeWithTag(tag).assertIsNotEnabled()
        onNodeWithTag(TestTags.BackButton).assertIsEnabled()
    }

    @Test
    fun notes_flyOnlyWhilePlaying() = appTest(TestPlayer(testSongs(1))) { test ->
        openPlayer()
        mainClock.autoAdvance = false
        mainClock.advanceTimeBy(1_000)
        assertEquals(0, noteCount())

        runOnUiThread { test.player.play() }
        mainClock.advanceTimeBy(1_000)
        assertEquals(2, noteCount())
        mainClock.advanceTimeBy(3_500)
        assertEquals(6, noteCount())

        runOnUiThread { test.player.pause() }
        mainClock.advanceTimeBy(4_200)
        assertEquals(0, noteCount())
    }

    private fun ComposeUiTest.noteCount() =
        listOf(false, true).sumOf { onAllNodesWithTag(TestTags.note(it)).fetchSemanticsNodes().size }

    @Test
    fun eachNote_isSingleOrDouble_asChosenWhenItAppears()= runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            FloatingNotes(isActive = true, origin = { Offset.Zero }, isNextDouble = listOf(false, true).iterator()::next)
        }
        mainClock.advanceTimeBy(1_000)

        assertCount(1, TestTags.note(isDouble = false))
        assertCount(1, TestTags.note(isDouble = true))
    }

    @Test
    fun notes_startAtTheirOrigin_andStayInTheWindow_inBothLayoutDirections() {
        for (direction in LayoutDirection.entries) runComposeUiTest {
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                    FloatingNotes(
                        isActive = true,
                        origin = { Offset(100f, 200f) },
                        modifier = Modifier.testTag(WindowTag),
                        isNextDouble = listOf(false, true, true, true, true, true, true).iterator()::next
                    )
                }
            }
            mainClock.advanceTimeByFrame()
            val start = bounds(TestTags.note(isDouble = false)).center
            assertEquals(100f, start.x, 2f, "$direction")
            assertEquals(200f, start.y, 2f, "$direction")

            repeat(7) {
                mainClock.advanceTimeBy(500)
                val note = bounds(TestTags.note(isDouble = false)).center
                assertTrue(bounds(WindowTag).contains(note), "$direction $note")
            }
        }
    }

    @Test
    fun seekBar_isFilledOnTheSideThatTheThumbComesFrom() {
        for (direction in LayoutDirection.entries) runComposeUiTest {
            val test = TestPlayer(listOf(testSong(1).copy(duration = 100_000)))
            test.engine.progress = 25
            var accent = Color.Unspecified
            var track = Color.Unspecified
            setContent {
                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                    MusicPlayerTheme {
                        accent = MaterialTheme.colorScheme.primary
                        track = MaterialTheme.colorScheme.outline
                        val state by test.player.state.collectAsState()
                        PlaySongTrackInfo(test.player, state, isVisible = true)
                    }
                }
            }

            val pixels = onNodeWithTag(TestTags.SeekBar).image().toPixelMap()
            fun colorAt(fraction: Float): Color {
                val x = pixels.width * if (direction == LayoutDirection.Ltr) fraction else 1 - fraction
                return pixels[x.toInt(), pixels.height / 2]
            }
            for ((fraction, color) in listOf(0.15f to accent, 0.25f to accent, 0.5f to track, 0.85f to track)) {
                assertEquals(color, colorAt(fraction), "$direction $fraction")
            }
        }
    }

    private fun SemanticsNodeInteraction.assertDescription(
        description: StringResource,
        state: StringResource? = null
    ): SemanticsNodeInteraction = runBlocking {
        assertContentDescriptionEquals(getString(description))
        if (state != null) {
            assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, getString(state)))
        }
        this@assertDescription
    }
}
