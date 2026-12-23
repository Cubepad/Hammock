package app.hammock.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hammock.Arrival
import app.hammock.R
import app.hammock.data.remote.ImageUrls
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaKey
import app.hammock.domain.model.MediaList
import app.hammock.domain.model.MediaListSummary
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.PosterRef
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.rules.TimeBudget
import app.hammock.ui.components.AddAsMenu
import app.hammock.ui.components.ChoiceGroup
import app.hammock.ui.components.ChromeButton
import app.hammock.ui.components.GroupedColumn
import app.hammock.ui.components.HEADER_RANGE
import app.hammock.ui.components.HammockCard
import app.hammock.ui.components.InProgressEntry
import app.hammock.ui.components.ListCard
import app.hammock.ui.components.MediaRowCard
import app.hammock.ui.components.MediaTypeNavOrder
import app.hammock.ui.components.MessageState
import app.hammock.ui.components.NameDialog
import app.hammock.ui.components.NewListCard
import app.hammock.ui.components.NowStack
import app.hammock.ui.components.PosterImage
import app.hammock.ui.components.ProgressSummary
import app.hammock.ui.components.ScreenHeader
import app.hammock.ui.components.ScreenSection
import app.hammock.ui.components.SkyScaffold
import app.hammock.ui.components.WithItemMenu
import app.hammock.ui.components.aboutDuration
import app.hammock.ui.components.groupedShape
import app.hammock.ui.components.holdable
import app.hammock.ui.components.labelRes
import app.hammock.ui.components.lines
import app.hammock.ui.components.pluralLabelRes
import app.hammock.ui.components.rememberHeaderCollapse
import app.hammock.ui.components.runtimeText
import app.hammock.ui.components.scoreText
import app.hammock.ui.motion.reduceMotion
import app.hammock.ui.motion.screenReaderOn
import app.hammock.ui.motion.springyClickable
import app.hammock.ui.navigation.LocalFloatingBarInset
import app.hammock.ui.navigation.floatingBarFade
import app.hammock.ui.search.NoticeCard
import app.hammock.ui.search.NoticeKind
import app.hammock.ui.search.ResultRow
import app.hammock.ui.search.SearchField
import app.hammock.ui.search.SearchIdle
import app.hammock.ui.search.SearchListPicker
import app.hammock.ui.search.SearchPhase
import app.hammock.ui.search.SearchResultsContent
import app.hammock.ui.search.SearchUiState
import app.hammock.ui.search.SearchViewModel
import app.hammock.ui.search.SourceNotice
import app.hammock.ui.theme.HammockTheme
import java.time.Instant
import java.time.LocalTime
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

@Composable
fun HomeRoute(
    snackbarHostState: SnackbarHostState,
    scrollToTopSignal: Int,
    onOpenItem: (Long) -> Unit,
    onOpenTitle: (MediaMetadata) -> Unit,
    onOpenLists: () -> Unit,
    onOpenList: (Long) -> Unit,
    onOpenHistory: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    arrival: Arrival? = null,
    onArrived: () -> Unit = {},
    homeViewModel: HomeViewModel = hiltViewModel(),
    searchViewModel: SearchViewModel = hiltViewModel()
) {
    val home by homeViewModel.uiState.collectAsStateWithLifecycle()
    val search by searchViewModel.uiState.collectAsStateWithLifecycle()
    val adding by searchViewModel.addingKeys.collectAsStateWithLifecycle()
    HomeScreen(
        state = home,
        search = search,
        query = searchViewModel.query,
        adding = adding,
        scrollToTopSignal = scrollToTopSignal,
        actions = HomeActions(
            onOpenItem = onOpenItem,
            onOpenTitle = onOpenTitle,
            onOpenLists = onOpenLists,
            onOpenList = onOpenList,
            onCreateList = { homeViewModel.createList(it, onOpenList) },
            onOpenHistory = onOpenHistory,
            onOpenCalendar = onOpenCalendar,
            onOpenSettings = onOpenSettings,
            onQuickStep = homeViewModel::quickStep,
            onBudget = homeViewModel::setBudget,
            onPick = homeViewModel::pickForMe,
            onPickRevealed = homeViewModel::pickRevealed,
            onPopularType = homeViewModel::showPopular,
            onRetryPopular = homeViewModel::retryPopular,
            onAdd = searchViewModel::add,
            onChooseLists = searchViewModel::openListPicker,
            onClearQuery = searchViewModel::clearQuery,
            onRetrySearch = searchViewModel::retry,
            onUseRecent = searchViewModel::useRecent,
            onClearRecent = searchViewModel::clearRecent,
            onRememberQuery = searchViewModel::rememberQuery
        ),
        arrival = arrival,
        onArrived = onArrived
    )
    SearchListPicker(search, searchViewModel)
}

/** Everything Home can ask for, in one place so the screen's signature stays readable. */
data class HomeActions(
    val onOpenItem: (Long) -> Unit = {},
    val onOpenTitle: (MediaMetadata) -> Unit = {},
    val onUseRecent: (String) -> Unit = {},
    val onClearRecent: () -> Unit = {},
    val onRememberQuery: () -> Unit = {},
    val onOpenLists: () -> Unit = {},
    val onOpenList: (Long) -> Unit = {},
    val onCreateList: (String) -> Unit = {},
    val onOpenHistory: () -> Unit = {},
    val onOpenCalendar: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onQuickStep: (MediaItem) -> Unit = {},
    val onBudget: (TimeBudget) -> Unit = {},
    val onPick: () -> Unit = {},
    val onPickRevealed: (Int) -> Unit = {},
    val onPopularType: (MediaType) -> Unit = {},
    val onRetryPopular: () -> Unit = {},
    val onAdd: (ResultRow, Status) -> Unit = { _, _ -> },
    val onChooseLists: (ResultRow) -> Unit = {},
    val onClearQuery: () -> Unit = {},
    val onRetrySearch: () -> Unit = {}
) {
    /** A saved title opens its own page; anything else opens the title's page. */
    fun open(row: ResultRow) {
        onRememberQuery()
        row.libraryId?.let(onOpenItem) ?: onOpenTitle(row.metadata)
    }
}

/**
 * Home: a greeting on the sky with a search across every type, then Now (everything in progress,
 * as the page's feature cards), Tonight (what fits the time you have, and "Pick for me"), your
 * lists, and what's popular this week.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    search: SearchUiState,
    query: TextFieldState,
    actions: HomeActions,
    modifier: Modifier = Modifier,
    adding: Set<MediaKey> = emptySet(),
    scrollToTopSignal: Int = 0,
    arrival: Arrival? = null,
    onArrived: () -> Unit = {}
) {
    val spacing = HammockTheme.spacing
    var fieldFocused by rememberSaveable { mutableStateOf(false) }
    val searching = fieldFocused || query.text.isNotEmpty()
    val focusManager = LocalFocusManager.current
    val searchFocus = remember { FocusRequester() }
    BackHandler(enabled = searching) {
        actions.onClearQuery()
        focusManager.clearFocus()
    }
    val rangePx = with(LocalDensity.current) { HEADER_RANGE.toPx() }
    val collapse = rememberHeaderCollapse(rangePx)
    val listState = rememberLazyListState()
    // Re-selecting the current tab leaves search and goes back to the top of the page. The last
    // signal handled is saved, so coming back to the tab later doesn't repeat it.
    var handledSignal by rememberSaveable { mutableIntStateOf(scrollToTopSignal) }
    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal != handledSignal) {
            handledSignal = scrollToTopSignal
            if (searching) {
                actions.onClearQuery()
                focusManager.clearFocus()
            }
            listState.animateScrollToItem(0)
            collapse.expand()
        }
    }
    // Opened from one of the app icon's shortcuts.
    val latest by rememberUpdatedState(state)
    LaunchedEffect(arrival, state.loading) {
        when {
            arrival == Arrival.Search -> searchFocus.requestFocus()

            arrival == Arrival.Pick && !state.loading -> {
                actions.onPick()
                if (!state.isEmpty) listState.animateScrollToItem(state.tonightIndex)
                if (state.canPick) {
                    snapshotFlow { latest.pick }.first { it != null }
                    listState.scrollToEndOf(state.tonightIndex)
                }
            }

            else -> return@LaunchedEffect
        }
        onArrived()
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
                    title = stringResource(greetingRes()),
                    subtitle = if (state.loading || state.isEmpty) {
                        null
                    } else {
                        homeSummary(state.now.size, state.waitingCount)
                    },
                    collapse = collapse,
                    actions = {
                        ChromeButton(
                            R.drawable.ic_calendar_month,
                            stringResource(R.string.calendar_open),
                            actions.onOpenCalendar
                        )
                        ChromeButton(
                            R.drawable.ic_history,
                            stringResource(R.string.history_title),
                            actions.onOpenHistory
                        )
                        ChromeButton(
                            R.drawable.ic_settings,
                            stringResource(R.string.settings_title),
                            actions.onOpenSettings
                        )
                    }
                )
            }
            SearchField(
                query = query,
                type = null,
                onClear = actions.onClearQuery,
                onFocusChange = { fieldFocused = it },
                focusRequester = searchFocus,
                modifier = Modifier.padding(start = spacing.screenEdge, end = spacing.screenEdge, top = spacing.sm)
            )
        }
    ) {
        when {
            searching && search.phase != SearchPhase.Idle -> SearchResultsContent(
                state = search,
                queryText = query.text.toString(),
                onRetry = actions.onRetrySearch,
                onAdd = actions.onAdd,
                onOpen = { row -> actions.open(row) },
                onChooseLists = actions.onChooseLists
            )

            searching -> SearchIdle(
                recent = search.recent,
                body = stringResource(R.string.home_search_idle_body),
                onPick = actions.onUseRecent,
                onClear = actions.onClearRecent
            )

            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }

            else -> HomeContent(state, adding, listState, actions, onSearch = { searchFocus.requestFocus() })
        }
    }
}

/** Scrolls until the end of item [index] clears the floating bar: that's where a pick lands. */
private suspend fun LazyListState.scrollToEndOf(index: Int) {
    // A pick that was only just made is laid out on the next frame.
    repeat(2) { withFrameNanos {} }
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return
    val hidden = item.offset + item.size - (layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding)
    if (hidden > 0) animateScrollBy(hidden.toFloat())
}

@Composable
private fun HomeContent(
    state: HomeUiState,
    adding: Set<MediaKey>,
    listState: LazyListState,
    actions: HomeActions,
    onSearch: () -> Unit
) {
    val spacing = HammockTheme.spacing
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(top = spacing.sm, bottom = spacing.section + LocalFloatingBarInset.current),
        verticalArrangement = Arrangement.spacedBy(spacing.section),
        modifier = Modifier
            .fillMaxSize()
            .testTag(HomeTestTags.CONTENT)
    ) {
        if (state.isEmpty) {
            item(key = "welcome", contentType = "welcome") {
                MessageState(
                    icon = R.drawable.ic_home_filled,
                    title = stringResource(R.string.home_welcome_title),
                    body = stringResource(R.string.home_welcome_body),
                    actionLabel = stringResource(R.string.home_welcome_action),
                    onAction = onSearch
                )
            }
        }
        if (state.now.isNotEmpty()) {
            item(key = "now", contentType = "now") {
                ScreenSection(
                    title = stringResource(R.string.home_now),
                    index = 0,
                    count = state.now.size.takeIf { it > 1 }
                ) {
                    NowStack(state.now, actions.onOpenItem, actions.onQuickStep)
                }
            }
        }
        if (!state.isEmpty) {
            // Lists sit high on Home, always with a way in, even before you've made one.
            item(key = "lists", contentType = "lists") {
                ScreenSection(
                    title = stringResource(R.string.home_your_lists),
                    index = 1,
                    trailing = {
                        TextButton(onClick = actions.onOpenLists) {
                            Text(stringResource(R.string.home_see_all))
                        }
                    }
                ) {
                    ListsRow(state.lists, actions.onOpenList, actions.onCreateList)
                }
            }
        }
        if (!state.isEmpty) {
            item(key = "tonight", contentType = "tonight") {
                ScreenSection(title = stringResource(R.string.home_tonight), index = 2) {
                    Tonight(state, actions, Modifier.padding(horizontal = spacing.screenEdge))
                }
            }
        }
        item(key = "popular", contentType = "popular") {
            ScreenSection(title = stringResource(R.string.home_popular), index = 3) {
                Popular(state, adding, actions)
            }
        }
    }
}

// region Tonight

/**
 * How long you have, up to three suggestions that fit, and "Pick for me". A pick shuffles through
 * what fits before it lands, so it feels drawn rather than looked up.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Tonight(state: HomeUiState, actions: HomeActions, modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    Column(modifier, verticalArrangement = Arrangement.spacedBy(spacing.gutter)) {
        Text(
            stringResource(R.string.home_tonight_time),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        ChoiceGroup(
            options = TimeBudget.entries,
            selected = state.budget,
            onSelect = actions.onBudget,
            label = { stringResource(it.labelRes()) },
            description = { stringResource(it.descriptionRes()) },
            modifier = Modifier.testTag(HomeTestTags.BUDGET)
        )
        if (state.tonight.isEmpty()) {
            HammockCard {
                Text(
                    stringResource(
                        if (state.waitingCount == 0) R.string.home_tonight_empty else R.string.home_tonight_none_fit
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            GroupedColumn {
                state.tonight.forEachIndexed { index, item ->
                    WithItemMenu(item) { onHold ->
                        MediaRowCard(
                            source = item.source,
                            imageRef = item.imageRef,
                            type = item.type,
                            title = item.title,
                            meta = tonightMeta(item),
                            supporting = tonightSupporting(item),
                            shape = groupedShape(index, state.tonight.size),
                            modifier = Modifier
                                .testTag(HomeTestTags.suggestion(item.id))
                                .holdable({ actions.onOpenItem(item.id) }, onHold, pressedScale = 0.97f)
                        )
                    }
                }
            }
        }
        state.pick?.let { pick ->
            PickCard(
                pick,
                state.pickPool,
                onOpen = { actions.onOpenItem(pick.item.id) },
                onReveal = { actions.onPickRevealed(pick.round) }
            )
        }
        if (state.canPick) {
            Button(
                onClick = actions.onPick,
                contentPadding = ButtonDefaults.MediumContentPadding,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = ButtonDefaults.MediumContainerHeight)
                    .testTag(HomeTestTags.PICK)
            ) {
                Icon(painterResource(R.drawable.ic_casino), contentDescription = null)
                Text(
                    stringResource(if (state.pick == null) R.string.home_pick_for_me else R.string.home_pick_again),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = spacing.sm)
                )
            }
        }
    }
}

/**
 * The pick, on an accent card. Each new pick first flicks through a few things that fit, slowing
 * down, then lands on the pick with a little bounce and a tap of haptics. That plays once: the card
 * is drawn afresh whenever Home comes back or scrolls into view, and then just shows the pick.
 */
@Composable
private fun PickCard(
    pick: TonightPick,
    pool: List<MediaItem>,
    onOpen: () -> Unit,
    onReveal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = HammockTheme.spacing
    // With TalkBack on, the shuffle would read out every title it flicks past: go straight to the pick.
    val still = reduceMotion() || screenReaderOn()
    val haptics = LocalHapticFeedback.current
    var shown by remember { mutableStateOf(pick.item) }
    var settled by remember { mutableStateOf(true) }
    val bounce = remember { Animatable(1f) }
    LaunchedEffect(pick.round) {
        if (pick.revealed) return@LaunchedEffect
        onReveal()
        val others = pool.filter { it.id != pick.item.id }.shuffled(Random(pick.round))
        if (!still && others.isNotEmpty()) {
            settled = false
            repeat(SHUFFLE_STEPS) { step ->
                shown = others[step % others.size]
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                delay(SHUFFLE_START_MS + step * step * SHUFFLE_SLOWDOWN_MS)
            }
        }
        shown = pick.item
        settled = true
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        if (!still) {
            bounce.snapTo(LAND_SCALE)
            bounce.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
        }
    }
    val scheme = MaterialTheme.colorScheme
    val title = shown.title
    val openDescription = stringResource(R.string.home_open_description, pick.item.title)
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
        modifier = modifier
            .graphicsLayer {
                scaleX = bounce.value
                scaleY = bounce.value
            }
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag(HomeTestTags.PICK_CARD)
    ) {
        MediaRowCard(
            source = shown.source,
            imageRef = shown.imageRef,
            type = shown.type,
            title = title,
            meta = if (settled) stringResource(R.string.home_your_pick) else stringResource(R.string.home_picking),
            supporting = tonightMeta(shown),
            color = scheme.primaryContainer,
            modifier = Modifier.springyClickableOpen(enabled = settled, onClick = onOpen)
        ) {
            AnimatedVisibility(settled, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                Button(
                    onClick = onOpen,
                    contentPadding = ButtonDefaults.SmallContentPadding,
                    modifier = Modifier.semantics { contentDescription = openDescription }
                ) { Text(stringResource(R.string.action_open)) }
            }
        }
    }
}

/** "Movie, 1 h 48 min", "TV show, 45 min episodes", "Book, 320 pages" or "Game, about 14 h". */
@Composable
private fun tonightMeta(item: MediaItem): String {
    val type = stringResource(item.type.labelRes())
    val length = when (item.type) {
        MediaType.MOVIE -> item.runtimeMinutes?.let { runtimeText(it) }

        MediaType.TV -> item.runtimeMinutes?.let { stringResource(R.string.home_episode_length, runtimeText(it)) }

        MediaType.BOOK -> item.totalUnits?.let { pluralStringResource(R.plurals.detail_pages, it, it) }

        MediaType.GAME -> item.runtimeMinutes?.let {
            stringResource(R.string.duration_about_inline, aboutDuration(LocalResources.current, it))
        } ?: item.year?.toString()
    }
    return listOfNotNull(type, length).joinToString(", ")
}

/** "2 on the go · 5 waiting", leaving out whichever side is zero. */
@Composable
private fun homeSummary(onTheGo: Int, waiting: Int): String? = when {
    onTheGo > 0 && waiting > 0 -> pluralStringResource(R.plurals.home_summary, onTheGo, onTheGo, waiting)
    onTheGo > 0 -> pluralStringResource(R.plurals.home_summary_on_the_go, onTheGo, onTheGo)
    waiting > 0 -> pluralStringResource(R.plurals.home_summary_waiting, waiting, waiting)
    else -> null
}

/** An episode's length decides tonight; the whole run, on its own line, says how long the show will last you. */
@Composable
private fun tonightSupporting(item: MediaItem): String? {
    if (item.type != MediaType.TV) return null
    val count = item.totalUnits?.takeIf { it > 0 } ?: return null
    val episodes = pluralStringResource(R.plurals.detail_episodes, count, count)
    return item.runtimeMinutes?.let {
        stringResource(R.string.left_with_time, episodes, aboutDuration(LocalResources.current, count * it))
    } ?: episodes
}

private fun TimeBudget.labelRes(): Int = when (this) {
    TimeBudget.ANY -> R.string.home_time_any
    TimeBudget.ONE_HOUR -> R.string.home_time_1h
    TimeBudget.TWO_HOURS -> R.string.home_time_2h
    TimeBudget.THREE_HOURS -> R.string.home_time_3h
}

private fun TimeBudget.descriptionRes(): Int = when (this) {
    TimeBudget.ANY -> R.string.home_time_any_description
    TimeBudget.ONE_HOUR -> R.string.home_time_1h_description
    TimeBudget.TWO_HOURS -> R.string.home_time_2h_description
    TimeBudget.THREE_HOURS -> R.string.home_time_3h_description
}

// endregion

// region Lists and Popular

/** Your lists, then a card of the same size that starts a new one. "See all" is in the header above. */
@Composable
private fun ListsRow(lists: List<MediaListSummary>, onOpenList: (Long) -> Unit, onCreateList: (String) -> Unit) {
    val spacing = HammockTheme.spacing
    var creating by rememberSaveable { mutableStateOf(false) }
    // The new-list card is as tall as the tallest list beside it.
    var tallest by remember { mutableIntStateOf(0) }
    val minHeight = with(LocalDensity.current) { tallest.toDp() }
    BoxWithConstraints {
        // One list and the new-list card share the width evenly; more lists scroll.
        val half = (maxWidth - spacing.screenEdge * 2 - spacing.gutter) / 2
        val width = if (lists.size > 1) LIST_CARD else half.coerceIn(LIST_CARD_MIN, LIST_CARD_MAX)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.gutter),
            contentPadding = PaddingValues(horizontal = spacing.screenEdge)
        ) {
            items(lists, key = { it.list.id }, contentType = { "list" }) { summary ->
                ListCard(
                    summary,
                    onClick = { onOpenList(summary.list.id) },
                    modifier = Modifier
                        .width(width)
                        .onSizeChanged { tallest = maxOf(tallest, it.height) }
                )
            }
            item(key = "new-list", contentType = "new-list") {
                NewListCard(
                    onClick = { creating = true },
                    modifier = Modifier
                        .width(width)
                        .heightIn(min = minHeight)
                )
            }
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

/** A type to choose, then this week's popular titles of that type with a one-tap add. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Popular(state: HomeUiState, adding: Set<MediaKey>, actions: HomeActions) {
    val spacing = HammockTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.gutter)) {
        ChoiceGroup(
            options = MediaTypeNavOrder,
            selected = state.popularType,
            onSelect = actions.onPopularType,
            label = { stringResource(it.pluralLabelRes()) },
            modifier = Modifier
                .padding(horizontal = spacing.screenEdge)
                .testTag(HomeTestTags.POPULAR_TYPES)
        )
        AnimatedContent(
            targetState = state.popular,
            contentKey = { it::class to state.popularType },
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "popular"
        ) { popular ->
            when (popular) {
                PopularState.Loading -> PopularSkeleton(state.popularType)

                is PopularState.Failed -> NoticeCard(
                    SourceNotice(state.popularType.popularSource(), popular.kind),
                    onRetry = actions.onRetryPopular,
                    modifier = Modifier.padding(horizontal = spacing.screenEdge)
                )

                is PopularState.Loaded -> if (popular.rows.isEmpty()) {
                    HammockCard(Modifier.padding(horizontal = spacing.screenEdge)) {
                        Text(
                            stringResource(R.string.home_popular_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.gutter),
                        contentPadding = PaddingValues(horizontal = spacing.screenEdge),
                        modifier = Modifier.testTag(HomeTestTags.POPULAR)
                    ) {
                        items(popular.rows, key = {
                            it.key.id
                        }, contentType = { "tile" }) {
                            PopularTile(
                                row = it,
                                adding = it.key in adding,
                                onAdd = { status -> actions.onAdd(it, status) },
                                onOpen = { actions.open(it) },
                                onChooseLists = { actions.onChooseLists(it) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * A popular title: its poster with an add button in the corner (a tick once it's yours), then
 * the title and year. Tapping adds it, or opens it if you have it; a long press picks lists.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PopularTile(
    row: ResultRow,
    adding: Boolean,
    onAdd: (Status) -> Unit,
    onOpen: () -> Unit,
    onChooseLists: () -> Unit,
    modifier: Modifier = Modifier.width(POPULAR_TILE)
) {
    var choosing by remember { mutableStateOf(false) }
    val addAs = stringResource(R.string.add_as_label)
    val spacing = HammockTheme.spacing
    val meta = row.metadata
    val scheme = MaterialTheme.colorScheme
    val typeLabel = stringResource(meta.type.labelRes())
    val state = if (row.inLibrary) stringResource(R.string.search_in_library) else null
    val score = meta.score?.let { scoreText(it) }
    val spokenScore = score?.let { stringResource(R.string.detail_score_description, it) }
    val description =
        listOfNotNull(meta.title, typeLabel, meta.year?.toString(), spokenScore, state).joinToString(", ")
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
        modifier = modifier
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onOpen,
                onClickLabel = stringResource(R.string.action_open),
                onLongClick = onChooseLists,
                onLongClickLabel = stringResource(R.string.search_choose_lists)
            )
            .semantics(mergeDescendants = true) { contentDescription = description }
            .testTag(HomeTestTags.popular(meta.source, meta.externalId))
    ) {
        Box {
            PosterImage(
                source = meta.source,
                imageRef = meta.imageRef,
                type = meta.type,
                contentDescription = null,
                size = ImageUrls.Size.GRID,
                modifier = Modifier.fillMaxWidth()
            )
            // The corner button is its own 48 dp target: it saves without opening the page.
            val addLabel = stringResource(R.string.home_add_description, meta.title)
            Surface(
                shape = CircleShape,
                color = if (row.inLibrary) scheme.surfaceContainerHighest else scheme.primary,
                contentColor = if (row.inLibrary) scheme.primary else scheme.onPrimary,
                shadowElevation = 3.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(spacing.xs)
                    .size(HammockTheme.tokens.minTouchTarget)
                    .clip(CircleShape)
                    // Once saved, the tick is only a badge: the tile already says "In your library",
                    // so it is not offered to TalkBack as a dead button.
                    .then(
                        if (row.inLibrary) {
                            Modifier.clearAndSetSemantics {}
                        } else {
                            Modifier
                                .combinedClickable(
                                    enabled = !adding,
                                    role = Role.Button,
                                    onLongClick = { choosing = true },
                                    onLongClickLabel = addAs
                                ) { onAdd(Status.WANT) }
                                .semantics { contentDescription = addLabel }
                        }
                    )
                    .padding(BADGE_INSET)
                    .testTag(HomeTestTags.popularAdd(meta.source, meta.externalId))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AnimatedContent(
                        targetState = when {
                            row.inLibrary -> R.drawable.ic_check
                            adding -> 0
                            else -> R.drawable.ic_add
                        },
                        transitionSpec = { scaleIn() + fadeIn() togetherWith scaleOut() + fadeOut() },
                        label = "popular-add"
                    ) { icon ->
                        if (icon == 0) {
                            LoadingIndicator(Modifier.size(POPULAR_BADGE), color = scheme.onPrimary)
                        } else {
                            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
            AddAsMenu(choosing, meta.type, onDismiss = { choosing = false }, onPick = onAdd)
        }
        Text(
            meta.title,
            style = MaterialTheme.typography.titleSmall,
            color = scheme.onSurface,
            maxLines = lines(2),
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = spacing.xs)
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            meta.year?.let {
                Text(it.toString(), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            score?.let {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painterResource(R.drawable.ic_star_filled),
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(SCORE_STAR)
                    )
                    Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
        }
    }
}

private val SCORE_STAR = 14.dp

/** Grey poster shapes while popular titles load. */
@Composable
private fun PopularSkeleton(type: MediaType) {
    val spacing = HammockTheme.spacing
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(spacing.gutter),
        contentPadding = PaddingValues(horizontal = spacing.screenEdge),
        userScrollEnabled = false
    ) {
        items(SKELETON_TILES) {
            Box(
                Modifier
                    .width(POPULAR_TILE)
                    .aspectRatio(if (type == MediaType.GAME) GAME_ASPECT else POSTER_ASPECT)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, HammockTheme.tokens.posterShape)
            )
        }
    }
}

private fun MediaType.popularSource(): Source = when (this) {
    MediaType.MOVIE, MediaType.TV -> Source.TMDB
    MediaType.GAME -> Source.IGDB
    MediaType.BOOK -> Source.OPEN_LIBRARY
}

// endregion

/** Opens a card on tap, with the shared springy press. */
@Composable
private fun Modifier.springyClickableOpen(enabled: Boolean = true, onClick: () -> Unit): Modifier = if (enabled) {
    springyClickable(onClickLabel = stringResource(R.string.action_open), pressedScale = 0.97f, onClick = onClick)
} else {
    this
}

private fun greetingRes(hour: Int = LocalTime.now().hour): Int = when (hour) {
    in MORNING -> R.string.home_greeting_morning
    in AFTERNOON -> R.string.home_greeting_afternoon
    in EVENING -> R.string.home_greeting_evening
    else -> R.string.home_greeting_night
}

private val MORNING = 5..11
private val AFTERNOON = 12..17
private val EVENING = 18..22
private val LIST_CARD = 172.dp
private val LIST_CARD_MIN = 148.dp
private val LIST_CARD_MAX = 220.dp
private val POPULAR_TILE = 124.dp
private val POPULAR_BADGE = 36.dp
private val BADGE_INSET = 6.dp
private const val POSTER_ASPECT = 2f / 3f
private const val GAME_ASPECT = 3f / 4f
private const val SKELETON_TILES = 4
private const val SHUFFLE_STEPS = 9
private const val SHUFFLE_START_MS = 45L
private const val SHUFFLE_SLOWDOWN_MS = 4L
private const val LAND_SCALE = 0.92f

object HomeTestTags {
    const val CONTENT = "home-content"
    const val BUDGET = "home-budget"
    const val PICK = "home-pick"
    const val PICK_CARD = "home-pick-card"
    const val POPULAR = "home-popular"
    const val POPULAR_TYPES = "home-popular-types"
    fun suggestion(id: Long) = "home-suggestion-$id"
    fun popular(source: Source, externalId: String) = "home-popular-$source-$externalId"
    fun popularAdd(source: Source, externalId: String) = "home-popular-add-$source-$externalId"
}

// region Previews

internal object HomePreviewData {
    fun item(
        id: Long,
        title: String,
        type: MediaType,
        status: Status = Status.WANT,
        runtime: Int? = null,
        units: Int? = null
    ) = MediaItem(
        id = id, type = type, source = Source.TMDB, externalId = "$id", title = title, subtitle = null,
        year = 2024, imageRef = null, overview = null, genres = emptyList(), runtimeMinutes = runtime,
        totalUnits = units, releaseDate = null, status = status, rating = null, note = null,
        addedAt = Instant.EPOCH, startedAt = null, finishedAt = null, lastRefreshedAt = Instant.EPOCH
    )

    private val want = listOf(
        item(3, "Dune: Part Two", MediaType.MOVIE, runtime = 166),
        item(4, "Project Hail Mary", MediaType.BOOK, units = 476),
        item(5, "Hades II", MediaType.GAME)
    )

    val full = HomeUiState(
        loading = false,
        now = listOf(
            InProgressEntry(
                item(1, "Severance", MediaType.TV, Status.IN_PROGRESS, runtime = 50),
                ProgressSummary(0.4f, 2, 4, null, null)
            ),
            InProgressEntry(
                item(2, "A Book With A Very Long Title That Wraps", MediaType.BOOK, Status.IN_PROGRESS),
                ProgressSummary(0.1f, null, null, 30, null)
            )
        ),
        waitingCount = 3,
        libraryCount = 5,
        tonight = want,
        pickPool = want,
        lists = listOf(
            MediaListSummary(
                MediaList(1, "Want to", "bookmark", 0, true, Instant.EPOCH),
                3,
                want.map { PosterRef(it.type, null, it.title, it.source) }
            )
        ),
        popular = PopularState.Loaded(
            listOf(
                ResultRow(
                    MediaMetadata(MediaType.MOVIE, Source.TMDB, "9", "Avengers: Doomsday", year = 2026),
                    null,
                    false
                ),
                ResultRow(MediaMetadata(MediaType.MOVIE, Source.TMDB, "3", "Dune: Part Two", year = 2024), 3, false)
            )
        )
    )
}

@Composable
private fun Preview(state: HomeUiState) {
    HammockTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            HomeScreen(
                state = state,
                search = SearchUiState(),
                query = remember { TextFieldState() },
                actions = HomeActions()
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun HomePreview() = Preview(HomePreviewData.full)

@PreviewLightDark
@Composable
private fun HomeEmptyPreview() = Preview(
    HomeUiState(loading = false, popular = PopularState.Failed(NoticeKind.OFFLINE))
)

@Preview(name = "Font scale 200%", fontScale = 2f)
@Composable
private fun HomeLargeFontPreview() = Preview(HomePreviewData.full)

// endregion
