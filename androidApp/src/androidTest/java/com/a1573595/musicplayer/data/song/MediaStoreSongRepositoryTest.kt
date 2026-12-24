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
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.a1573595.musicplayer.TestAudioFile
import com.a1573595.musicplayer.grantE2EPermissions
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Answers in the order in which Android gives them while it mounts the storage. */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = Build.VERSION_CODES.Q)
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
    fun loadSongs_beforeTheStorageIsMounted_waitsForTheSongs() {
        val songs = loadSongs(
            { throw IllegalArgumentException("Volume external_primary not found") },
            { null },
            { songs() },
            { songs(audioFile.title) }
        )

        assertEquals(listOf(audioFile.title), songs.map { it.name })
    }

    @Test
    fun loadSongs_withoutSongs_isEmpty() {
        assertEquals(emptyList<String>(), loadSongs({ songs() }, { songs() }).map { it.name })
    }

    @Test
    fun loadSongs_withAnotherError_throws() {
        assertThrows(IllegalArgumentException::class.java) {
            loadSongs({ throw IllegalArgumentException("Invalid column") })
        }
    }

    private fun loadSongs(vararg answers: () -> Cursor?) = runBlocking {
        MediaStoreSongRepository(FakeMediaContext(context, answers.toMutableList())).loadSongs()
    }

    private fun songs(vararg titles: String) =
        MatrixCursor(arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE)).apply {
            titles.forEach { addRow(arrayOf(audioFile.uri.lastPathSegment, it)) }
        }
}

@SdkSuppress(minSdkVersion = Build.VERSION_CODES.Q)
private class FakeMediaContext(base: Context, answers: MutableList<() -> Cursor?>) : ContextWrapper(base) {
    private val resolver = ContentResolver.wrap(object : ContentProvider() {
        override fun onCreate() = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?
        ) = answers.removeAt(0)()

        override fun openFile(uri: Uri, mode: String) = base.contentResolver.openFileDescriptor(uri, mode)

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
