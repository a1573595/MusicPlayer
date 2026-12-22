package com.a1573595.musicplayer.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.a1573595.musicplayer.R

@Composable
fun PermissionDialog(onAgree: () -> Unit, onDisagree: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.permission_requirement)) },
        text = {
            Text(
                text = stringResource(R.string.need_permission_to_access),
                modifier = Modifier.testTag("permission_dialog_message")
            )
        },
        confirmButton = {
            TextButton(onClick = onAgree, modifier = Modifier.testTag("permission_dialog_agree")) {
                Text(stringResource(R.string.agree))
            }
        },
        dismissButton = {
            TextButton(onClick = onDisagree, modifier = Modifier.testTag("permission_dialog_disagree")) {
                Text(stringResource(R.string.disagree))
            }
        },
        // A dialog is a window of its own and does not get this from the screen below it.
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    )
}
