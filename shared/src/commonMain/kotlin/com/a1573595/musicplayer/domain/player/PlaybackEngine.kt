package com.a1573595.musicplayer.domain.player

import com.a1573595.musicplayer.domain.song.Song

interface PlaybackEngine {
    var progress: Int

    /** Returns false when the song cannot be opened, so the caller should try another one. */
    fun open(song: Song): Boolean

    /** Returns false when the opened song cannot be played. */
    fun play(): Boolean

    fun seekTo(progress: Int)

    fun pause()
}

enum class EngineEvent { Started, Paused, Completed, Stopped, Failed }
