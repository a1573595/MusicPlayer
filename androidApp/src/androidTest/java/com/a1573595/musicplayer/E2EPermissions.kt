package com.a1573595.musicplayer

import android.Manifest.permission.POST_NOTIFICATIONS
import android.Manifest.permission.READ_EXTERNAL_STORAGE
import android.Manifest.permission.READ_MEDIA_AUDIO
import android.app.Instrumentation
import android.os.Build
import android.os.ParcelFileDescriptor

fun Instrumentation.grantE2EPermissions() {
    val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        listOf(READ_MEDIA_AUDIO, POST_NOTIFICATIONS)
    } else {
        listOf(READ_EXTERNAL_STORAGE)
    }

    for (permission in permissions) {
        shell("pm grant ${targetContext.packageName} $permission")
    }
}

/** Returns the output, which also waits for the command to end. */
fun Instrumentation.shell(command: String): String =
    ParcelFileDescriptor.AutoCloseInputStream(uiAutomation.executeShellCommand(command))
        .bufferedReader()
        .use { it.readText() }
