package com.a1573595.musicplayer.data.player

import com.a1573595.musicplayer.domain.song.Song
import platform.MediaPlayer.MPMediaItemPropertyArtist
import platform.MediaPlayer.MPMediaItemPropertyPlaybackDuration
import platform.MediaPlayer.MPMediaItemPropertyTitle
import platform.MediaPlayer.MPNowPlayingInfoCenter
import platform.MediaPlayer.MPNowPlayingInfoPropertyElapsedPlaybackTime
import platform.MediaPlayer.MPNowPlayingInfoPropertyPlaybackRate

/** iOS skips an update that is within about 0.01 seconds of the last one, and its own time would run on. */
private const val RestartOffset = 0.1

private var lastStart = -1.0

internal fun updateNowPlaying(song: Song?, seconds: Double, isPlaying: Boolean) {
    val elapsed = if (isPlaying && seconds == lastStart) seconds + RestartOffset else seconds
    if (isPlaying) lastStart = elapsed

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
