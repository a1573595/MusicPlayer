package com.a1573595.musicplayer.data.song

import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.a1573595.musicplayer.R
import com.a1573595.musicplayer.domain.song.SongRepository
import com.a1573595.musicplayer.domain.song.Song
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.FileDescriptor

private const val MountRetryMillis = 500L

/** MediaStore.MediaColumns.AUTHOR, which Android 10 and older do not have. */
private const val AuthorColumn = "author"

/** With every column, the sort key that Android 7 keeps of a very long title makes the row too large to read. */
private val SongColumns = listOfNotNull(
    MediaStore.Audio.Media._ID,
    MediaStore.Audio.Media.TITLE,
    MediaStore.Audio.Media.ARTIST,
    MediaStore.Audio.Media.DURATION,
    AuthorColumn.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.R }
).toTypedArray()

class MediaStoreSongRepository(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : SongRepository {
    private val contentResolver = context.contentResolver
    private val audioUri: Uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

    override suspend fun loadSongs(): List<Song> = withContext(ioDispatcher) {
        val songs = mutableListOf<Song>()

        queryWhenMounted().use { cursor ->
            while (cursor.moveToNext()) {
                cursor.song()?.let { song ->
                    if (!songs.contains(song)) {
                        songs += song
                    }
                }
            }
        }

        songs
    }

    private fun Cursor.song(): Song? {
        val id = getString(getColumnIndexOrThrow(MediaStore.Audio.Media._ID))
        val title = getString(getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE))
        val duration = getLong(getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION))

        return if (duration > 0) Song(id, title, artist(), duration) else findSongById(id, title)
    }

    private fun Cursor.artist(): String =
        getString(getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)).takeIf { it != MediaStore.UNKNOWN_STRING }
            ?: getColumnIndex(AuthorColumn).takeIf { it >= 0 }?.let(::getString)
            ?: context.getString(R.string.unknown)

    /** Android starts apps for their widgets before it mounts the storage, and has no songs for a moment after that. */
    private suspend fun queryWhenMounted(): Cursor {
        var wasEmpty = false

        while (true) {
            queryIfMounted(audioUri)?.let { cursor ->
                if (cursor.count > 0 || (wasEmpty && !isMainStorageLeftOut())) return cursor
                cursor.close()
                wasEmpty = true
            }
            delay(MountRetryMillis)
        }
    }

    /** From Android 10 on, all storage together has no songs until MediaStore hears that the main one is mounted. */
    private fun isMainStorageLeftOut(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false

        val mainStorage = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        return queryIfMounted(mainStorage)?.use { it.count > 0 } ?: true
    }

    private fun queryIfMounted(uri: Uri): Cursor? = try {
        querySongs(uri)
    } catch (e: IllegalArgumentException) {
        // Android 10 and later throw "Volume external_primary not found" where older versions return null.
        if (e.message?.startsWith("Volume ") != true) throw e
        null
    }

    private fun querySongs(uri: Uri): Cursor? = contentResolver.query(uri, SongColumns, null, null, null)

    suspend fun findSong(id: String): Song? = withContext(ioDispatcher) {
        try {
            querySongs(Uri.withAppendedPath(audioUri, id))?.use { cursor ->
                if (cursor.moveToFirst()) cursor.song() else null
            }
        } catch (e: Exception) {
            // Android also notifies of addresses that are not a song, and MediaStore throws on those.
            Timber.e(e)
            null
        }
    }

    private fun findSongById(id: String, title: String): Song? {
        val songUri = Uri.withAppendedPath(audioUri, id)

        return try {
            contentResolver.openFileDescriptor(songUri, "r")?.use {
                createSong(it.fileDescriptor, id, title)
            }
        } catch (e: Exception) {
            Timber.e(e)
            null
        }
    }

    private fun createSong(fd: FileDescriptor, id: String, title: String): Song? {
        if (!fd.valid()) {
            return null
        }

        val metadataRetriever = MediaMetadataRetriever()
        return try {
            metadataRetriever.setDataSource(fd)

            val duration =
                metadataRetriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val artist = metadataRetriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            val author = metadataRetriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_AUTHOR)

            if (duration.isNullOrEmpty()) {
                return null
            }

            Song(
                id = id,
                name = title,
                author = artist ?: author ?: context.getString(R.string.unknown),
                duration = duration.toLong()
            )
        } catch (e: Exception) {
            Timber.e(e)
            null
        } finally {
            metadataRetriever.release()
        }
    }
}
