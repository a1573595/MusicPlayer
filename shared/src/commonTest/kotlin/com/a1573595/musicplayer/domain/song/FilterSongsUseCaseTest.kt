package com.a1573595.musicplayer.domain.song

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FilterSongsUseCaseTest {
    private val filterSongs = FilterSongsUseCase()

    private val songs = listOf(
        Song(id = "1", name = "Hello", author = "Adele", duration = 1000),
        Song(id = "2", name = "Beat It", author = "Michael Jackson", duration = 2000),
        Song(id = "3", name = "Nothing Else Matters", author = "Metallica", duration = 3000)
    )

    @Test
    fun emptyQuery_returnsAllSongsWithOriginalPositions() {
        val result = filterSongs(songs, "")

        assertEquals(songs, result.songs)
        assertEquals(listOf(0, 1, 2), result.originalPositions)
    }

    @Test
    fun query_matchesSongNameIgnoringCase() {
        val result = filterSongs(songs, "beat")

        assertEquals(listOf(songs[1]), result.songs)
        assertEquals(listOf(1), result.originalPositions)
    }

    @Test
    fun query_matchesAuthorIgnoringCase() {
        val result = filterSongs(songs, "metal")

        assertEquals(listOf(songs[2]), result.songs)
        assertEquals(2, result.originalPositionAt(0))
    }

    @Test
    fun originalPositionAt_returnsNullForInvalidFilteredIndex() {
        val result = filterSongs(songs, "hello")

        assertNull(result.originalPositionAt(1))
    }
}
