package com.a1573595.musicplayer.data.song

import com.a1573595.musicplayer.TestFolder
import com.a1573595.musicplayer.domain.song.Song
import kotlinx.coroutines.runBlocking
import platform.Foundation.NSThread
import platform.Foundation.NSURL
import platform.MediaPlayer.MPMediaLibraryAuthorizationStatus
import platform.MediaPlayer.MPMediaLibraryAuthorizationStatusAuthorized
import platform.MediaPlayer.MPMediaLibraryAuthorizationStatusDenied
import platform.MediaPlayer.MPMediaLibraryAuthorizationStatusNotDetermined
import platform.MediaPlayer.MPMediaLibraryAuthorizationStatusRestricted
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IosSongRepositoryTest {
    private val folder = TestFolder()
    private val library = TestLibrary()
    private val repository = repository(library)

    @AfterTest
    fun tearDown() = folder.delete()

    @Test
    fun songs_areOrderedByWhenTheyWereAdded_notByNameOrCreationDate() {
        folder.addSong("b.mp3")
        NSThread.sleepForTimeInterval(1.1)
        folder.addSong("a.mp3", createdAt = 1_577_836_800.0)

        assertEquals(listOf("file:b.mp3", "file:a.mp3"), loadIds())
    }

    @Test
    fun songsAddedAtTheSameTime_areOrderedById() {
        val songs = listOf(datedSong("c", 1.0), datedSong("b", 2.0), datedSong("a", 2.0))

        assertEquals(listOf("c", "a", "b"), songs.sortedByAdded().map { it.id })
    }

    @Test
    fun filesAndLibrary_becomeOneListOrderedByWhenTheyWereAdded() {
        folder.addSong("a.mp3")
        NSThread.sleepForTimeInterval(1.1)
        folder.addSong("b.mp3")
        val (addedA, addedB) = ImportedSongFiles(folder.path).songs("unknown").map { it.addedAt }.sorted()
        library.items = listOf(item(2u, addedAt = addedB + 1), item(1u, addedAt = (addedA + addedB) / 2))

        assertEquals(listOf("file:a.mp3", "library:1", "file:b.mp3", "library:2"), loadIds())
    }

    @Test
    fun librarySongsThatCannotPlay_areNotListed() {
        library.items = listOf(
            item(1u),
            item(2u).copy(url = null),
            item(3u).copy(isProtected = true),
            item(4u).copy(seconds = 0.0),
            item(5u).copy(seconds = 0.9)
        )

        assertEquals(listOf("library:1"), loadIds())
    }

    @Test
    fun librarySong_keepsItsTextsAndLength() {
        library.items = listOf(item(1u).copy(title = "琥珀色的月台", artist = "北窗電台", seconds = 61.5))

        assertEquals(Song("library:1", "琥珀色的月台", "北窗電台", 61_500L), load(repository).single())
    }

    @Test
    fun missingLibraryTexts_areUnknown() {
        library.items = listOf(item(1u).copy(title = null, artist = null), item(2u).copy(title = " ", artist = ""))

        assertEquals(List(2) { "unknown" to "unknown" }, load(repository).map { it.name to it.author })
    }

    @Test
    fun sameSongInBothSources_isListedTwice_andEachRowHasItsOwnAddress() {
        folder.addSong("7.mp3", title = "Same", artist = "Artist")
        library.items = listOf(item(7u).copy(title = "Same", artist = "Artist"))

        val songs = load(repository)

        assertEquals(List(2) { "Same" to "Artist" }, songs.map { it.name to it.author })
        assertEquals(
            mapOf("file:7.mp3" to "${folder.path}/7.mp3", "library:7" to "/7"),
            songs.associate { it.id to repository.urlOf(it)?.path }
        )
    }

    @Test
    fun librarySongThatIsGone_hasNoAddress() {
        assertNull(repository.urlOf(Song("library:7", "name", "artist", 1_000L)))
    }

    @Test
    fun unansweredPermission_isAskedForOnce_andTheAnswerDecides() {
        folder.addSong("a.mp3")

        for ((answer, expected) in listOf(
            MPMediaLibraryAuthorizationStatusAuthorized to setOf("file:a.mp3", "library:1"),
            MPMediaLibraryAuthorizationStatusDenied to setOf("file:a.mp3")
        )) {
            val library = TestLibrary(MPMediaLibraryAuthorizationStatusNotDetermined, answer)
            library.items = listOf(item(1u))
            val repository = repository(library)

            assertEquals(listOf("file:a.mp3"), load(repository).map { it.id })
            assertEquals(0, library.reads, "read before the answer")
            assertEquals(0, library.requests, "reading must not ask")

            repeat(2) { runBlocking { repository.requestLibraryAccess() } }

            assertEquals(1, library.requests)
            assertEquals(expected, load(repository).map { it.id }.toSet())
        }
    }

    @Test
    fun answeredPermission_isNotAskedForAgain_andOnlyPermissionReadsTheLibrary() {
        folder.addSong("a.mp3")

        for ((status, reads) in listOf(
            MPMediaLibraryAuthorizationStatusDenied to 0,
            MPMediaLibraryAuthorizationStatusRestricted to 0,
            MPMediaLibraryAuthorizationStatusAuthorized to 1
        )) {
            val library = TestLibrary(status)
            library.items = listOf(item(1u))
            val repository = repository(library)

            runBlocking { repository.requestLibraryAccess() }

            assertEquals(1 + reads, load(repository).size, "status $status")
            assertEquals(reads, library.reads, "status $status")
            assertEquals(0, library.requests, "status $status")
        }
    }

    private fun repository(library: MusicLibrary) =
        IosSongRepository(ImportedSongFiles(folder.path), library) { "unknown" }

    private fun load(repository: IosSongRepository) = runBlocking { repository.loadSongs() }

    private fun loadIds() = load(repository).map { it.id }

    private fun datedSong(id: String, addedAt: Double) =
        DatedSong(Song(id, "name", "artist", 1_000L), addedAt)

    private fun item(persistentId: ULong, addedAt: Double = 1.0) = LibraryItem(
        persistentId = persistentId,
        title = "title",
        artist = "artist",
        seconds = 60.0,
        addedAt = addedAt,
        url = NSURL(string = "ipod-library://item/$persistentId"),
        isProtected = false
    )
}

/** @param answer what the user answers when the app asks. */
internal class TestLibrary(
    private var status: MPMediaLibraryAuthorizationStatus = MPMediaLibraryAuthorizationStatusAuthorized,
    private val answer: MPMediaLibraryAuthorizationStatus = status,
    private val awaitAnswer: suspend () -> Unit = {}
) : MusicLibrary {
    var items = emptyList<LibraryItem>()
    var requests = 0
    var reads = 0

    override fun authorizationStatus() = status

    override suspend fun requestAuthorization() {
        requests++
        awaitAnswer()
        status = answer
    }

    override fun items() = items.also { reads++ }

    override fun urlOf(persistentId: ULong) = items.find { it.persistentId == persistentId }?.url
}
