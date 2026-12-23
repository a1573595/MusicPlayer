package com.a1573595.musicplayer.ui.songlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.a1573595.musicplayer.common.format.toSystemText
import com.a1573595.musicplayer.domain.song.Song
import com.a1573595.musicplayer.ui.TestTags
import com.a1573595.musicplayer.ui.VinylDisc
import com.a1573595.musicplayer.ui.playsong.PlayPauseButton
import com.a1573595.musicplayer.ui.screenInsets
import com.a1573595.musicplayer.ui.sharedDisc
import com.a1573595.musicplayer.ui.sharedPlayButton
import com.a1573595.musicplayer.ui.sharedTitle

@Composable
internal fun BottomMiniPlayer(
    song: Song,
    isPlaying: Boolean,
    discAngle: () -> Float,
    onPlayPause: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onOpen)
            .testTag(TestTags.MiniPlayer)
    ) {
        HorizontalDivider()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .windowInsetsPadding(
                    WindowInsets.screenInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                )
                .heightIn(min = 71.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            VinylDisc(discAngle, Modifier.sharedDisc().size(48.dp).testTag(TestTags.MiniPlayerDisc))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    text = song.name.toSystemText(),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    modifier = Modifier.sharedTitle().testTag(TestTags.MiniPlayerTitle)
                )
                Text(
                    text = song.author.toSystemText(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag(TestTags.MiniPlayerArtist)
                )
            }
            PlayPauseButton(
                isPlaying = isPlaying,
                onClick = onPlayPause,
                modifier = Modifier
                    .sharedPlayButton()
                    .size(48.dp)
                    .testTag(TestTags.miniPlayerPlayPause(isPlaying))
            )
        }
    }
}
