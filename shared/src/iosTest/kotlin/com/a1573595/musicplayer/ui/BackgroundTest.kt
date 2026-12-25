package com.a1573595.musicplayer.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.a1573595.musicplayer.TestPlayer
import com.a1573595.musicplayer.ui.playsong.PlaySongScreen
import com.a1573595.musicplayer.ui.theme.MusicPlayerTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val FrameMillis = 20L
private const val OneMinute = 60_000L

/**
 * iOS draws no frames in the background while the app plays on, so nothing is recomposed there. The usual test clock
 * cannot do that: it draws a frame whenever time passes.
 */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalCoroutinesApi::class)
class BackgroundTest {
    private val test = TestPlayer()
    private val clock = TestCoroutineScheduler()
    private val owner = object : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this)
    }
    private lateinit var scene: ImageComposeScene

    @AfterTest
    fun close() = scene.close()

    @Test
    fun notes_neverPileUp_whileTheAppIsInTheBackground() {
        showPlayer()
        assertEquals(6, mostNotesIn(5_000))

        spendInTheBackground(OneMinute)

        assertEquals(6, mostNotesIn(5_000))
    }

    @Test
    fun position_isNotReadInTheBackground_andIsRightAtOnceAfterIt() {
        showPlayer()
        drawFor(1_000)
        val reads = test.engine.progressReads

        spendInTheBackground(OneMinute)
        assertEquals(0, test.engine.progressReads - reads)

        test.engine.progress = 42
        drawFor(FrameMillis * 2)
        assertEquals("00:42", textOf(TestTags.TrackProgress))
    }

    private fun showPlayer() {
        owner.lifecycle.currentState = Lifecycle.State.RESUMED
        test.player.play()
        scene = ImageComposeScene(402, 874, Density(1f), StandardTestDispatcher(clock)) {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                val state by test.player.state.collectAsState()
                MusicPlayerTheme {
                    PlaySongScreen(test.player, state, { 0f }, WindowInsets(), fold = null, onBack = {})
                }
            }
        }
    }

    private fun spendInTheBackground(millis: Long) {
        owner.lifecycle.currentState = Lifecycle.State.CREATED
        pass(millis)
        owner.lifecycle.currentState = Lifecycle.State.RESUMED
    }

    private fun drawFor(millis: Long, afterEachFrame: () -> Unit = {}) {
        repeat((millis / FrameMillis).toInt()) {
            pass(FrameMillis)
            scene.render(clock.currentTime * 1_000_000).close()
            afterEachFrame()
        }
    }

    private fun pass(millis: Long) {
        clock.advanceTimeBy(millis)
        clock.runCurrent()
    }

    private fun mostNotesIn(millis: Long): Int {
        var most = 0
        drawFor(millis) {
            most = maxOf(most, tags().count { it == TestTags.note(false) || it == TestTags.note(true) })
        }
        return most
    }

    private fun nodes() = scene.semanticsOwners.flatMap { it.getAllSemanticsNodes(mergingEnabled = false) }

    private fun tags() = nodes().mapNotNull { it.config.getOrNull(SemanticsProperties.TestTag) }

    private fun textOf(tag: String) = nodes().single { it.config.getOrNull(SemanticsProperties.TestTag) == tag }
        .config[SemanticsProperties.Text].single().text
}
