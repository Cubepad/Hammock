package app.hammock.ui.history

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hammock.R
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.domain.rules.History
import app.hammock.domain.rules.HistoryEntry
import app.hammock.domain.rules.HistoryRules
import app.hammock.domain.rules.YearReviewRules
import app.hammock.domain.rules.YearSummary
import app.hammock.ui.components.ChromeButton
import app.hammock.ui.components.EmptyState
import app.hammock.ui.components.GroupedGap
import app.hammock.ui.components.HEADER_RANGE
import app.hammock.ui.components.HammockCard
import app.hammock.ui.components.MediaRowCard
import app.hammock.ui.components.MediaTypeChip
import app.hammock.ui.components.MediaTypeNavOrder
import app.hammock.ui.components.Pill
import app.hammock.ui.components.ScreenHeader
import app.hammock.ui.components.SectionHeader
import app.hammock.ui.components.SkyScaffold
import app.hammock.ui.components.WithItemMenu
import app.hammock.ui.components.groupedShape
import app.hammock.ui.components.holdable
import app.hammock.ui.components.iconRes
import app.hammock.ui.components.lines
import app.hammock.ui.components.pluralLabelRes
import app.hammock.ui.components.rememberHeaderCollapse
import app.hammock.ui.motion.entrance
import app.hammock.ui.motion.hammockSpring
import app.hammock.ui.motion.springyClickable
import app.hammock.ui.theme.HammockTheme
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

object HistoryTestTags {
    const val CONTENT = "history-content"
    const val PREVIOUS_YEAR = "history-previous-year"
    const val NEXT_YEAR = "history-next-year"
    const val TOTAL = "history-total"
    const val REVIEW = "history-review"

    fun row(id: Long) = "history-row-$id"
}

@Composable
fun HistoryRoute(
    onBack: () -> Unit,
    onOpenItem: (Long) -> Unit,
    onOpenReview: (Int) -> Unit,
    viewModel: HistoryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HistoryScreen(
        state,
        onBack = onBack,
        onOpenItem = onOpenItem,
        onSelectYear = viewModel::selectYear,
        onOpenReview = onOpenReview
    )
}

/**
 * History: a card for the year (how much was finished, in total and by type, with arrows to step
 * between years), then that year's finished items, newest first, a group for each month.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onBack: () -> Unit,
    onOpenItem: (Long) -> Unit,
    onSelectYear: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onOpenReview: (Int) -> Unit = {}
) {
    val spacing = HammockTheme.spacing
    val rangePx = with(LocalDensity.current) { HEADER_RANGE.toPx() }
    val collapse = rememberHeaderCollapse(rangePx)
    val history = state.history
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    SkyScaffold(
        collapse = collapse,
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        header = {
            ScreenHeader(
                title = stringResource(R.string.history_title),
                subtitle = history?.takeIf { !state.isEmpty }?.let {
                    pluralStringResource(R.plurals.history_summary, it.summary.total, it.summary.total, it.year)
                },
                collapse = collapse,
                leading = { ChromeButton(R.drawable.ic_arrow_back, stringResource(R.string.action_back), onBack) }
            )
        }
    ) {
        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }

            state.isEmpty || history == null -> EmptyState(
                icon = R.drawable.ic_history,
                title = stringResource(R.string.history_empty_title),
                body = stringResource(R.string.history_empty_body)
            )

            else -> LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = spacing.screenEdge,
                    end = spacing.screenEdge,
                    top = spacing.sm,
                    bottom = spacing.section + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                ),
                // Each month's rows are one group; the month headings keep their own space above.
                verticalArrangement = Arrangement.spacedBy(GroupedGap),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(HistoryTestTags.CONTENT)
            ) {
                item(key = "year", contentType = "year") {
                    YearCard(history, onSelectYear, Modifier.entrance(0))
                }
                item(key = "review", contentType = "review") {
                    // Always an item, so the month chart's jumps can count on the order of the list.
                    if (history.summary.total >= YearReviewRules.MIN_FINISHED) {
                        ReviewCard(
                            year = history.year,
                            onOpen = { onOpenReview(history.year) },
                            modifier = Modifier.padding(top = spacing.sm).entrance(1)
                        )
                    }
                }
                item(key = "tiles-${history.year}", contentType = "tiles") {
                    StatTiles(history.stats, history.year, Modifier.padding(top = spacing.sm).entrance(1))
                }
                item(key = "chart-${history.year}", contentType = "chart") {
                    MonthChart(
                        stats = history.stats,
                        year = history.year,
                        today = state.today,
                        onJump = { month ->
                            val index = monthHeadingIndex(history, month)
                            if (index != null) scope.launch { listState.animateScrollToItem(index) }
                        },
                        modifier = Modifier.padding(top = spacing.sm).entrance(2)
                    )
                }
                item(key = "highlights-${history.year}", contentType = "highlights") {
                    Highlights(
                        stats = history.stats,
                        onOpenItem = onOpenItem,
                        modifier = Modifier.padding(top = spacing.section - GroupedGap).entrance(3)
                    )
                }
                history.months.forEachIndexed { monthIndex, month ->
                    item(key = "month-${month.month}", contentType = "heading") {
                        SectionHeader(
                            title = monthName(month.month.atDay(1)),
                            count = month.entries.size,
                            modifier = Modifier
                                .padding(top = spacing.section, bottom = spacing.sm - GroupedGap)
                                .animateItem()
                        )
                    }
                    itemsIndexed(
                        month.entries,
                        key = { _, entry -> entry.item.id },
                        contentType = { _, _ -> "row" }
                    ) { index, entry ->
                        HistoryRow(
                            entry = entry,
                            shape = groupedShape(index, month.entries.size),
                            onOpen = { onOpenItem(entry.item.id) },
                            modifier = Modifier
                                .animateItem()
                                .then(if (monthIndex == 0) Modifier.entrance(index + 4) else Modifier)
                        )
                    }
                }
            }
        }
    }
}

/** The way into the year in review. */
@Composable
private fun ReviewCard(year: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .springyClickable(pressedScale = 0.97f, onClick = onOpen)
            .clip(HammockTheme.tokens.cardShape)
            .background(scheme.primaryContainer)
            .padding(HammockTheme.spacing.card)
            .testTag(HistoryTestTags.REVIEW)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.review_entry, year),
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onPrimaryContainer
            )
            Text(
                stringResource(R.string.review_entry_body),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onPrimaryContainer
            )
        }
        Icon(painterResource(R.drawable.ic_chevron_right), null, tint = scheme.onPrimaryContainer)
    }
}

/** The list position of [month]'s heading: the five cards come first, then each month's heading and rows. */
private fun monthHeadingIndex(history: History, month: Month): Int? {
    var index = LEADING_ITEMS
    history.months.forEach {
        if (it.month.month == month) return index
        index += 1 + it.entries.size
    }
    return null
}

/**
 * The year at the top: arrows either side of it, the total and how it compares with the year
 * before, and a tile for each type. Swiping across the card steps between years too.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun YearCard(history: History, onSelectYear: (Int) -> Unit, modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    val threshold = with(LocalDensity.current) { SWIPE_THRESHOLD.toPx() }
    HammockCard(
        modifier.pointerInput(history.previousYear, history.nextYear) {
            var dragged = 0f
            detectHorizontalDragGestures(
                onDragStart = { dragged = 0f },
                onDragEnd = {
                    // Like turning pages: drag left for the later year, right for the earlier one.
                    val target = if (dragged <
                        -threshold
                    ) {
                        history.nextYear
                    } else if (dragged > threshold) {
                        history.previousYear
                    } else {
                        null
                    }
                    target?.let(onSelectYear)
                },
                onHorizontalDrag = { change, amount ->
                    change.consume()
                    dragged += amount
                }
            )
        }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            YearArrow(
                icon = R.drawable.ic_chevron_left,
                description = stringResource(R.string.history_previous_year),
                target = history.previousYear,
                onSelectYear = onSelectYear,
                modifier = Modifier.testTag(HistoryTestTags.PREVIOUS_YEAR)
            )
            Text(
                text = history.year.toString(),
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            YearArrow(
                icon = R.drawable.ic_chevron_right,
                description = stringResource(R.string.history_next_year),
                target = history.nextYear,
                onSelectYear = onSelectYear,
                modifier = Modifier.testTag(HistoryTestTags.NEXT_YEAR)
            )
        }
        // The total lands from the side you stepped towards, so a new year reads as a new page.
        AnimatedContent(
            targetState = history.summary,
            transitionSpec = {
                val later = targetState.year > initialState.year
                (slideInVertically(hammockSpring()) { if (later) it / 2 else -it / 2 } + fadeIn()) togetherWith
                    (slideOutVertically(hammockSpring()) { if (later) -it / 2 else it / 2 } + fadeOut())
            },
            contentAlignment = Alignment.Center,
            label = "year"
        ) { summary ->
            YearTotals(summary, history.stats.previousTotal.takeIf { summary.year == history.year })
        }
    }
}

@Composable
private fun YearArrow(
    icon: Int,
    description: String,
    target: Int?,
    onSelectYear: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(onClick = { target?.let(onSelectYear) }, enabled = target != null, modifier = modifier) {
        Icon(painterResource(icon), description)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun YearTotals(summary: YearSummary, previousTotal: Int?) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.md),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .testTag(HistoryTestTags.TOTAL)
                .semantics(mergeDescendants = true) {}
        ) {
            CountUp(summary.total) { shown ->
                Text(
                    shown.toString(),
                    style = MaterialTheme.typography.displayLargeEmphasized,
                    color = scheme.primary
                )
            }
            Text(
                pluralStringResource(R.plurals.history_total_label, summary.total),
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurfaceVariant
            )
            previousTotal?.let { before ->
                val change = summary.total - before
                Pill(
                    when {
                        change > 0 -> stringResource(R.string.history_vs_more, change, summary.year - 1)
                        change < 0 -> stringResource(R.string.history_vs_fewer, -change, summary.year - 1)
                        else -> stringResource(R.string.history_vs_same, summary.year - 1)
                    },
                    Modifier.padding(top = spacing.sm)
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), modifier = Modifier.fillMaxWidth()) {
            MediaTypeNavOrder.forEach { type ->
                TypeTotal(type, summary.byType[type] ?: 0, Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TypeTotal(type: MediaType, count: Int, modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    val none = count == 0
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .clip(RoundedCornerShape(TILE_CORNER))
            .background(scheme.surfaceContainerHigh)
            .padding(vertical = spacing.md, horizontal = spacing.xs)
            .semantics(mergeDescendants = true) {}
    ) {
        Icon(
            painterResource(type.iconRes()),
            contentDescription = null,
            tint = if (none) scheme.onSurfaceVariant else scheme.primary,
            modifier = Modifier.size(TILE_ICON)
        )
        Text(
            count.toString(),
            style = MaterialTheme.typography.titleLargeEmphasized,
            color = if (none) scheme.onSurfaceVariant else scheme.onSurface
        )
        Text(
            stringResource(type.pluralLabelRes()),
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onSurfaceVariant,
            maxLines = lines(1),
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A finished item: when it was finished and your rating, if you gave one. */
@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    shape: Shape,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val item = entry.item
    val finished = stringResource(R.string.history_finished_on, dayAndMonth(entry.finishedOn))
    WithItemMenu(item, modifier) { onHold ->
        MediaRowCard(
            source = item.source,
            imageRef = item.imageRef,
            type = item.type,
            title = item.title,
            meta = listOfNotNull(finished, item.rating?.let { stringResource(R.string.rating_stars_short, it) })
                .joinToString(", "),
            supporting = item.subtitle,
            shape = shape,
            modifier = Modifier
                .testTag(HistoryTestTags.row(item.id))
                .holdable(onOpen, onHold, pressedScale = 0.97f),
            extra = { MediaTypeChip(item.type) }
        )
    }
}

@Composable
private fun locale(): Locale = LocalConfiguration.current.locales[0]

/** "4 Dec" or "Dec 4", as the user's locale writes it. */
@Composable
private fun dayAndMonth(date: LocalDate): String {
    val locale = locale()
    val formatter = remember(locale) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)
    }
    return date.format(formatter)
}

/** The month on its own, as a heading: "December". */
@Composable
private fun monthName(date: LocalDate): String {
    val locale = locale()
    val formatter = remember(locale) { DateTimeFormatter.ofPattern("LLLL", locale) }
    return date.format(formatter)
}

private val TILE_CORNER = 16.dp
private val SWIPE_THRESHOLD = 72.dp

/** Year card, year in review, stat tiles, month chart and highlights sit above the months. */
private const val LEADING_ITEMS = 5
private val TILE_ICON = 20.dp

@PreviewLightDark
@Composable
private fun HistoryScreenPreview() {
    val zone = ZoneOffset.UTC
    fun finished(id: Long, type: MediaType, title: String, date: String, rating: Int? = null): MediaItem {
        val at = Instant.parse("${date}T20:00:00Z")
        return MediaItem(
            id = id, type = type, source = Source.TMDB, externalId = "$id", title = title, subtitle = null,
            year = 2024, imageRef = null, overview = null, genres = emptyList(), runtimeMinutes = null,
            totalUnits = null, releaseDate = null, status = Status.FINISHED, rating = rating, note = null,
            addedAt = at, startedAt = at, finishedAt = at, lastRefreshedAt = at
        )
    }
    val items = listOf(
        finished(1, MediaType.MOVIE, "Harbour Lights", "2026-12-04", 4),
        finished(2, MediaType.BOOK, "The Quiet Orchard", "2026-12-01"),
        finished(3, MediaType.TV, "Night Shift", "2026-11-20", 5),
        finished(4, MediaType.GAME, "Lanternfall", "2025-08-02")
    )
    HammockTheme {
        HistoryScreen(
            state = HistoryUiState(
                loading = false,
                history = HistoryRules.build(items, zone, null, LocalDate.of(2026, 12, 7))
            ),
            onBack = {},
            onOpenItem = {},
            onSelectYear = {}
        )
    }
}
