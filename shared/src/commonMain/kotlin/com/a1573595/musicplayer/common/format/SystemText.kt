package com.a1573595.musicplayer.common.format

private const val MaxLength = 200

/**
 * A title or an artist to show, in the app or by the system, cut to 200 characters. A title can be much longer: Android
 * closes the app when it sends about 1 MB, such as in a notification, and takes seconds to break it into lines.
 */
fun String.toSystemText(): String {
    if (length <= MaxLength) return this
    return take(if (this[MaxLength - 1].isHighSurrogate()) MaxLength - 1 else MaxLength)
}
