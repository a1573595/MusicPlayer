package com.a1573595.musicplayer.ui

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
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
import kotlinx.coroutines.flow.drop

internal const val ProjectUrl = "https://github.com/a1573595/MusicPlayer"
internal const val PrivacyPolicyUrl = "$ProjectUrl/blob/master/PRIVACY.md"

private data object SongListKey
private data object PlaySongKey

/** What the content keeps clear of. The keyboard is left out: only the song list avoids it. */
internal val WindowInsets.Companion.screenInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout)

/**
 * Shows the song list and the player side by side in a wide window, and one at a time in any other.
 *
 * @param fold the hinge while the device is half open, in dp from the window's top left corner.
 * @param onImport null where songs cannot be imported, which removes the import buttons.
 * @param homeRequests a count that returns to the song list each time it grows.
 * @param menuModifier for menus, which are windows of their own on Android and get nothing from the
 * modifiers around the app.
 * @param duringTransition composed only while one screen turns into the other. Use it to block the
 * system back button, which blocking touches does not cover.
 */
@Composable
fun MusicPlayerApp(
    player: PlaybackCoordinator,
    onOpenUrl: (String) -> Unit,
    menuModifier: Modifier = Modifier,
    fold: Fold? = null,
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
    LaunchedEffect(Unit) {
        // Without the first value, so that a restored list keeps its place.
        snapshotFlow { query.text.isEmpty() }.drop(1).collect { isEmpty ->
            if (isEmpty) listState.requestScrollToItem(0)
        }
    }
    // LazyColumn finds its first song again only within about 100 rows. Runs before the new rows are measured.
    DisposableEffect(keyword) {
        val firstId = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.key
        val position = filteredSongs.songs.indexOfFirst { it.id == firstId }
        // Without a first song, the list was not shown yet, and a restored one keeps its place.
        if (keyword.isNotEmpty() && firstId != null) {
            if (position >= 0) {
                listState.requestScrollToItem(position, listState.firstVisibleItemScrollOffset)
            } else {
                listState.requestScrollToItem(0)
            }
        }
        onDispose {}
    }
    val entrance = rememberListEntrance(hasSongs = !state.songs.isNullOrEmpty())
    val discAngle = rememberDiscAngle(isTurning = state.isPlaying)

    val isFirstLoad = remember { state.songs == null }
    LaunchedEffect(state.songs == null) {
        if (isFirstLoad && state.songs?.isEmpty() == true) showPlayer = false
    }
    LaunchedEffect(homeRequests) {
        if (homeRequests > 0) showPlayer = false
    }

    MusicPlayerTheme {
        BoxWithConstraints(Modifier.fillMaxSize().grooveBackground().then(remember { stateReadingModifier() })) {
            val insets = WindowInsets.screenInsets
            val verticalInsets = insets.only(WindowInsetsSides.Vertical).asPaddingValues()
            // After a change of the split, the keyboard shrinks the content on the first Android 15, and Android 13
            // can leave the window's size as it was. The greater height is right on both.
            val height = max(maxHeight, LocalWindowInfo.current.containerDpSize.height)
            val layout = WindowLayout(
                size = DpSize(maxWidth, height),
                playerHeight = height - verticalInsets.calculateTopPadding() - verticalInsets.calculateBottomPadding(),
                fold = fold
            )
            val isPlayerAlone = showPlayer && !layout.isSideBySide
            LaunchedEffect(isPlayerAlone) { onStatusBarHidden(isPlayerAlone) }

            // Closes the keyboard. Opening it does not come here, because it changes neither the width nor this height.
            val focusManager = LocalFocusManager.current
            LaunchedEffect(maxWidth, height, fold) { focusManager.clearFocus() }

            val songList = @Composable { listInsets: WindowInsets, bottomBar: @Composable () -> Unit ->
                SongListScreen(
                    state = state,
                    filteredSongs = filteredSongs,
                    query = query,
                    listState = listState,
                    entrance = entrance,
                    insets = listInsets,
                    messageClearance = layout.horizontalFold?.let { maxHeight - it.top } ?: 0.dp,
                    onSongClick = player::play,
                    onOpenUrl = onOpenUrl,
                    menuModifier = menuModifier,
                    onImport = onImport,
                    bottomBar = bottomBar
                )
            }

            if (layout.isSideBySide) {
                // As in SharedTransitionLayout: in Compose 1.13.0 a list state that was in one gets stuck outside.
                LookaheadScope {
                    Box(Modifier.width(layout.listWidth).align(AbsoluteAlignment.TopLeft)) {
                        songList(insets.only(WindowInsetsSides.Left + WindowInsetsSides.Vertical)) {}
                    }
                }
                if (layout.verticalFold == null) {
                    VerticalDivider(
                        Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset(x = layout.listWidth)
                    )
                }
                PlaySongScreen(
                    player = player,
                    state = state,
                    discAngle = discAngle,
                    insets = insets.only(WindowInsetsSides.Right + WindowInsetsSides.Vertical),
                    fold = layout.horizontalFold,
                    onBack = null,
                    modifier = Modifier.width(layout.playerWidth).align(AbsoluteAlignment.TopRight)
                )
            } else SharedTransitionLayout {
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
                                songList(insets) {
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
                                PlaySongScreen(
                                    player = player,
                                    state = state,
                                    discAngle = discAngle,
                                    insets = insets,
                                    fold = layout.horizontalFold,
                                    onBack = { showPlayer = false }
                                )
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

/**
 * Compose 1.13.0 stops measuring again on state changes once every node that reads state while measuring is
 * replaced within one measurement, as a change of layout does. This one stays.
 */
private fun stateReadingModifier(): Modifier {
    val state = mutableIntStateOf(0)
    return Modifier.layout { measurable, constraints ->
        state.intValue
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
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
