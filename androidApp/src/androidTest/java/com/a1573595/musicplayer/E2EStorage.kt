package com.a1573595.musicplayer

import android.app.Instrumentation
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Process
import android.provider.MediaStore

/** Runs [action] as if the device had just started: Android mounts the storage of the songs a little later than that. */
fun Instrumentation.beforeStorageIsMounted(action: () -> Unit) {
    val (volume) = storageOfThisUser()

    shell("sm unmount $volume")
    try {
        action()
    } finally {
        mountStorage()
    }
}

/** Call it before each test too: a process that crashes in [beforeStorageIsMounted] leaves the storage unmounted. */
fun Instrumentation.mountStorage() {
    val (volume, state) = storageOfThisUser()
    if (state == "unmounted") shell("sm mount $volume")

    waitUntil("MediaStore to find the storage") {
        try {
            val songs = songCount(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
            val isMounted = Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED
            isMounted && songs != null && songs >= mainStorageSongCount()
        } catch (_: IllegalArgumentException) {
            false
        }
    }
}

/** What Android sends when it mounts or removes a card. It does not notify of each song that it knew from before. */
fun Instrumentation.notifyOfAllSongs() =
    targetContext.contentResolver.notifyChange(Uri.parse("content://media/external"), null)

/** Its name and its state. Up to Android 10 all users share one, and later versions list one for each. */
private fun Instrumentation.storageOfThisUser(): List<String> {
    val user = Process.myUid() / 100_000

    return shell("sm list-volumes emulated").lines()
        .map { it.split(' ') }
        .first { (name) -> name == "emulated" || name == "emulated;$user" }
}

/** From Android 10 on, MediaStore refuses to delete a song for as long as it leaves the main storage out of the rest. */
private fun Instrumentation.mainStorageSongCount(): Int {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return 0

    return songCount(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)) ?: 0
}

private fun Instrumentation.songCount(uri: Uri): Int? =
    targetContext.contentResolver.query(uri, arrayOf(MediaStore.Audio.Media._ID), null, null, null)?.use { it.count }
