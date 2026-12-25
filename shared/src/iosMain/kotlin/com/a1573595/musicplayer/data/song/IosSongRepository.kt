package com.a1573595.musicplayer.data.song

import com.a1573595.musicplayer.domain.song.Song
import com.a1573595.musicplayer.domain.song.SongRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.Foundation.NSURL
import platform.MediaPlayer.MPMediaLibraryAuthorizationStatusAuthorized
import platform.MediaPlayer.MPMediaLibraryAuthorizationStatusNotDetermined

private const val LibraryIdPrefix = "library:"

/** One list of the imported files and, where the user allows it, the songs of the Music app. */
internal class IosSongRepository(
    private val importedSongFiles: ImportedSongFiles,
    private val musicLibrary: MusicLibrary,
    private val unknown: suspend () -> String
) : SongRepository {
    /** Asks the user for the music library and returns true, unless they have answered before. */
    suspend fun requestLibraryAccess(): Boolean {
        if (musicLibrary.authorizationStatus() != MPMediaLibraryAuthorizationStatusNotDetermined) return false

        musicLibrary.requestAuthorization()
        return true
    }

    override suspend fun loadSongs(): List<Song> {
        val unknown = unknown()

        return withContext(Dispatchers.IO) {
            (importedSongFiles.songs(unknown) + librarySongs(unknown)).sortedByAdded()
        }
    }

    fun urlOf(song: Song): NSURL? =
        if (song.id.startsWith(LibraryIdPrefix)) {
            musicLibrary.urlOf(song.id.removePrefix(LibraryIdPrefix).toULong())
        } else {
            importedSongFiles.urlOf(song)
        }

    private fun librarySongs(unknown: String): List<DatedSong> {
        if (musicLibrary.authorizationStatus() != MPMediaLibraryAuthorizationStatusAuthorized) return emptyList()

        return musicLibrary.items()
            .filter { it.url != null && !it.isProtected && it.seconds >= MinPlayableSeconds }
            .map {
                val song = Song(
                    id = "$LibraryIdPrefix${it.persistentId}",
                    name = it.title.orUnknown(unknown),
                    author = it.artist.orUnknown(unknown),
                    duration = (it.seconds * 1000).toLong()
                )
                DatedSong(song, it.addedAt)
            }
    }
}

private fun String?.orUnknown(unknown: String) = if (isNullOrBlank()) unknown else this

internal fun List<DatedSong>.sortedByAdded(): List<Song> =
    sortedWith(compareBy({ it.addedAt }, { it.song.id })).map { it.song }
