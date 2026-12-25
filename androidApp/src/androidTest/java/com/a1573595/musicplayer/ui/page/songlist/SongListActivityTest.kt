package com.a1573595.musicplayer.ui.page.songlist

import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.IntentFilter
import android.os.PatternMatcher
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.a1573595.musicplayer.E2E_TEST_TIMEOUT_MILLIS
import com.a1573595.musicplayer.PlayerApplication
import com.a1573595.musicplayer.TestAudioFile
import com.a1573595.musicplayer.beforeStorageIsMounted
import com.a1573595.musicplayer.grantE2EPermissions
import com.a1573595.musicplayer.launchActivity
import com.a1573595.musicplayer.mountStorage
import com.a1573595.musicplayer.newSongsLockForE2E
import com.a1573595.musicplayer.notifyOfAllSongs
import com.a1573595.musicplayer.replaceSongsForE2E
import com.a1573595.musicplayer.shell
import com.a1573595.musicplayer.stopPlayerServiceForE2E
import com.a1573595.musicplayer.waitForActivity
import com.a1573595.musicplayer.waitUntil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
private const val Loading = "song_list_loading"
private const val NoMatchMessage = "song_list_no_match_message"
private const val MiniPlayer = "bottom_mini_player_content"
private const val MiniPlayerPlayPause = "bottom_mini_player_play_pause.paused"
private const val MiniPlayerTitle = "bottom_mini_player_title"
private const val BackButton = "play_song_back_button"
private const val PlayerTitle = "play_song_track_title_text"
private const val RepeatOff = "play_song_repeat_button.off"
private const val RepeatOn = "play_song_repeat_button.on"

/** Run it before Android 9 and on 13 or later: Android hands out the focus and the Back key differently there. */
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
        instrumentation.mountStorage()
        instrumentation.setInTouchMode(true)
        app.stopPlayerServiceForE2E()
        composeRule.mainClock.autoAdvance = false
    }

    @After
    fun tearDown() {
        try {
            if (::activity.isInitialized) onMain { activity.finish() }
            app.stopPlayerServiceForE2E()
        } finally {
            audioFiles.forEach { it.delete() }
        }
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

    /** Without a timeout: JUnit would clean up while the test still runs and the storage is not back. */
    @Test
    fun openedBeforeTheStorageIsMounted_keepsLoading_thenShowsTheSongs() {
        val song = insertSong("Song")
        app.replaceSongsForE2E(null)

        instrumentation.beforeStorageIsMounted {
            activity = instrumentation.launchActivity(SongListActivity::class.java)
            waitForNode(Loading)
            SystemClock.sleep(1_500)
            assertNull(state.songs)
        }

        scrollTo(song)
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

        pressBack()
        assertFalse("the second press was not ignored", activity.isFinishing)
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
        val songsOfTheDevice = songNames()
        val first = insertSong("First")
        val second = insertSong("Second")
        val third = insertSong("Third", durationSeconds = 60)
        open()

        delete(first)
        recreate()
        waitForNode(MiniPlayer)
        assertEquals(songsOfTheDevice + listOf(first, second, third), songNames())

        leave()
        open()
        assertEquals(songsOfTheDevice + listOf(second, third), songNames())

        tapSong(third)
        waitUntil("$third to play") { state.isPlaying }
        leave()
        delete(second)
        open()
        assertEquals(songsOfTheDevice + listOf(second, third), songNames())
        assertTrue(state.isPlaying)
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun mountedCard_addsItsSongs_andKeepsTheSearch() {
        val cardSong = insertSong("Card")
        val removedSong = insertSong("Removed")
        open()
        node(SearchInput).performTextInput("Card")
        waitForNode(item(cardSong))
        SystemClock.sleep(1_000)
        app.replaceSongsForE2E(state.songs.orEmpty().filter { it.name != cardSong })
        waitForNoNode(item(cardSong))

        instrumentation.notifyOfAllSongs()

        waitForNode(item(cardSong))
        waitForNoNode(item(removedSong))
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun removedCard_leavesItsSongsInTheList() {
        val song = insertSong("Card")
        open()
        val songs = songNames()
        delete(song)

        instrumentation.notifyOfAllSongs()

        SystemClock.sleep(1_500)
        assertEquals(songs, songNames())
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun notifiedOfAllSongsTwice_readsThemOnce_andStillAddsANewSong() {
        val cardSong = insertSong("Card")
        val newSong = insertSong("New")
        open()
        SystemClock.sleep(1_500)

        val songs = withNewSongsLock { newSongs, (start, first) ->
            newSongs.lock(start)
            forget(cardSong, newSong)
            instrumentation.notifyOfAllSongs()
            SystemClock.sleep(1_000)
            val firstReading = launch(start = CoroutineStart.UNDISPATCHED) { newSongs.lock(first) }
            instrumentation.notifyOfAllSongs()
            app.contentResolver.notifyChange(audioFiles.last().uri, null)
            SystemClock.sleep(1_000)
            newSongs.unlock(start)

            firstReading.join()
            waitForTheList()
            songNames().also {
                forget(cardSong, newSong)
                newSongs.unlock(first)
            }
        }

        assertTrue(songs.containsAll(listOf(cardSong, newSong)))
        waitUntil("the new song") { newSong in songNames() }
        assertFalse(cardSong in songNames())
        instrumentation.notifyOfAllSongs()
        waitUntil("the song of the card") { cardSong in songNames() }
    }

    /** Without a timeout, for the same reason as [openedBeforeTheStorageIsMounted_keepsLoading_thenShowsTheSongs]. */
    @Test
    fun notifiedOfAllSongsWhileTheyAreRead_readsThemAgain() {
        val song = insertSong("Card")
        open()
        SystemClock.sleep(1_500)

        val songs = withNewSongsLock { newSongs, (start, first, second) ->
            lateinit var firstReading: Job
            lateinit var secondReading: Job
            newSongs.lock(start)
            instrumentation.beforeStorageIsMounted {
                instrumentation.notifyOfAllSongs()
                SystemClock.sleep(1_000)
                firstReading = launch(start = CoroutineStart.UNDISPATCHED) { newSongs.lock(first) }
                newSongs.unlock(start)
                SystemClock.sleep(1_000)
                instrumentation.notifyOfAllSongs()
                SystemClock.sleep(1_000)
                secondReading = launch(start = CoroutineStart.UNDISPATCHED) { newSongs.lock(second) }
            }

            firstReading.join()
            waitForTheList()
            forget(song)
            newSongs.unlock(first)
            secondReading.join()
            waitForTheList()
            songNames().also { newSongs.unlock(second) }
        }

        assertTrue(song in songs)
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun infoMenu_opensTheProjectPageAndThePrivacyPolicyInTheBrowser() {
        insertSong("Song")
        val project = takePagesOf("//github.com/a1573595/MusicPlayer")
        val privacy = takePagesOf("//github.com/a1573595/MusicPlayer/blob/master/PRIVACY.md")
        val others = takePagesOf(null)
        open()

        for ((tag, opened) in listOf(InfoProject to listOf(1, 0, 0), InfoPrivacy to listOf(1, 1, 0))) {
            node(SearchInfo).performClick()
            waitForNode(tag)
            advance(500)
            node(tag).performClick()
            waitForNoNode(tag)
            assertEquals(opened, listOf(project, privacy, others).map { it.hits })
        }

        listOf(project, privacy, others).forEach(instrumentation::removeMonitor)
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun keyboard_staysClosed_whenTheAppOpens() {
        insertSong("Song")
        open()

        assertKeyboardStaysClosed()
        node(SearchInput).assertIsNotFocused()
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun keyboard_opensOnATapOnTheSearch_andClosesOnTheSearchKey() {
        val song = insertSong("Song")
        open()

        node(SearchInput).performClick()
        waitForKeyboard()
        node(SearchInput).assertIsFocused().performTextInput(song)
        node(SearchInput).performImeAction()

        assertKeyboardStaysClosed()
        node(SearchInput).assertIsNotFocused().assertTextContains(song)
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun keyboard_staysClosed_whenASongIsTapped() {
        val song = insertSong("Song")
        open()
        node(SearchInput).performTextInput(song)
        waitForKeyboard()

        tapSong(song, index = 0)
        assertKeyboardStaysClosed()

        node(SearchInput).performClick()
        waitForKeyboard()
        pressBack()
        tapSong(song, index = 0)
        assertKeyboardStaysClosed()
        node(SearchInput).assertIsNotFocused().assertTextContains(song)
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun keyboard_staysClosed_onTheWayBackFromThePlayer() {
        insertSong("Song")
        open()
        openPlayer()
        assertKeyboardStaysClosed()

        pressBack()
        advance(1_500)
        assertOnList()
        assertKeyboardStaysClosed()
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun keyboard_closes_whenTheActivityIsRecreated() {
        val song = insertSong("Song")
        open()
        node(SearchInput).performTextInput(song)
        waitForKeyboard()

        recreate()
        waitForNode(MiniPlayer)
        assertKeyboardStaysClosed()
        node(SearchInput).assertIsNotFocused().assertTextContains(song)
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun keyboard_closes_whenTheActivityIsRecreatedAfterKeys() {
        insertSong("Song")
        instrumentation.setInTouchMode(false)
        open()
        assertEquals(SearchInput, focusAfter(KeyEvent.KEYCODE_TAB))
        waitForKeyboard()

        recreate()
        waitForNode(MiniPlayer)
        assertKeyboardStaysClosed()
        node(SearchInput).assertIsNotFocused()
    }

    /** Android 7 recreates the activity for this. Newer versions often keep it, such as in split screen. */
    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun keyboard_closes_whenTheWindowIsResized() {
        val song = insertSong("Song")
        open()
        node(SearchInput).performTextInput(song)
        waitForKeyboard()
        advance(1_000)
        assertTrue(isKeyboardOpen())

        val window = activity.window.decorView
        val (width, height) = window.width to window.height
        val sizeBefore = instrumentation.shell("wm size").substringAfter("Override size: ", "reset").trim()
        try {
            instrumentation.shell("wm size ${width}x${height * 9 / 10}")
            waitForWindow { it < height }
            waitForNode(MiniPlayer)
            assertKeyboardStaysClosed()
            node(SearchInput).assertIsNotFocused().assertTextContains(song)
        } finally {
            instrumentation.shell("wm size $sizeBefore")
            waitForWindow { it == height }
        }
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun hardwareKeys_openTheKeyboardOnlyInTheSearch() {
        val song = insertSong("Song")
        instrumentation.setInTouchMode(false)
        open()
        assertFalse(activity.window.decorView.isInTouchMode)
        assertKeyboardStaysClosed()
        node(SearchInput).assertIsNotFocused()

        assertEquals(SearchInput, focusAfter(KeyEvent.KEYCODE_TAB))
        waitForKeyboard()
        instrumentation.sendStringSync(song.lowercase())
        waitUntil("the typed text") {
            composeRule.mainClock.advanceTimeByFrame()
            state.songs.orEmpty().count { count(item(it.name)) > 0 } == 1
        }
        node(SearchInput).assertTextContains(song.lowercase())
        press(KeyEvent.KEYCODE_ENTER)
        assertKeyboardStaysClosed()

        moveTo(item(song))
        press(KeyEvent.KEYCODE_ENTER)
        waitUntil("$song to play") { state.currentSong?.name == song && state.isPlaying }
        assertKeyboardStaysClosed()

        moveTo(MiniPlayer)
        press(KeyEvent.KEYCODE_ENTER)
        waitForNode(BackButton)
        advance(1_500)
        pressBack()
        advance(1_500)
        assertOnList()
        assertKeyboardStaysClosed()
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun hardwareKeys_reachEveryControl_andStopNowhereElse() {
        val song = insertSong("Song")
        open()
        node(SearchInput).performTextInput(song)
        waitForKeyboard()
        press(KeyEvent.KEYCODE_SHIFT_LEFT)
        node(SearchInput).performImeAction()
        assertKeyboardStaysClosed()

        val controls = setOf(SearchInput, SearchInfo, item(song), MiniPlayer, MiniPlayerPlayPause)
        assertEquals(controls, List(controls.size) { focusAfter(KeyEvent.KEYCODE_TAB) }.toSet())

        assertEquals(SearchInput, focusAfter(KeyEvent.KEYCODE_TAB))
        assertEquals(
            listOf(item(song), MiniPlayer),
            List(2) { focusAfter(KeyEvent.KEYCODE_DPAD_DOWN) }
        )
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun hardwareArrows_findTheSearch_whenNoControlHasTheFocus() {
        val song = insertSong("Song")
        instrumentation.setInTouchMode(false)
        open()
        assertEquals(SearchInput, focusAfter(KeyEvent.KEYCODE_DPAD_DOWN))

        press(KeyEvent.KEYCODE_ENTER)
        assertKeyboardStaysClosed()
        assertEquals(SearchInput, focusAfter(KeyEvent.KEYCODE_DPAD_DOWN))

        moveTo(item(song))
        press(KeyEvent.KEYCODE_ENTER)
        waitUntil("$song to play") { state.currentSong?.name == song && state.isPlaying }
        assertEquals(SearchInput, focusAfter(KeyEvent.KEYCODE_DPAD_DOWN))
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun hardwareEnter_closesTheKeyboard_rightAfterATouch() {
        insertSong("Song")
        open()
        node(SearchInput).performClick()
        waitForKeyboard()

        press(KeyEvent.KEYCODE_ENTER)

        assertKeyboardStaysClosed()
        node(SearchInput).assertIsNotFocused()
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun keyboard_staysClosed_whenKeysWereUsedInAnotherApp() {
        val song = insertSong("Song")
        open()
        tapSong(song)

        instrumentation.shell("am start -a android.intent.action.MAIN -c android.intent.category.HOME")
        waitUntil("the app to be left") { !activity.hasWindowFocus() }
        instrumentation.setInTouchMode(false)
        instrumentation.shell(
            "am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER " +
                activity.componentName.flattenToString()
        )
        waitUntil("the app to be back") { activity.hasWindowFocus() }

        assertKeyboardStaysClosed()
        node(SearchInput).assertIsNotFocused()
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun systemBack_withTheSearchFocused_leavesTheAppOnTheSecondPress() {
        insertSong("Song")
        open()
        node(SearchInput).performClick()
        waitForKeyboard()
        pressBack()
        assertKeyboardStaysClosed()
        node(SearchInput).assertIsFocused()

        pressBack()
        pressBack()
        waitUntil("the activity to finish") { activity.isFinishing }
    }

    @Test(timeout = E2E_TEST_TIMEOUT_MILLIS)
    fun systemBack_withAPlayerButtonFocused_returnsToTheList() {
        insertSong("Song")
        open()
        openPlayer()
        focusAfter(KeyEvent.KEYCODE_TAB)

        pressBack()
        advance(1_500)
        assertOnList()
    }

    /**
     * Takes the page that would open in the browser: the one at [address], or any other for null. The monitor that was
     * added first wins. A monitor that reads the intent itself needs Android 8.
     */
    private fun takePagesOf(address: String?): Instrumentation.ActivityMonitor {
        val filter = IntentFilter(Intent.ACTION_VIEW).apply {
            addDataScheme("https")
            if (address != null) addDataSchemeSpecificPart(address, PatternMatcher.PATTERN_LITERAL)
        }
        return instrumentation.addMonitor(filter, null, true)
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

    private fun forget(vararg names: String) =
        app.replaceSongsForE2E(state.songs.orEmpty().filter { it.name !in names })

    /** The app takes the lock too, so [action] uses a name for each hold, and only those are let go when it fails. */
    private fun <T> withNewSongsLock(action: suspend CoroutineScope.(Mutex, holds: List<Any>) -> T): T {
        val newSongs = app.newSongsLockForE2E()
        val holds = List(3) { Any() }

        return try {
            runBlocking { withTimeout(E2E_TEST_TIMEOUT_MILLIS) { action(newSongs, holds) } }
        } finally {
            holds.filter(newSongs::holdsLock).forEach(newSongs::unlock)
        }
    }

    private fun waitForTheList() = waitUntil("the list to be read") { !state.isLoading }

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

    private fun waitForWindow(hasHeight: (Int) -> Boolean) = waitUntil("the window to change") {
        onMain {
            ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                .filterIsInstance<SongListActivity>()
                .firstOrNull()
                ?.let { activity = it }
        }
        hasHeight(activity.window.decorView.height)
    }

    /** By index: while the clock stands still, performScrollToNode never ends for a row that is not in full view. */
    private fun scrollTo(name: String, index: Int? = null) {
        waitForNode(SongList)
        node(SongList).performScrollToIndex(index ?: songNames().indexOf(name))
        waitForNode(item(name))
    }

    /** Give the [index] when a search leaves songs out. */
    private fun tapSong(name: String, index: Int? = null) {
        scrollTo(name, index)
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

    private fun isKeyboardOpen(): Boolean {
        var isOpen = false
        onMain {
            isOpen = ViewCompat.getRootWindowInsets(activity.window.decorView)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
        }
        return isOpen
    }

    private fun waitForKeyboard() = waitUntil("the keyboard to open") {
        composeRule.mainClock.advanceTimeByFrame()
        isKeyboardOpen()
    }

    private fun assertKeyboardStaysClosed() {
        waitUntil("the keyboard to close") {
            composeRule.mainClock.advanceTimeByFrame()
            !isKeyboardOpen()
        }
        repeat(20) {
            advance(100)
            SystemClock.sleep(100)
            assertFalse("the keyboard opened by itself, focus: ${focusedTags()}", isKeyboardOpen())
        }
    }

    private fun press(key: Int) {
        instrumentation.sendKeyDownUpSync(key)
        advance(500)
    }

    private fun moveTo(tag: String) {
        var presses = 0
        while (focusAfter(KeyEvent.KEYCODE_TAB) != tag) assertTrue("no way to $tag", ++presses < 10)
    }

    /** The only control that has the focus once the key was handled. */
    private fun focusAfter(key: Int): String? {
        press(key)
        waitUntil("a control to take the focus") {
            composeRule.mainClock.advanceTimeByFrame()
            focusedTags().size == 1
        }
        return focusedTags().single()
    }

    private fun focusedTags() = composeRule.onAllNodes(isFocused(), useUnmergedTree = true)
        .fetchSemanticsNodes(false)
        .map { it.config.getOrNull(SemanticsProperties.TestTag) }

    private fun item(name: String) = "song_item.$name"

    private fun node(tag: String) = composeRule.onNode(hasTestTag(tag), useUnmergedTree = true)

    private fun count(tag: String) =
        composeRule.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes(false).size

    private fun waitForNode(tag: String) = waitForCount(1, tag, "$tag to appear")

    private fun waitForNoNode(tag: String) = waitForCount(0, tag, "$tag to go away")

    /** Each try takes about 100 ms, so animations run at their normal speed. */
    private fun waitForCount(expected: Int, tag: String, description: String) = waitUntil(description) {
        advance(100)
        count(tag) == expected
    }

    private fun advance(millis: Long) = composeRule.mainClock.advanceTimeBy(millis)

    private fun onMain(action: () -> Unit) = instrumentation.runOnMainSync(action)
}
