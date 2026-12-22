package com.a1573595.musicplayer

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry

fun Context.stopPlayerServiceForE2E() {
    val app = applicationContext as PlayerApplication

    InstrumentationRegistry.getInstrumentation().runOnMainSync {
        app.player.pause()
        app.serviceWanted.value = false
        if (app.player.state.value.isRepeat) app.player.toggleRepeat()
        if (app.player.state.value.isRandom) app.player.toggleRandom()
        app.player.reloadSongs()
    }
    waitUntil("the player to reload its songs") { !app.player.state.value.isLoading }
}
