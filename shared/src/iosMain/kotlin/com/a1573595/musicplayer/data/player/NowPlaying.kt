package com.a1573595.musicplayer.data.player

import com.a1573595.musicplayer.domain.song.Song
import platform.MediaPlayer.MPMediaItemPropertyArtist
import platform.MediaPlayer.MPMediaItemPropertyPlaybackDuration
import platform.MediaPlayer.MPMediaItemPropertyTitle
import platform.MediaPlayer.MPNowPlayingInfoCenter
import platform.MediaPlayer.MPNowPlayingInfoPropertyElapsedPlaybackTime
import platform.MediaPlayer.MPNowPlayingInfoPropertyPlaybackRate
import kotlin.math.abs

/** iOS skips an update that is within about 0.01 seconds of the last one, and its own time would run on. */
private const val RestartOffset = 0.1

/** With three offsets, a start that follows a skipped one still differs from the last one that iOS took. */
private const val RestartOffsets = 3

private var lastStart = -1.0
private var restarts = 0

internal fun updateNowPlaying(song: Song?, seconds: Double, isPlaying: Boolean) {
    var elapsed = seconds
    if (isPlaying) {
        restarts = if (abs(seconds - lastStart) < RestartOffset / 2) (restarts + 1) % RestartOffsets else 0
        lastStart = seconds
        elapsed += restarts * RestartOffset
    }

    MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = song?.let {
        mapOf(
            MPMediaItemPropertyTitle to it.name,
            MPMediaItemPropertyArtist to it.author,
            MPMediaItemPropertyPlaybackDuration to it.duration / 1000.0,
            MPNowPlayingInfoPropertyElapsedPlaybackTime to elapsed,
            MPNowPlayingInfoPropertyPlaybackRate to if (isPlaying) 1.0 else 0.0
        )
    }
}
