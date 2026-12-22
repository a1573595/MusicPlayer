package com.a1573595.musicplayer.ui

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.a1573595.musicplayer.domain.player.PlaybackCoordinator
import com.a1573595.musicplayer.domain.song.FilterSongsUseCase
import com.a1573595.musicplayer.ui.playsong.PlaySongScreen
import com.a1573595.musicplayer.ui.songlist.BottomMiniPlayer
import com.a1573595.musicplayer.ui.songlist.SongListScreen
import com.a1573595.musicplayer.ui.songlist.rememberListEntrance
import com.a1573595.musicplayer.ui.theme.MusicPlayerTheme

const val ProjectUrl = "https://github.com/a1573595/MusicPlayer"

private data object SongListKey
private data object PlaySongKey

/** What the content keeps clear of. The keyboard is left out: only the song list avoids it. */
internal val WindowInsets.Companion.screenInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout)

/**
 * @param onImport null where songs cannot be imported, which removes the import buttons.
 * @param homeRequests a count that returns to the song list each time it grows.
 * @param duringTransition composed only while one screen turns into the other. Use it to block the
 * system back button, which blocking touches does not cover.
 */
@Composable
fun MusicPlayerApp(
    player: PlaybackCoordinator,
    onOpenProject: () -> Unit,
    onImport: (() -> Unit)? = null,
    message: String? = null,
    onMessageShown: () -> Unit = {},
    onStatusBarHidden: (Boolean) -> Unit = {},
    homeRequests: Int = 0,
    duringTransition: @Composable () -> Unit = {}
) {
    val state by player.state.collectAsStateWithLifecycle()
    var showPlayer by rememberSaveable { mutableStateOf(false) }
    val query = rememberTextFieldState()
    val filterSongs = remember { FilterSongsUseCase() }
    val keyword = query.text.toString()
    val filteredSongs = remember(state.songs, keyword) { filterSongs(state.songs.orEmpty(), keyword) }
    val listState = rememberLazyListState()
    val entrance = rememberListEntrance(hasSongs = !state.songs.isNullOrEmpty())
    val discAngle = rememberDiscAngle(isTurning = state.isPlaying)

    val isFirstLoad = remember { state.songs == null }
    LaunchedEffect(state.songs == null) {
        if (isFirstLoad && state.songs?.isEmpty() == true) showPlayer = false
    }
    LaunchedEffect(homeRequests) {
        if (homeRequests > 0) showPlayer = false
    }
    LaunchedEffect(showPlayer) { onStatusBarHidden(showPlayer) }

    MusicPlayerTheme {
        Box(Modifier.fillMaxSize().grooveBackground()) {
            SharedTransitionLayout {
                CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                    NavDisplay(
                        backStack = if (showPlayer) listOf(SongListKey, PlaySongKey) else listOf(SongListKey),
                        modifier = Modifier.ignoreTouchesWhile { isTransitionActive },
                        onBack = { showPlayer = false },
                        transitionSpec = { crossfade() },
                        popTransitionSpec = { crossfade() },
                        predictivePopTransitionSpec = { crossfade() },
                        entryProvider = entryProvider {
                            entry<SongListKey> {
                                SongListScreen(
                                    state = state,
                                    filteredSongs = filteredSongs,
                                    query = query,
                                    listState = listState,
                                    entrance = entrance,
                                    onSongClick = player::play,
                                    onOpenProject = onOpenProject,
                                    onImport = onImport
                                ) {
                                    state.currentSong?.let { song ->
                                        BottomMiniPlayer(
                                            song = song,
                                            isPlaying = state.isPlaying,
                                            discAngle = discAngle,
                                            onPlayPause = player::togglePlay,
                                            onOpen = { showPlayer = true }
                                        )
                                    }
                                }
                            }
                            entry<PlaySongKey> {
                                PlaySongScreen(player, state, discAngle, onBack = { showPlayer = false })
                            }
                        }
                    )
                }
                if (isTransitionActive) duringTransition()
            }
            AppMessage(message, onMessageShown, Modifier.align(Alignment.BottomCenter))
        }
    }
}

private fun crossfade() = fadeIn(transitionTween()) togetherWith fadeOut(transitionTween())

private fun Modifier.ignoreTouchesWhile(isBlocked: () -> Boolean) = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (isBlocked()) event.changes.forEach { it.consume() }
        }
    }
}
