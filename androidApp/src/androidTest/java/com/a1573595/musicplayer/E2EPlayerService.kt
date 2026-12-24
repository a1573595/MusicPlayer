package com.a1573595.musicplayer

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import com.a1573595.musicplayer.data.player.PlayerService
import com.a1573595.musicplayer.domain.player.PlaybackCoordinator
import com.a1573595.musicplayer.domain.player.PlaybackQueue
import com.a1573595.musicplayer.domain.song.Song
import kotlinx.coroutines.sync.Mutex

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

/** Null puts the player back to where a new process begins, before it reads the songs. */
fun PlayerApplication.replaceSongsForE2E(songs: List<Song>?) {
    fun field(name: String) = PlaybackCoordinator::class.java.getDeclaredField(name).apply { isAccessible = true }

    InstrumentationRegistry.getInstrumentation().runOnMainSync {
        (field("queue").get(player) as PlaybackQueue).replaceSongs(songs.orEmpty())
        field("isLoaded").setBoolean(player, songs != null)
        repeat(2) { player.toggleRepeat() }
    }
}

/** While a test holds it, the app adds no songs of the device to the list. */
fun PlayerApplication.newSongsLockForE2E(): Mutex =
    PlayerApplication::class.java.getDeclaredField("newSongs").apply { isAccessible = true }.get(this) as Mutex

/** Empty while the service is not running. */
fun serviceRecord(): String {
    val instrumentation = InstrumentationRegistry.getInstrumentation()

    return instrumentation
        .shell("dumpsys activity services ${instrumentation.targetContext.packageName}/${PlayerService::class.java.name}")
        .takeIf { it.contains("ServiceRecord{") }
        .orEmpty()
}
