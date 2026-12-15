package app.hammock.ui.history

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hammock.R
import app.hammock.data.remote.ImageUrls
import app.hammock.domain.model.MediaItem
import app.hammock.domain.rules.YearStats
import app.hammock.ui.components.CardTitle
import app.hammock.ui.components.HammockCard
import app.hammock.ui.components.PosterImage
import app.hammock.ui.components.SectionHeader
import app.hammock.ui.components.lines
import app.hammock.ui.motion.hammockSpring
import app.hammock.ui.motion.reduceMotion
import app.hammock.ui.motion.springyClickable
import app.hammock.ui.theme.HammockTheme
import java.text.NumberFormat
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

object HistoryStatsTestTags {
    const val TILES = "history-stat-tiles"
    const val CHART = "history-month-chart"
    const val HIGHLIGHTS = "history-highlights"

    fun tile(key: String) = "history-stat-$key"
    fun bar(month: Int) = "history-bar-$month"
}

/** One stat tile: a number on the front, and a fun fact about it once tapped. */
private data class StatTile(
    val key: String,
    @DrawableRes val icon: Int,
    val value: Int,
    val valueText: (Int) -> String,
    val label: String,
    val facts: List<String>
)

/**
 * The year's numbers as tiles, two to a row. Tapping a tile turns it over to a fact about that
 * number (pages a day, how tall the stack of books would be); tapping again turns it back.
 * Tiles with nothing to show are left out.
 */
@Composable
fun StatTiles(stats: YearStats, year: Int, modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    val tiles = statTiles(stats)
    if (tiles.isEmpty()) return
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
        modifier = modifier.testTag(HistoryStatsTestTags.TILES)
    ) {
        tiles.chunked(2).forEach { pair ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                pair.forEach { tile ->
                    // A new year starts every tile on its number again.
                    key(year, tile.key) {
                        StatTileCard(tile, Modifier.weight(1f).fillMaxHeight())
                    }
                }
                if (pair.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun statTiles(stats: YearStats): List<StatTile> {
    val locale = locale()
    val numbers = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val days = stats.daysCounted.coerceAtLeast(1)
    val tiles = mutableListOf<StatTile>()
    if (stats.pagesRead > 0) {
        val perDay = stats.pagesRead.toFloat() / days
        val rate = if (perDay >= 1f) {
            pluralStringResource(R.plurals.stats_pages_day, perDay.roundToInt(), perDay.roundToInt())
        } else {
            val perWeek = (perDay * DAYS_IN_WEEK).roundToInt().coerceAtLeast(1)
            pluralStringResource(R.plurals.stats_pages_week, perWeek, perWeek)
        }
        // A sheet of paper is about a tenth of a millimetre and holds two pages.
        val cm = stats.pagesRead * CM_PER_PAGE
        val height = if (cm < 10f) String.format(locale, "%.1f", cm) else numbers.format(cm.roundToInt())
        tiles += StatTile(
            key = "pages",
            icon = R.drawable.ic_menu_book,
            value = stats.pagesRead,
            valueText = { numbers.format(it) },
            label = stringResource(R.string.stats_pages_label),
            facts = listOf(rate, stringResource(R.string.stats_pages_stack, height))
        )
    }
    if (stats.episodesWatched > 0) {
        val perWeek = stats.episodesWatched.toFloat() * DAYS_IN_WEEK / days
        val rate = if (perWeek >= 1f) {
            pluralStringResource(R.plurals.stats_episodes_week, perWeek.roundToInt(), perWeek.roundToInt())
        } else {
            val perMonth = (stats.episodesWatched.toFloat() * DAYS_IN_MONTH / days).roundToInt().coerceAtLeast(1)
            pluralStringResource(R.plurals.stats_episodes_month, perMonth, perMonth)
        }
        tiles += StatTile(
            key = "episodes",
            icon = R.drawable.ic_tv,
            value = stats.episodesWatched,
            valueText = { numbers.format(it) },
            label = stringResource(R.string.stats_episodes_label),
            facts = listOf(rate, stringResource(R.string.stats_episodes_source))
        )
    }
    stats.averageRating?.let { average ->
        // Counted up in tenths, so 4.2 rolls up through 4.1.
        val tenths = (average * 10).roundToInt()
        tiles += StatTile(
            key = "rating",
            icon = R.drawable.ic_star_filled,
            value = tenths,
            valueText = { String.format(locale, "%.1f", it / 10f) },
            label = stringResource(R.string.stats_rating_label),
            facts = listOf(pluralStringResource(R.plurals.stats_rating_fact, stats.ratedCount, stats.ratedCount))
        )
    }
    stats.streak?.takeIf { it.weeks >= 2 }?.let { streak ->
        val weeksText = pluralStringResource(R.plurals.stats_streak_value, streak.weeks, streak.weeks)
        tiles += StatTile(
            key = "streak",
            icon = R.drawable.ic_done_all,
            value = streak.weeks,
            valueText = { if (it == streak.weeks) weeksText else it.toString() },
            label = stringResource(R.string.stats_streak_label),
            facts = listOf(
                stringResource(R.string.stats_streak_fact, dayAndMonth(streak.from), dayAndMonth(streak.to))
            )
        )
    }
    return tiles
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StatTileCard(tile: StatTile, modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    var showFact by rememberSaveable { mutableStateOf(false) }
    val still = reduceMotion()
    val container by animateColorAsState(
        if (showFact) scheme.primaryContainer else HammockTheme.cardColor,
        label = "tile"
    )
    val front = "${tile.valueText(tile.value)} ${tile.label}"
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
        modifier = modifier
            .clip(RoundedCornerShape(TILE_CORNER))
            .background(container)
            .springyClickable(
                onClickLabel = stringResource(if (showFact) R.string.stats_show_less else R.string.stats_show_more),
                pressedScale = 0.96f,
                role = Role.Button,
                onClick = { showFact = !showFact }
            )
            .semantics(mergeDescendants = true) {
                contentDescription = if (showFact) (listOf(front) + tile.facts).joinToString(". ") else front
            }
            .testTag(HistoryStatsTestTags.tile(tile.key))
            .padding(spacing.card)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(ICON_DISC)
                .clip(CircleShape)
                .background(if (showFact) scheme.surface.copy(alpha = 0.5f) else scheme.primaryContainer)
        ) {
            Icon(
                painterResource(tile.icon),
                contentDescription = null,
                tint = scheme.onPrimaryContainer,
                modifier = Modifier.size(ICON)
            )
        }
        // The front and the fact swap with a little pop, like turning a card in your hand.
        AnimatedContent(
            targetState = showFact,
            transitionSpec = {
                if (still) {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                } else {
                    (scaleIn(hammockSpring(), initialScale = 0.85f) + fadeIn(tween(FADE_MS))) togetherWith
                        (scaleOut(tween(FADE_MS), targetScale = 0.9f) + fadeOut(tween(FADE_MS)))
                }
            },
            contentAlignment = Alignment.TopStart,
            label = "fact"
        ) { fact ->
            if (fact) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    // The number stays, small, so the fact always says what it's about.
                    Text(
                        front,
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onPrimaryContainer.copy(alpha = 0.8f),
                        maxLines = lines(1),
                        overflow = TextOverflow.Ellipsis
                    )
                    tile.facts.forEach {
                        Text(it, style = MaterialTheme.typography.titleSmall, color = scheme.onPrimaryContainer)
                    }
                }
            } else {
                Column {
                    CountUp(tile.value) { shown ->
                        Text(
                            tile.valueText(shown),
                            style = MaterialTheme.typography.headlineMediumEmphasized,
                            color = scheme.onSurface,
                            maxLines = 1
                        )
                    }
                    Text(
                        tile.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurfaceVariant,
                        maxLines = lines(2),
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Counts up to [target] when it first shows or changes; jumps straight there with reduced motion. */
@Composable
fun CountUp(target: Int, content: @Composable (Int) -> Unit) {
    val still = reduceMotion()
    val value = remember { Animatable(if (still) target.toFloat() else 0f) }
    LaunchedEffect(target, still) {
        if (still) {
            value.snapTo(target.toFloat())
        } else {
            value.animateTo(target.toFloat(), tween(COUNT_MS, easing = FastOutSlowInEasing))
        }
    }
    content(value.value.roundToInt())
}

/**
 * Twelve bars, one a month. Tapping a bar picks that month: the line above says what happened
 * then, and [onJump] scrolls the list to it. Months still to come this year are left faint.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonthChart(
    stats: YearStats,
    year: Int,
    today: LocalDate,
    onJump: (Month) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    val locale = locale()
    var selected by rememberSaveable(year) { mutableStateOf<Int?>(null) }
    val peak = stats.perMonth.maxOrNull()?.coerceAtLeast(1) ?: 1
    HammockCard(modifier.testTag(HistoryStatsTestTags.CHART)) {
        CardTitle(stringResource(R.string.stats_months_title))
        val caption = selected?.let { index ->
            val name = Month.of(index + 1).getDisplayName(TextStyle.FULL_STANDALONE, locale)
            val count = stats.perMonth[index]
            if (count == 0) {
                stringResource(R.string.stats_month_none, name)
            } else {
                pluralStringResource(R.plurals.stats_month_count, count, name, count)
            }
        } ?: stats.busiestMonth?.let {
            stringResource(R.string.stats_busiest, it.getDisplayName(TextStyle.FULL_STANDALONE, locale))
        }
        AnimatedContent(targetState = caption, label = "caption") { text ->
            Text(
                text.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(BAR_GAP),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth()
        ) {
            stats.perMonth.forEachIndexed { index, count ->
                val month = Month.of(index + 1)
                val future = year == today.year && index + 1 > today.monthValue
                MonthBar(
                    count = count,
                    peak = peak,
                    initial = month.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                    name = month.getDisplayName(TextStyle.FULL_STANDALONE, locale),
                    selected = selected == index,
                    future = future,
                    onClick = {
                        selected = if (selected == index) null else index
                        if (count > 0 && selected == index) onJump(month)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag(HistoryStatsTestTags.bar(index + 1))
                )
            }
        }
    }
}

@Composable
private fun MonthBar(
    count: Int,
    peak: Int,
    initial: String,
    name: String,
    selected: Boolean,
    future: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val still = reduceMotion()
    // Bars grow from the floor on a spring each time the year changes.
    var grown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { grown = true }
    val fraction by animateFloatAsState(
        targetValue = if (grown) count.toFloat() / peak else 0f,
        animationSpec = if (still) snap() else hammockSpring(),
        label = "bar"
    )
    val fill by animateColorAsState(
        when {
            selected -> scheme.primary
            count == 0 -> Color.Transparent
            else -> scheme.primaryContainer
        },
        label = "barColour"
    )
    val label = pluralStringResource(R.plurals.stats_month_count, count, name, count)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(BAR_CORNER))
            .springyClickable(
                onClickLabel = stringResource(R.string.stats_month_jump, name),
                pressedScale = 0.9f,
                role = Role.Button,
                onClick = onClick
            )
            .semantics(mergeDescendants = true) {
                contentDescription = if (count == 0) "" else label
                this.selected = selected
            }
    ) {
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .fillMaxWidth()
                .height(CHART_HEIGHT)
        ) {
            // The floor line, so empty months still have a place.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(FLOOR)
                    .clip(CircleShape)
                    .background(scheme.outlineVariant.copy(alpha = if (future) 0.3f else 0.8f))
            )
            if (count > 0) {
                Box(
                    Modifier
                        .width(BAR_WIDTH)
                        .height((CHART_HEIGHT * fraction).coerceAtLeast(BAR_WIDTH))
                        .clip(RoundedCornerShape(BAR_CORNER))
                        .background(fill)
                )
            }
        }
        Text(
            initial,
            style = MaterialTheme.typography.labelMedium,
            color = when {
                selected -> scheme.primary
                future -> scheme.onSurfaceVariant.copy(alpha = 0.5f)
                else -> scheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = HammockTheme.spacing.xs, bottom = HammockTheme.spacing.xs)
        )
    }
}

/** One highlight card: a poster when it is about one title, or a big word when it isn't. */
private data class Highlight(
    val key: String,
    val label: String,
    val value: String,
    val item: MediaItem?,
    val word: String? = null
)

/**
 * The year's highlights in a row you can swipe: the top-rated title, the quickest finish, the
 * longest book, who you came back to most and your top genre. Titles open their page.
 */
@Composable
fun Highlights(stats: YearStats, onOpenItem: (Long) -> Unit, modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    val highlights = highlights(stats)
    if (highlights.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        SectionHeader(stringResource(R.string.stats_highlights_title))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            // Bleeds to the screen edges so cards slide out of view instead of being cut at the margin.
            contentPadding = PaddingValues(horizontal = spacing.screenEdge),
            modifier = Modifier
                .bleed(spacing.screenEdge)
                .testTag(HistoryStatsTestTags.HIGHLIGHTS)
        ) {
            items(highlights, key = { it.key }) { highlight ->
                HighlightCard(highlight, onOpenItem)
            }
        }
    }
}

@Composable
private fun highlights(stats: YearStats): List<Highlight> = buildList {
    stats.topRated?.let { item ->
        add(Highlight("rated", stringResource(R.string.stats_top_rated), stars(item.rating ?: 0), item))
    }
    stats.quickest?.let { quickest ->
        val value = if (quickest.days == 0) {
            stringResource(R.string.stats_quickest_same_day)
        } else {
            pluralStringResource(R.plurals.stats_quickest_days, quickest.days, quickest.days)
        }
        add(Highlight("quickest", stringResource(R.string.stats_quickest), value, quickest.item))
    }
    stats.longestBook?.let { book ->
        val pages = book.totalUnits ?: 0
        add(
            Highlight(
                "longest",
                stringResource(R.string.stats_longest_book),
                pluralStringResource(R.plurals.detail_pages, pages, pages),
                book
            )
        )
    }
    stats.topCreator?.let { tally ->
        add(
            Highlight(
                "creator",
                stringResource(R.string.stats_top_creator),
                pluralStringResource(R.plurals.stats_titles, tally.count, tally.count),
                item = null,
                word = tally.name
            )
        )
    }
    stats.topGenre?.let { tally ->
        add(
            Highlight(
                "genre",
                stringResource(R.string.stats_top_genre),
                pluralStringResource(R.plurals.stats_titles, tally.count, tally.count),
                item = null,
                word = tally.name
            )
        )
    }
}

private fun stars(rating: Int) = "★".repeat(rating.coerceIn(0, 5))

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HighlightCard(highlight: Highlight, onOpenItem: (Long) -> Unit) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    val item = highlight.item
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
        modifier = Modifier
            .width(HIGHLIGHT_WIDTH)
            .clip(RoundedCornerShape(TILE_CORNER))
            .background(HammockTheme.cardColor)
            .then(
                if (item != null) {
                    Modifier.springyClickable(
                        onClickLabel = stringResource(R.string.action_open),
                        pressedScale = 0.96f,
                        onClick = { onOpenItem(item.id) }
                    )
                } else {
                    Modifier
                }
            )
            .semantics(mergeDescendants = true) {}
            .padding(spacing.md)
    ) {
        Text(
            highlight.label,
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (item != null) {
            PosterImage(
                source = item.source,
                imageRef = item.imageRef,
                type = item.type,
                contentDescription = null,
                size = ImageUrls.Size.THUMB,
                keepAspectRatio = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HIGHLIGHT_ART)
            )
            Column {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    maxLines = lines(1),
                    overflow = TextOverflow.Ellipsis
                )
                Text(highlight.value, style = MaterialTheme.typography.bodyMedium, color = scheme.primary)
            }
        } else {
            // No single title: the name itself is the picture, on the sunset container.
            Box(
                contentAlignment = Alignment.BottomStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = HIGHLIGHT_ART)
                    .clip(RoundedCornerShape(POSTER_CORNER))
                    .background(scheme.primaryContainer)
                    .padding(spacing.md)
            ) {
                Text(
                    highlight.word.orEmpty(),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = scheme.onPrimaryContainer,
                    maxLines = lines(3),
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(highlight.value, style = MaterialTheme.typography.bodyMedium, color = scheme.primary)
        }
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

/** Widens a row by [edge] on both sides, so it runs to the screen edges inside a padded list. */
private fun Modifier.bleed(edge: Dp): Modifier = layout { measurable, constraints ->
    val extra = (edge * 2).roundToPx()
    val placeable = measurable.measure(
        constraints.copy(minWidth = constraints.minWidth + extra, maxWidth = constraints.maxWidth + extra)
    )
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}

private const val DAYS_IN_WEEK = 7
private const val DAYS_IN_MONTH = 30.44f
private const val CM_PER_PAGE = 0.005f
private const val COUNT_MS = 700
private const val FADE_MS = 120
private val TILE_CORNER = 20.dp
private val POSTER_CORNER = 12.dp
private val ICON_DISC = 36.dp
private val ICON = 20.dp
private val CHART_HEIGHT = 96.dp
private val BAR_WIDTH = 14.dp
private val BAR_GAP = 2.dp
private val BAR_CORNER = 8.dp
private val FLOOR = 2.dp
private val HIGHLIGHT_WIDTH = 152.dp
private val HIGHLIGHT_ART = 112.dp
