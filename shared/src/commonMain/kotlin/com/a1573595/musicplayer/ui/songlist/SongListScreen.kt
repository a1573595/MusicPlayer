package com.a1573595.musicplayer.ui.songlist

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.a1573595.musicplayer.domain.player.PlaybackState
import com.a1573595.musicplayer.domain.song.FilteredSongs
import com.a1573595.musicplayer.resources.Res
import com.a1573595.musicplayer.resources.import_songs
import com.a1573595.musicplayer.resources.no_matching_songs
import com.a1573595.musicplayer.resources.no_song_found
import com.a1573595.musicplayer.ui.LoadingDisc
import com.a1573595.musicplayer.ui.TestTags
import com.a1573595.musicplayer.ui.VinylDisc
import com.a1573595.musicplayer.ui.screenInsets
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val MessageAlignment = BiasAlignment(horizontalBias = 0f, verticalBias = -0.16f)

/**
 * @param insets what the content keeps clear of, on the sides where the screen touches the window's edge.
 * @param messageClearance the height at the bottom that messages stay out of, below a horizontal fold.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SongListScreen(
    state: PlaybackState,
    filteredSongs: FilteredSongs,
    query: TextFieldState,
    listState: LazyListState,
    entrance: ListEntrance,
    insets: WindowInsets,
    messageClearance: Dp,
    onSongClick: (position: Int) -> Unit,
    onOpenUrl: (String) -> Unit,
    menuModifier: Modifier,
    onImport: (() -> Unit)?,
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit
) {
    val focusManager = LocalFocusManager.current
    // Without rows there is no list, and its state stays as it was.
    val hasRows by rememberUpdatedState(filteredSongs.songs.isNotEmpty())
    val searchBarState = rememberTopAppBarState()
    var height by remember { mutableIntStateOf(0) }
    val canScroll by remember(listState) {
        derivedStateOf { hasRows && listState.exceeds(height + searchBarState.heightOffsetLimit) }
    }
    val searchBarBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(searchBarState, canScroll = { canScroll })
    val bottomBarVisibility = remember { BottomBarVisibility() }
    var bottomBarHeight by remember { mutableIntStateOf(0) }

    // A search that jumps to the top does not scroll, so the bars would stay hidden.
    LaunchedEffect(canScroll, query.text.toString()) {
        val isAtTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        if (!canScroll || isAtTop) {
            searchBarState.heightOffset = 0f
            bottomBarVisibility.isShown = true
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .nestedScroll(bottomBarVisibility)
            .nestedScroll(searchBarBehavior.nestedScrollConnection)
    ) {
        Column(
            Modifier
                .windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                .onSizeChanged { height = it.height }
        ) {
            SongSearchBar(
                query = query,
                onOpenUrl = onOpenUrl,
                menuModifier = menuModifier,
                onImport = onImport,
                modifier = Modifier.collapsing(searchBarState)
            )

            when {
                state.songs == null -> if (state.isLoading) {
                    Message(messageClearance) { LoadingDisc() }
                }

                state.songs.isEmpty() -> Message(messageClearance) { NoSongs(onImport) }

                filteredSongs.songs.isEmpty() -> Message(messageClearance) {
                    Text(
                        text = stringResource(Res.string.no_matching_songs),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.testTag(TestTags.NoMatchMessage)
                    )
                }

                else -> LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(bottom = listBottomPadding(bottomBarHeight)),
                    modifier = Modifier.fillMaxSize().testTag(TestTags.SongList)
                ) {
                    itemsIndexed(filteredSongs.songs, key = { _, song -> song.id }) { index, song ->
                        SongListItem(
                            song = song,
                            onClick = {
                                focusManager.clearFocus()
                                bottomBarVisibility.isShown = true
                                filteredSongs.originalPositionAt(index)?.let(onSongClick)
                            },
                            modifier = Modifier.entering {
                                entrance.fractionOf(index - listState.firstVisibleItemIndex)
                            }
                        )
                    }
                }
            }
        }

        val hiddenFraction by animateFloatAsState(if (bottomBarVisibility.isShown) 0f else 1f)
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { bottomBarHeight = it.height }
                .graphicsLayer { translationY = size.height * hiddenFraction }
        ) {
            bottomBar()
        }
    }
}

@Composable
private fun Message(clearance: Dp, content: @Composable () -> Unit) {
    val keyboard = with(LocalDensity.current) { WindowInsets.ime.getBottom(this).toDp() }

    Box(
        contentAlignment = MessageAlignment,
        modifier = Modifier.fillMaxSize().padding(bottom = max(clearance, keyboard))
    ) {
        content()
    }
}

@Composable
private fun NoSongs(onImport: (() -> Unit)?) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        VinylDisc(angle = { 20f }, modifier = Modifier.size(128.dp))
        Text(
            text = stringResource(Res.string.no_song_found),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.testTag(TestTags.EmptyMessage)
        )
        if (onImport != null) {
            Button(
                onClick = onImport,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.testTag(TestTags.EmptyImport)
            ) {
                Text(stringResource(Res.string.import_songs), Modifier.padding(vertical = 4.dp))
            }
        }
    }
}

@Composable
private fun listBottomPadding(bottomBarHeight: Int) = with(LocalDensity.current) {
    maxOf(
        bottomBarHeight,
        WindowInsets.ime.getBottom(this),
        WindowInsets.screenInsets.getBottom(this)
    ).toDp()
}

/** Whether the rows and the padding take more than [height], even if the list is higher at the moment. */
private fun LazyListState.exceeds(height: Float): Boolean {
    if (canScrollForward || canScrollBackward) return true
    val last = layoutInfo.visibleItemsInfo.lastOrNull() ?: return false
    return last.offset + last.size + layoutInfo.afterContentPadding > height
}

@OptIn(ExperimentalMaterial3Api::class)
private fun Modifier.collapsing(state: TopAppBarState) = clipToBounds()
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val height = (placeable.height + state.heightOffset).roundToInt().coerceAtLeast(0)
        layout(placeable.width, height) { placeable.place(0, height - placeable.height) }
    }
    .onSizeChanged { state.heightOffsetLimit = -it.height.toFloat() }

private fun Modifier.entering(fraction: () -> Float) = graphicsLayer {
    val remaining = 1f - FastOutSlowInEasing.transform(fraction())
    alpha = 1f - remaining
    scaleX = 1f + remaining * 0.1f
    scaleY = scaleX
    translationY = -remaining * size.height * 0.2f
}

private class BottomBarVisibility : NestedScrollConnection {
    var isShown by mutableStateOf(true)

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (consumed.y != 0f) isShown = consumed.y > 0f
        return Offset.Zero
    }
}
