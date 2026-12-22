package com.a1573595.musicplayer.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.v2.runComposeUiTest
import com.a1573595.musicplayer.TestPlayer
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class AppMessageTest {
    @Test
    fun message_isShownForAtLeastFourSeconds_thenGoesAway() = runComposeUiTest {
        var message by mutableStateOf<String?>(null)
        mainClock.autoAdvance = false
        setContent {
            MusicPlayerApp(
                player = TestPlayer().player,
                onOpenProject = {},
                message = message,
                onMessageShown = { message = null }
            )
        }
        assertCount(0, TestTags.Message)

        message = "No song found"
        mainClock.advanceTimeBy(4_000)
        node(TestTags.Message).assertTextEquals("No song found")

        mainClock.advanceTimeBy(1_000)
        assertCount(0, TestTags.Message)
    }
}
