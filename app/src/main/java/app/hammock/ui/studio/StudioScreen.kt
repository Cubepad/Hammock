package app.hammock.ui.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hammock.R
import app.hammock.domain.model.MediaKey
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.ui.components.ChoiceGroup
import app.hammock.ui.components.ChromeButton
import app.hammock.ui.components.HEADER_RANGE
import app.hammock.ui.components.MessageState
import app.hammock.ui.components.ScreenHeader
import app.hammock.ui.components.SkyScaffold
import app.hammock.ui.components.nameRes
import app.hammock.ui.components.rememberHeaderCollapse
import app.hammock.ui.home.PopularTile
import app.hammock.ui.motion.entrance
import app.hammock.ui.search.NoticeCard
import app.hammock.ui.search.ResultRow
import app.hammock.ui.search.SearchListPicker
import app.hammock.ui.search.SearchViewModel
import app.hammock.ui.search.SourceNotice
import app.hammock.ui.shelf.shelfTitleRes
import app.hammock.ui.theme.HammockTheme

@Composable
fun StudioRoute(
    onBack: () -> Unit,
    onOpenItem: (Long) -> Unit,
    onOpenTitle: (MediaMetadata) -> Unit,
    viewModel: StudioViewModel = hiltViewModel(),
    saver: SearchViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val adding by saver.addingKeys.collectAsStateWithLifecycle()
    val search by saver.uiState.collectAsStateWithLifecycle()
    StudioScreen(
        state = state,
        tiles = StudioTileActions(
            adding = adding,
            onAdd = saver::add,
            onOpen = { row -> row.libraryId?.let(onOpenItem) ?: onOpenTitle(row.metadata) },
            onChooseLists = saver::openListPicker
        ),
        onBack = onBack,
        onSelect = viewModel::select,
        onLoadMore = viewModel::loadMore
    )
    SearchListPicker(search, saver)
}

/** What a tile can do: the same as on Home. */
class StudioTileActions(
    val adding: Set<MediaKey> = emptySet(),
    val onAdd: (ResultRow, Status) -> Unit = { _, _ -> },
    val onOpen: (ResultRow) -> Unit = {},
    val onChooseLists: (ResultRow) -> Unit = {}
)

/** Everything by one studio or on one network: a grid of posters, each with a one-tap add. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StudioScreen(
    state: StudioUiState,
    tiles: StudioTileActions,
    onBack: () -> Unit,
    onSelect: (MediaType) -> Unit,
    onLoadMore: (MediaType) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = HammockTheme.spacing
    val rangePx = with(LocalDensity.current) { HEADER_RANGE.toPx() }
    val collapse = rememberHeaderCollapse(rangePx)
    // Movies and shows each keep their own place when you switch between them.
    val movies = rememberLazyGridState()
    val shows = rememberLazyGridState()
    SkyScaffold(
        collapse = collapse,
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        header = {
            ScreenHeader(
                title = state.name,
                // A blank line holds the summary's place, so the page doesn't jump when it loads.
                subtitle = summary(state).ifEmpty { if (state.opening) " " else null },
                collapse = collapse,
                leading = { ChromeButton(R.drawable.ic_arrow_back, stringResource(R.string.action_back), onBack) }
            )
            if (!state.opening && state.types.size > 1) {
                ChoiceGroup(
                    options = state.types,
                    selected = state.selected,
                    onSelect = onSelect,
                    label = { stringResource(it.shelfTitleRes()) },
                    modifier = Modifier.padding(horizontal = spacing.screenEdge, vertical = spacing.sm)
                )
            }
        }
    ) {
        when {
            state.opening -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }

            state.shown.nothingThere -> MessageState(
                icon = R.drawable.ic_movie,
                title = stringResource(R.string.studio_empty_title),
                body = stringResource(R.string.studio_empty_body)
            )

            else -> Box(Modifier.entrance(0)) {
                val type = state.selected
                key(type) {
                    WorksGrid(
                        works = state.shown,
                        gridState = if (type == MediaType.MOVIE) movies else shows,
                        tiles = tiles,
                        onLoadMore = { onLoadMore(type) }
                    )
                }
            }
        }
    }
}

@Composable
private fun summary(state: StudioUiState): String = state.works.mapNotNull { (type, works) ->
    works.total.takeIf { it > 0 }?.let {
        val words = if (type == MediaType.MOVIE) R.plurals.studio_movies else R.plurals.studio_shows
        pluralStringResource(words, it, it)
    }
}.joinToString(", ")

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WorksGrid(works: Works, gridState: LazyGridState, tiles: StudioTileActions, onLoadMore: () -> Unit) {
    val spacing = HammockTheme.spacing
    val nearEnd by remember(gridState) {
        derivedStateOf {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= gridState.layoutInfo.totalItemsCount - LOAD_AHEAD
        }
    }
    // After a failure the notice asks first, rather than trying over and over.
    LaunchedEffect(nearEnd, works.rows.size, works.failure, works.loading) {
        if (nearEnd && works.hasMore && !works.loading && works.failure == null) onLoadMore()
    }
    // Larger text gets wider tiles, so long words in a title still fit on a line.
    val tileMin = GRID_MIN * LocalDensity.current.fontScale.coerceAtLeast(1f)
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(tileMin),
        contentPadding = PaddingValues(
            start = spacing.screenEdge,
            end = spacing.screenEdge,
            top = spacing.sm,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + spacing.section
        ),
        horizontalArrangement = Arrangement.spacedBy(spacing.gutter),
        verticalArrangement = Arrangement.spacedBy(spacing.xl),
        modifier = Modifier
            .fillMaxSize()
            .testTag(STUDIO_GRID_TAG)
    ) {
        items(works.rows, key = { it.key.id }, contentType = { "tile" }) { row ->
            PopularTile(
                row = row,
                adding = row.key in tiles.adding,
                onAdd = { status -> tiles.onAdd(row, status) },
                onOpen = { tiles.onOpen(row) },
                onChooseLists = { tiles.onChooseLists(row) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item(key = "end", span = { GridItemSpan(maxLineSpan) }, contentType = "end") {
            when {
                works.failure != null -> NoticeCard(SourceNotice(Source.TMDB, works.failure), onRetry = onLoadMore)

                works.loading || works.hasMore -> Box(contentAlignment = Alignment.Center) { LoadingIndicator() }

                else -> Text(
                    stringResource(R.string.detail_source, stringResource(Source.TMDB.nameRes())),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

const val STUDIO_GRID_TAG = "studio-grid"

private val GRID_MIN = 108.dp

/** Loads the next page while this many tiles are still to come. */
private const val LOAD_AHEAD = 9
