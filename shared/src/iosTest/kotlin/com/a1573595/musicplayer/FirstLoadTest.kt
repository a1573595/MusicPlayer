package com.a1573595.musicplayer

import com.a1573595.musicplayer.data.song.ImportedSongFiles
import com.a1573595.musicplayer.data.song.IosSongRepository
import com.a1573595.musicplayer.data.song.TestLibrary
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import platform.MediaPlayer.MPMediaLibraryAuthorizationStatusAuthorized
import platform.MediaPlayer.MPMediaLibraryAuthorizationStatusDenied
import platform.MediaPlayer.MPMediaLibraryAuthorizationStatusNotDetermined
import kotlin.test.Test
import kotlin.test.assertEquals

class FirstLoadTest {
    private val answer = CompletableDeferred<Unit>()
    private val unanswered = TestLibrary(
        MPMediaLibraryAuthorizationStatusNotDetermined,
        MPMediaLibraryAuthorizationStatusAuthorized
    ) { answer.await() }

    @Test
    fun songsTheWidgetHasRead_areReadAgainAfterTheQuestion() {
        val test = TestPlayer(testSongs(2))

        showScreen(test, unanswered)
        assertEquals(1, unanswered.requests)
        assertEquals(1, test.loads, "read before the answer")

        answer.complete(Unit)
        assertEquals(2, test.loads)

        showScreen(test, unanswered)
        assertEquals(1, unanswered.requests)
        assertEquals(2, test.loads)
    }

    @Test
    fun songsReadAfterAnEarlierAnswer_areNeitherAskedForNorReadAgain() {
        val library = TestLibrary(MPMediaLibraryAuthorizationStatusDenied)
        val test = TestPlayer(testSongs(2))

        showScreen(test, library)

        assertEquals(0, library.requests)
        assertEquals(1, test.loads)
    }

    @Test
    fun nothingRead_waitsForTheAnswer() {
        val test = TestPlayer(songs = null)

        showScreen(test, unanswered)
        assertEquals(1, unanswered.requests)
        assertEquals(0, test.loads)

        answer.complete(Unit)
        assertEquals(1, test.loads)
    }

    @Test
    fun readingThatIsUnderWay_isNotRestarted() {
        val test = TestPlayer(songs = null)
        test.startLoading()

        showScreen(test, TestLibrary())

        assertEquals(1, test.loads)
    }

    private fun showScreen(test: TestPlayer, library: TestLibrary) {
        val repository = IosSongRepository(ImportedSongFiles("unused"), library) { "unknown" }
        CoroutineScope(Dispatchers.Unconfined).launch { loadSongsForTheFirstTime(test.player, repository) }
    }
}
