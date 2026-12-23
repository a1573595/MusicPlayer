package com.a1573595.musicplayer.ui.songlist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.a1573595.musicplayer.common.format.TimeFormatter
import com.a1573595.musicplayer.common.format.toSystemText
import com.a1573595.musicplayer.domain.song.Song
import com.a1573595.musicplayer.ui.TestTags
import com.a1573595.musicplayer.ui.VinylDisc

@Composable
internal fun SongListItem(song: Song, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant
    val name = song.name.toSystemText()

    Column(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .testTag(TestTags.songItem(name))
                .heightIn(min = 71.dp)
                .padding(start = 18.dp, top = 8.dp, end = 16.dp, bottom = 8.dp)
        ) {
            VinylDisc(angle = { 20f }, modifier = Modifier.size(40.dp))
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.author.toSystemText(),
                    color = secondaryColor,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = TimeFormatter.timeMillisToTime(song.duration),
                color = secondaryColor,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        HorizontalDivider(Modifier.padding(start = 72.dp))
    }
}
