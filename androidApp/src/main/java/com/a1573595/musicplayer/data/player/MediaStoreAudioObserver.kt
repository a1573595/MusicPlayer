package com.a1573595.musicplayer.data.player

import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper

class MediaStoreAudioObserver(
    private val onSongChange: (id: String) -> Unit
) : ContentObserver(Handler(Looper.getMainLooper())) {
    override fun onChange(selfChange: Boolean, uri: Uri?) {
        super.onChange(selfChange, uri)

        if (selfChange) return

        uri?.lastPathSegment?.let(onSongChange)
    }
}
