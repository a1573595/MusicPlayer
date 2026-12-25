package com.a1573595.musicplayer.data.song

import com.a1573595.musicplayer.TestFolder
import com.a1573595.musicplayer.domain.song.Song
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import platform.Foundation.NSFileManager
import platform.Foundation.NSThread
import platform.Foundation.NSURL
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ImportedSongFilesTest {
    private val folder = TestFolder()
    private val files = ImportedSongFiles(folder.path)

    /** Where the file picker leaves its copies. */
    private val inbox = TestFolder()

    @AfterTest
    fun tearDown() {
        folder.delete()
        inbox.delete()
    }

    @Test
    fun taggedFile_usesItsTags() {
        folder.addSong("a.mp3", title = "琥珀色的月台", artist = "北窗電台", seconds = 20.0)

        val song = songs().single()

        assertEquals("file:a.mp3", song.id)
        assertEquals("琥珀色的月台", song.name)
        assertEquals("北窗電台", song.author)
        assertTrue(song.duration in 20_000L..20_100L, "duration is ${song.duration}")
    }

    @Test
    fun untaggedFile_usesFileNameAndUnknownArtist() {
        folder.addSong("My song.v2.mp3")

        assertEquals("My song.v2" to "unknown", songs().single().let { it.name to it.author })
    }

    @Test
    fun blankTags_countAsMissing() {
        folder.addSong("a.mp3", title = " ", artist = "")

        assertEquals("a" to "unknown", songs().single().let { it.name to it.author })
    }

    @Test
    fun subfolders_areIncluded_andKeptInTheId() {
        folder.createFolder("Album/Disc 1")
        folder.addSong("Album/Disc 1/a.mp3")

        assertEquals("file:Album/Disc 1/a.mp3", songs().single().id)
    }

    @Test
    fun unplayableFiles_areNotListed_andNotDeleted() {
        folder.addSong("good.mp3")
        folder.addSong("too short.mp3", seconds = 0.9)
        for (seed in 1..20) folder.addNoise("noise $seed.mp3", seed)
        folder.addNoise("noise.wav")
        folder.addNoise("notes.txt")

        assertEquals(listOf("file:good.mp3"), songs().map { it.id })
        assertTrue(NSFileManager.defaultManager.fileExistsAtPath("${folder.path}/noise 1.mp3"))
    }

    @Test
    fun filesDeletedInTheFilesApp_areNotListed() {
        folder.createFolder(".Trash")
        folder.addSong(".Trash/a.mp3")

        assertEquals(emptyList(), songs())
    }

    @Test
    fun missingFolder_hasNoSongs() {
        assertEquals(emptyList(), ImportedSongFiles("${folder.path}/missing").songs("unknown"))
    }

    @Test
    fun urlOf_findsTheFile_onlyForImportedSongs() {
        assertEquals("${folder.path}/Album/a b.mp3", files.urlOf(song("file:Album/a b.mp3"))?.path)
        assertNull(files.urlOf(song("library:7")))
    }

    @Test
    fun import_keepsTheGoodFiles_andCountsTheBadOnes() {
        inbox.addSong("good 1.mp3")
        inbox.addNoise("bad.mp3")
        inbox.addSong("too short.mp3", seconds = 0.9)
        inbox.addSong("good 2.mp3")

        val result = import("good 1.mp3", "bad.mp3", "too short.mp3", "good 2.mp3")

        assertEquals(ImportResult(imported = 2, failed = 2), result)
        assertEquals(setOf("file:good 1.mp3", "file:good 2.mp3"), songs().map { it.id }.toSet())
        assertEquals(setOf("good 1.mp3", "good 2.mp3"), folder.files())
        assertEquals(emptySet(), inbox.files())
    }

    @Test
    fun importingTheSameFileAgain_countsAsImported_withoutACopy() {
        // The accents are one character each here, and two characters each in the names that follow.
        for (name in listOf("a.mp3", "Caf\u00E9 \u304C.mp3", "Cafe\u0301 \u304B\u3099.mp3", "no extension")) {
            repeat(2) {
                inbox.addSong(name)
                assertEquals(ImportResult(imported = 1, failed = 0), import(name), name)
            }
        }

        assertEquals(3, folder.files().size, "${folder.files()}")
        assertEquals(emptySet(), inbox.files())
    }

    @Test
    fun songWhoseNameStartsWithADot_isListed_andNotCopiedAgain() {
        val name = "...Baby One More Time.mp3"

        repeat(2) {
            inbox.addSong(name)

            assertEquals(ImportResult(imported = 1, failed = 0), import(name))
            assertEquals(listOf("file:$name"), songs().map { it.id })
        }
        assertEquals(setOf(name), folder.files())
    }

    @Test
    fun secondImport_waitsUntilTheFirstIsDone() = runBlocking {
        inbox.addSong("a.mp3")
        inbox.addSong("b.mp3")
        val firstStarted = CompletableDeferred<Unit>()
        val firstMayGoOn = CompletableDeferred<Unit>()
        val secondStarted = CompletableDeferred<Unit>()

        val first = launch(Dispatchers.IO) {
            files.import(copies("a.mp3") {
                firstStarted.complete(Unit)
                runBlocking { firstMayGoOn.await() }
            })
        }
        firstStarted.await()
        val second = launch(Dispatchers.IO) {
            files.import(copies("b.mp3") { secondStarted.complete(Unit) })
        }
        val overlap = withTimeoutOrNull(1_000) { secondStarted.await() }
        firstMayGoOn.complete(Unit)
        joinAll(first, second)

        assertNull(overlap, "the second import started during the first")
        assertEquals(setOf("a.mp3", "b.mp3"), folder.files())
    }

    @Test
    fun import_comparesWithEveryNumberedFileOfThatName() {
        folder.addSong("a.mp3", title = "One")
        folder.addSong("a 2.mp3", title = "Two")
        folder.addSong("a 4.mp3", title = "Four")

        for (title in listOf("One", "Two", "Four")) {
            inbox.addSong("a.mp3", title = title)
            assertEquals(ImportResult(imported = 1, failed = 0), import("a.mp3"))
        }
        assertEquals(setOf("a.mp3", "a 2.mp3", "a 4.mp3"), folder.files())
    }

    @Test
    fun otherContentOfTheSameName_getsTheNextNumber_andOverwritesNothing() {
        folder.addSong("a.mp3", title = "One")
        folder.addSong("a 2.mp3", title = "Two")
        inbox.addSong("a.mp3", title = "Three")

        import("a.mp3")

        assertEquals(
            mapOf("file:a.mp3" to "One", "file:a 2.mp3" to "Two", "file:a 3.mp3" to "Three"),
            songs().associate { it.id to it.name }
        )
    }

    @Test
    fun sameFileInASubfolder_isNotCopied() {
        folder.createFolder("Album")
        folder.addSong("Album/a.mp3")
        inbox.addSong("a.mp3")

        assertEquals(ImportResult(imported = 1, failed = 0), import("a.mp3"))
        assertEquals(listOf("file:Album/a.mp3"), songs().map { it.id })
    }

    @Test
    fun folderThatCannotBeWritten_failsWithoutLeftovers() {
        inbox.addSong("a.mp3")
        folder.setWritable(false)

        val result = import("a.mp3")

        folder.setWritable(true)
        assertEquals(ImportResult(imported = 0, failed = 1), result)
        assertEquals(emptySet(), folder.files())
        assertEquals(emptySet(), inbox.files())
    }

    @Test
    fun importedSong_isTheNewestOne_evenIfTheFileIsOld() {
        folder.addSong("b.mp3")
        NSThread.sleepForTimeInterval(1.1)
        inbox.addSong("a.mp3", createdAt = 1_577_836_800.0)

        import("a.mp3")

        assertEquals(listOf("file:b.mp3", "file:a.mp3"), files.songs("unknown").sortedByAdded().map { it.id })
    }

    private fun import(vararg names: String) =
        runBlocking { files.import(names.map { NSURL.fileURLWithPath("${inbox.path}/$it") }) }

    /** One copy that calls [onRead] when the import gets to it. */
    private fun copies(name: String, onRead: () -> Unit) = object : AbstractList<NSURL>() {
        override val size = 1

        override fun get(index: Int): NSURL {
            onRead()
            return NSURL.fileURLWithPath("${inbox.path}/$name")
        }
    }

    private fun songs() = files.songs("unknown").map { it.song }

    private fun song(id: String) = Song(id, "name", "author", 1_000L)
}
