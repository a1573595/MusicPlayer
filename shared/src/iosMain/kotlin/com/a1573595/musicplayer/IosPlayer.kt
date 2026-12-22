@file:OptIn(ExperimentalForeignApi::class)

package com.a1573595.musicplayer

import com.a1573595.musicplayer.data.player.AvPlayerPlaybackEngine
import com.a1573595.musicplayer.data.player.updateNowPlaying
import com.a1573595.musicplayer.data.song.ImportedSongFiles
import com.a1573595.musicplayer.data.song.IosSongRepository
import com.a1573595.musicplayer.data.song.SystemMusicLibrary
import com.a1573595.musicplayer.domain.player.PlaybackCoordinator
import com.a1573595.musicplayer.domain.player.PlaybackQueue
import com.a1573595.musicplayer.resources.Res
import com.a1573595.musicplayer.resources.imported
import com.a1573595.musicplayer.resources.imported_with_failures
import com.a1573595.musicplayer.resources.no_song_found
import com.a1573595.musicplayer.resources.unknown
import com.a1573595.musicplayer.ui.SongImporter
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.MediaPlayer.MPRemoteCommand
import platform.MediaPlayer.MPRemoteCommandCenter
import platform.MediaPlayer.MPRemoteCommandHandlerStatusSuccess

private val scope = MainScope()

private val importedSongFiles = ImportedSongFiles()

private val songRepository =
    IosSongRepository(importedSongFiles, SystemMusicLibrary) { getString(Res.string.unknown) }

internal val songImporter = SongImporter { copies ->
    scope.launch {
        val (imported, failed) = withContext(Dispatchers.IO) { importedSongFiles.import(copies) }
        appMessage.value =
            if (failed == 0) getString(Res.string.imported, imported)
            else getString(Res.string.imported_with_failures, imported, failed)
        player.reloadSongs()
    }
}

/** Shown inside the app, because iOS has no toasts. */
internal val appMessage = MutableStateFlow<String?>(null)

/** The only player of the app: a rebuilt screen must not start a second one. */
val player: PlaybackCoordinator by lazy {
    PlaybackCoordinator(
        queue = PlaybackQueue(),
        engine = AvPlayerPlaybackEngine(scope, songRepository::urlOf) { player.onEngineEvent(it) },
        songRepository = songRepository,
        scope = scope,
        onPlaybackStart = {},
        onPlaybackUnavailable = {
            scope.launch { appMessage.value = getString(Res.string.no_song_found) }
        }
    ).also {
        AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryPlayback, null)
        addRemoteCommands(it)
        showReplacedSong(it)
        reloadSongsOnReturn(it, scope)
    }
}

/** Asks for the music library first, so that the list stays blank behind the question. */
internal fun loadSongsForTheFirstTime() {
    if (player.state.value.songs != null) return

    scope.launch {
        songRepository.requestLibraryAccess()
        player.reloadSongs()
    }
}

private fun addRemoteCommands(player: PlaybackCoordinator) {
    with(MPRemoteCommandCenter.sharedCommandCenter()) {
        playCommand.onTriggered { player.play() }
        pauseCommand.onTriggered { player.pause() }
        togglePlayPauseCommand.onTriggered { player.togglePlay() }
        nextTrackCommand.onTriggered { player.skipToNext() }
        previousTrackCommand.onTriggered { player.skipToPrevious() }
    }
}

private fun MPRemoteCommand.onTriggered(action: () -> Unit) {
    addTargetWithHandler {
        scope.launch { action() }
        MPRemoteCommandHandlerStatusSuccess
    }
}

/** The engine reports its own song, but reloading can replace that song while it is paused. */
private fun showReplacedSong(player: PlaybackCoordinator) {
    scope.launch {
        player.state.distinctUntilChangedBy { it.currentSong }.collect {
            if (!it.isPlaying) updateNowPlaying(it.currentSong, player.progress().toDouble(), false)
        }
    }
}
