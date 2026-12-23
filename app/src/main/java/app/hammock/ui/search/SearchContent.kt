package app.hammock.ui.search

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hammock.R
import app.hammock.domain.model.GamePlatform
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.ui.components.AddAsMenu
import app.hammock.ui.components.EmptyState
import app.hammock.ui.components.FeatureButton
import app.hammock.ui.components.FeatureCard
import app.hammock.ui.components.FeaturePoster
import app.hammock.ui.components.GroupedGap
import app.hammock.ui.components.ListRow
import app.hammock.ui.components.MediaRowCard
import app.hammock.ui.components.MediaTypeChip
import app.hammock.ui.components.MessageState
import app.hammock.ui.components.OnFeature
import app.hammock.ui.components.Pill
import app.hammock.ui.components.SectionHeader
import app.hammock.ui.components.WithItemMenu
import app.hammock.ui.components.featureHeight
import app.hammock.ui.components.groupedShape
import app.hammock.ui.components.holdable
import app.hammock.ui.components.nameRes
import app.hammock.ui.detail.verbRes
import app.hammock.ui.motion.entrance
import app.hammock.ui.motion.hammockSpring
import app.hammock.ui.motion.reduceMotion
import app.hammock.ui.motion.springyClickable
import app.hammock.ui.navigation.LocalFloatingBarInset
import app.hammock.ui.theme.HammockTheme
import kotlinx.coroutines.flow.filter

/**
 * The search bar for one media type, or for everything when [type] is null. At rest it is a soft pill with a sunset-gradient search
 * badge; when focused it lifts, gains a primary outline, and shows an X at its end that clears the
 * text and closes the search.
 */
@Composable
fun SearchField(
    query: TextFieldState,
    type: MediaType?,
    onClear: () -> Unit,
    onFocusChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() }
) {
    val spacing = HammockTheme.spacing
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val outline by animateColorAsState(if (focused) scheme.primary else scheme.outlineVariant, label = "outline")
    val outlineWidth by animateDpAsState(if (focused) 2.dp else 1.dp, label = "outline-width")
    val lift by animateDpAsState(if (focused) 10.dp else 3.dp, hammockSpring(), label = "lift")
    val hint = stringResource(type?.searchHintRes() ?: R.string.search_hint_all)
    Surface(
        shape = CircleShape,
        color = HammockTheme.cardColor,
        shadowElevation = lift,
        border = BorderStroke(outlineWidth, outline),
        modifier = modifier
            .fillMaxWidth()
            // Grows with large fonts so the two-line hint below is never cut.
            .heightIn(min = SEARCH_HEIGHT)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = SEARCH_HEIGHT)
                .padding(start = spacing.sm, end = spacing.xs)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(SEARCH_BADGE)
                    .background(scheme.primary, CircleShape)
            ) {
                Icon(painterResource(R.drawable.ic_search), contentDescription = null, tint = scheme.onPrimary)
            }
            BasicTextField(
                state = query,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = {
                    keyboard?.hide()
                    focusManager.clearFocus()
                },
                decorator = { field ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.text.isEmpty()) {
                            Text(
                                hint,
                                style = MaterialTheme.typography.bodyLarge,
                                color = scheme.onSurfaceVariant,
                                // With large fonts the hint wraps onto a second line instead of being cut.
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        field()
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = spacing.md)
                    .focusRequester(focusRequester)
                    .onFocusChanged {
                        focused = it.isFocused
                        onFocusChange(it.isFocused)
                    }
                    .semantics { contentDescription = hint }
                    .testTag(SearchTestTags.FIELD)
            )
            AnimatedVisibility(
                visible = focused || query.text.isNotEmpty(),
                enter = scaleIn(hammockSpring()) + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                IconButton(
                    onClick = {
                        onClear()
                        keyboard?.hide()
                        focusManager.clearFocus()
                    }
                ) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.search_close))
                }
            }
        }
    }
}

private val SEARCH_HEIGHT = 60.dp
private val SEARCH_BADGE = 44.dp

fun MediaType.searchHintRes(): Int = when (this) {
    MediaType.MOVIE -> R.string.search_hint_movies
    MediaType.TV -> R.string.search_hint_tv
    MediaType.BOOK -> R.string.search_hint_books
    MediaType.GAME -> R.string.search_hint_games
}

/** What games can be narrowed to while searching. Any of the ones picked will do; none means anything. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlatformFilter(selected: Set<GamePlatform>, onToggle: (GamePlatform) -> Unit, modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        contentPadding = PaddingValues(horizontal = spacing.screenEdge),
        modifier = modifier.testTag(SearchTestTags.PLATFORMS)
    ) {
        items(GamePlatform.entries, key = { it.name }) { platform ->
            ToggleButton(checked = platform in selected, onCheckedChange = { onToggle(platform) }) {
                Text(stringResource(platform.labelRes()), maxLines = 1)
            }
        }
    }
}

private fun GamePlatform.labelRes(): Int = when (this) {
    GamePlatform.PC -> R.string.platform_pc
    GamePlatform.PS5 -> R.string.platform_ps5
    GamePlatform.XBOX -> R.string.platform_xbox
    GamePlatform.SWITCH_2 -> R.string.platform_switch_2
    GamePlatform.SWITCH -> R.string.platform_switch
    GamePlatform.PS4 -> R.string.platform_ps4
    GamePlatform.MOBILE -> R.string.platform_mobile
}

/** "PC, PS5, Xbox": what a game is out on, when the source says. */
@Composable
private fun ResultRow.platformLine(): String? =
    metadata.platforms.sorted().map { stringResource(it.labelRes()) }.joinToString(", ").takeIf(String::isNotEmpty)

/** Search results, loading, offline and no-match states. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchResultsContent(
    state: SearchUiState,
    queryText: String,
    onRetry: () -> Unit,
    onAdd: (ResultRow, Status) -> Unit,
    onOpen: (ResultRow) -> Unit,
    onChooseLists: (ResultRow) -> Unit,
    modifier: Modifier = Modifier
) {
    // With something of yours to show, the list stays: it says below it how the rest is going.
    if (state.mine.isNotEmpty()) {
        ResultsList(state, queryText, onRetry, onAdd, onOpen, onChooseLists, modifier)
        return
    }
    when (state.phase) {
        SearchPhase.Idle -> Unit

        SearchPhase.Offline -> MessageState(
            icon = R.drawable.ic_cloud_off,
            title = stringResource(R.string.search_offline_title),
            body = stringResource(R.string.search_offline_body),
            actionLabel = stringResource(R.string.action_retry),
            onAction = onRetry,
            modifier = modifier
        )

        SearchPhase.NoMatches -> Column(modifier) {
            NoticeList(
                state.notices,
                onRetry,
                Modifier.padding(horizontal = HammockTheme.spacing.screenEdge, vertical = HammockTheme.spacing.sm)
            )
            MessageState(
                icon = R.drawable.ic_search,
                title = stringResource(R.string.search_no_matches_title, queryText.trim()),
                body = stringResource(
                    if (state.platforms.isEmpty()) {
                        R.string.search_no_matches_body
                    } else {
                        R.string.search_no_matches_platform
                    }
                )
            )
        }

        SearchPhase.Loading, SearchPhase.Results -> if (state.rows.isEmpty()) {
            val label = stringResource(R.string.search_loading)
            SkeletonResults(
                modifier
                    .fillMaxSize()
                    .semantics { contentDescription = label }
            )
        } else {
            ResultsList(state, queryText, onRetry, onAdd, onOpen, onChooseLists, modifier)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ResultsList(
    state: SearchUiState,
    queryText: String,
    onRetry: () -> Unit,
    onAdd: (ResultRow, Status) -> Unit,
    onOpen: (ResultRow) -> Unit,
    onChooseLists: (ResultRow) -> Unit,
    modifier: Modifier
) {
    val spacing = HammockTheme.spacing
    val listState = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    // Scrolling the results puts the keyboard away so more results fit.
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.filter { it }.collect {
            keyboard?.hide()
            focusManager.clearFocus()
        }
    }
    val top = state.rows.firstOrNull()
    val rest = state.rows.drop(1)
    val label = stringResource(R.string.search_loading)
    var showAll by rememberSaveable(queryText) { mutableStateOf(false) }
    val mine = if (showAll) state.mine else state.mine.take(MINE_SHOWN)
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag(SearchTestTags.RESULTS),
        // The rows below "More results" are one group; everything else keeps its own space above.
        verticalArrangement = Arrangement.spacedBy(GroupedGap),
        contentPadding = PaddingValues(
            start = spacing.screenEdge,
            end = spacing.screenEdge,
            top = spacing.sm,
            bottom = spacing.section + LocalFloatingBarInset.current
        )
    ) {
        // The list holds on to whatever is at its top, so this stays there while sections come and go below.
        item(key = "start", contentType = "start") { Spacer(Modifier.height(1.dp)) }
        if (mine.isNotEmpty()) {
            item(key = "mine-heading", contentType = "heading") {
                SectionHeader(
                    stringResource(R.string.search_in_library),
                    Modifier.padding(bottom = spacing.sm - GroupedGap),
                    count = state.mine.size.takeIf { it > 1 }
                )
            }
            itemsIndexed(mine, key = { _, hit ->
                "mine-${hit.item.id}"
            }, contentType = { _, _ -> "mine" }) { index, hit ->
                LibraryHitRow(
                    hit,
                    showType = state.mixedTypes,
                    shape = groupedShape(index, mine.size),
                    onOpen = { onOpen(hit.row) },
                    modifier = Modifier.animateItem()
                )
            }
            if (mine.size < state.mine.size) {
                item(key = "mine-more", contentType = "more") {
                    TextButton(onClick = { showAll = true }) {
                        Text(stringResource(R.string.search_show_all, state.mine.size))
                    }
                }
            }
        }
        val gap = if (mine.isNotEmpty()) spacing.section else 0.dp
        if (state.phase == SearchPhase.Offline) {
            item(key = "offline", contentType = "notices") {
                OfflineCard(onRetry, Modifier.padding(top = spacing.gutter))
            }
        }
        if (state.notices.isNotEmpty()) {
            item(key = "notices", contentType = "notices") {
                NoticeList(
                    state.notices,
                    onRetry,
                    Modifier.padding(top = if (mine.isNotEmpty()) spacing.gutter else 0.dp)
                )
            }
        }
        if (top == null) {
            if (state.phase == SearchPhase.Loading) {
                item(key = "looking", contentType = "looking") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = spacing.section)
                            .semantics { contentDescription = label }
                    ) { LoadingIndicator() }
                }
            }
            return@LazyColumn
        }
        item(key = "top-heading", contentType = "heading") {
            SectionHeader(
                stringResource(R.string.search_top_result),
                Modifier.padding(top = if (state.notices.isNotEmpty()) spacing.gutter else gap)
            ) {
                // Still looking: a few more results may join the list.
                AnimatedVisibility(state.phase == SearchPhase.Loading, enter = fadeIn(), exit = fadeOut()) {
                    LoadingIndicator(Modifier.size(28.dp))
                }
            }
        }
        item(key = rowKey(top), contentType = "top") {
            TopResultCard(
                row = top,
                onAdd = { onAdd(top, it) },
                onOpen = { onOpen(top) },
                onChooseLists = { onChooseLists(top) },
                modifier = Modifier
                    .padding(top = spacing.sm)
                    .animateItem()
                    .entrance(0)
            )
        }
        if (rest.isNotEmpty()) {
            item(key = "more", contentType = "heading") {
                SectionHeader(
                    stringResource(R.string.search_more_results),
                    Modifier.padding(top = spacing.section, bottom = spacing.sm - GroupedGap),
                    count = rest.size
                )
            }
        }
        itemsIndexed(rest, key = { _, row -> rowKey(row) }, contentType = { _, _ -> "row" }) { index, row ->
            ResultRowItem(
                row = row,
                showType = state.mixedTypes,
                onAdd = { onAdd(row, it) },
                onOpen = { onOpen(row) },
                onChooseLists = { onChooseLists(row) },
                shape = groupedShape(index, rest.size),
                modifier = Modifier
                    .animateItem()
                    .entrance(index + 1)
            )
        }
    }
}

private fun rowKey(row: ResultRow) = row.key.id

/** One of your own titles: where it stands, and the bit of your note that matched, if that's why it's here. */
@Composable
private fun LibraryHitRow(
    hit: LibraryHit,
    showType: Boolean,
    shape: Shape,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val item = hit.item
    val status = stringResource(
        if (item.status == Status.WANT) R.string.status_want else item.status.verbRes(item.type)
    )
    WithItemMenu(item, modifier) { onHold ->
        MediaRowCard(
            source = item.source,
            imageRef = item.imageRef,
            type = item.type,
            title = item.title,
            meta = listOfNotNull(status, item.year?.toString(), item.subtitle).joinToString(", "),
            supporting = hit.note?.let { stringResource(R.string.search_your_note, it) },
            shape = shape,
            modifier = Modifier
                .holdable(onOpen, onHold, pressedScale = 0.97f)
                .testTag(SearchTestTags.mine(item.id)),
            extra = { if (showType) MediaTypeChip(item.type) }
        )
    }
}

/** Under your own titles when there's no connection: the rest of the search has to wait. */
@Composable
private fun OfflineCard(onRetry: () -> Unit, modifier: Modifier = Modifier) = MessageCard(
    R.drawable.ic_cloud_off,
    stringResource(R.string.search_offline_mine),
    onRetry,
    modifier
)

private const val MINE_SHOWN = 4

/** "2024, Denis Villeneuve": the year and the source's subtitle, when there are any. */
private fun ResultRow.metaLine(): String? =
    listOfNotNull(metadata.year?.toString(), metadata.subtitle).joinToString(", ").takeIf(String::isNotEmpty)

/** Press-to-shrink for a card that also has a long press (springyClickable has only a tap). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.resultClickable(onOpen: () -> Unit, onChooseLists: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) PRESSED_SCALE else 1f, hammockSpring(), label = "press")
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.combinedClickable(
        interactionSource = interaction,
        indication = null,
        onClick = onOpen,
        onClickLabel = stringResource(R.string.action_open),
        onLongClick = onChooseLists,
        onLongClickLabel = stringResource(R.string.search_choose_lists)
    )
}

/** The best match, as the screen's feature card. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TopResultCard(
    row: ResultRow,
    onAdd: (Status) -> Unit,
    onOpen: () -> Unit,
    onChooseLists: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = HammockTheme.spacing
    val meta = row.metadata
    FeatureCard(
        source = meta.source,
        imageRef = meta.imageRef,
        type = meta.type,
        modifier = modifier
            .resultClickable(onOpen, onChooseLists)
            .testTag(SearchTestTags.row(meta.source, meta.externalId))
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .padding(spacing.card),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FeaturePoster(meta.source, meta.imageRef, meta.type)
            Column(
                Modifier
                    .weight(1f)
                    // As tall as the card allows, so the buttons sit at its bottom edge.
                    .heightIn(min = featureHeight() - spacing.card * 2)
                    .padding(start = spacing.lg, top = spacing.xs)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    modifier = Modifier.semantics(mergeDescendants = true) {}
                ) {
                    Text(
                        meta.title,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = OnFeature,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    row.metaLine()?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = OnFeature.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val playedOn = row.platformLine()
                    playedOn?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = OnFeature.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    meta.overview?.takeIf(String::isNotBlank)?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = OnFeature.copy(alpha = 0.75f),
                            maxLines = if (playedOn == null) 2 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AddState(row, onAdd, onFeature = true)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onChooseLists) {
                        Icon(
                            painterResource(R.drawable.ic_more_vert),
                            stringResource(R.string.search_choose_lists_for, meta.title),
                            tint = OnFeature
                        )
                    }
                }
            }
        }
    }
}

/** One search result as a media row card, with the add button and the lists button at the end. */
@Composable
internal fun ResultRowItem(
    row: ResultRow,
    onAdd: (Status) -> Unit,
    onOpen: () -> Unit,
    onChooseLists: () -> Unit,
    modifier: Modifier = Modifier,
    showType: Boolean = false,
    shape: Shape = HammockTheme.tokens.cardShape
) {
    val meta = row.metadata
    MediaRowCard(
        source = meta.source,
        imageRef = meta.imageRef,
        type = meta.type,
        title = meta.title,
        meta = row.metaLine(),
        supporting = meta.overview,
        shape = shape,
        modifier = modifier
            .resultClickable(onOpen, onChooseLists)
            .testTag(SearchTestTags.row(meta.source, meta.externalId)),
        extra = {
            row.platformLine()?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showType) MediaTypeChip(meta.type)
        }
    ) {
        AddState(row, onAdd, onFeature = false)
        // Clear space between the two, so neither is hit by mistake.
        Spacer(Modifier.height(HammockTheme.spacing.sm))
        IconButton(onClick = onChooseLists) {
            Icon(
                painterResource(R.drawable.ic_more_vert),
                stringResource(R.string.search_choose_lists_for, meta.title),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private enum class AddPhase { ADD, ADDING, SAVED }

/**
 * The add control and what it becomes: a + button, a spinner while saving, then a tick. The
 * change pops between states. [onFeature] is for the top result's feature card.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AddState(row: ResultRow, onAdd: (Status) -> Unit, onFeature: Boolean, modifier: Modifier = Modifier) {
    val phase = when {
        row.inLibrary -> AddPhase.SAVED
        row.adding -> AddPhase.ADDING
        else -> AddPhase.ADD
    }
    val scheme = MaterialTheme.colorScheme
    val saved = stringResource(R.string.search_in_library)
    AnimatedContent(
        targetState = phase,
        transitionSpec = {
            (scaleIn(hammockSpring(), initialScale = 0.6f) + fadeIn()) togetherWith
                (scaleOut(targetScale = 0.6f) + fadeOut())
        },
        contentAlignment = if (onFeature) Alignment.CenterStart else Alignment.Center,
        label = "add",
        modifier = modifier
    ) { state ->
        when (state) {
            AddPhase.SAVED -> if (onFeature) {
                Pill(
                    saved,
                    icon = R.drawable.ic_check_circle,
                    container = OnFeature.copy(alpha = 0.18f),
                    content = OnFeature,
                    modifier = Modifier.testTag(SearchTestTags.IN_LIBRARY)
                )
            } else {
                Box(Modifier.size(HammockTheme.tokens.minTouchTarget), contentAlignment = Alignment.Center) {
                    Icon(
                        painterResource(R.drawable.ic_check_circle),
                        contentDescription = saved,
                        tint = scheme.primary,
                        modifier = Modifier.testTag(SearchTestTags.IN_LIBRARY)
                    )
                }
            }

            AddPhase.ADDING -> Box(
                Modifier.size(HammockTheme.tokens.minTouchTarget),
                contentAlignment = Alignment.Center
            ) {
                LoadingIndicator(Modifier.size(32.dp), color = if (onFeature) OnFeature else scheme.primary)
            }

            AddPhase.ADD -> Box {
                var choosing by remember { mutableStateOf(false) }
                val addAs = stringResource(R.string.add_as_label)
                if (onFeature) {
                    FeatureButton(
                        text = stringResource(R.string.search_want_to),
                        icon = R.drawable.ic_add,
                        description = stringResource(R.string.search_add_title, row.metadata.title),
                        onClick = { onAdd(Status.WANT) },
                        tag = SearchTestTags.ADD,
                        onLongClick = { choosing = true },
                        onLongClickLabel = addAs
                    )
                } else {
                    // A plain + that also takes a long press, to add straight in as watching or watched.
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(HammockTheme.tokens.minTouchTarget)
                            .clip(CircleShape)
                            .springyClickable(
                                onClickLabel = stringResource(R.string.search_add_title, row.metadata.title),
                                pressedScale = 0.88f,
                                ripple = true,
                                onLongClick = { choosing = true },
                                onLongClickLabel = addAs
                            ) { onAdd(Status.WANT) }
                            .testTag(SearchTestTags.ADD)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(ADD_BUTTON)
                                .background(scheme.primaryContainer, CircleShape)
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_add),
                                stringResource(R.string.search_add_title, row.metadata.title),
                                tint = scheme.onPrimaryContainer
                            )
                        }
                    }
                }
                AddAsMenu(choosing, row.metadata.type, onDismiss = { choosing = false }, onPick = onAdd)
            }
        }
    }
}

/** Stand-ins for the results while the first answer is on its way, with a light sweeping across. */
@Composable
private fun SkeletonResults(modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    val sweep = rememberInfiniteTransition(label = "skeleton")
    val still = reduceMotion()
    val x by sweep.animateFloat(
        initialValue = -1f,
        targetValue = if (still) -1f else 2f,
        animationSpec = infiniteRepeatable(tween(SHEEN_MS, easing = LinearEasing)),
        label = "skeleton-x"
    )
    val block = MaterialTheme.colorScheme.surfaceContainerHigh
    val light = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.6f)
    // The light only lands on the shapes themselves (SrcAtop), so their rounded corners and the
    // gaps between them stay clear.
    val sheen = Modifier
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val start = size.width * x
            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, light, Color.Transparent),
                    start = Offset(start - size.width * 0.4f, 0f),
                    end = Offset(start, size.height)
                ),
                blendMode = BlendMode.SrcAtop
            )
        }
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.gutter),
        modifier = modifier
            .padding(start = spacing.screenEdge, end = spacing.screenEdge, top = spacing.sm)
            .then(sheen)
    ) {
        SkeletonBar(0.35f, SKELETON_HEADING, block)
        Box(
            Modifier
                .fillMaxWidth()
                .height(featureHeight())
                .background(block, HammockTheme.tokens.featureShape)
        )
        SkeletonBar(0.45f, SKELETON_HEADING, block, Modifier.padding(top = spacing.section - spacing.gutter))
        repeat(SKELETON_ROWS) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HammockTheme.cardColor, HammockTheme.tokens.cardShape)
                    .padding(spacing.md)
            ) {
                Box(
                    Modifier
                        .width(SKELETON_POSTER)
                        .height(SKELETON_POSTER * 1.5f)
                        .background(block, HammockTheme.tokens.posterShape)
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = spacing.md)
                ) {
                    SkeletonBar(0.7f, 16.dp, block)
                    SkeletonBar(0.4f, 12.dp, block)
                    SkeletonBar(0.9f, 12.dp, block)
                }
            }
        }
    }
}

@Composable
private fun SkeletonBar(fraction: Float, height: Dp, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth(fraction)
            .height(height)
            .background(color, CircleShape)
    )
}

private val SKELETON_POSTER = 64.dp
private val SKELETON_HEADING = 24.dp
private const val PRESSED_SCALE = 0.97f
private const val SHEEN_MS = 1_300
private const val SKELETON_ROWS = 5

@Composable
private fun NoticeList(notices: List<SourceNotice>, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    if (notices.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(HammockTheme.spacing.gutter), modifier = modifier) {
        notices.forEach { NoticeCard(it, onRetry) }
    }
}

/** A source that couldn't answer, as a plain card with a way to try again. */
@Composable
internal fun NoticeCard(notice: SourceNotice, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val source = stringResource(notice.source.nameRes())
    val (icon, text) = when (notice.kind) {
        NoticeKind.OFFLINE -> R.drawable.ic_cloud_off to stringResource(R.string.notice_offline, source)
        NoticeKind.RATE_LIMITED -> R.drawable.ic_refresh to stringResource(R.string.notice_rate_limited, source)
        NoticeKind.NOT_SET_UP -> R.drawable.ic_key to stringResource(R.string.notice_not_set_up, source)
        NoticeKind.UNAVAILABLE -> R.drawable.ic_error to stringResource(R.string.notice_unavailable, source)
    }
    MessageCard(icon, text, onRetry.takeIf { notice.kind != NoticeKind.NOT_SET_UP }, modifier)
}

@Composable
private fun MessageCard(@DrawableRes icon: Int, text: String, onRetry: (() -> Unit)?, modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .background(HammockTheme.cardColor, HammockTheme.tokens.cardShape)
            .padding(start = spacing.card, end = spacing.sm, top = spacing.sm, bottom = spacing.sm)
    ) {
        Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = spacing.md)
        )
        if (onRetry != null) {
            TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
        }
    }
}

object SearchTestTags {
    const val RECENT = "search-recent"
    const val FIELD = "search-field"
    const val PLATFORMS = "search-platforms"
    const val RESULTS = "search-results"
    const val ADD = "search-add"
    const val IN_LIBRARY = "search-in-library"
    fun row(source: Source, externalId: String) = "search-row-$source-$externalId"
    fun mine(id: Long) = "search-mine-$id"
}

/**
 * What search shows before you type: your recent searches to pick up again (tap one to run it,
 * or clear them all), or, with none yet, a short invitation to search.
 */
@Composable
fun SearchIdle(
    recent: List<String>,
    body: String,
    onPick: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = HammockTheme.spacing
    if (recent.isEmpty()) {
        EmptyState(
            icon = R.drawable.ic_search,
            title = stringResource(R.string.search_idle_title),
            body = body,
            modifier = modifier.padding(top = spacing.lg)
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(
            start = spacing.screenEdge,
            end = spacing.screenEdge,
            top = spacing.sm,
            bottom = spacing.section + LocalFloatingBarInset.current
        ),
        verticalArrangement = Arrangement.spacedBy(GroupedGap),
        modifier = modifier
            .fillMaxSize()
            .testTag(SearchTestTags.RECENT)
    ) {
        item(key = "recent-heading", contentType = "heading") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = spacing.sm)) {
                SectionHeader(stringResource(R.string.search_recent), Modifier.weight(1f))
                TextButton(onClick = onClear) { Text(stringResource(R.string.search_recent_clear)) }
            }
        }
        itemsIndexed(recent, key = { _, it -> it }, contentType = { _, _ -> "recent" }) { index, text ->
            ListRow(
                title = text,
                icon = R.drawable.ic_history,
                shape = groupedShape(index, recent.size),
                onClickLabel = stringResource(R.string.search_recent_run),
                onClick = { onPick(text) }
            )
        }
    }
}

private val ADD_BUTTON = 40.dp
