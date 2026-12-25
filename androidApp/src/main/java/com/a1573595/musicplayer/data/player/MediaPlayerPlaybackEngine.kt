package com.a1573595.musicplayer.data.player

import android.content.ContentResolver
import android.media.MediaPlayer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import com.a1573595.musicplayer.domain.player.EngineEvent
import com.a1573595.musicplayer.domain.player.PlaybackEngine
import com.a1573595.musicplayer.domain.song.Song
import timber.log.Timber

class MediaPlayerPlaybackEngine(
    private val contentResolver: ContentResolver,
    private val onEvent: (EngineEvent) -> Unit
) : PlaybackEngine {
    private enum class State {
        IDLE,
        PREPARING,
        PLAYING,
        PAUSED
    }

    private val mediaPlayer: MediaPlayer = MediaPlayer()
    private var audioFile: ParcelFileDescriptor? = null
    private var state: State = State.IDLE
    private var resumePositionMs: Int = 0

    override var progress: Int
        get() {
            return if (state == State.PLAYING && mediaPlayer.isPlaying) {
                mediaPlayer.currentPosition / 1000
            } else {
                resumePositionMs / 1000
            }
        }
        set(value) {
            resumePositionMs = value * 1000
        }

    init {
        setListen()
    }

    override fun open(song: Song): Boolean {
        val songUri = Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, song.id)
        audioFile = try {
            contentResolver.openFileDescriptor(songUri, "r")
        } catch (e: Exception) {
            Timber.e(e)
            null
        }

        return audioFile != null
    }

    override fun play(): Boolean {
        return try {
            if (state == State.PLAYING || state == State.PAUSED) {
                mediaPlayer.stop()
            }
            mediaPlayer.reset()
            audioFile?.use { mediaPlayer.setDataSource(it.fileDescriptor) }
            state = State.PREPARING
            mediaPlayer.prepareAsync()
            true
        } catch (e: Exception) {
            Timber.e(e)
            state = State.IDLE
            resumePositionMs = 0
            false
        }
    }

    override fun seekTo(progress: Int) {
        this.progress = progress

        if (state == State.PLAYING || state == State.PAUSED) {
            try {
                mediaPlayer.seekTo(resumePositionMs)
            } catch (e: IllegalStateException) {
                Timber.e(e)
                state = State.IDLE
                resumePositionMs = 0
                onEvent(EngineEvent.Stopped)
            }
        }
    }

    override fun pause() {
        if (state == State.PLAYING) {
            if (mediaPlayer.isPlaying) {
                resumePositionMs = mediaPlayer.currentPosition
                mediaPlayer.pause()
            } else {
                // At the end of the song, currentPosition goes back to where the last seek went.
                resumePositionMs = mediaPlayer.duration
            }

            state = State.PAUSED
            onEvent(EngineEvent.Paused)
        } else if (state == State.PREPARING) {
            state = State.PAUSED
            onEvent(EngineEvent.Paused)
        }
    }

    private fun setListen() {
        mediaPlayer.setOnPreparedListener {
            if (state == State.PAUSED) {
                mediaPlayer.seekTo(resumePositionMs)
                return@setOnPreparedListener
            }

            if (state != State.PREPARING) {
                return@setOnPreparedListener
            }

            mediaPlayer.seekTo(resumePositionMs)
            mediaPlayer.start()
            state = State.PLAYING
            onEvent(EngineEvent.Started)
        }

        mediaPlayer.setOnCompletionListener {
            // It also comes up to a second after a pause near the end of the song.
            if (state == State.PAUSED) return@setOnCompletionListener

            state = State.IDLE
            resumePositionMs = 0
            onEvent(EngineEvent.Completed)
        }

        mediaPlayer.setOnErrorListener { mp, what, extra ->
            val currentPosition = runCatching { mp.currentPosition }.getOrDefault(-1)
            Timber.e("MediaPlayer error type:$what, code:$extra, currentPosition:$currentPosition")
            state = State.IDLE
            resumePositionMs = 0
            onEvent(EngineEvent.Stopped)
            return@setOnErrorListener true
        }
    }
}
