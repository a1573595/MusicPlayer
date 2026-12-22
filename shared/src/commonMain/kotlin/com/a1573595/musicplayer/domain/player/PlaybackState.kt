package com.a1573595.musicplayer.domain.player

import com.a1573595.musicplayer.domain.song.Song

/** [songs] is null until the first load finishes, and empty when that load found nothing. */
data class PlaybackState(
    val songs: List<Song>? = null,
    val isLoading: Boolean = false,
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val isRepeat: Boolean = false,
    val isRandom: Boolean = false
)
