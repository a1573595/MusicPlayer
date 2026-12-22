package com.a1573595.musicplayer.data.player

import com.a1573595.musicplayer.domain.song.Song
import platform.MediaPlayer.MPMediaItemPropertyArtist
import platform.MediaPlayer.MPMediaItemPropertyPlaybackDuration
import platform.MediaPlayer.MPMediaItemPropertyTitle
import platform.MediaPlayer.MPNowPlayingInfoCenter
import platform.MediaPlayer.MPNowPlayingInfoPropertyElapsedPlaybackTime
import platform.MediaPlayer.MPNowPlayingInfoPropertyPlaybackRate

/** Tells the Lock Screen and Control Center what is playing. */
internal fun updateNowPlaying(song: Song?, seconds: Double, isPlaying: Boolean) {
    MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = song?.let {
        mapOf(
            MPMediaItemPropertyTitle to it.name,
            MPMediaItemPropertyArtist to it.author,
            MPMediaItemPropertyPlaybackDuration to it.duration / 1000.0,
            MPNowPlayingInfoPropertyElapsedPlaybackTime to seconds,
            MPNowPlayingInfoPropertyPlaybackRate to if (isPlaying) 1.0 else 0.0
        )
    }
}
