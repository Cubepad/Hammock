package app.hammock.ui.detail

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hammock.R
import app.hammock.data.remote.ImageUrls
import app.hammock.domain.model.Maker
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Progress
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.model.TvEpisode
import app.hammock.domain.rules.EpisodeRef
import app.hammock.ui.components.CardTitle
import app.hammock.ui.components.ChoiceGroup
import app.hammock.ui.components.ChromeButton
import app.hammock.ui.components.EpisodeStrip
import app.hammock.ui.components.GroupedColumn
import app.hammock.ui.components.HammockCard
import app.hammock.ui.components.KeepsakeArt
import app.hammock.ui.components.KeepsakeStamp
import app.hammock.ui.components.KeepsakeTicketShape
import app.hammock.ui.components.ListPickerSheet
import app.hammock.ui.components.ListRow
import app.hammock.ui.components.MediaTypeChip
import app.hammock.ui.components.Pill
import app.hammock.ui.components.PosterImage
import app.hammock.ui.components.ScreenSection
import app.hammock.ui.components.Ticket
import app.hammock.ui.components.aboutDuration
import app.hammock.ui.components.groupedShape
import app.hammock.ui.components.keepsakeStamp
import app.hammock.ui.components.nameRes
import app.hammock.ui.components.releaseLabel
import app.hammock.ui.components.scoreText
import app.hammock.ui.motion.entrance
import app.hammock.ui.motion.hammockSpring
import app.hammock.ui.motion.reduceMotion
import app.hammock.ui.motion.springyClickable
import app.hammock.ui.theme.HammockTheme
import coil3.compose.AsyncImage
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.delay

/** Callbacks from the detail screen; one object keeps the composables' signatures readable. */
interface ItemDetailActions {
    fun setStatus(status: Status)
    fun rate(stars: Int)
    fun advanceEpisode()
    fun setEpisodeWatched(season: Int, episode: Int, watched: Boolean)
    fun markWatchedThrough(season: Int, episode: Int)
    fun setSeasonWatched(season: Int, watched: Boolean)
    fun setShowStills(show: Boolean)
    fun loadStills(season: Int)
    fun syncEpisodes()
    fun setPage(page: Int)

    fun stepPage(delta: Int)
    fun setPercent(percent: Int)

    /** Turns a game's percent off or back on. */
    fun setEndless(endless: Boolean)
    fun setMovieWatched(watched: Boolean)
    fun setFinishedDate(date: LocalDate)
    fun editLists()
    fun refresh()
    fun remove()
}

private class ViewModelActions(private val vm: ItemDetailViewModel) : ItemDetailActions {
    override fun setStatus(status: Status) = vm.setStatus(status)
    override fun rate(stars: Int) = vm.rate(stars)
    override fun advanceEpisode() = vm.advanceEpisode()
    override fun setEpisodeWatched(
        season: Int,
        episode: Int,
        watched: Boolean
    ) = vm.setEpisodeWatched(season, episode, watched)
    override fun markWatchedThrough(season: Int, episode: Int) = vm.markWatchedThrough(season, episode)
    override fun setSeasonWatched(season: Int, watched: Boolean) = vm.setSeasonWatched(season, watched)
    override fun setShowStills(show: Boolean) = vm.setShowStills(show)
    override fun loadStills(season: Int) = vm.loadStills(season)
    override fun syncEpisodes() = vm.syncEpisodes()
    override fun setPage(page: Int) = vm.setPage(page)

    override fun stepPage(delta: Int) = vm.stepPage(delta)
    override fun setPercent(percent: Int) = vm.setPercent(percent)
    override fun setEndless(endless: Boolean) {
        vm.setEndless(endless)
    }
    override fun setMovieWatched(watched: Boolean) = vm.setMovieWatched(watched)
    override fun setFinishedDate(date: LocalDate) = vm.setFinishedDate(date)
    override fun editLists() = vm.openListPicker()
    override fun refresh() = vm.refresh()
    override fun remove() = vm.remove()
}

@Composable
fun ItemDetailRoute(
    onBack: () -> Unit,
    extras: TitleExtrasUi = TitleExtrasUi(),
    viewModel: ItemDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actions = remember(viewModel) { ViewModelActions(viewModel) }
    LaunchedEffect(viewModel) { viewModel.eventFlow.collect { if (it == DetailEvent.Removed) onBack() } }
    LaunchedEffect(state.gone) { if (state.gone) onBack() }
    ItemDetailScreen(state, actions, viewModel.note, viewModel.milestoneNote, onBack, extras = extras)
    state.listPicker?.let { picker ->
        ListPickerSheet(
            state = picker,
            onToggle = viewModel::toggleList,
            onCreateList = viewModel::createList,
            onSave = viewModel::saveListPicker,
            onDismiss = viewModel::dismissListPicker
        )
    }
}

/**
 * Item detail. The screen takes its accent colours from the poster (falling back to Hammock's
 * own scheme), so each item feels like its own place. The poster itself is the backdrop: blurred,
 * drifting slower than the page, with the sharp poster floating on top and tipping back as you
 * scroll.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ItemDetailScreen(
    state: ItemDetailUiState,
    actions: ItemDetailActions,
    note: TextFieldState,
    milestoneNote: TextFieldState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    extras: TitleExtrasUi = TitleExtrasUi()
) {
    val item = state.item
    val scheme = rememberPosterColorScheme(item?.source ?: Source.TMDB, item?.imageRef)
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        val listState = rememberLazyListState()
        val tracker = remember { HeroTitleTracker() }
        val finish = rememberFinishMoment(item?.status)
        Box(
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (item == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
            } else {
                DetailContent(state, item, actions, note, milestoneNote, listState, tracker, finish, extras)
            }
            DetailTopBar(
                title = item?.title,
                // The title joins the bar once the hero's own title reaches it.
                solid = rememberBarSolid(listState, tracker),
                tracker = tracker,
                onBack = onBack,
                onRefresh = actions::refresh,
                onRemove = actions::remove
            )
        }
        if (item != null && item.status == Status.FINISHED && finish.sheetOpen) {
            FinishSheet(
                item = item,
                justFinished = finish.fresh,
                onRate = actions::rate,
                onDate = actions::setFinishedDate,
                onDismiss = finish::close,
                extras = extras
            )
        }
    }
}

/**
 * The finish moment: when the item becomes finished while you're on its page, the stamp presses
 * on with a tap of haptics and, a beat later, the sheet asks for stars and the day. Tapping the
 * stamp opens the same sheet to change them.
 */
@Stable
internal class FinishMoment {
    /**
     * Set while composing, the moment the status turns finished, so a stamp appearing in that same
     * pass starts lifted and presses on rather than flashing in. Plain fields: nothing redraws on them.
     */
    var armed = false
    var sheetDue = false
    var lastSeen: Status? = null
    var sheetOpen by mutableStateOf(false)

    /** True when the sheet follows a finish just now, rather than a tap on the stamp. */
    var fresh by mutableStateOf(false)

    fun edit() {
        fresh = false
        sheetOpen = true
    }

    fun close() {
        sheetOpen = false
    }
}

@Composable
private fun rememberFinishMoment(status: Status?): FinishMoment {
    val moment = remember { FinishMoment() }
    val haptics = LocalHapticFeedback.current
    val before = moment.lastSeen
    if (status != before) {
        moment.armed = before != null && before != Status.FINISHED && status == Status.FINISHED
        moment.sheetDue = moment.armed
        moment.lastSeen = status
    }
    LaunchedEffect(status) {
        if (status != Status.FINISHED) {
            moment.close()
            return@LaunchedEffect
        }
        if (moment.sheetDue) {
            moment.sheetDue = false
            delay(STAMP_LAND_MS)
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            delay(SHEET_DELAY_MS)
            moment.fresh = true
            moment.sheetOpen = true
        }
    }
    return moment
}

/** Back at the start and, for saved items, a menu at the end; solid once the hero scrolls away. */
@Composable
internal fun DetailTopBar(
    title: String?,
    solid: Boolean,
    onBack: () -> Unit,
    tracker: HeroTitleTracker? = null,
    onRefresh: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null
) {
    val spacing = HammockTheme.spacing
    val barColor by animateColorAsState(
        if (solid) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent,
        label = "bar"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { tracker?.barBottom = it.boundsInRoot().bottom }
            .background(barColor)
            .statusBarsPadding()
            .padding(horizontal = spacing.sm, vertical = spacing.xs)
    ) {
        RoundButton(R.drawable.ic_arrow_back, stringResource(R.string.action_back), solid, onBack)
        AnimatedVisibility(
            visible = solid && title != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.weight(1f)
        ) {
            Text(
                title.orEmpty(),
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = spacing.sm)
            )
        }
        if (!solid || title == null) Spacer(Modifier.weight(1f))
        if (onRefresh != null && onRemove != null) {
            DetailMenu(solid, onRefresh, onRemove)
        }
    }
}

@Composable
private fun DetailMenu(solid: Boolean, onRefresh: () -> Unit, onRemove: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        RoundButton(R.drawable.ic_more_vert, stringResource(R.string.detail_more_actions), solid) {
            menuOpen = true
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.detail_refresh)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_sync), null) },
                onClick = {
                    menuOpen = false
                    onRefresh()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.detail_remove)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_delete), null) },
                onClick = {
                    menuOpen = false
                    onRemove()
                }
            )
        }
    }
}

/** An icon button that keeps a soft round backing while it floats over the poster. */
@Composable
private fun RoundButton(icon: Int, label: String, solid: Boolean, onClick: () -> Unit) {
    val backing by animateColorAsState(
        if (solid) Color.Transparent else HammockTheme.cardColor.copy(alpha = 0.9f),
        label = "backing"
    )
    ChromeButton(icon, label, onClick, container = backing)
}

/**
 * Where the hero's title and the top bar are on screen, so the bar turns solid (and takes the title)
 * exactly when the hero title would slide under it, and the hero title fades on its way there.
 */
@Stable
internal class HeroTitleTracker {
    var barBottom by mutableFloatStateOf(0f)
    var titleTop by mutableFloatStateOf(Float.POSITIVE_INFINITY)
    var titleBottom by mutableFloatStateOf(Float.POSITIVE_INFINITY)
}

@Composable
internal fun rememberBarSolid(listState: LazyListState, tracker: HeroTitleTracker): Boolean {
    val solid by remember(listState, tracker) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 ||
                (tracker.barBottom > 0f && tracker.titleBottom <= tracker.barBottom)
        }
    }
    return solid
}

@Composable
private fun DetailContent(
    state: ItemDetailUiState,
    item: MediaItem,
    actions: ItemDetailActions,
    note: TextFieldState,
    milestoneNote: TextFieldState,
    listState: LazyListState,
    tracker: HeroTitleTracker,
    finish: FinishMoment,
    extras: TitleExtrasUi
) {
    val spacing = HammockTheme.spacing
    val edge = Modifier.padding(horizontal = spacing.screenEdge)
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + spacing.section
        ),
        verticalArrangement = Arrangement.spacedBy(spacing.xl),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "hero") { Hero(item.heroInfo(extras.state.score), listState, tracker, finish, extras) }
        item(key = "actions") { DetailActions(state, item, actions, edge.entrance(1)) }
        if (!item.overview.isNullOrBlank()) {
            item(key = "about") { Overview(item.overview, item.source, edge.entrance(2)) }
        }
        when (item.type) {
            MediaType.TV -> item(key = "tv") { TvProgressCard(state, actions, edge.entrance(3)) }

            MediaType.BOOK -> item(key = "book") {
                BookProgressCard(item, state.progress, actions::setPage, actions::stepPage, edge.entrance(3))
            }

            MediaType.GAME -> item(key = "game") {
                GameProgressCard(
                    state.progress,
                    milestoneNote,
                    actions::setPercent,
                    actions::setEndless,
                    edge.entrance(3)
                )
            }

            MediaType.MOVIE -> Unit
        }
        if (item.status == Status.FINISHED) {
            item(key = "rating") { RatingCard(item.rating, actions::rate, edge.entrance(4)) }
            extras.state.next?.let { next ->
                item(key = "next") {
                    ScreenSection(title = stringResource(R.string.detail_next_in_series), index = 5) {
                        NextInSeries(extras, next, edge)
                    }
                }
            }
        }
        item(key = "yours") { YourRows(state, note, actions::editLists, edge.entrance(5)) }
        if (extras.state.similar.isNotEmpty()) {
            item(key = "similar") { MoreLikeThis(extras, index = 6) }
        }
    }
}

/** What the hero shows: the same for a saved item and for a title you are only looking at. */
internal data class HeroInfo(
    val source: Source,
    val imageRef: String?,
    val type: MediaType,
    val title: String,
    val subtitle: String?,
    val year: Int?,
    val runtimeMinutes: Int?,
    val totalUnits: Int?,
    val genres: List<String> = emptyList(),
    /** Null for a title that isn't saved. */
    val status: Status? = null,
    val finishedAt: Instant? = null,
    val releaseDate: LocalDate? = null,
    /** The audience score on TMDB, out of 10. */
    val score: Double? = null
)

internal fun MediaItem.heroInfo(score: Double? = null) =
    HeroInfo(
        source, imageRef, type, title, subtitle, year, runtimeMinutes, totalUnits, genres, status, finishedAt,
        releaseDate, score
    )

internal fun MediaMetadata.heroInfo() =
    HeroInfo(
        source, imageRef, type, title, subtitle, year, runtimeMinutes, totalUnits, genres,
        releaseDate = releaseDate,
        score = score
    )

/**
 * Hero moment. The blurred poster fills the top and moves at half the scroll speed; the sharp
 * poster floats with a glow in the poster's own colour and eases smaller as it leaves.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Hero(
    item: HeroInfo,
    listState: LazyListState,
    tracker: HeroTitleTracker? = null,
    finish: FinishMoment? = null,
    extras: TitleExtrasUi = TitleExtrasUi()
) {
    val spacing = HammockTheme.spacing
    val background = MaterialTheme.colorScheme.background
    val glow = MaterialTheme.colorScheme.primary
    val still = reduceMotion()
    // How far the hero has scrolled, read only while drawing.
    val scrolled = {
        if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset.toFloat() else 2000f
    }
    Box(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                // A touch shorter than the gradient above it, so no sliver of the blurred poster
                // can peek out below the fade while the page is scaled by predictive back.
                .height(BACKDROP_HEIGHT - BACKDROP_TUCK)
                .clipToBounds()
        ) {
            PosterImage(
                source = item.source,
                imageRef = item.imageRef,
                type = item.type,
                contentDescription = null,
                size = ImageUrls.Size.GRID,
                keepAspectRatio = false,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = if (still) 0f else scrolled() * 0.5f
                        scaleX = BACKDROP_ZOOM
                        scaleY = BACKDROP_ZOOM
                        alpha = BACKDROP_ALPHA
                    }
                    .blur(BACKDROP_BLUR)
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(BACKDROP_HEIGHT)
                .background(
                    Brush.verticalGradient(
                        0f to background.copy(alpha = 0.1f),
                        0.55f to background.copy(alpha = 0.35f),
                        0.94f to background,
                        1f to background
                    )
                )
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = HERO_TOP_GAP, start = spacing.screenEdge, end = spacing.screenEdge)
        ) {
            val stamp = keepsakeStamp(item.type, item.status, item.finishedAt)
            val posterDescription = listOfNotNull(stringResource(R.string.detail_poster_of, item.title), stamp)
                .joinToString(", ")
            val keepsakeModifier = Modifier
                .width(HERO_POSTER)
                .graphicsLayer {
                    // Fade each drawing on its own: a faded layer would be cut to the cover's
                    // bounds and slice off the stamp hanging over its corner, and the glow.
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    if (!still) {
                        val t = (scrolled() / size.height).coerceIn(0f, 1f)
                        val s = 1f - LEAVE_SHRINK * t
                        scaleX = s
                        scaleY = s
                        alpha = 1f - LEAVE_FADE * t
                    }
                }
            // The title as its keepsake: a ticket, a book, a case or a box set, stamped once finished.
            if (item.type == MediaType.MOVIE) {
                Ticket(
                    source = item.source,
                    imageRef = item.imageRef,
                    size = ImageUrls.Size.DETAIL,
                    contentDescription = posterDescription,
                    stubPadding = PaddingValues(horizontal = spacing.lg, vertical = spacing.md),
                    modifier = keepsakeModifier
                        .shadow(28.dp, KeepsakeTicketShape, clip = false, ambientColor = glow, spotColor = glow)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (stamp != null) {
                            HeroStamp(stamp, finish)
                        } else {
                            Text(
                                stringResource(R.string.keepsake_admit_one),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        lengthLabel(item)?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                Box(keepsakeModifier) {
                    KeepsakeArt(
                        type = item.type,
                        source = item.source,
                        imageRef = item.imageRef,
                        size = ImageUrls.Size.DETAIL,
                        contentDescription = posterDescription,
                        reading = item.status == Status.IN_PROGRESS,
                        glow = glow
                    )
                    if (stamp != null) {
                        // Hung over the cover's bottom corner, clear of the title and author printed on it.
                        HeroStamp(
                            stamp,
                            finish,
                            onImage = true,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .offset(x = -spacing.md, y = spacing.md)
                        )
                    }
                }
            }
            Spacer(Modifier.height(spacing.xl))
            // On a poster-coloured page the chip joins the poster's palette.
            MediaTypeChip(
                item.type,
                container = MaterialTheme.colorScheme.secondaryContainer,
                content = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Text(
                item.title,
                style = MaterialTheme.typography.headlineLargeEmphasized,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(top = spacing.sm)
                    .onGloballyPositioned {
                        if (tracker != null) {
                            val bounds = it.boundsInRoot()
                            tracker.titleTop = bounds.top
                            tracker.titleBottom = bounds.bottom
                        }
                    }
                    .graphicsLayer {
                        // Fades and lifts away as it nears the top bar, so the two never overlap.
                        if (tracker != null && tracker.barBottom > 0f) {
                            val gap = tracker.titleTop - tracker.barBottom
                            val t = (gap / TITLE_FADE_RANGE.toPx()).coerceIn(0f, 1f)
                            alpha = t
                            translationY = (1f - t) * -TITLE_LIFT.toPx()
                        }
                    }
                    .semantics { heading() }
            )
            val linked = item.type == MediaType.MOVIE || item.type == MediaType.TV
            if (linked) {
                MakerLinks(item.subtitle, extras.state.makers) { extras.onOpenMaker(it, item.type) }
            } else {
                item.subtitle?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = spacing.xs)
                    )
                }
            }
            // Not out yet: the release date leads, in the accent, in place of the year.
            val release = releaseLabel(item.releaseDate, full = true)
            val facts = listOfNotNull(item.year?.toString().takeIf { release == null }, lengthLabel(item)) +
                item.genres.take(HERO_GENRES)
            if (facts.isNotEmpty() || release != null || item.score != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    // The links above already leave a gap: their touch targets are taller than their text.
                    modifier = Modifier.padding(top = if (linked && item.subtitle != null) 0.dp else spacing.md)
                ) {
                    release?.let {
                        Pill(
                            it,
                            icon = R.drawable.ic_schedule,
                            container = MaterialTheme.colorScheme.primaryContainer,
                            content = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    // The score comes from the network after the page opens, so it slips in.
                    AnimatedVisibility(
                        visible = item.score != null,
                        enter = fadeIn() + expandHorizontally(hammockSpring())
                    ) {
                        item.score?.let { ScorePill(it) }
                    }
                    facts.forEach { fact -> Pill(fact) }
                }
            }
            Spacer(Modifier.height(spacing.lg))
        }
    }
}

/**
 * Who made a movie or show. The saved [name] is there from the start; once the makers have loaded
 * it becomes a link to everything of theirs, and a show's studio joins its network.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MakerLinks(name: String?, makers: List<Maker>, onOpen: (Maker) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(HammockTheme.spacing.lg, Alignment.CenterHorizontally),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        val first = makers.firstOrNull()
        (first?.name ?: name)?.let { MakerLink(it, first, onOpen) }
        makers.drop(1).forEach { maker ->
            key(maker) {
                var shown by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { shown = true }
                AnimatedVisibility(visible = shown, enter = fadeIn() + expandHorizontally(hammockSpring())) {
                    MakerLink(maker.name, maker, onOpen)
                }
            }
        }
    }
}

/** One maker: plain text until there is somewhere to go, then in the accent with a chevron. */
@Composable
private fun MakerLink(name: String, maker: Maker?, onOpen: (Maker) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val color by animateColorAsState(if (maker != null) scheme.primary else scheme.onSurfaceVariant, label = "maker")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .heightIn(min = HammockTheme.tokens.minTouchTarget)
            .then(
                if (maker != null) {
                    Modifier.springyClickable(onClickLabel = stringResource(R.string.studio_open)) { onOpen(maker) }
                } else {
                    Modifier
                }
            )
    ) {
        Text(
            name,
            style = MaterialTheme.typography.titleMedium,
            color = color,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f, fill = false)
        )
        AnimatedVisibility(visible = maker != null, enter = fadeIn() + expandHorizontally(hammockSpring())) {
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(MAKER_CHEVRON)
            )
        }
    }
}

private val MAKER_CHEVRON = 20.dp

/** The audience score, named as TMDB's and out of 10, so it never reads as your own star rating. */
@Composable
private fun ScorePill(score: Double) {
    val text = scoreText(score)
    val spoken = stringResource(R.string.detail_score_description, text)
    Pill(
        stringResource(R.string.detail_score, text),
        icon = R.drawable.ic_star_filled,
        modifier = Modifier.clearAndSetSemantics { contentDescription = spoken }
    )
}

@Composable
private fun lengthLabel(item: HeroInfo): String? = when (item.type) {
    MediaType.MOVIE -> item.runtimeMinutes?.let { runtimeLabel(it) }

    MediaType.TV -> item.totalUnits?.let { pluralStringResource(R.plurals.detail_episodes, it, it) }

    MediaType.BOOK -> item.totalUnits?.let { pluralStringResource(R.plurals.detail_pages, it, it) }

    MediaType.GAME -> item.runtimeMinutes?.let {
        stringResource(R.string.duration_about, aboutDuration(LocalResources.current, it))
    }
}

@Composable
private fun runtimeLabel(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return if (hours >
        0
    ) {
        stringResource(R.string.detail_runtime_hm, hours, rest)
    } else {
        stringResource(R.string.detail_runtime_m, rest)
    }
}

/**
 * The item's next step as one big button (start it, tick off the next episode, mark it done), with
 * the status beside it as a button that opens the four statuses. Once it's done, the status alone.
 */
@Composable
private fun DetailActions(
    state: ItemDetailUiState,
    item: MediaItem,
    actions: ItemDetailActions,
    modifier: Modifier = Modifier
) {
    val spacing = HammockTheme.spacing
    val next = nextStep(state, item, actions)
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
    ) {
        if (next != null) {
            Button(
                onClick = next.onClick,
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = ACTION_HEIGHT)
            ) {
                Icon(painterResource(next.icon), null, Modifier.size(ButtonDefaults.IconSize))
                Text(
                    next.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = ButtonDefaults.IconSpacing)
                )
            }
        }
        StatusMenu(
            item,
            actions::setStatus,
            fill = next == null,
            modifier = Modifier
                .then(if (next == null) Modifier.weight(1f) else Modifier)
                .heightIn(min = ACTION_HEIGHT)
        )
    }
}

private class NextStep(val label: String, val icon: Int, val onClick: () -> Unit)

@Composable
private fun nextStep(state: ItemDetailUiState, item: MediaItem, actions: ItemDetailActions): NextStep? {
    val episode = state.nextEpisode
    return when {
        item.status == Status.FINISHED -> null

        item.type == MediaType.MOVIE -> NextStep(
            stringResource(R.string.detail_mark_watched),
            R.drawable.ic_visibility
        ) { actions.setMovieWatched(true) }

        item.status != Status.IN_PROGRESS -> NextStep(
            stringResource(
                when (item.type) {
                    MediaType.BOOK -> R.string.detail_start_reading
                    MediaType.GAME -> R.string.detail_start_playing
                    else -> R.string.detail_start_watching
                }
            ),
            R.drawable.ic_add
        ) { actions.setStatus(Status.IN_PROGRESS) }

        item.type == MediaType.TV && episode != null -> NextStep(
            stringResource(R.string.detail_watched_next, episode.season, episode.episode),
            R.drawable.ic_check
        ) { actions.advanceEpisode() }

        else -> NextStep(
            stringResource(
                when (item.type) {
                    MediaType.BOOK -> R.string.detail_mark_read

                    MediaType.GAME -> R.string.detail_mark_played

                    // Every episode is watched, so what's left is to finish the show.
                    else -> R.string.action_finish
                }
            ),
            R.drawable.ic_check_circle
        ) { actions.setStatus(Status.FINISHED) }
    }
}

/** The current status in the type's own words; tap for the four statuses. */
@Composable
private fun StatusMenu(item: MediaItem, onStatus: (Status) -> Unit, fill: Boolean, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val current = stringResource(item.status.verbRes(item.type))
    val describe = stringResource(R.string.detail_change_status, current)
    Box(modifier) {
        FilledTonalButton(
            onClick = { open = true },
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            modifier = Modifier
                .then(if (fill) Modifier.fillMaxWidth() else Modifier)
                .heightIn(min = ACTION_HEIGHT)
                .semantics { contentDescription = describe }
        ) {
            if (item.status == Status.FINISHED) {
                Icon(painterResource(R.drawable.ic_check_circle), null, Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            }
            Text(current, maxLines = 1)
            Icon(
                painterResource(R.drawable.ic_expand_more),
                null,
                Modifier
                    .padding(start = ButtonDefaults.IconSpacing)
                    .size(ButtonDefaults.IconSize)
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Status.entries.forEach { status ->
                DropdownMenuItem(
                    text = { Text(stringResource(status.verbRes(item.type))) },
                    trailingIcon = {
                        if (status == item.status) Icon(painterResource(R.drawable.ic_check), null)
                    },
                    onClick = {
                        open = false
                        if (status != item.status) onStatus(status)
                    }
                )
            }
        }
    }
}

fun Status.verbRes(type: MediaType): Int = when (this) {
    Status.WANT -> R.string.status_verb_want

    Status.DROPPED -> R.string.status_verb_dropped

    Status.IN_PROGRESS -> when (type) {
        MediaType.MOVIE, MediaType.TV -> R.string.status_verb_watching
        MediaType.BOOK -> R.string.status_verb_reading
        MediaType.GAME -> R.string.status_verb_playing
    }

    Status.FINISHED -> when (type) {
        MediaType.MOVIE, MediaType.TV -> R.string.status_verb_watched
        MediaType.BOOK -> R.string.status_verb_read
        MediaType.GAME -> R.string.status_verb_played
    }
}

@Composable
internal fun DetailCard(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // A section, not a box: a heading, then the content on the page itself.
    Column(
        verticalArrangement = Arrangement.spacedBy(HammockTheme.spacing.md),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLargeEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() }
        )
        content()
    }
}

@Composable
private fun RollingNumber(value: Int, style: TextStyle, color: Color) {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            val up = targetState > initialState
            (slideInVertically(hammockSpring()) { if (up) it else -it } + fadeIn()) togetherWith
                (slideOutVertically(hammockSpring()) { if (up) -it else it } + fadeOut()) using
                SizeTransform(clip = false)
        },
        label = "number"
    ) { shown ->
        Text(shown.toString(), style = style, color = color)
    }
}

// region Progress

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TvProgressCard(state: ItemDetailUiState, actions: ItemDetailActions, modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    DetailCard(stringResource(R.string.detail_progress), modifier) {
        if (state.seasons.isEmpty()) {
            when (state.episodeSync) {
                EpisodeSync.FAILED -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.detail_episodes_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = actions::syncEpisodes) { Text(stringResource(R.string.action_retry)) }
                }

                else -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.md)
                ) {
                    LoadingIndicator(Modifier.size(40.dp))
                    Text(stringResource(R.string.detail_episodes_loading), style = MaterialTheme.typography.bodyMedium)
                }
            }
            return@DetailCard
        }
        val watched = state.watchedEpisodes
        val total = state.totalEpisodes
        Row(verticalAlignment = Alignment.Bottom) {
            RollingNumber(
                watched,
                MaterialTheme.typography.displaySmallEmphasized,
                MaterialTheme.colorScheme.primary
            )
            Text(
                stringResource(R.string.detail_of_episodes, total),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = spacing.sm, bottom = spacing.xs)
            )
        }
        // The show's episode strip: one block per episode, the next one outlined.
        EpisodeStrip(total, watched, height = DETAIL_STRIP, next = true)
        // Ticking off the next episode is the big button at the top of the page.
        val seasons = state.seasons.keys.toList()
        var selected by rememberSaveable { mutableIntStateOf(state.nextEpisode?.season ?: seasons.first()) }
        if (selected !in seasons) selected = seasons.first()
        if (seasons.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                items(seasons, key = { it }) { season ->
                    val complete = state.seasons[season].orEmpty().let { eps ->
                        eps.isNotEmpty() &&
                            eps.all { it.watched }
                    }
                    ToggleButton(
                        checked = season == selected,
                        onCheckedChange = { selected = season },
                        colors = ToggleButtonDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        // A finished season carries a tick, so you can see where you're up to.
                        if (complete) {
                            Icon(
                                painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                modifier = Modifier.size(ButtonDefaults.IconSize)
                            )
                            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        }
                        Text(stringResource(R.string.detail_season, season))
                    }
                }
            }
        }
        if (state.showStills) LaunchedEffect(selected) { actions.loadStills(selected) }
        val episodes = state.seasons[selected].orEmpty()
        val seasonDone = episodes.isNotEmpty() && episodes.all { it.watched }
        SeasonHeader(
            season = selected,
            watched = episodes.count { it.watched },
            total = episodes.size,
            done = seasonDone,
            several = seasons.size > 1,
            showStills = state.showStills,
            onTickAll = { actions.setSeasonWatched(selected, !seasonDone) },
            onShowStills = actions::setShowStills
        )
        val stills = state.stills[selected]
        val today = remember { LocalDate.now() }
        GroupedColumn {
            episodes.forEachIndexed { index, episode ->
                EpisodeRow(
                    episode,
                    isNext = state.nextEpisode == EpisodeRef(episode.season, episode.episode),
                    upcoming = episode.airDate?.isAfter(today) == true,
                    shape = groupedShape(index, episodes.size),
                    actions = actions,
                    still = if (state.showStills) {
                        EpisodeStill(
                            stills?.get(episode.episode),
                            loading = stills == null
                        )
                    } else {
                        null
                    }
                )
            }
        }
        Text(
            stringResource(R.string.detail_episodes_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * The season's own line above its episodes: which season, how far through it you are, the stills
 * switch, and a button to tick (or untick) the whole season.
 */
@Composable
private fun SeasonHeader(
    season: Int,
    watched: Int,
    total: Int,
    done: Boolean,
    several: Boolean,
    showStills: Boolean,
    onTickAll: () -> Unit,
    onShowStills: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) {}
        ) {
            Text(
                stringResource(R.string.detail_season, season),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                stringResource(R.string.episodes_season_progress, watched, total),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        // Episode stills are opt-in: the plain list is quicker to scan.
        IconToggleButton(
            checked = showStills,
            onCheckedChange = onShowStills,
            colors = IconButtonDefaults.iconToggleButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
        ) {
            Icon(
                painterResource(R.drawable.ic_image),
                stringResource(if (showStills) R.string.detail_stills_hide else R.string.detail_stills_show)
            )
        }
        val description = seasonButtonLabel(season, done, several)
        TextButton(onClick = onTickAll, modifier = Modifier.semantics { contentDescription = description }) {
            Icon(
                painterResource(if (done) R.drawable.ic_remove else R.drawable.ic_done_all),
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.IconSize)
            )
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(if (done) R.string.episodes_untick_all else R.string.episodes_tick_all))
        }
    }
}

@Composable
private fun seasonButtonLabel(season: Int, done: Boolean, several: Boolean): String = when {
    several && done -> stringResource(R.string.detail_season_n_unmark, season)
    several -> stringResource(R.string.detail_season_n_mark, season)
    done -> stringResource(R.string.detail_season_unmark)
    else -> stringResource(R.string.detail_season_mark)
}

/** The still slot of an episode row: the image path once known, or still loading. */
private class EpisodeStill(val path: String?, val loading: Boolean)

/**
 * One episode, as a row of the season's grouped list: its number (or its still), the title and
 * when it aired, and a round tick at the end. Tap anywhere to tick it off or back on; press and
 * hold to mark it and everything before it. The next one to watch says so in the accent, and
 * episodes still to air are dimmed with their date.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpisodeRow(
    episode: TvEpisode,
    isNext: Boolean,
    upcoming: Boolean,
    shape: Shape,
    actions: ItemDetailActions,
    still: EpisodeStill? = null
) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    val title = episode.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.episode_untitled, episode.episode)
    val date = episode.airDate?.format(formatter)
    val meta = when {
        isNext -> stringResource(R.string.episode_up_next)
        upcoming && date != null -> stringResource(R.string.episode_airs, date)
        else -> date
    }
    val label = stringResource(R.string.detail_episode_label, episode.episode, title)
    val container by animateColorAsState(
        if (isNext) scheme.primaryContainer.copy(alpha = 0.35f) else HammockTheme.cardColor,
        label = "episode-row"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(container)
            .combinedClickable(
                role = Role.Checkbox,
                onLongClickLabel = stringResource(R.string.detail_watched_through, episode.episode),
                onLongClick = { actions.markWatchedThrough(episode.season, episode.episode) },
                onClick = { actions.setEpisodeWatched(episode.season, episode.episode, !episode.watched) }
            )
            .semantics(mergeDescendants = true) {
                contentDescription = listOfNotNull(label, meta).joinToString(", ")
                toggleableState = ToggleableState(episode.watched)
            }
            .padding(horizontal = spacing.md, vertical = if (still != null) spacing.sm else spacing.md)
            .graphicsLayer { alpha = if (upcoming && !episode.watched) UPCOMING_ALPHA else 1f }
    ) {
        if (still != null) {
            StillImage(still, episode.episode, episode.watched, isNext)
        } else {
            EpisodeNumber(episode.episode, isNext)
        }
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = spacing.md)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            meta?.let {
                Text(
                    it,
                    style = if (isNext) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodySmall,
                    color = if (isNext || upcoming) scheme.primary else scheme.onSurfaceVariant
                )
            }
        }
        EpisodeTick(episode.watched)
    }
}

/** The episode's number on a soft disc; the accent marks the next one to watch. */
@Composable
private fun EpisodeNumber(number: Int, isNext: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(EPISODE_DISC)
            .background(if (isNext) scheme.primaryContainer else scheme.surfaceContainerHighest, CircleShape)
    ) {
        Text(
            number.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = if (isNext) scheme.onPrimaryContainer else scheme.onSurfaceVariant
        )
    }
}

/** The round tick at the end of a row: an empty ring, filled in the accent once watched. */
@Composable
private fun EpisodeTick(watched: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (watched) scheme.primary else Color.Transparent, label = "tick-fill")
    val ring by animateColorAsState(if (watched) scheme.primary else scheme.outline, label = "tick-ring")
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(EPISODE_TICK)
            .background(fill, CircleShape)
            .border(2.dp, ring, CircleShape)
    ) {
        AnimatedVisibility(watched, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
            Icon(
                painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = scheme.onPrimary,
                modifier = Modifier.size(EPISODE_TICK - 8.dp)
            )
        }
    }
}

/**
 * A 16:9 episode still with its number in the corner. Watched ones dim a little, so the unwatched
 * ones ahead stand out; the next one is ringed in the accent. Shows the surface colour while
 * loading or when TMDB has no still.
 */
@Composable
private fun StillImage(still: EpisodeStill, number: Int, watched: Boolean, isNext: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val url = remember(still.path) { ImageUrls.still(still.path) }
    val shape = RoundedCornerShape(STILL_CORNER)
    Box(
        modifier = Modifier
            .size(STILL_WIDTH, STILL_WIDTH * 9 / 16)
            .clip(shape)
            .background(scheme.surfaceContainerHighest)
            .then(if (isNext) Modifier.border(2.dp, scheme.primary, shape) else Modifier)
    ) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (watched) WATCHED_STILL_ALPHA else 1f }
            )
        }
        Text(
            number.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(NUMBER_INSET)
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}

private val NUMBER_INSET = 4.dp
private val STILL_WIDTH = 104.dp
private val STILL_CORNER = 10.dp
private val EPISODE_DISC = 40.dp
private val EPISODE_TICK = 28.dp
private const val WATCHED_STILL_ALPHA = 0.55f
private const val UPCOMING_ALPHA = 0.6f

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BookProgressCard(
    item: MediaItem,
    progress: Progress?,
    onPage: (Int) -> Unit,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = HammockTheme.spacing
    val page = progress?.page ?: 0
    val total = item.totalUnits
    var editing by rememberSaveable { mutableStateOf(false) }
    DetailCard(stringResource(R.string.detail_progress), modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
            FilledTonalIconButton(onClick = { onStep(-1) }, enabled = page > 0) {
                Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.detail_page_back))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f).clickable(onClickLabel = stringResource(R.string.detail_set_page)) {
                    editing =
                        true
                }
            ) {
                RollingNumber(page, MaterialTheme.typography.displaySmallEmphasized, MaterialTheme.colorScheme.primary)
                Text(
                    if (total !=
                        null
                    ) {
                        stringResource(R.string.detail_of_pages, total)
                    } else {
                        stringResource(R.string.detail_page_word)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledIconButton(onClick = { onStep(1) }, enabled = total == null || page < total) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.detail_page_forward))
            }
        }
        if (total != null && total > 0) {
            val fraction by animateFloatAsState(page / total.toFloat(), hammockSpring(), label = "pages")
            LinearWavyProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
        }
    }
    if (editing) {
        PageDialog(page, total, onDismiss = { editing = false }, onSave = {
            editing = false
            onPage(it)
        })
    }
}

@Composable
private fun PageDialog(page: Int, total: Int?, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf(page.toString()) }
    val value = text.toIntOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.detail_set_page)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.filter(Char::isDigit).take(6) },
                label = { Text(stringResource(R.string.detail_page_word)) },
                supportingText = total?.let { { Text(stringResource(R.string.detail_of_pages, it)) } },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        },
        confirmButton = {
            TextButton(onClick = {
                value?.let(onSave)
            }, enabled = value != null) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

@Composable
private fun GameProgressCard(
    progress: Progress?,
    milestoneNote: TextFieldState,
    onPercent: (Int) -> Unit,
    onEndless: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val tracked = progress?.endless != true
    val saved = progress?.percent ?: 0
    var value by remember(saved) { mutableFloatStateOf(saved.toFloat()) }
    DetailCard(stringResource(R.string.detail_progress), modifier) {
        AnimatedVisibility(visible = tracked) {
            Column {
                Text(
                    stringResource(R.string.progress_percent, value.toInt()),
                    style = MaterialTheme.typography.displaySmallEmphasized,
                    color = MaterialTheme.colorScheme.primary
                )
                val percentLabel = stringResource(R.string.progress_percent, value.toInt())
                val sliderLabel = stringResource(R.string.detail_game_progress)
                Slider(
                    value = value,
                    onValueChange = { value = it },
                    onValueChangeFinished = { onPercent(value.toInt()) },
                    valueRange = 0f..100f,
                    steps = 19,
                    modifier = Modifier.semantics {
                        contentDescription = sliderLabel
                        stateDescription = percentLabel
                    }
                )
            }
        }
        OutlinedTextField(
            state = milestoneNote,
            label = { Text(stringResource(R.string.detail_milestone)) },
            placeholder = { Text(stringResource(R.string.detail_milestone_hint)) },
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = Modifier.fillMaxWidth()
        )
        ListRow(
            title = stringResource(R.string.detail_track_percent),
            supporting = stringResource(R.string.detail_track_percent_hint),
            checked = tracked,
            onClick = { onEndless(tracked) }
        )
    }
}

// endregion

/**
 * The stamp on the hero. It presses on from above when the item is finished on this page, and
 * tapping it opens the sheet to change the day or the stars.
 */
@Composable
private fun HeroStamp(text: String, finish: FinishMoment?, modifier: Modifier = Modifier, onImage: Boolean = false) {
    val still = reduceMotion()
    val pressing = remember { finish?.armed == true && !still }
    val press = remember { Animatable(if (pressing) 0f else 1f) }
    LaunchedEffect(Unit) {
        finish?.armed = false
        if (pressing) press.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow))
    }
    val click = if (finish != null) {
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .springyClickable(onClickLabel = stringResource(R.string.finish_edit_label), onClick = finish::edit)
            .padding(HammockTheme.spacing.xs)
    } else {
        Modifier
    }
    KeepsakeStamp(
        text,
        onImage = onImage,
        modifier = modifier
            .then(click)
            .graphicsLayer {
                val p = press.value
                val s = 1f + (1f - p) * STAMP_RISE
                scaleX = s
                scaleY = s
                alpha = p.coerceIn(0f, 1f)
            }
    )
}

@Composable
private fun RatingCard(rating: Int?, onRate: (Int) -> Unit, modifier: Modifier = Modifier) {
    DetailCard(stringResource(R.string.detail_rating), modifier) { StarRow(rating, onRate) }
}

/** Your own bits: which lists it's in, and your note. Tap either to change it. */
@Composable
private fun YourRows(
    state: ItemDetailUiState,
    note: TextFieldState,
    onEditLists: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingNote by rememberSaveable { mutableStateOf(false) }
    GroupedColumn(modifier) {
        ListRow(
            title = stringResource(R.string.detail_lists),
            supporting = if (state.lists.isEmpty()) {
                stringResource(R.string.detail_no_lists)
            } else {
                stringResource(R.string.detail_in_lists, state.lists.joinToString { it.name })
            },
            icon = R.drawable.ic_bookmarks,
            shape = groupedShape(0, 2),
            onClickLabel = stringResource(R.string.detail_edit_lists),
            onClick = onEditLists
        ) {
            Icon(painterResource(R.drawable.ic_chevron_right), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val text = note.text.toString().trim()
        ListRow(
            title = stringResource(R.string.detail_note),
            supporting = text.ifEmpty { stringResource(R.string.detail_note_add) }.lineSequence().first(),
            icon = R.drawable.ic_edit,
            shape = groupedShape(1, 2),
            onClick = { editingNote = true }
        )
    }
    if (editingNote) NoteSheet(note, onDismiss = { editingNote = false })
}

/** The note, edited in a sheet; it saves as you type. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteSheet(note: TextFieldState, onDismiss: () -> Unit) {
    val spacing = HammockTheme.spacing
    val focus = remember { FocusRequester() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.md),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.screenEdge)
                .padding(bottom = spacing.xl)
                .imePadding()
        ) {
            Text(
                stringResource(R.string.detail_note),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() }
            )
            OutlinedTextField(
                state = note,
                placeholder = { Text(stringResource(R.string.detail_note_hint)) },
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 4, maxHeightInLines = 10),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
            )
            Button(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.action_done))
            }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/** The description, cut to four lines until you ask for more, and where the details came from. */
@Composable
internal fun Overview(overview: String, source: Source, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var overflows by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().animateContentSize()) {
        Text(
            overview,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = if (expanded) Int.MAX_VALUE else OVERVIEW_LINES,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow }
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.detail_source, stringResource(source.nameRes())),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (overflows || expanded) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(stringResource(if (expanded) R.string.detail_less else R.string.detail_more))
                }
            }
        }
    }
}

private val HERO_POSTER = 220.dp
private val DETAIL_STRIP = 12.dp
private val ACTION_HEIGHT = 56.dp
private val TITLE_FADE_RANGE = 48.dp
private val TITLE_LIFT = 12.dp
private const val HERO_GENRES = 2
private const val OVERVIEW_LINES = 4
private val HERO_TOP_GAP = 56.dp
private val BACKDROP_TUCK = 8.dp
private val BACKDROP_HEIGHT = 560.dp
private val BACKDROP_BLUR = 36.dp
private const val BACKDROP_ZOOM = 1.3f
private const val BACKDROP_ALPHA = 0.85f
private const val LEAVE_SHRINK = 0.12f
private const val LEAVE_FADE = 0.4f
private const val STAMP_LAND_MS = 160L
private const val SHEET_DELAY_MS = 650L
private const val STAMP_RISE = 1.6f

private object NoActions : ItemDetailActions {
    override fun setStatus(status: Status) = Unit
    override fun rate(stars: Int) = Unit
    override fun advanceEpisode() = Unit
    override fun setEpisodeWatched(season: Int, episode: Int, watched: Boolean) = Unit
    override fun markWatchedThrough(season: Int, episode: Int) = Unit
    override fun setSeasonWatched(season: Int, watched: Boolean) = Unit
    override fun setShowStills(show: Boolean) = Unit
    override fun loadStills(season: Int) = Unit
    override fun syncEpisodes() = Unit
    override fun setPage(page: Int) = Unit

    override fun stepPage(delta: Int) = Unit
    override fun setPercent(percent: Int) = Unit
    override fun setEndless(endless: Boolean) = Unit
    override fun setMovieWatched(watched: Boolean) = Unit
    override fun setFinishedDate(date: LocalDate) = Unit
    override fun editLists() = Unit
    override fun refresh() = Unit
    override fun remove() = Unit
}

@PreviewLightDark
@Composable
private fun ItemDetailPreview() {
    val item = MediaItem(
        1, MediaType.TV, Source.TMDB, "1", "The Long Quiet Coast", "Northlight Studios", 2024, null,
        "A small fishing town keeps a secret for three seasons.", listOf("Drama", "Mystery"), 48, 20, null,
        Status.IN_PROGRESS, null, null, Instant.EPOCH, null, null, Instant.EPOCH
    )
    val episodes = (1..5).map { TvEpisode(1, 1, it, "Episode title $it", LocalDate.of(2024, 1, it), watched = it <= 2) }
    HammockTheme {
        ItemDetailScreen(
            state = ItemDetailUiState(
                loading = false,
                item = item,
                seasons = mapOf(1 to episodes),
                nextEpisode = EpisodeRef(1, 3)
            ),
            actions = NoActions,
            note = TextFieldState(),
            milestoneNote = TextFieldState(),
            onBack = {}
        )
    }
}
