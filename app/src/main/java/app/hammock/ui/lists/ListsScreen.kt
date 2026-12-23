package app.hammock.ui.lists

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hammock.R
import app.hammock.domain.model.MediaList
import app.hammock.domain.model.MediaListSummary
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.PosterRef
import app.hammock.domain.model.Source
import app.hammock.ui.components.ChromeButton
import app.hammock.ui.components.HEADER_RANGE
import app.hammock.ui.components.ListCard
import app.hammock.ui.components.NameDialog
import app.hammock.ui.components.NewListCard
import app.hammock.ui.components.ScreenHeader
import app.hammock.ui.components.SkyScaffold
import app.hammock.ui.components.rememberHeaderCollapse
import app.hammock.ui.motion.entrance
import app.hammock.ui.theme.HammockTheme
import java.time.Instant

@Composable
fun ListsRoute(onBack: () -> Unit, onOpenList: (Long) -> Unit, viewModel: ListsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ListsScreen(
        state = state,
        onBack = onBack,
        onOpenList = onOpenList,
        onCreateList = { name -> viewModel.createList(name, onOpenList) },
        onRename = viewModel::rename,
        onDelete = viewModel::delete,
        onMove = viewModel::move
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ListsScreen(
    state: ListsUiState,
    onBack: () -> Unit,
    onOpenList: (Long) -> Unit,
    onCreateList: (String) -> Unit,
    modifier: Modifier = Modifier,
    onRename: (Long, String) -> Unit = { _, _ -> },
    onDelete: (Long) -> Unit = {},
    onMove: (Long, Int) -> Unit = { _, _ -> }
) {
    val spacing = HammockTheme.spacing
    val rangePx = with(LocalDensity.current) { HEADER_RANGE.toPx() }
    val collapse = rememberHeaderCollapse(rangePx)
    var creating by rememberSaveable { mutableStateOf(false) }
    // The new-list tile is as tall as the tallest list card.
    var tallest by remember { mutableIntStateOf(0) }
    val tileHeight = with(LocalDensity.current) { tallest.toDp() }
    SkyScaffold(
        collapse = collapse,
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        header = {
            ScreenHeader(
                title = stringResource(R.string.lists_title),
                subtitle = if (state.loading) {
                    null
                } else {
                    pluralStringResource(
                        R.plurals.lists_count,
                        state.lists.size,
                        state.lists.size
                    )
                },
                collapse = collapse,
                leading = { ChromeButton(R.drawable.ic_arrow_back, stringResource(R.string.action_back), onBack) }
            )
        }
    ) {
        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(LIST_CARD_MIN),
                contentPadding = PaddingValues(
                    start = spacing.screenEdge,
                    end = spacing.screenEdge,
                    top = spacing.sm,
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + FAB_CLEARANCE
                ),
                horizontalArrangement = Arrangement.spacedBy(spacing.gutter),
                verticalArrangement = Arrangement.spacedBy(spacing.gutter),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(state.lists, key = { _, it ->
                    it.list.id
                }, contentType = { _, _ -> "list" }) { index, summary ->
                    val id = summary.list.id
                    ListCardWithMenu(
                        summary = summary,
                        isFirst = index == 0,
                        isLast = index == state.lists.lastIndex,
                        onOpen = { onOpenList(id) },
                        onRename = { onRename(id, it) },
                        onDelete = { onDelete(id) },
                        onMove = { onMove(id, it) },
                        modifier = Modifier
                            .animateItem()
                            .entrance(index)
                            .onSizeChanged { tallest = maxOf(tallest, it.height) }
                    )
                }
                if (state.lists.size < FAB_FROM) {
                    item(key = "new", contentType = "new") {
                        NewListCard(
                            onClick = { creating = true },
                            modifier = Modifier
                                .animateItem()
                                .fillMaxWidth()
                                .heightIn(min = tileHeight)
                                .entrance(state.lists.size)
                        )
                    }
                }
            }
        }
        // With a few lists the dashed tile does the job; past that, the button stays in reach.
        if (state.lists.size >= FAB_FROM) {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text(stringResource(R.string.lists_new)) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(spacing.screenEdge)
            )
        }
    }
    if (creating) {
        NameDialog(
            title = stringResource(R.string.lists_new),
            confirmLabel = stringResource(R.string.list_picker_create),
            onConfirm = {
                creating = false
                onCreateList(it)
            },
            onDismiss = { creating = false }
        )
    }
}

/** A list card that opens on a tap; holding it offers rename, moving it along the grid and delete. */
@Composable
private fun ListCardWithMenu(
    summary: MediaListSummary,
    isFirst: Boolean,
    isLast: Boolean,
    onOpen: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onMove: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val choose: (() -> Unit) -> () -> Unit = { action ->
        {
            menuOpen = false
            action()
        }
    }
    Box(modifier) {
        ListCard(summary, onClick = onOpen, onLongClick = { menuOpen = true }, modifier = Modifier.fillMaxWidth())
        // A step lighter than the cards and just clear of this one, so it reads as sitting above them.
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            offset = DpOffset(0.dp, HammockTheme.spacing.sm),
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            ListMenuItem(R.string.list_rename, R.drawable.ic_edit, choose { renaming = true })
            if (!isFirst) ListMenuItem(R.string.list_move_earlier, R.drawable.ic_chevron_left, choose { onMove(-1) })
            if (!isLast) ListMenuItem(R.string.list_move_later, R.drawable.ic_chevron_right, choose { onMove(1) })
            // "Want to" is where things go when you save them, so it can't be deleted.
            if (!summary.list.isDefault) {
                ListMenuItem(R.string.list_delete, R.drawable.ic_delete, choose { deleting = true })
            }
        }
    }
    if (renaming) RenameListDialog(summary.list.name, onRename, onDismiss = { renaming = false })
    if (deleting) DeleteListDialog(summary.list.name, onDelete, onDismiss = { deleting = false })
}

@Composable
private fun ListMenuItem(@StringRes label: Int, @DrawableRes icon: Int, onClick: () -> Unit) = DropdownMenuItem(
    text = { Text(stringResource(label)) },
    leadingIcon = { Icon(painterResource(icon), contentDescription = null) },
    onClick = onClick
)

private val LIST_CARD_MIN = 156.dp
private val FAB_CLEARANCE = 96.dp

@PreviewLightDark
@Composable
private fun ListsPreview() {
    HammockTheme {
        ListsScreen(
            state = ListsUiState(
                loading = false,
                lists = listOf(
                    MediaListSummary(
                        MediaList(1, "Want to", "bookmark", 0, true, Instant.EPOCH),
                        8,
                        List(4) { PosterRef(MediaType.MOVIE, null, "P$it", Source.TMDB) }
                    ),
                    MediaListSummary(
                        MediaList(2, "Cosy winter evenings", "list", 1, false, Instant.EPOCH),
                        0,
                        emptyList()
                    )
                )
            ),
            onBack = {},
            onOpenList = {},
            onCreateList = {}
        )
    }
}

private const val FAB_FROM = 4
