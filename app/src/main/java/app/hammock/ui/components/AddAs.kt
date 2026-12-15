package app.hammock.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.hammock.R
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Status
import app.hammock.ui.detail.verbRes
import app.hammock.ui.theme.HammockTheme

/** What a title can go straight in as. A movie is either still to see or seen. */
fun addChoices(type: MediaType): List<Status> = if (type == MediaType.MOVIE) {
    listOf(Status.WANT, Status.FINISHED)
} else {
    listOf(Status.WANT, Status.IN_PROGRESS, Status.FINISHED)
}

/**
 * The menu a long press on an add button opens: add as Want, Watching or Watched (Reading, Read;
 * Playing, Played). Finished titles go in stamped with today's date.
 */
@Composable
fun AddAsMenu(expanded: Boolean, type: MediaType, onDismiss: () -> Unit, onPick: (Status) -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Text(
            stringResource(R.string.add_as_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(horizontal = HammockTheme.spacing.lg, vertical = 8.dp)
                .semantics { heading() }
        )
        addChoices(type).forEach { status ->
            DropdownMenuItem(
                text = { Text(stringResource(status.verbRes(type))) },
                leadingIcon = { Icon(painterResource(status.addIcon(type)), contentDescription = null) },
                onClick = {
                    onDismiss()
                    onPick(status)
                }
            )
        }
    }
}

private fun Status.addIcon(type: MediaType): Int = when (this) {
    Status.WANT -> R.drawable.ic_bookmark
    Status.FINISHED -> R.drawable.ic_check_circle
    else -> type.iconRes()
}
