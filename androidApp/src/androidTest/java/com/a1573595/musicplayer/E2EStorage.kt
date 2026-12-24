package com.a1573595.musicplayer

import android.app.Instrumentation
import android.provider.MediaStore

/** Runs [action] as if the device had just started: Android mounts the storage of the songs a little later than that. */
fun Instrumentation.beforeStorageIsMounted(action: () -> Unit) {
    val volume = shell("sm list-volumes emulated").substringBefore(' ')

    shell("sm unmount $volume")
    try {
        action()
    } finally {
        mountStorage()
    }
}

/** Call it before each test too: a process that crashes in [beforeStorageIsMounted] leaves the storage unmounted. */
fun Instrumentation.mountStorage() {
    val (volume, state) = shell("sm list-volumes emulated").split(' ')
    if (state == "unmounted") shell("sm mount $volume")

    waitUntil("MediaStore to find the storage") {
        try {
            targetContext.contentResolver
                .query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, null, null, null, null)
                .use { it != null }
        } catch (_: IllegalArgumentException) {
            false
        }
    }
}
