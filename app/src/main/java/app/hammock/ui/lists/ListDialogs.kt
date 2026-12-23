package app.hammock.ui.lists

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.hammock.R
import app.hammock.ui.components.NameDialog

/** Renames a list, from its own page or from its card. */
@Composable
internal fun RenameListDialog(name: String, onRename: (String) -> Unit, onDismiss: () -> Unit) = NameDialog(
    title = stringResource(R.string.list_rename),
    confirmLabel = stringResource(R.string.action_save),
    initial = name,
    onConfirm = {
        onDismiss()
        onRename(it)
    },
    onDismiss = onDismiss
)

/** Asks before a list goes, and says that what's in it stays. */
@Composable
internal fun DeleteListDialog(name: String, onDelete: () -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.list_delete_title, name)) },
    text = { Text(stringResource(R.string.list_delete_body)) },
    confirmButton = {
        TextButton(onClick = {
            onDismiss()
            onDelete()
        }) { Text(stringResource(R.string.list_delete)) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
)
