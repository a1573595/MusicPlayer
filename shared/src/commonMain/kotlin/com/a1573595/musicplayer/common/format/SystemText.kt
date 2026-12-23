package com.a1573595.musicplayer.common.format

private const val MaxLength = 200

/**
 * A title or an artist for the system, such as in a notification, cut to 200 characters. Android closes the app when
 * it sends about 1 MB, and a title can be that long.
 */
fun String.toSystemText(): String {
    if (length <= MaxLength) return this
    return take(if (this[MaxLength - 1].isHighSurrogate()) MaxLength - 1 else MaxLength)
}
