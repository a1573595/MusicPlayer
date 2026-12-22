package com.a1573595.musicplayer

import android.app.Application
import android.content.Intent
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.a1573595.musicplayer.data.player.MediaPlayerPlaybackEngine
import com.a1573595.musicplayer.data.player.MediaStoreAudioObserver
import com.a1573595.musicplayer.data.player.PlayerService
import com.a1573595.musicplayer.data.song.MediaStoreSongRepository
import com.a1573595.musicplayer.domain.player.PlaybackCoordinator
import com.a1573595.musicplayer.domain.player.PlaybackQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import timber.log.Timber

class PlayerApplication : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val songRepository by lazy { MediaStoreSongRepository(this) }

    val serviceWanted = MutableStateFlow(false)

    val player: PlaybackCoordinator by lazy {
        PlaybackCoordinator(
            queue = PlaybackQueue(),
            engine = MediaPlayerPlaybackEngine(contentResolver) { player.onEngineEvent(it) },
            songRepository = songRepository,
            scope = scope,
            onPlaybackStart = ::startPlayerService,
            onPlaybackUnavailable = ::notifyNoSongFound
        ).also(::observeNewSongs)
    }

    override fun onCreate() {
        super.onCreate()

        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
    }

    private fun observeNewSongs(player: PlaybackCoordinator) {
        scope.launch {
            player.state.first { it.isLoading }
            contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                MediaStoreAudioObserver(::addNewSong)
            )
        }
    }

    private fun addNewSong(id: String) {
        scope.launch {
            val song = songRepository.findSong(id) ?: return@launch
            if (player.addIfAbsent(song)) {
                showToast(R.string.found_new_song)
            }
        }
    }

    private fun startPlayerService() {
        // Starting it again from the background throws on Android 12 and later.
        if (serviceWanted.value) return

        serviceWanted.value = true
        ContextCompat.startForegroundService(this, Intent(this, PlayerService::class.java))
    }

    private fun notifyNoSongFound() {
        serviceWanted.value = false
        showToast(R.string.no_song_found)
    }

    private fun showToast(message: Int) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
