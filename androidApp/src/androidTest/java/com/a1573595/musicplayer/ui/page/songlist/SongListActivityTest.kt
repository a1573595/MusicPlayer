package com.a1573595.musicplayer.ui.page.songlist

import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.os.SystemClock
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.a1573595.musicplayer.E2E_TEST_TIMEOUT_MILLIS
import com.a1573595.musicplayer.PlayerApplication
import com.a1573595.musicplayer.TestAudioFile
import com.a1573595.musicplayer.grantE2EPermissions
import com.a1573595.musicplayer.launchActivity
import com.a1573595.musicplayer.stopPlayerServiceForE2E
import com.a1573595.musicplayer.waitForActivity
import com.a1573595.musicplayer.waitUntil
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val SearchInput = "song_search_bar_input"
private const val SearchInfo = "song_search_bar_info"
private const val InfoProject = "song_search_bar_info_project"
private const val InfoPrivacy = "song_search_bar_info_privacy"
private const val SongList = "song_list"
private const val NoMatchMessage = "song_list_no_match_message"
private const val MiniPlayer = "bottom_mini_player_content"
private const val MiniPlayerTitle = "bottom_mini_player_title"
private const val BackButton = "play_song_back_button"
private const val PlayerTitle = "play_song_track_title_text"
private const val RepeatOff = "play_song_repeat_button.off"
private const val RepeatOn = "play_song_repeat_button.on"

@RunWith(AndroidJUnit4::class)
class SongListActivityTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as PlayerApplication
    private val state get() = app.player.state.value
    private val audioFiles = mutableListOf<TestAudioFile>()

    private lateinit var activity: SongListActivity

    @Before
    fun setUp() {
        instrumentation.grantE2EPermissions()
        app.stopPlayerServiceForE2E()
        composeRule.mainClock.autoAdvance = false
    }

    @After
    fun tearDown() {
        onMain { activity.finish() }
        audioFiles.forEach { it.delete() }
        app.stopPlayerServiceForE2E()
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun search_findsASongOfTheDevice() {
        val song = insertSong("Searched")
        val other = insertSong("Other")
        open()

        node(SearchInput).performTextInput(song)
        waitForNode(item(song))
        waitForNoNode(item(other))

        node(SearchInput).performTextReplacement("$song no match")
        waitForNode(NoMatchMessage)
        waitForNoNode(item(song))
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun tappedSong_plays_andTheMiniPlayerOpensIt() {
        insertSong("First")
        val song = insertSong("Tapped", durationSeconds = 60)
        open()

        tapSong(song)
        node(MiniPlayerTitle).assertTextEquals(song)
        waitUntil("$song to play") { state.isPlaying }

        openPlayer()
        node(PlayerTitle).assertTextEquals(song)
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun systemBack_onTheWayToThePlayer_isIgnored() {
        insertSong("Song")
        open()

        node(MiniPlayer).performClick()
        advance(500)
        pressBack()
        advance(1_500)
        assertOnPlayer()

        pressBack()
        advance(1_500)
        assertOnList()
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun twoSystemBacks_onThePlayer_stopAtTheList() {
        insertSong("Song")
        open()
        openPlayer()

        pressBack()
        advance(300)
        pressBack()
        advance(1_500)

        assertOnList()
        assertFalse(activity.isFinishing)
        node(SearchInput).assertIsNotFocused()
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun twoSystemBacks_onTheList_leaveTheApp_onlyWithinTwoSeconds() {
        insertSong("Song")
        open()

        pressBack()
        SystemClock.sleep(2_100)
        pressBack()
        assertFalse(activity.isFinishing)

        pressBack()
        waitUntil("the activity to finish") { activity.isFinishing }
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun launcherOrNotificationTap_returnsToTheList() {
        insertSong("Song")
        open()
        openPlayer()

        app.startActivity(
            Intent(app, SongListActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )

        waitForNoNode(BackButton)
        assertOnList()
        assertFalse(activity.isFinishing)
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun recreatedActivity_keepsTheScreenTheSearchAndTheModes() {
        val song = insertSong("Song")
        val other = insertSong("Other")
        open()
        node(SearchInput).performTextInput("song")
        openPlayer()
        node(RepeatOff).performClick()

        recreate()
        waitForNode(RepeatOn)
        assertOnPlayer()
        node(PlayerTitle).assertTextEquals(checkNotNull(state.currentSong).name)

        pressBack()
        advance(1_500)
        node(SearchInput).assertTextContains("song")
        waitForNode(item(song))
        assertEquals(0, count(item(other)))
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun onlyAReopenedApp_readsTheSongsAgain_unlessASongIsPlaying() {
        val first = insertSong("First")
        val second = insertSong("Second")
        val third = insertSong("Third", durationSeconds = 60)
        open()

        delete(first)
        recreate()
        waitForNode(MiniPlayer)
        assertEquals(listOf(first, second, third), songNames())

        leave()
        open()
        assertEquals(listOf(second, third), songNames())

        tapSong(third)
        waitUntil("$third to play") { state.isPlaying }
        leave()
        delete(second)
        open()
        assertEquals(listOf(second, third), songNames())
        assertTrue(state.isPlaying)
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun infoMenu_opensTheProjectPageAndThePrivacyPolicyInTheBrowser() {
        insertSong("Song")
        val browser = FakeBrowser()
        instrumentation.addMonitor(browser)
        open()

        for (tag in listOf(InfoProject, InfoPrivacy)) {
            node(SearchInfo).performClick()
            waitForNode(tag)
            advance(500)
            node(tag).performClick()
            waitForNoNode(tag)
        }

        instrumentation.removeMonitor(browser)
        assertEquals(
            listOf(
                "https://github.com/a1573595/MusicPlayer",
                "https://github.com/a1573595/MusicPlayer/blob/master/PRIVACY.md"
            ),
            browser.urls
        )
    }

    /** Takes the pages that would open in the browser. */
    private class FakeBrowser : Instrumentation.ActivityMonitor() {
        val urls = mutableListOf<String?>()

        override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
            if (intent.action != Intent.ACTION_VIEW) return null

            urls += intent.dataString
            return Instrumentation.ActivityResult(Activity.RESULT_OK, null)
        }
    }

    private fun insertSong(name: String, durationSeconds: Int = 1): String {
        val file = TestAudioFile.insert(
            app,
            title = "$name ${System.currentTimeMillis()}",
            durationSeconds = durationSeconds
        )
        audioFiles += file
        return file.title
    }

    private fun delete(name: String) {
        val file = audioFiles.first { it.title == name }
        file.delete()
        audioFiles -= file
    }

    private fun songNames() = state.songs.orEmpty().map { it.name }

    private fun open() {
        activity = instrumentation.launchActivity(SongListActivity::class.java)
        waitUntil("the songs to load") { state.songs != null && !state.isLoading }
        waitForNode(MiniPlayer)
        advance(1_500)
    }

    private fun leave() {
        onMain { activity.finish() }
        waitUntil("the activity to close") { activity.isDestroyed }
    }

    private fun recreate() {
        val previous: Activity = activity
        activity = instrumentation.waitForActivity(SongListActivity::class.java) {
            onMain { previous.recreate() }
        }
    }

    private fun tapSong(name: String) {
        waitForNode(SongList)
        node(SongList).performScrollToNode(hasTestTag(item(name)))
        advance(100)
        node(item(name)).performClick()
        advance(500)
    }

    private fun openPlayer() {
        node(MiniPlayer).performClick()
        advance(1_500)
        assertOnPlayer()
    }

    private fun assertOnPlayer() {
        assertEquals(1, count(BackButton))
        assertEquals(0, count(MiniPlayer))
    }

    private fun assertOnList() {
        assertEquals(1, count(MiniPlayer))
        assertEquals(0, count(BackButton))
    }

    /** Goes through the system, like the back gesture and the back key of a user. */
    private fun pressBack() {
        assertTrue(instrumentation.uiAutomation.performGlobalAction(GLOBAL_ACTION_BACK))
        SystemClock.sleep(500)
    }

    private fun item(name: String) = "song_item.$name"

    private fun node(tag: String) = composeRule.onNode(hasTestTag(tag), useUnmergedTree = true)

    private fun count(tag: String) =
        composeRule.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes(false).size

    private fun waitForNode(tag: String) = waitUntil("$tag to appear") {
        composeRule.mainClock.advanceTimeByFrame()
        count(tag) == 1
    }

    private fun waitForNoNode(tag: String) = waitUntil("$tag to go away") {
        composeRule.mainClock.advanceTimeByFrame()
        count(tag) == 0
    }

    private fun advance(millis: Long) = composeRule.mainClock.advanceTimeBy(millis)

    private fun onMain(action: () -> Unit) = instrumentation.runOnMainSync(action)
}
