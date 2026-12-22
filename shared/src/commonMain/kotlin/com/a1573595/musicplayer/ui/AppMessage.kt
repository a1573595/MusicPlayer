package com.a1573595.musicplayer.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val ShownMillis = 4_500L

/** Stands just above the mini player. */
@Composable
internal fun AppMessage(message: String?, onShown: () -> Unit, modifier: Modifier = Modifier) {
    if (message == null) return

    LaunchedEffect(message) {
        delay(ShownMillis)
        onShown()
    }

    Surface(
        color = MaterialTheme.colorScheme.onBackground,
        contentColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .windowInsetsPadding(WindowInsets.screenInsets)
            .padding(start = 16.dp, end = 16.dp, bottom = 88.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag(TestTags.Message)
        )
    }
}
