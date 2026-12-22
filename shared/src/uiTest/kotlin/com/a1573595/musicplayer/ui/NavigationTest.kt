package com.a1573595.musicplayer.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import com.a1573595.musicplayer.TestPlayer
import com.a1573595.musicplayer.testSongs
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class NavigationTest {
    @Test
    fun withoutSongs_thereIsNoWayIntoThePlayer() = appTest(TestPlayer(emptyList())) {
        assertCount(0, TestTags.MiniPlayer)
        assertCount(0, TestTags.BackButton)
    }

    @Test
    fun miniPlayerOpensThePlayer_andBackReturnsToTheSameList() = appTest(TestPlayer(testSongs(60))) {
        node(TestTags.SearchInput).performTextInput("song")
        node(TestTags.SongList).performScrollToIndex(40)

        node(TestTags.MiniPlayer).performClick()
        waitForIdle()
        node(TestTags.PlayerDisc).assertIsDisplayed()
        assertCount(0, TestTags.MiniPlayer)

        node(TestTags.BackButton).performClick()
        waitForIdle()
        assertCount(0, TestTags.BackButton)
        node(TestTags.SearchInput).assertTextContains("song")
        node(TestTags.songItem("Song 41")).assertIsDisplayed()
    }
}
