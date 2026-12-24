package com.a1573595.musicplayer.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.a1573595.musicplayer.TestPlayer
import kotlin.math.floor
import kotlin.test.assertEquals

internal val PhonePortrait = DpSize(402.dp, 874.dp)
internal val PhoneLandscape = DpSize(874.dp, 402.dp)

/** The area that [appTest] gives to the app. */
internal const val WindowTag = "test_window"

/**
 * A window that can change while the test runs, up to the size of [room]. [keyboard] is the height that a keyboard
 * takes from the content, which leaves the window's size as it is. [oldSize] is what the system still reports when it
 * does not tell the app about a change.
 */
internal class TestWindow(size: DpSize, fold: Fold? = null, val room: DpSize = size) {
    var size by mutableStateOf(size)
    var fold by mutableStateOf(fold)
    var keyboard by mutableStateOf(0.dp)
    var oldSize by mutableStateOf<DpSize?>(null)
}

/**
 * Runs the whole app on a [TestPlayer] in a window of the given [size].
 *
 * @param back sends system back events.
 * @param blocksBack false for iOS, where nothing stops the back gesture during a transition.
 */
@OptIn(ExperimentalTestApi::class)
internal fun appTest(
    player: TestPlayer = TestPlayer(),
    size: DpSize = PhonePortrait,
    window: TestWindow = TestWindow(size),
    fontScale: Float = 1f,
    back: DirectNavigationEventInput = DirectNavigationEventInput(),
    blocksBack: Boolean = true,
    homeRequests: () -> Int = { 0 },
    onStatusBarHidden: (Boolean) -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    onImport: (() -> Unit)? = null,
    test: ComposeUiTest.(TestPlayer) -> Unit
) = runComposeUiTest {
    val dispatcherOwner = object : NavigationEventDispatcherOwner {
        override val navigationEventDispatcher = NavigationEventDispatcher()
    }
    dispatcherOwner.navigationEventDispatcher.addInput(back)

    setContent {
        CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides dispatcherOwner) {
            Window(window, fontScale) {
                MusicPlayerApp(
                    player = player.player,
                    onOpenUrl = onOpenUrl,
                    fold = window.fold,
                    onImport = onImport,
                    onStatusBarHidden = onStatusBarHidden,
                    homeRequests = homeRequests(),
                    duringTransition = { if (blocksBack) IgnoreBack() }
                )
            }
        }
    }
    test(player)
}

/**
 * The same on every device: without system bars, and with a lower density where the device is smaller
 * than the window's room, so that everything can be touched.
 */
@Composable
internal fun Window(
    window: TestWindow,
    fontScale: Float = 1f,
    content: @Composable () -> Unit
) = BoxWithConstraints {
    // Android 7 hands the focus to the first control when it is cleared. The app keeps a view there for that.
    Box(Modifier.size(1.dp).focusable())

    val fit = minOf(1f, maxWidth / window.room.width, maxHeight / window.room.height)
    // Quarter steps, so that a size does not lose a fraction of a dp when it is rounded to pixels.
    val density = floor(LocalDensity.current.density * fit * 4) / 4
    val deviceWindow = LocalWindowInfo.current
    val windowInfo = remember(deviceWindow, window) {
        object : WindowInfo by deviceWindow {
            override val containerDpSize get() = window.oldSize ?: window.size
        }
    }

    CompositionLocalProvider(
        LocalDensity provides Density(density, fontScale),
        LocalWindowInfo provides windowInfo
    ) {
        Box(
            Modifier
                .size(window.size.width, window.size.height - window.keyboard)
                .consumeWindowInsets(WindowInsets.screenInsets)
                .testTag(WindowTag)
        ) { content() }
    }
}

@Composable
private fun IgnoreBack() = NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None)) {}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.node(tag: String) = onNodeWithTag(tag, useUnmergedTree = true)

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.assertCount(expected: Int, tag: String) =
    assertEquals(expected, onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().size, tag)

/** Where the node is, including the part that is outside the window. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.bounds(tag: String): Rect = node(tag).fetchSemanticsNode().let {
    Rect(it.positionInRoot, it.size.toSize())
}

/** [bounds] in dp from the corner of the window. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.dpBounds(tag: String, window: TestWindow): DpRect {
    val outer = bounds(WindowTag)
    val dp = outer.width / window.size.width.value
    val inner = bounds(tag).translate(-outer.topLeft)
    return DpRect((inner.left / dp).dp, (inner.top / dp).dp, (inner.right / dp).dp, (inner.bottom / dp).dp)
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.openPlayer() {
    node(TestTags.MiniPlayer).performClick()
    waitForIdle()
    assertCount(0, TestTags.MiniPlayer)
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.assertOnPlayer() {
    assertCount(1, TestTags.BackButton)
    assertCount(0, TestTags.MiniPlayer)
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.assertOnList() {
    assertCount(1, TestTags.MiniPlayer)
    assertCount(0, TestTags.BackButton)
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.assertSideBySide() {
    assertCount(1, TestTags.SearchInput)
    assertCount(1, TestTags.PlayerDisc)
    assertCount(1, TestTags.SeekBar)
    assertCount(0, TestTags.MiniPlayer)
    assertCount(0, TestTags.BackButton)
}
