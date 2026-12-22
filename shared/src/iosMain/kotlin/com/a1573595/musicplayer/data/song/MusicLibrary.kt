package com.a1573595.musicplayer.data.song

import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.numberWithUnsignedLongLong
import platform.Foundation.timeIntervalSince1970
import platform.MediaPlayer.MPMediaItem
import platform.MediaPlayer.MPMediaItemPropertyPersistentID
import platform.MediaPlayer.MPMediaLibrary
import platform.MediaPlayer.MPMediaLibraryAuthorizationStatus
import platform.MediaPlayer.MPMediaPropertyPredicate
import platform.MediaPlayer.MPMediaQuery
import kotlin.coroutines.resume

/** @property url null when the song is not on this device. */
internal data class LibraryItem(
    val persistentId: ULong,
    val title: String?,
    val artist: String?,
    val seconds: Double,
    val addedAt: Double,
    val url: NSURL?,
    val isProtected: Boolean
)

/** The library of the Music app. It only copies: simulators have no library, so nothing here can be tested. */
internal interface MusicLibrary {
    fun authorizationStatus(): MPMediaLibraryAuthorizationStatus

    /** Shows the system dialog, and returns after the answer. */
    suspend fun requestAuthorization()

    fun items(): List<LibraryItem>

    fun urlOf(persistentId: ULong): NSURL?
}

internal object SystemMusicLibrary : MusicLibrary {
    override fun authorizationStatus() = MPMediaLibrary.authorizationStatus()

    override suspend fun requestAuthorization() = suspendCancellableCoroutine { continuation ->
        MPMediaLibrary.requestAuthorization { continuation.resume(Unit) }
    }

    override fun items() = MPMediaQuery.songsQuery().mediaItems().map {
        LibraryItem(
            persistentId = it.persistentID,
            title = it.title,
            artist = it.artist,
            seconds = it.playbackDuration,
            addedAt = it.dateAdded.timeIntervalSince1970,
            url = it.assetURL,
            isProtected = it.hasProtectedAsset()
        )
    }

    override fun urlOf(persistentId: ULong): NSURL? {
        val predicate = MPMediaPropertyPredicate.predicateWithValue(
            NSNumber.numberWithUnsignedLongLong(persistentId),
            MPMediaItemPropertyPersistentID
        )
        return MPMediaQuery(setOf(predicate)).mediaItems().firstOrNull()?.assetURL
    }
}

private fun MPMediaQuery.mediaItems() = items.orEmpty().map { it as MPMediaItem }
