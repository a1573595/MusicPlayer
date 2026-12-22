package com.a1573595.musicplayer.ui

/** Identifiers read by UI tests. They are part of the release build too. */
internal object TestTags {
    const val SearchInput = "song_search_bar_input"
    const val SearchHint = "song_search_bar_hint"
    const val SearchImport = "song_search_bar_import"
    const val SearchInfo = "song_search_bar_info"

    const val SongList = "song_list"
    const val SongListLoading = "song_list_loading"
    const val EmptyMessage = "song_list_empty_message"
    const val EmptyImport = "song_list_empty_import"
    const val NoMatchMessage = "song_list_no_match_message"

    const val MiniPlayer = "bottom_mini_player_content"
    const val MiniPlayerDisc = "bottom_mini_player_disc"
    const val MiniPlayerTitle = "bottom_mini_player_title"
    const val MiniPlayerArtist = "bottom_mini_player_artist"

    const val BackButton = "play_song_back_button"
    const val PlayerDisc = "play_song_disc"

    const val Message = "app_message"

    fun songItem(name: String) = "song_item.$name"

    fun miniPlayerPlayPause(isPlaying: Boolean) =
        "bottom_mini_player_play_pause." + if (isPlaying) "playing" else "paused"
}
