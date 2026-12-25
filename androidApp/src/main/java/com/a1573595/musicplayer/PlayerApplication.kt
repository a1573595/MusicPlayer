package com.a1573595.musicplayer

import android.Manifest.permission.READ_EXTERNAL_STORAGE
import android.Manifest.permission.READ_MEDIA_AUDIO
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.a1573595.musicplayer.data.player.MediaPlayerPlaybackEngine
import com.a1573595.musicplayer.data.player.MediaStoreAudioObserver
import com.a1573595.musicplayer.data.player.PlayerService
import com.a1573595.musicplayer.data.song.MediaStoreSongRepository
import com.a1573595.musicplayer.domain.player.PlaybackCoordinator
import com.a1573595.musicplayer.domain.player.PlaybackQueue
import com.a1573595.musicplayer.domain.player.PlaybackState
import com.a1573595.musicplayer.widget.PlayerWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber

class PlayerApplication : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val songRepository by lazy { MediaStoreSongRepository(this) }

    /** Android notifies of a file again once it has scanned it, so the last notification has to be read last. */
    private val newSongs = Mutex()

    /** Android 7 names the place of all songs once for each file that is deleted, whatever its type. */
    private var isWaitingToReadAllSongs = false

    val serviceWanted = MutableStateFlow(false)

    val player: PlaybackCoordinator by lazy {
        PlaybackCoordinator(
            queue = PlaybackQueue(),
            engine = MediaPlayerPlaybackEngine(contentResolver) { player.onEngineEvent(it) },
            songRepository = songRepository,
            scope = scope,
            onPlaybackStart = ::startPlayerService,
            onPlaybackUnavailable = ::notifyNoSongFound
        ).also(::observeNewSongs).also(::updateWidgets)
    }

    override fun onCreate() {
        super.onCreate()

        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
    }

    fun canReadSongs(): Boolean {
        val permission =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) READ_MEDIA_AUDIO else READ_EXTERNAL_STORAGE

        return ContextCompat.checkSelfPermission(this, permission) == PERMISSION_GRANTED
    }

    fun showToast(message: Int) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun updateWidgets(player: PlaybackCoordinator) {
        scope.launch {
            player.state
                .filter { it.songs != null }
                .distinctUntilChangedBy { it.currentSong to it.isPlaying }
                .collect { PlayerWidget.updateAll(this@PlayerApplication, it) }
        }
    }

    private fun observeNewSongs(player: PlaybackCoordinator) {
        scope.launch {
            player.state.first { it.isLoading }
            contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                MediaStoreAudioObserver(::addNewSongs)
            )
        }
    }

    private fun addNewSongs(id: String) {
        // For the songs of a card that was in the device before, Android names only the place of all songs.
        if (id.toLongOrNull() == null) {
            addAllNewSongs()
            return
        }

        scope.launch {
            newSongs.withLock {
                stateWithSongs()
                val song = songRepository.findSong(id) ?: return@launch
                if (player.addIfAbsent(song)) {
                    showToast(R.string.found_new_song)
                }
            }
        }
    }

    private fun addAllNewSongs() {
        if (isWaitingToReadAllSongs) return

        isWaitingToReadAllSongs = true
        scope.launch {
            newSongs.withLock {
                stateWithSongs()
                isWaitingToReadAllSongs = false
                val songs = songRepository.loadSongs()
                // Until then, the state still lists the songs that could not be opened.
                player.awaitSearch()
                val state = stateWithSongs()
                val ids = state.songs.orEmpty().mapTo(HashSet()) { it.id }
                val missingSongs = songs.filter { it.id !in ids }

                if (state.isPlaying && songs.none { it.id == state.currentSong?.id }) {
                    // Reading the list again would stop a song that plays on after its file was deleted.
                    missingSongs.forEach(player::addIfAbsent)
                } else if (missingSongs.isNotEmpty()) {
                    player.reloadSongs()
                }
            }
        }
    }

    /** Waits while the list is being read. */
    private suspend fun stateWithSongs(): PlaybackState =
        player.state.first { it.songs != null && !it.isLoading }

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
}
