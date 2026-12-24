package com.a1573595.musicplayer

import android.app.Instrumentation

/** Runs [action] as if the device had just started: Android mounts the storage of the songs a little later than that. */
fun Instrumentation.beforeStorageIsMounted(action: () -> Unit) {
    val volume = shell("sm list-volumes emulated").substringBefore(' ')

    shell("sm unmount $volume")
    try {
        action()
    } finally {
        shell("sm mount $volume")
    }
}
