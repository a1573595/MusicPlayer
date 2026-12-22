package com.a1573595.musicplayer.ui.page.playsong

import com.a1573595.musicplayer.ui.base.BasePresenter
import com.a1573595.musicplayer.domain.player.PlaybackCoordinator

class PlaySongPresenter(view: PlaySongView) : BasePresenter<PlaySongView>(view) {
    private lateinit var player: PlaybackCoordinator

    fun setPlayer(player: PlaybackCoordinator) {
        this.player = player

        fetchSongState()
    }

    fun fetchSongState() {
        val state = player.state.value
        state.currentSong?.let {
            view.updateSongState(it, state.isPlaying, player.progress())

            view.showRepeat(state.isRepeat)
            view.showRandom(state.isRandom)
        }
    }

    fun progress(): Int = player.progress()

    fun updateRepeat(): Boolean {
        player.toggleRepeat()
        return player.state.value.isRepeat
    }

    fun updateRandom(): Boolean {
        player.toggleRandom()
        return player.state.value.isRandom
    }

    fun onSongPlay() = player.togglePlay()

    fun skipToNext() = player.skipToNext()

    fun skipToPrevious() = player.skipToPrevious()

    fun seekTo(duration: Int) = player.seekTo(duration)
}
