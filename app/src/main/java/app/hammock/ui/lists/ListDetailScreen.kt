package app.hammock.ui.lists

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hammock.R
import app.hammock.data.remote.ImageUrls
import app.hammock.domain.model.ListEntry
import app.hammock.domain.model.ListSort
import app.hammock.domain.model.ListViewSettings
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaList
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.ui.components.ChromeButton
import app.hammock.ui.components.GroupedGap
import app.hammock.ui.components.HEADER_RANGE
import app.hammock.ui.components.HeaderCollapse
import app.hammock.ui.components.MediaRowCard
import app.hammock.ui.components.MediaTypeChip
import app.hammock.ui.components.MessageState
import app.hammock.ui.components.NameDialog
import app.hammock.ui.components.PosterCard
import app.hammock.ui.components.PosterImage
import app.hammock.ui.components.ScreenHeader
import app.hammock.ui.components.SkyScaffold
import app.hammock.ui.components.groupedShape
import app.hammock.ui.components.labelRes
import app.hammock.ui.components.rememberHeaderCollapse
import app.hammock.ui.motion.entrance
import app.hammock.ui.motion.springyClickable
import app.hammock.ui.theme.HammockTheme
import java.time.Instant
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun ListDetailRoute(onBack: () -> Unit, onOpenItem: (Long) -> Unit, viewModel: ListDetailViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.gone) { if (state.gone) onBack() }
    ListDetailScreen(
        state = state,
        onBack = onBack,
        onOpenItem = onOpenItem,
        onToggleGrid = viewModel::toggleGrid,
        onSort = viewModel::setSort,
        onChangeSettings = viewModel::updateSettings,
        onClearFilters = viewModel::clearFilters,
        onSaveOrder = viewModel::saveOrder,
        onRename = viewModel::rename,
        onDelete = viewModel::delete
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ListDetailScreen(
    state: ListDetailUiState,
    onBack: () -> Unit,
    onOpenItem: (Long) -> Unit,
    onToggleGrid: () -> Unit,
    onSort: (ListSort) -> Unit,
    onChangeSettings: ((ListViewSettings) -> ListViewSettings) -> Unit,
    onClearFilters: () -> Unit,
    onSaveOrder: (List<Long>) -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = HammockTheme.spacing
    val rangePx = with(LocalDensity.current) { HEADER_RANGE.toPx() }
    val collapse = rememberHeaderCollapse(rangePx)
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    val list = state.list
    SkyScaffold(
        collapse = collapse,
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        header = {
            ScreenHeader(
                title = list?.name.orEmpty(),
                subtitle = if (state.loading) null else itemCountLine(state),
                collapse = collapse,
                leading = { ChromeButton(R.drawable.ic_arrow_back, stringResource(R.string.action_back), onBack) },
                actions = {
                    Box {
                        ChromeButton(R.drawable.ic_more_vert, stringResource(R.string.list_more_actions), {
                            menuOpen =
                                true
                        })
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.list_rename)) },
                                leadingIcon = { Icon(painterResource(R.drawable.ic_edit), null) },
                                onClick = {
                                    menuOpen = false
                                    renaming = true
                                }
                            )
                            if (list?.isDefault == false) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.list_delete)) },
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_delete), null) },
                                    onClick = {
                                        menuOpen = false
                                        confirmDelete = true
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }
    ) {
        val contentPadding = PaddingValues(
            start = spacing.screenEdge,
            end = spacing.screenEdge,
            top = spacing.sm,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + TOOLBAR_CLEARANCE
        )
        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }

            state.totalCount == 0 -> MessageState(
                icon = R.drawable.ic_bookmarks,
                title = stringResource(R.string.list_empty_title),
                body = stringResource(R.string.list_empty_body)
            )

            state.entries.isEmpty() -> MessageState(
                icon = R.drawable.ic_filter_list,
                title = stringResource(R.string.list_filtered_empty_title),
                body = stringResource(R.string.list_filtered_empty_body),
                actionLabel = stringResource(R.string.filter_clear),
                onAction = onClearFilters
            )

            state.settings.grid -> PosterGrid(state, contentPadding, onOpenItem, onSaveOrder)

            else -> CompactRows(state, contentPadding, onOpenItem, onSaveOrder)
        }
        if (state.totalCount > 0) {
            ListToolbar(
                settings = state.settings,
                onToggleGrid = onToggleGrid,
                onFilter = { showFilters = true },
                onSort = onSort,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = spacing.lg)
            )
        }
    }
    if (showFilters) {
        FilterSheet(
            settings = state.settings,
            genres = state.genres,
            onChange = onChangeSettings,
            onClear = onClearFilters,
            onDismiss = { showFilters = false }
        )
    }
    if (renaming && list != null) {
        NameDialog(
            title = stringResource(R.string.list_rename),
            confirmLabel = stringResource(R.string.action_save),
            initial = list.name,
            onConfirm = {
                renaming = false
                onRename(it)
            },
            onDismiss = { renaming = false }
        )
    }
    if (confirmDelete && list != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.list_delete_title, list.name)) },
            text = { Text(stringResource(R.string.list_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text(stringResource(R.string.list_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun itemCountLine(state: ListDetailUiState): String = if (state.settings.hasFilters) {
    stringResource(R.string.list_showing_of, state.entries.size, state.totalCount)
} else {
    pluralStringResource(R.plurals.list_item_count, state.totalCount, state.totalCount)
}

/** Floating toolbar in the nav bar's style: layout, filter (filled while filters are on) and sort. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ListToolbar(
    settings: ListViewSettings,
    onToggleGrid: () -> Unit,
    onFilter: () -> Unit,
    onSort: (ListSort) -> Unit,
    modifier: Modifier = Modifier
) {
    var sortOpen by remember { mutableStateOf(false) }
    HorizontalFloatingToolbar(
        expanded = true,
        colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
            toolbarContainerColor = HammockTheme.cardColor,
            toolbarContentColor = MaterialTheme.colorScheme.onSurface
        ),
        // Same lift as the nav bar, so the two floating pills read as one family.
        modifier = modifier.shadow(TOOLBAR_SHADOW, CircleShape)
    ) {
        IconButton(onClick = onToggleGrid) {
            Icon(
                painterResource(if (settings.grid) R.drawable.ic_view_agenda else R.drawable.ic_grid_view),
                contentDescription = stringResource(
                    if (settings.grid) R.string.list_show_rows else R.string.list_show_grid
                )
            )
        }
        val filterLabel = stringResource(R.string.filter_title)
        if (settings.hasFilters) {
            FilledIconButton(onClick = onFilter) {
                BadgedBox(badge = { Badge { Text(settings.filterCount.toString()) } }) {
                    Icon(painterResource(R.drawable.ic_filter_list), filterLabel)
                }
            }
        } else {
            IconButton(onClick = onFilter) { Icon(painterResource(R.drawable.ic_filter_list), filterLabel) }
        }
        Box {
            IconButton(onClick = { sortOpen = true }) {
                Icon(painterResource(R.drawable.ic_sort), stringResource(R.string.sort_title))
            }
            DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                ListSort.entries.forEach { sort ->
                    DropdownMenuItem(
                        text = { Text(stringResource(sort.labelRes())) },
                        leadingIcon = { RadioButton(selected = settings.sort == sort, onClick = null) },
                        onClick = {
                            sortOpen = false
                            onSort(sort)
                        }
                    )
                }
            }
        }
    }
}

fun ListSort.labelRes(): Int = when (this) {
    ListSort.MANUAL -> R.string.sort_manual
    ListSort.DATE_ADDED -> R.string.sort_date_added
    ListSort.TITLE -> R.string.sort_title_az
    ListSort.YEAR -> R.string.sort_year
    ListSort.RATING -> R.string.sort_rating
}

/** Adaptive poster grid (minimum 108 dp). In manual order, long-press and drag to reorder. */
@Composable
private fun PosterGrid(
    state: ListDetailUiState,
    contentPadding: PaddingValues,
    onOpenItem: (Long) -> Unit,
    onSaveOrder: (List<Long>) -> Unit
) {
    val spacing = HammockTheme.spacing
    var items by remember(state.entries) { mutableStateOf(state.entries) }
    val gridState = rememberLazyGridState()
    val reorder = rememberReorderableLazyGridState(gridState) { from, to ->
        items = items.toMutableList().apply { add(to.index, removeAt(from.index)) }
    }
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(GRID_MIN),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(spacing.gutter),
        verticalArrangement = Arrangement.spacedBy(spacing.xl),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(items, key = { _, it -> it.item.id }, contentType = { _, _ -> "poster" }) { index, entry ->
            ReorderableItem(reorder, key = entry.item.id, enabled = state.settings.canReorder) { dragging ->
                val card = Modifier.longPressDraggableHandle(
                    enabled = state.settings.canReorder,
                    onDragStopped = { onSaveOrder(items.map { it.item.id }) }
                )
                // The card lifts (grows slightly) while it is being dragged.
                val lift by animateFloatAsState(if (dragging) DRAG_SCALE else 1f, label = "lift")
                PosterCard(
                    item = entry.item,
                    onClick = { onOpenItem(entry.item.id) },
                    caption = entry.item.year?.toString(),
                    uniform = true,
                    modifier = card
                        .entrance(index)
                        .graphicsLayer {
                            scaleX = lift
                            scaleY = lift
                        }
                )
            }
        }
    }
}

/** Compact rows with a drag handle in manual order. */
@Composable
private fun CompactRows(
    state: ListDetailUiState,
    contentPadding: PaddingValues,
    onOpenItem: (Long) -> Unit,
    onSaveOrder: (List<Long>) -> Unit
) {
    val spacing = HammockTheme.spacing
    var items by remember(state.entries) { mutableStateOf(state.entries) }
    val listState = rememberLazyListState()
    val cardColor = HammockTheme.cardColor
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        items = items.toMutableList().apply { add(to.index, removeAt(from.index)) }
    }
    LazyColumn(
        state = listState,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(GroupedGap),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(items, key = { _, it -> it.item.id }, contentType = { _, _ -> "row" }) { index, entry ->
            // A row being dragged lifts out of the group, so it gets the full card corners.
            ReorderableItem(reorder, key = entry.item.id, enabled = state.settings.canReorder) { dragging ->
                val item = entry.item
                val shape = if (dragging) HammockTheme.tokens.cardShape else groupedShape(index, items.size)
                MediaRowCard(
                    source = item.source,
                    imageRef = item.imageRef,
                    type = item.type,
                    title = item.title,
                    meta = listOfNotNull(
                        item.year?.toString(),
                        stringResource(item.status.labelRes())
                    ).joinToString(", "),
                    color = if (dragging) MaterialTheme.colorScheme.surfaceContainerHigh else cardColor,
                    shape = shape,
                    modifier = Modifier
                        .entrance(index)
                        .shadow(if (dragging) 8.dp else 0.dp, shape)
                        .springyClickable(pressedScale = 0.97f) { onOpenItem(item.id) },
                    extra = { MediaTypeChip(item.type) }
                ) {
                    if (state.settings.canReorder) {
                        IconButton(
                            onClick = {},
                            modifier = Modifier.draggableHandle(onDragStopped = {
                                onSaveOrder(items.map { it.item.id })
                            })
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_drag_handle),
                                stringResource(R.string.list_reorder_handle, item.title)
                            )
                        }
                    }
                }
            }
        }
    }
}

private val GRID_MIN = 108.dp
private const val DRAG_SCALE = 1.06f
private val TOOLBAR_CLEARANCE = 104.dp
private val TOOLBAR_SHADOW = 10.dp

@PreviewLightDark
@Composable
private fun ListDetailPreview() {
    val entries = (1L..6L).map {
        ListEntry(
            MediaItem(
                it, MediaType.entries[(it % 4).toInt()], Source.TMDB, "$it", "Title number $it", null,
                2000 + it.toInt(), null,
                null, emptyList(), 100, null, null, Status.WANT, null, null, Instant.EPOCH, null, null, Instant.EPOCH
            ),
            Instant.EPOCH,
            it.toInt()
        )
    }
    HammockTheme {
        ListDetailScreen(
            state = ListDetailUiState(
                loading = false,
                list = MediaList(1, "Cosy winter evenings", "list", 0, false, Instant.EPOCH),
                entries = entries,
                totalCount = entries.size
            ),
            onBack = {},
            onOpenItem = {},
            onToggleGrid = {},
            onSort = {},
            onChangeSettings = {},
            onClearFilters = {},
            onSaveOrder = {},
            onRename = {},
            onDelete = {}
        )
    }
}
