package app.hammock.ui.shelf

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hammock.R
import app.hammock.data.remote.ImageUrls
import app.hammock.domain.model.GamePlatform
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaKey
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.model.WaitingSort
import app.hammock.ui.components.ChromeButton
import app.hammock.ui.components.ChromePill
import app.hammock.ui.components.EmptyState
import app.hammock.ui.components.FeatureButton
import app.hammock.ui.components.FeatureCard
import app.hammock.ui.components.FeaturePoster
import app.hammock.ui.components.HEADER_RANGE
import app.hammock.ui.components.HeaderCollapse
import app.hammock.ui.components.InProgressEntry
import app.hammock.ui.components.KeepsakeTile
import app.hammock.ui.components.ListPickerSheet
import app.hammock.ui.components.NowStack
import app.hammock.ui.components.OnFeature
import app.hammock.ui.components.PosterImage
import app.hammock.ui.components.ProgressSummary
import app.hammock.ui.components.ScreenHeader
import app.hammock.ui.components.ScreenSection
import app.hammock.ui.components.SectionHeader
import app.hammock.ui.components.SkyScaffold
import app.hammock.ui.components.SortMenu
import app.hammock.ui.components.SpineShelf
import app.hammock.ui.components.SunsetSky
import app.hammock.ui.components.continueRes
import app.hammock.ui.components.lengthLabel
import app.hammock.ui.components.progressLabel
import app.hammock.ui.components.rememberHeaderCollapse
import app.hammock.ui.components.rememberPosterSeed
import app.hammock.ui.components.shelfReleaseLabel
import app.hammock.ui.home.PopularTile
import app.hammock.ui.motion.entrance
import app.hammock.ui.motion.hammockSpring
import app.hammock.ui.motion.reduceMotion
import app.hammock.ui.motion.springyClickable
import app.hammock.ui.navigation.LocalFloatingBarInset
import app.hammock.ui.navigation.floatingBarFade
import app.hammock.ui.search.PlatformFilter
import app.hammock.ui.search.ResultRow
import app.hammock.ui.search.SearchField
import app.hammock.ui.search.SearchIdle
import app.hammock.ui.search.SearchListPicker
import app.hammock.ui.search.SearchPhase
import app.hammock.ui.search.SearchResultsContent
import app.hammock.ui.search.SearchUiState
import app.hammock.ui.search.SearchViewModel
import app.hammock.ui.theme.HammockTheme
import java.time.Instant
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

@Composable
fun ShelfRoute(
    snackbarHostState: SnackbarHostState,
    scrollToTopSignal: Int,
    onOpenItem: (Long) -> Unit,
    onOpenLists: () -> Unit,
    onOpenTitle: (MediaMetadata) -> Unit = {},
    shelfViewModel: ShelfViewModel = hiltViewModel(),
    searchViewModel: SearchViewModel = hiltViewModel()
) {
    val shelf by shelfViewModel.uiState.collectAsStateWithLifecycle()
    val search by searchViewModel.uiState.collectAsStateWithLifecycle()
    ShelfScreen(
        shelf = shelf,
        search = search,
        query = searchViewModel.query,
        scrollToTopSignal = scrollToTopSignal,
        onClearQuery = searchViewModel::clearQuery,
        onRetry = searchViewModel::retry,
        onAdd = searchViewModel::add,
        onOpenResult = { row ->
            searchViewModel.rememberQuery()
            row.libraryId?.let(onOpenItem) ?: onOpenTitle(row.metadata)
        },
        onChooseLists = searchViewModel::openListPicker,
        onOpenItem = onOpenItem,
        onOpenLists = onOpenLists,
        onQuickStep = shelfViewModel::quickStep,
        onSort = shelfViewModel::sortWaiting,
        adding = searchViewModel.addingKeys.collectAsStateWithLifecycle().value,
        onUseRecent = searchViewModel::useRecent,
        onClearRecent = searchViewModel::clearRecent,
        onTogglePlatform = searchViewModel::togglePlatform
    )
    SearchListPicker(search, searchViewModel)
}

@Composable
fun ShelfScreen(
    shelf: ShelfUiState,
    search: SearchUiState,
    query: TextFieldState,
    onClearQuery: () -> Unit,
    onRetry: () -> Unit,
    onAdd: (ResultRow, Status) -> Unit,
    onOpenResult: (ResultRow) -> Unit,
    onChooseLists: (ResultRow) -> Unit,
    onOpenItem: (Long) -> Unit,
    onOpenLists: () -> Unit,
    modifier: Modifier = Modifier,
    scrollToTopSignal: Int = 0,
    onQuickStep: (MediaItem) -> Unit = {},
    onSort: (WaitingSort) -> Unit = {},
    adding: Set<MediaKey> = emptySet(),
    onUseRecent: (String) -> Unit = {},
    onClearRecent: () -> Unit = {},
    onTogglePlatform: (GamePlatform) -> Unit = {}
) {
    val spacing = HammockTheme.spacing
    val searchFocus = remember { FocusRequester() }
    var fieldFocused by rememberSaveable { mutableStateOf(false) }
    val searching = fieldFocused || query.text.isNotEmpty()
    val focusManager = LocalFocusManager.current
    // Back leaves search before it leaves the shelf.
    BackHandler(enabled = searching) {
        onClearQuery()
        focusManager.clearFocus()
    }
    val rangePx = with(LocalDensity.current) { HEADER_RANGE.toPx() }
    val collapse = rememberHeaderCollapse(rangePx)
    val listState = rememberLazyListState()
    // Re-selecting the current tab scrolls back to the top and opens the header again.
    // Re-selecting the current tab leaves search and goes back to the top of the page. The last
    // signal handled is saved, so coming back to the tab later doesn't repeat it.
    var handledSignal by rememberSaveable { mutableIntStateOf(scrollToTopSignal) }
    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal != handledSignal) {
            handledSignal = scrollToTopSignal
            if (searching) {
                onClearQuery()
                focusManager.clearFocus()
            }
            listState.animateScrollToItem(0)
            collapse.expand()
        }
    }
    SkyScaffold(
        collapse = collapse,
        modifier = modifier,
        bottomFade = floatingBarFade(),
        header = {
            AnimatedVisibility(
                visible = !searching,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                ScreenHeader(
                    title = stringResource(shelf.type.shelfTitleRes()),
                    // Nothing to count on an empty shelf: its empty state says so.
                    subtitle = if (shelf.loading || shelf.totalCount == 0) {
                        null
                    } else if (shelf.inProgress.isEmpty()) {
                        // "0 on the go" is noise; just the count.
                        pluralStringResource(R.plurals.shelf_summary_saved, shelf.totalCount, shelf.totalCount)
                    } else {
                        pluralStringResource(
                            R.plurals.shelf_summary,
                            shelf.totalCount,
                            shelf.totalCount,
                            shelf.inProgress.size
                        )
                    },
                    collapse = collapse,
                    actions = {
                        ChromePill(R.drawable.ic_bookmarks, stringResource(R.string.lists_title), onOpenLists)
                    }
                )
            }
            SearchField(
                query = query,
                type = shelf.type,
                onClear = onClearQuery,
                onFocusChange = { fieldFocused = it },
                focusRequester = searchFocus,
                modifier = Modifier.padding(start = spacing.screenEdge, end = spacing.screenEdge, top = spacing.sm)
            )
            if (shelf.type == MediaType.GAME) {
                AnimatedVisibility(
                    visible = searching,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    PlatformFilter(search.platforms, onTogglePlatform, Modifier.padding(top = spacing.sm))
                }
            }
        }
    ) {
        if (searching && search.phase != SearchPhase.Idle) {
            SearchResultsContent(
                state = search,
                queryText = query.text.toString(),
                onRetry = onRetry,
                onAdd = onAdd,
                onOpen = onOpenResult,
                onChooseLists = onChooseLists
            )
        } else if (searching) {
            SearchIdle(
                recent = search.recent,
                body = stringResource(shelf.type.searchIdleBodyRes()),
                onPick = onUseRecent,
                onClear = onClearRecent
            )
        } else {
            ShelfContent(
                shelf,
                listState,
                onOpenItem,
                onQuickStep,
                onSort,
                popular = PopularActions(adding, onAdd, onOpenResult, onChooseLists),
                onSearch = { searchFocus.requestFocus() }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShelfContent(
    shelf: ShelfUiState,
    listState: LazyListState,
    onOpenItem: (Long) -> Unit,
    onQuickStep: (MediaItem) -> Unit,
    onSort: (WaitingSort) -> Unit,
    popular: PopularActions,
    onSearch: () -> Unit
) {
    val spacing = HammockTheme.spacing
    when {
        shelf.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }

        // An empty shelf points at search, then offers this week's popular titles to start from.
        shelf.isEmpty -> LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = spacing.sm, bottom = spacing.section + LocalFloatingBarInset.current),
            verticalArrangement = Arrangement.spacedBy(spacing.section),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "empty") {
                EmptyState(
                    icon = shelf.type.emptyIconRes(),
                    title = stringResource(shelf.type.emptyTitleRes()),
                    body = stringResource(R.string.shelf_empty_body),
                    actionLabel = stringResource(shelf.type.searchActionRes()),
                    actionIcon = R.drawable.ic_search,
                    onAction = onSearch
                )
            }
            popularSection(shelf, popular)
        }

        else -> LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = spacing.sm, bottom = spacing.section + LocalFloatingBarInset.current),
            verticalArrangement = Arrangement.spacedBy(spacing.section),
            modifier = Modifier.fillMaxSize()
        ) {
            if (shelf.inProgress.isNotEmpty()) {
                item(key = "continue", contentType = "section") {
                    ScreenSection(
                        title = stringResource(shelf.type.continueRes()),
                        count = shelf.inProgress.size.takeIf { it > 1 },
                        index = 0
                    ) {
                        NowStack(shelf.inProgress, onOpenItem, onQuickStep)
                    }
                }
            }
            if (shelf.wantTo.isNotEmpty()) {
                item(key = "want-to", contentType = "section") {
                    ScreenSection(
                        title = stringResource(R.string.shelf_want_to),
                        count = shelf.wantTo.size,
                        index = 1,
                        trailing = {
                            if (shelf.wantTo.size > 1) {
                                SortMenu(
                                    options = WaitingSort.entries,
                                    selected = shelf.sort,
                                    onSelect = onSort,
                                    label = { stringResource(it.labelRes()) },
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    ) {
                        // A new order starts from its beginning, wherever the old one was scrolled to.
                        key(shelf.sort) {
                            PosterRow(shelf.wantTo, onOpenItem) { item ->
                                val length = if (shelf.sort == WaitingSort.SHORTEST) lengthLabel(item) else null
                                length ?: shelfReleaseLabel(item.releaseDate)
                            }
                        }
                    }
                }
            }
            if (shelf.finished.isNotEmpty()) {
                item(key = "finished", contentType = "section") {
                    ScreenSection(title = stringResource(R.string.shelf_finished), count = null, index = 2) {
                        // Finished books stand on a shelf; everything else keeps its stamped keepsake.
                        if (shelf.type == MediaType.BOOK) {
                            SpineShelf(shelf.finished, onOpenItem)
                        } else {
                            PosterRow(shelf.finished, onOpenItem) { item ->
                                item.rating?.let { stringResource(R.string.rating_stars_short, it) }
                            }
                        }
                    }
                }
            }
            if (shelf.isSparse) popularSection(shelf, popular)
        }
    }
}

/** What a popular tile can do: add it, open it, or pick its lists. */
internal class PopularActions(
    val adding: Set<MediaKey>,
    val onAdd: (ResultRow, Status) -> Unit,
    val onOpen: (ResultRow) -> Unit,
    val onChooseLists: (ResultRow) -> Unit
)

private fun LazyListScope.popularSection(shelf: ShelfUiState, actions: PopularActions) {
    if (shelf.popular.isEmpty()) return
    item(key = "popular", contentType = "section") {
        val spacing = HammockTheme.spacing
        ScreenSection(title = stringResource(R.string.shelf_popular), count = null, index = 3) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.gutter),
                contentPadding = PaddingValues(horizontal = spacing.screenEdge)
            ) {
                items(shelf.popular, key = { it.key.id }, contentType = { "tile" }) {
                    PopularTile(
                        row = it,
                        adding = it.key in actions.adding,
                        onAdd = { status -> actions.onAdd(it, status) },
                        onOpen = { actions.onOpen(it) },
                        onChooseLists = { actions.onChooseLists(it) }
                    )
                }
            }
        }
    }
}

/** A row of keepsakes: tickets, books, cases or shows, depending on the shelf. */
@Composable
private fun PosterRow(items: List<MediaItem>, onOpenItem: (Long) -> Unit, caption: @Composable (MediaItem) -> String?) {
    val spacing = HammockTheme.spacing
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(spacing.gutter),
        verticalAlignment = Alignment.Top,
        contentPadding = PaddingValues(horizontal = spacing.screenEdge)
    ) {
        items(items, key = { it.id }, contentType = { "keepsake" }) { item ->
            KeepsakeTile(
                item = item,
                onClick = { onOpenItem(item.id) },
                caption = caption(item)
            )
        }
    }
}

fun MediaType.shelfTitleRes(): Int = when (this) {
    MediaType.MOVIE -> R.string.media_type_movies
    MediaType.TV -> R.string.media_type_tv_plural
    MediaType.BOOK -> R.string.media_type_books
    MediaType.GAME -> R.string.media_type_games
}

private fun WaitingSort.labelRes(): Int = when (this) {
    WaitingSort.RECENT -> R.string.sort_date_added
    WaitingSort.LONGEST_WAIT -> R.string.sort_longest_wait
    WaitingSort.SHORTEST -> R.string.sort_shortest
    WaitingSort.NEWEST -> R.string.sort_year
}

private fun MediaType.emptyTitleRes(): Int = when (this) {
    MediaType.MOVIE -> R.string.shelf_empty_movies
    MediaType.TV -> R.string.shelf_empty_tv
    MediaType.BOOK -> R.string.shelf_empty_books
    MediaType.GAME -> R.string.shelf_empty_games
}

private fun MediaType.searchIdleBodyRes(): Int = when (this) {
    MediaType.MOVIE -> R.string.search_idle_movies
    MediaType.TV -> R.string.search_idle_tv
    MediaType.BOOK -> R.string.search_idle_books
    MediaType.GAME -> R.string.search_idle_games
}

private fun MediaType.searchActionRes(): Int = when (this) {
    MediaType.MOVIE -> R.string.shelf_search_movies
    MediaType.TV -> R.string.shelf_search_tv
    MediaType.BOOK -> R.string.shelf_search_books
    MediaType.GAME -> R.string.shelf_search_games
}

private fun MediaType.emptyIconRes(): Int = when (this) {
    MediaType.MOVIE -> R.drawable.ic_movie_filled
    MediaType.TV -> R.drawable.ic_tv_filled
    MediaType.BOOK -> R.drawable.ic_menu_book_filled
    MediaType.GAME -> R.drawable.ic_sports_esports_filled
}

// region Previews

internal object ShelfPreviewData {
    private fun item(id: Long, title: String, status: Status, type: MediaType = MediaType.TV) = MediaItem(
        id = id, type = type, source = Source.TMDB, externalId = "$id", title = title, subtitle = null, year = 2024,
        imageRef = null, overview = null, genres = emptyList(), runtimeMinutes = 50, totalUnits = 20,
        releaseDate = null,
        status = status, rating = if (status == Status.FINISHED) 4 else null, note = null, addedAt = Instant.EPOCH,
        startedAt = null, finishedAt = Instant.EPOCH, lastRefreshedAt = Instant.EPOCH
    )

    val full = ShelfUiState(
        type = MediaType.TV,
        loading = false,
        inProgress = listOf(
            InProgressEntry(item(1, "Severance", Status.IN_PROGRESS), ProgressSummary(0.4f, 2, 4, null, null)),
            InProgressEntry(
                item(2, "A Very Long Show Title That Needs Two Lines", Status.IN_PROGRESS),
                ProgressSummary(0.1f, 1, 2, null, null)
            )
        ),
        wantTo = (3L..8L).map { item(it, "Show $it", Status.WANT) },
        finished = (9L..11L).map { item(it, "Finished $it", Status.FINISHED) },
        totalCount = 11
    )
}

@Composable
private fun Preview(state: ShelfUiState) {
    HammockTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            ShelfScreen(
                shelf = state,
                search = SearchUiState(),
                query = remember { TextFieldState() },
                onClearQuery = {},
                onRetry = {},
                onAdd = { _, _ -> },
                onOpenResult = {},
                onChooseLists = {},
                onOpenItem = {},
                onOpenLists = {}
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun ShelfPreview() = Preview(ShelfPreviewData.full)

@PreviewLightDark
@Composable
private fun ShelfEmptyPreview() = Preview(ShelfUiState(MediaType.GAME, loading = false))

@Preview(name = "Font scale 200%", fontScale = 2f)
@Composable
private fun ShelfLargeFontPreview() = Preview(ShelfPreviewData.full)

// endregion
