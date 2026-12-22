package com.a1573595.musicplayer.common.format

object TimeFormatter {
    fun timeMillisToTime(duration: Long): String {
        val minutes = duration / 60000
        val seconds = duration % 60000 / 1000
        return "${minutes.twoDigits()}:${seconds.twoDigits()}"
    }

    private fun Long.twoDigits(): String = toString().padStart(2, '0')
}
