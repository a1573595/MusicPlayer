package com.a1573595.musicplayer.data.song

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.a1573595.musicplayer.R
import com.a1573595.musicplayer.TestAudioFile
import com.a1573595.musicplayer.domain.song.Song
import com.a1573595.musicplayer.grantE2EPermissions
import com.a1573595.musicplayer.mountStorage
import com.a1573595.musicplayer.shell
import com.a1573595.musicplayer.waitUntil
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer

@RunWith(AndroidJUnit4::class)
class MediaStoreSongRepositoryTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    private lateinit var audioFile: TestAudioFile

    @Before
    fun setUp() {
        instrumentation.grantE2EPermissions()
        instrumentation.mountStorage()
        audioFile = TestAudioFile.insert(context, "Song")
    }

    @After
    fun tearDown() = audioFile.delete()

    @Test
    fun loadSongs_takesTheDurationAndTheArtistFromTheMediaStore() {
        val song = loadSong(artist = "Listed", duration = 5_000)

        assertEquals(5_000L, song?.duration)
        assertEquals("Listed", song?.author)
    }

    @Test
    fun loadSongs_withoutAnArtist_showsOurText() {
        val song = loadSong(artist = MediaStore.UNKNOWN_STRING, duration = 5_000)

        assertEquals(5_000L, song?.duration)
        assertEquals(context.getString(R.string.unknown), song?.author)
    }

    @Test
    fun loadSongs_withoutADuration_readsItFromTheFile() {
        assertEquals(1_000L, loadSong(artist = "Listed", duration = 0)?.duration)
    }

    @Test
    fun loadSongs_withoutADurationAnywhere_leavesTheFileOut() {
        audioFile.delete()
        audioFile = TestAudioFile.insert(context, "Broken", content = ByteArray(2_000) { it.toByte() })

        assertNull(loadSong(artist = "Listed", duration = 0))
    }

    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.Q)
    @Test
    fun loadSongs_opensOnlyTheFilesWithoutADuration() {
        val id = checkNotNull(audioFile.uri.lastPathSegment)
        val listed = songs().apply {
            addRow(arrayOf<Any?>("1", "Complete", "Artist", 1_000))
            addRow(arrayOf<Any?>(id, "No duration", "Artist", null))
        }
        val fake = FakeMediaContext(context, mutableListOf({ listed }))

        val songs = runBlocking { MediaStoreSongRepository(fake).loadSongs() }

        assertEquals(listOf("Complete", "No duration"), songs.map { it.name })
        assertEquals(listOf(id), fake.opened)
    }

    /** Answers in the order in which Android gives them while it mounts the storage. */
    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.Q)
    @Test
    fun loadSongs_beforeTheStorageIsMounted_waitsForTheSongs() {
        val songs = loadSongs(
            { throw IllegalArgumentException("Volume external_primary not found") },
            { null },
            { songs() },
            { songs(audioFile.title) }
        )

        assertEquals(listOf(audioFile.title), songs.map { it.name })
    }

    /** All storage together has no songs for as long as MediaStore leaves the main storage out of it. */
    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.Q)
    @Test
    fun loadSongs_whileTheMainStorageIsLeftOut_waitsForTheSongs() {
        val mainStorageAnswers = listOf<() -> Cursor?>(
            { songs(audioFile.title) },
            { throw IllegalArgumentException("Volume external_primary not found") }
        )

        for (mainStorage in mainStorageAnswers) {
            val answers = mutableListOf<() -> Cursor?>({ songs() }, { songs() }, { songs() }, { songs(audioFile.title) })
            val repository = MediaStoreSongRepository(FakeMediaContext(context, answers, mainStorage))

            assertEquals(listOf(audioFile.title), runBlocking { repository.loadSongs() }.map { it.name })
        }
    }

    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.Q)
    @Test
    fun loadSongs_withoutSongs_isEmpty() {
        assertEquals(emptyList<String>(), loadSongs({ songs() }, { songs() }).map { it.name })
    }

    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.Q)
    @Test
    fun loadSongs_withAnotherError_throws() {
        assertThrows(IllegalArgumentException::class.java) {
            loadSongs({ throw IllegalArgumentException("Invalid column") })
        }
    }

    @Test
    fun findSong_takesTheDurationAndTheArtistFromTheMediaStore() {
        val song = repositoryWith(artist = "Listed", duration = 5_000).findSong()

        assertEquals(Song(audioFile.id, audioFile.title, "Listed", 5_000), song)
    }

    /** Android notifies of a new file before it has read it. */
    @Test
    fun findSong_withoutADuration_readsItFromTheFile() {
        val song = repositoryWith(artist = MediaStore.UNKNOWN_STRING, duration = 0).findSong()

        assertEquals(Song(audioFile.id, audioFile.title, context.getString(R.string.unknown), 1_000), song)
    }

    /** The last parts of addresses that Android notifies of, and of a song that is gone. */
    @Test
    fun findSong_withoutSuchASong_isNull() {
        for (id in listOf("media", "external", Long.MAX_VALUE.toString())) {
            assertNull(id, runBlocking { MediaStoreSongRepository(context).findSong(id) })
        }
    }

    /** The key that these versions sort a title by is several times as long, and one row has to fit into 2 MB. */
    @SdkSuppress(maxSdkVersion = Build.VERSION_CODES.P)
    @Test
    fun songWithAVeryLongTitle_isRead() {
        val title = "Amber Platform ".repeat(40_000).trim()
        val file = File(context.getExternalFilesDir(null), "LongTitle_${System.currentTimeMillis()}.mp3")
            .apply { writeBytes(silentMp3(title)) }
        val path = "/sdcard/Music/${file.name}"
        val scan = "am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file://$path"

        try {
            instrumentation.shell("cp ${file.path} $path")
            instrumentation.shell(scan)
            waitUntil("the file to be scanned") { idOf(file.name) != null }
            val id = checkNotNull(idOf(file.name))
            val repository = MediaStoreSongRepository(context)

            assertEquals(title, runBlocking { repository.loadSongs() }.find { it.id == id }?.name)
            assertEquals(title, runBlocking { repository.findSong(id) }?.name)
        } finally {
            instrumentation.shell("rm $path")
            instrumentation.shell(scan)
            file.delete()
        }
    }

    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.Q)
    @Test
    fun bothReadings_askOnlyForTheColumnsTheyUse() {
        val fake = FakeMediaContext(context, mutableListOf({ songs("One") }, { songs("One") }))
        val repository = MediaStoreSongRepository(fake)

        runBlocking {
            repository.loadSongs()
            repository.findSong(audioFile.id)
        }

        val columns = listOfNotNull(
            "_id",
            "title",
            "artist",
            "duration",
            "author".takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.R }
        )
        assertEquals(listOf(columns, columns), fake.projections)
    }

    private fun idOf(fileName: String): String? = context.contentResolver.query(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        arrayOf(MediaStore.Audio.Media._ID),
        "${MediaStore.Audio.Media.DISPLAY_NAME} = ?",
        arrayOf(fileName),
        null
    )?.use { if (it.moveToFirst()) it.getString(0) else null }

    /** One second of empty frames behind an ID3 tag with this title. */
    private fun silentMp3(title: String): ByteArray {
        val text = byteArrayOf(0) + title.toByteArray(Charsets.ISO_8859_1)
        val frame = "TIT2".toByteArray() + ByteBuffer.allocate(6).putInt(text.size).array() + text
        val size = ByteArray(4) { (frame.size shr (7 * (3 - it)) and 0x7F).toByte() }
        val silence = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x00) + ByteArray(413)

        return "ID3".toByteArray() + byteArrayOf(3, 0, 0) + size + frame + ByteArray(40 * silence.size) {
            silence[it % silence.size]
        }
    }

    private val TestAudioFile.id get() = checkNotNull(uri.lastPathSegment)

    private fun MediaStoreSongRepository.findSong() = runBlocking { findSong(audioFile.id) }

    private fun loadSong(artist: String, duration: Long) =
        runBlocking { repositoryWith(artist, duration).loadSongs() }.find { it.id == audioFile.id }

    /** Lists the test file with these values. From Android 10 on, MediaStore itself does not take them from a test. */
    private fun repositoryWith(artist: String, duration: Long): MediaStoreSongRepository {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val listed = songs().apply { addRow(arrayOf<Any?>(audioFile.id, audioFile.title, artist, duration)) }
            return MediaStoreSongRepository(FakeMediaContext(context, mutableListOf({ listed })))
        }

        instrumentation.shell("content update --uri ${audioFile.uri} --bind artist:s:$artist --bind duration:i:$duration")
        return MediaStoreSongRepository(context)
    }

    private fun loadSongs(vararg answers: () -> Cursor?) = runBlocking {
        MediaStoreSongRepository(FakeMediaContext(context, answers.toMutableList())).loadSongs()
    }

    private fun songs(vararg titles: String) = MatrixCursor(
        arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION
        )
    ).apply {
        titles.forEach { addRow(arrayOf<Any?>(audioFile.uri.lastPathSegment, it, "Artist", 1_000)) }
    }
}

@SdkSuppress(minSdkVersion = Build.VERSION_CODES.Q)
private class FakeMediaContext(
    base: Context,
    answers: MutableList<() -> Cursor?>,
    mainStorage: () -> Cursor? = { MatrixCursor(arrayOf(MediaStore.Audio.Media._ID)) }
) : ContextWrapper(base) {
    val opened = mutableListOf<String?>()
    val projections = mutableListOf<List<String>?>()

    private val resolver = ContentResolver.wrap(object : ContentProvider() {
        override fun onCreate() = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?
        ): Cursor? {
            projections += projection?.toList()
            val isMainStorage = uri.pathSegments.first() == MediaStore.VOLUME_EXTERNAL_PRIMARY
            return if (isMainStorage) mainStorage() else answers.removeAt(0)()
        }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
            opened += uri.lastPathSegment
            return base.contentResolver.openFileDescriptor(uri, mode)
        }

        override fun getType(uri: Uri) = null

        override fun insert(uri: Uri, values: ContentValues?) = null

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?
        ) = 0
    })

    override fun getContentResolver(): ContentResolver = resolver
}
