package com.a1573595.musicplayer.ui.songlist

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.a1573595.musicplayer.resources.Res
import com.a1573595.musicplayer.resources.ic_import
import com.a1573595.musicplayer.resources.ic_info
import com.a1573595.musicplayer.resources.ic_search
import com.a1573595.musicplayer.resources.import_songs
import com.a1573595.musicplayer.resources.information
import com.a1573595.musicplayer.resources.open_project_page
import com.a1573595.musicplayer.resources.privacy_policy
import com.a1573595.musicplayer.resources.search_song
import com.a1573595.musicplayer.ui.PrivacyPolicyUrl
import com.a1573595.musicplayer.ui.ProjectUrl
import com.a1573595.musicplayer.ui.TestTags
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SongSearchBar(
    query: TextFieldState,
    onOpenUrl: (String) -> Unit,
    menuModifier: Modifier,
    onImport: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp)
    ) {
        BasicTextField(
            state = query,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = MaterialTheme.typography.titleMedium.copy(color = colorScheme.onSurface),
            cursorBrush = SolidColor(colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            onKeyboardAction = { focusManager.clearFocus() },
            decorator = { input ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .background(colorScheme.surfaceContainer, CircleShape)
                        .border(1.dp, colorScheme.outline, CircleShape)
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 14.dp)
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_search),
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant
                    )
                    Box(Modifier.weight(1f)) {
                        if (query.text.isEmpty()) {
                            Text(
                                text = stringResource(Res.string.search_song),
                                color = colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag(TestTags.SearchHint)
                            )
                        }
                        input()
                    }
                }
            },
            modifier = Modifier.weight(1f).testTag(TestTags.SearchInput)
        )

        if (onImport != null) {
            SearchBarButton(
                icon = Res.drawable.ic_import,
                description = Res.string.import_songs,
                onClick = onImport,
                modifier = Modifier.testTag(TestTags.SearchImport)
            )
        }
        InfoMenu(onOpenUrl, menuModifier)
    }
}

@Composable
private fun InfoMenu(onOpenUrl: (String) -> Unit, menuModifier: Modifier) {
    var isOpen by remember { mutableStateOf(false) }
    var isOnScreen by remember { mutableStateOf(false) }
    var wasOnScreenAtPress by remember { mutableStateOf(false) }

    @Composable
    fun Item(label: StringResource, url: String, tag: String) = DropdownMenuItem(
        text = { Text(stringResource(label)) },
        onClick = {
            // The items still take touches while the menu fades out.
            if (isOpen) {
                isOpen = false
                onOpenUrl(url)
            }
        },
        modifier = Modifier.testTag(tag)
    )

    Box {
        SearchBarButton(
            icon = Res.drawable.ic_info,
            description = Res.string.information,
            onClick = {
                isOpen = !isOpen && !wasOnScreenAtPress
                wasOnScreenAtPress = false
            },
            // While the menu's window appears, Android gives a touch to both windows: the menu closes on
            // the press, and the button must not open it again on the release.
            modifier = Modifier.testTag(TestTags.SearchInfo).pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    wasOnScreenAtPress = isOnScreen
                }
            }
        )
        DropdownMenu(
            expanded = isOpen,
            onDismissRequest = { isOpen = false },
            modifier = menuModifier,
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            DisposableEffect(Unit) {
                isOnScreen = true
                onDispose { isOnScreen = false }
            }
            Item(Res.string.open_project_page, ProjectUrl, TestTags.InfoProject)
            Item(Res.string.privacy_policy, PrivacyPolicyUrl, TestTags.InfoPrivacy)
        }
    }
}

@Composable
private fun SearchBarButton(
    icon: DrawableResource,
    description: StringResource,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(painterResource(icon), contentDescription = stringResource(description))
    }
}
