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
import com.a1573595.musicplayer.shell
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MediaStoreSongRepositoryTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    private lateinit var audioFile: TestAudioFile

    @Before
    fun setUp() {
        instrumentation.grantE2EPermissions()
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

    /** Lists the test file with these values. From Android 10 on, MediaStore itself does not take them from a test. */
    private fun loadSong(artist: String, duration: Long): Song? {
        val id = checkNotNull(audioFile.uri.lastPathSegment)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val listed = songs().apply { addRow(arrayOf<Any?>(id, audioFile.title, artist, duration)) }
            return loadSongs({ listed }).singleOrNull()
        }

        instrumentation.shell("content update --uri ${audioFile.uri} --bind artist:s:$artist --bind duration:i:$duration")
        return runBlocking { MediaStoreSongRepository(context).loadSongs() }.find { it.id == id }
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
private class FakeMediaContext(base: Context, answers: MutableList<() -> Cursor?>) : ContextWrapper(base) {
    val opened = mutableListOf<String?>()

    private val resolver = ContentResolver.wrap(object : ContentProvider() {
        override fun onCreate() = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?
        ) = answers.removeAt(0)()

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
