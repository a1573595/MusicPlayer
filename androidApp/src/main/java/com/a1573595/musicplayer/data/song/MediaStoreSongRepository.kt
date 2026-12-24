package com.a1573595.musicplayer.data.song

import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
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

class MediaStoreSongRepository(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : SongRepository {
    private val contentResolver = context.contentResolver
    private val audioUri: Uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

    override suspend fun loadSongs(): List<Song> = withContext(ioDispatcher) {
        val songs = mutableListOf<Song>()

        queryWhenMounted().use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)

            while (cursor.moveToNext()) {
                val id = cursor.getString(idColumn)
                val title = cursor.getString(titleColumn)
                findSongById(id, title)?.let { song ->
                    if (!songs.contains(song)) {
                        songs += song
                    }
                }
            }
        }

        songs
    }

    /** Android starts apps for their widgets before it mounts the storage, and has no songs for a moment after that. */
    private suspend fun queryWhenMounted(): Cursor {
        var wasEmpty = false

        while (true) {
            queryIfMounted()?.let { cursor ->
                if (wasEmpty || cursor.count > 0) return cursor
                cursor.close()
                wasEmpty = true
            }
            delay(MountRetryMillis)
        }
    }

    private fun queryIfMounted(): Cursor? = try {
        contentResolver.query(audioUri, null, null, null, null)
    } catch (e: IllegalArgumentException) {
        // Android 10 and later throw "Volume external_primary not found" where older versions return null.
        if (e.message?.startsWith("Volume ") != true) throw e
        null
    }

    suspend fun findSong(id: String): Song? = withContext(ioDispatcher) {
        val songUri = Uri.withAppendedPath(audioUri, id)
        findSongById(id, getSongTitle(songUri))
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

    private fun getSongTitle(uri: Uri): String {
        var title: String? = uri.lastPathSegment

        try {
            contentResolver.query(uri, null, null, null, null)?.use {
                if (it.moveToNext()) {
                    title = it.getString(it.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE))
                }
            }
        } catch (e: Exception) {
            Timber.e(e)
        }

        return title ?: ""
    }
}
