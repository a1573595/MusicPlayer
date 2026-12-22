package com.a1573595.musicplayer.data.song

import com.a1573595.musicplayer.domain.song.Song
import com.a1573595.musicplayer.domain.song.SongRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

internal class IosSongRepository(
    private val importedSongFiles: ImportedSongFiles,
    private val unknownArtist: suspend () -> String
) : SongRepository {
    override suspend fun loadSongs(): List<Song> {
        val unknownArtist = unknownArtist()

        return withContext(Dispatchers.IO) {
            importedSongFiles.songs(unknownArtist).sortedByAdded()
        }
    }
}

internal fun List<DatedSong>.sortedByAdded(): List<Song> =
    sortedWith(compareBy({ it.addedAt }, { it.song.id })).map { it.song }
