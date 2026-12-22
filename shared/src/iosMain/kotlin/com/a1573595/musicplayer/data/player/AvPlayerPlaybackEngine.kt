@file:OptIn(ExperimentalForeignApi::class)

package com.a1573595.musicplayer.data.player

import com.a1573595.musicplayer.data.song.playableSeconds
import com.a1573595.musicplayer.domain.player.EngineEvent
import com.a1573595.musicplayer.domain.player.PlaybackEngine
import com.a1573595.musicplayer.domain.song.Song
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionInterruptionNotification
import platform.AVFAudio.AVAudioSessionInterruptionOptionKey
import platform.AVFAudio.AVAudioSessionInterruptionOptionShouldResume
import platform.AVFAudio.AVAudioSessionInterruptionTypeBegan
import platform.AVFAudio.AVAudioSessionInterruptionTypeKey
import platform.AVFAudio.setActive
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemFailedToPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVPlayerItemStatusUnknown
import platform.AVFoundation.AVPlayerRateDidChangeNotification
import platform.AVFoundation.currentItem
import platform.AVFoundation.currentTime
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.rate
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.seekToTime
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMakeWithSeconds
import platform.CoreMedia.kCMTimeZero
import platform.Foundation.NSNotification
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL

/** Lives as long as the app, so its observers are never removed. */
internal class AvPlayerPlaybackEngine(
    private val scope: CoroutineScope,
    private val urlOf: (Song) -> NSURL?,
    private val onEvent: (EngineEvent) -> Unit
) : PlaybackEngine {
    private val avPlayer = AVPlayer()
    private var song: Song? = null
    private var openedItem: AVPlayerItem? = null
    private var startJob: Job? = null
    private var isRunning = false
    private var isSeeking = false
    private var resumesAfterInterruption = false

    /** Where playback starts or is seeking to, in seconds. */
    private var target = 0.0

    override var progress: Int
        get() = position().toInt()
        set(value) {
            target = value.toDouble()
        }

    init {
        observe(AVPlayerItemDidPlayToEndTimeNotification) { finish(it, EngineEvent.Completed) }
        observe(AVPlayerItemFailedToPlayToEndTimeNotification) { finish(it, EngineEvent.Failed) }
        observe(AVPlayerRateDidChangeNotification, avPlayer) { pauseIfSystemStopped() }
        observe(AVAudioSessionInterruptionNotification, action = ::onInterruption)
    }

    override fun open(song: Song): Boolean {
        openedItem = urlOf(song)?.takeIf { playableSeconds(it) != null }?.let { AVPlayerItem(it) }
        this.song = song
        return openedItem != null
    }

    override fun play(): Boolean {
        val item = openedItem ?: return false
        halt()
        isSeeking = false
        avPlayer.replaceCurrentItemWithPlayerItem(item)

        startJob = scope.launch {
            // Kotlin cannot override observeValueForKeyPath, so the status has to be polled.
            while (item.status == AVPlayerItemStatusUnknown) delay(100)

            if (item.status == AVPlayerItemStatusFailed) {
                onEvent(EngineEvent.Failed)
                return@launch
            }

            if (target > 0) seek()
            run()
        }
        return true
    }

    override fun seekTo(progress: Int) {
        this.progress = progress
        seek()
        publishNowPlaying()
    }

    override fun pause() {
        target = position()
        halt()
        publishNowPlaying()
    }

    private fun position(): Double =
        if (isRunning && !isSeeking) CMTimeGetSeconds(avPlayer.currentTime()) else target

    private fun run() {
        AVAudioSession.sharedInstance().setActive(true, null)
        isRunning = true
        avPlayer.play()
        publishNowPlaying()
        onEvent(EngineEvent.Started)
    }

    private fun halt() {
        startJob?.cancel()
        isRunning = false
        resumesAfterInterruption = false
        avPlayer.pause()
    }

    private fun seek() {
        isSeeking = true
        val zero = kCMTimeZero.readValue()
        avPlayer.seekToTime(CMTimeMakeWithSeconds(target, 600), zero, zero) { isFinished ->
            // A newer seek or song cancels this one, and then owns isSeeking.
            if (isFinished) scope.launch { isSeeking = false }
        }
    }

    private fun finish(notification: NSNotification, event: EngineEvent) {
        if (!isRunning || notification.`object` != avPlayer.currentItem) return

        halt()
        target = 0.0
        onEvent(event)
    }

    /** Unplugging headphones stops the player without telling the app why. */
    private fun pauseIfSystemStopped() {
        if (!isRunning || avPlayer.rate != 0f) return

        scope.launch {
            // The rate can also be zero for a moment right after playing resumes.
            delay(300)
            if (isRunning && avPlayer.rate == 0f) {
                pause()
                onEvent(EngineEvent.Paused)
            }
        }
    }

    private fun onInterruption(notification: NSNotification) {
        val info = notification.userInfo.orEmpty()
        val type = (info[AVAudioSessionInterruptionTypeKey] as? NSNumber)?.unsignedIntegerValue

        if (type == AVAudioSessionInterruptionTypeBegan) {
            if (!isRunning && startJob?.isActive != true) return

            pause()
            resumesAfterInterruption = true
            onEvent(EngineEvent.Paused)
        } else if (resumesAfterInterruption) {
            resumesAfterInterruption = false
            val options = (info[AVAudioSessionInterruptionOptionKey] as? NSNumber)?.unsignedIntegerValue ?: 0u
            if (options and AVAudioSessionInterruptionOptionShouldResume != 0uL) play()
        }
    }

    private fun publishNowPlaying() = updateNowPlaying(song, position(), isRunning)

    private fun observe(name: String?, sender: Any? = null, action: (NSNotification) -> Unit) {
        NSNotificationCenter.defaultCenter.addObserverForName(name, sender, NSOperationQueue.mainQueue) {
            action(it!!)
        }
    }
}
