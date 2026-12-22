package com.a1573595.musicplayer.common.format

import kotlin.test.Test
import kotlin.test.assertEquals

class TimeFormatterTest {
    @Test
    fun timeMillisToTime_padsMinutesAndSeconds() {
        assertEquals("00:00", TimeFormatter.timeMillisToTime(0))
        assertEquals("00:42", TimeFormatter.timeMillisToTime(42_000))
    }

    @Test
    fun timeMillisToTime_keepsCountingMinutesPastAnHour() {
        assertEquals("59:59", TimeFormatter.timeMillisToTime(3_599_999))
        assertEquals("60:00", TimeFormatter.timeMillisToTime(3_600_000))
    }
}
