package app.hammock.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.hammock.R
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Status
import app.hammock.ui.motion.springyClickable
import app.hammock.ui.theme.HammockTheme

/** What holding one of your titles can do. */
class ItemActions(
    val onStatus: (MediaItem, Status) -> Unit,
    val onLists: (MediaItem) -> Unit,
    val onRemove: (MediaItem) -> Unit
)

/** Set once for the whole app. Null where there is nothing to act on, such as previews: no menu then. */
val LocalItemActions = staticCompositionLocalOf<ItemActions?> { null }

/**
 * Gives one of your titles its hold menu. [content] gets what to call on a long press, or null when
 * there's no menu; the menu opens right under it.
 */
@Composable
fun WithItemMenu(item: MediaItem, modifier: Modifier = Modifier, content: @Composable (onHold: (() -> Unit)?) -> Unit) {
    val actions = LocalItemActions.current
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        content(if (actions == null) null else ({ open = true }))
        if (actions != null) ItemMenu(item, open, actions, onDismiss = { open = false })
    }
}

/** Opens one of your titles on a tap and its menu on a long press, with the shared springy press. */
@Composable
fun Modifier.holdable(onClick: () -> Unit, onHold: (() -> Unit)?, pressedScale: Float = 0.94f): Modifier =
    springyClickable(
        onClickLabel = stringResource(R.string.action_open),
        pressedScale = pressedScale,
        onLongClick = onHold,
        onLongClickLabel = onHold?.let { stringResource(R.string.item_actions) },
        onClick = onClick
    )

@Composable
private fun ItemMenu(item: MediaItem, open: Boolean, actions: ItemActions, onDismiss: () -> Unit) {
    val choose: (() -> Unit) -> () -> Unit = { action ->
        {
            onDismiss()
            action()
        }
    }
    DropdownMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        offset = DpOffset(0.dp, HammockTheme.spacing.sm),
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.testTag(ITEM_MENU_TAG)
    ) {
        statusMoves(item.type, item.status).forEach { status ->
            Entry(status.moveLabel(item.type), status.moveIcon(item.type), choose { actions.onStatus(item, status) })
        }
        HorizontalDivider(Modifier.padding(vertical = HammockTheme.spacing.xs))
        Entry(R.string.list_picker_title, R.drawable.ic_playlist_add, choose { actions.onLists(item) })
        Entry(R.string.detail_remove, R.drawable.ic_delete, choose { actions.onRemove(item) })
    }
}

@Composable
private fun Entry(@StringRes label: Int, @DrawableRes icon: Int, onClick: () -> Unit) = DropdownMenuItem(
    text = { Text(stringResource(label)) },
    leadingIcon = { Icon(painterResource(icon), contentDescription = null) },
    onClick = onClick
)

/** Where a title can go from [from], the likeliest first. A finished one only goes back to waiting. */
internal fun statusMoves(type: MediaType, from: Status): List<Status> {
    val start = listOf(Status.IN_PROGRESS).filter { type != MediaType.MOVIE }
    return when (from) {
        Status.WANT -> start + Status.FINISHED
        Status.IN_PROGRESS -> listOf(Status.FINISHED, Status.WANT, Status.DROPPED)
        Status.FINISHED -> listOf(Status.WANT)
        Status.DROPPED -> start + listOf(Status.WANT, Status.FINISHED)
    }
}

@StringRes
private fun Status.moveLabel(type: MediaType): Int = when (this) {
    Status.WANT -> R.string.item_move_to_want

    Status.DROPPED -> R.string.item_drop

    Status.IN_PROGRESS -> when (type) {
        MediaType.BOOK -> R.string.detail_start_reading
        MediaType.GAME -> R.string.detail_start_playing
        MediaType.MOVIE, MediaType.TV -> R.string.detail_start_watching
    }

    Status.FINISHED -> when (type) {
        MediaType.BOOK -> R.string.detail_mark_read
        MediaType.GAME -> R.string.detail_mark_played
        MediaType.MOVIE, MediaType.TV -> R.string.detail_mark_watched
    }
}

@DrawableRes
private fun Status.moveIcon(type: MediaType): Int = when (this) {
    Status.WANT -> R.drawable.ic_bookmark
    Status.IN_PROGRESS -> type.iconRes()
    Status.FINISHED -> R.drawable.ic_check_circle
    Status.DROPPED -> R.drawable.ic_close
}

const val ITEM_MENU_TAG = "item-menu"
