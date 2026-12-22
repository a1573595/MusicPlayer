package com.a1573595.musicplayer.ui.page.songlist

import com.a1573595.musicplayer.ui.base.BasePresenter
import com.a1573595.musicplayer.domain.player.PlaybackCoordinator
import com.a1573595.musicplayer.domain.song.FilterSongsUseCase
import com.a1573595.musicplayer.domain.song.FilteredSongs
import kotlinx.coroutines.*

class SongListPresenter(
    view: SongListView,
    private val filterSongs: FilterSongsUseCase = FilterSongsUseCase(),
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO + Job()),
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main
) : BasePresenter<SongListView>(view) {

    private lateinit var player: PlaybackCoordinator

    private var filteredSongs: FilteredSongs = FilteredSongs(emptyList(), emptyList())
    private var currentFilterKey: String = ""
    private var isLoadingShown = false

    fun setPlayer(
        player: PlaybackCoordinator,
        isNewlyOpened: Boolean,
        initialFilterKey: String = ""
    ) {
        this.player = player
        currentFilterKey = initialFilterKey

        val state = player.state.value
        if (state.songs == null || (isNewlyOpened && !state.isPlaying)) {
            player.reloadSongs()
        }
    }

    fun updateState() {
        val state = player.state.value
        val isFirstLoading = state.isLoading && state.songs == null

        if (isFirstLoading != isLoadingShown) {
            isLoadingShown = isFirstLoading
            if (isFirstLoading) view.showLoading() else view.stopLoading()
        }

        filterSong(currentFilterKey)
        state.currentSong?.let {
            view.updateSongState(it, state.isPlaying)
        }
    }

    fun filterSong(key: String) {
        currentFilterKey = key
        val songs = player.state.value.songs ?: return

        scope.launch {
            val result = filterSongs(songs, key)

            withContext(mainDispatcher) {
                if (key == currentFilterKey && songs === player.state.value.songs) {
                    filteredSongs = result
                    view.renderSongs(result.songs)
                }
            }
        }
    }

    fun onSongPlay() = player.togglePlay()

    fun onSongClick(index: Int) {
        val position = filteredSongs.originalPositionAt(index) ?: return

        view.onSongClick()
        player.play(position)
    }

    fun clear() {
        scope.cancel()
    }
}
