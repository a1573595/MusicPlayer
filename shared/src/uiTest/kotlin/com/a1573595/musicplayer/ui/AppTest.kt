package com.a1573595.musicplayer.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.a1573595.musicplayer.TestPlayer
import kotlin.test.assertEquals

internal val PhonePortrait = DpSize(402.dp, 874.dp)

/** Runs the whole app on a [TestPlayer] in a window of the given [size]. */
@OptIn(ExperimentalTestApi::class)
internal fun appTest(
    player: TestPlayer = TestPlayer(),
    size: DpSize = PhonePortrait,
    onOpenProject: () -> Unit = {},
    onImport: (() -> Unit)? = null,
    test: ComposeUiTest.(TestPlayer) -> Unit
) = runComposeUiTest {
    setContent {
        Box(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).requiredSize(size)) {
            MusicPlayerApp(player.player, onOpenProject = onOpenProject, onImport = onImport)
        }
    }
    test(player)
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.node(tag: String) = onNodeWithTag(tag, useUnmergedTree = true)

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.assertCount(expected: Int, tag: String) =
    assertEquals(expected, onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().size, tag)

/** Where the node is, including the part that is outside the window. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.bounds(tag: String): Rect = node(tag).fetchSemanticsNode().let {
    Rect(it.positionInRoot, androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat()))
}
