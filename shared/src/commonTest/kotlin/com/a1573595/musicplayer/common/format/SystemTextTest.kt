package com.a1573595.musicplayer.common.format

import kotlin.test.Test
import kotlin.test.assertEquals

private const val Note = "\uD834\uDD1E"

class SystemTextTest {
    @Test
    fun textOf200Characters_staysAsItIs() {
        val text = "a".repeat(200)

        assertEquals(text, text.toSystemText())
    }

    @Test
    fun longerText_isCutAt200Characters() {
        assertEquals("a".repeat(200), ("a".repeat(200) + "b").toSystemText())
        assertEquals("a".repeat(200), "a".repeat(600_000).toSystemText())
    }

    @Test
    fun characterOfTwoUnits_isKeptWholeOrLeftOut() {
        assertEquals("a".repeat(198) + Note, ("a".repeat(198) + Note + "b").toSystemText())
        assertEquals("a".repeat(199), ("a".repeat(199) + Note).toSystemText())
    }
}
