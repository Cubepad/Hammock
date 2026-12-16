package app.hammock.ui.review

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.hammock.R
import app.hammock.data.remote.ImageUrls
import app.hammock.domain.model.MediaItem
import app.hammock.domain.rules.YearReview
import app.hammock.ui.components.MediaTypeNavOrder
import app.hammock.ui.components.PosterImage
import app.hammock.ui.components.iconRes
import app.hammock.ui.components.pluralLabelRes
import app.hammock.ui.components.posterAspectRatio
import app.hammock.ui.history.CountUp
import app.hammock.ui.motion.hammockSpring
import app.hammock.ui.motion.reduceMotion
import app.hammock.ui.theme.HammockTheme
import app.hammock.ui.theme.HeroNumber
import java.text.NumberFormat
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** A page's frame: left-aligned, filling the screen, scrolling only when large text needs it to. */
@Composable
private fun PageFrame(
    arrangement: Arrangement.Vertical = Arrangement.Center,
    content: @Composable ColumnScope.() -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            verticalArrangement = arrangement,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(vertical = HammockTheme.spacing.lg),
            content = content
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Headline(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.displaySmallEmphasized,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier
            .padding(horizontal = HammockTheme.spacing.screenEdge)
            .semantics { heading() }
    )
}

@Composable
private fun Support(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = HammockTheme.spacing.screenEdge, vertical = HammockTheme.spacing.xs)
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OpeningPage(review: YearReview, active: Boolean) {
    PageFrame {
        if (review.posters.isNotEmpty()) {
            PosterHammock(
                review.posters,
                play = active,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            )
        }
        Text(
            stringResource(if (review.soFar) R.string.review_title_so_far else R.string.review_title, review.year),
            style = MaterialTheme.typography.displayLargeEmphasized,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .padding(horizontal = HammockTheme.spacing.screenEdge)
                .reveal(active, 0)
                .semantics { heading() }
        )
        Support(stringResource(R.string.review_opening_body), Modifier.reveal(active, 1))
    }
}

@Composable
internal fun TotalsPage(review: YearReview, active: Boolean) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    val total = review.summary.total
    val counts = MediaTypeNavOrder.mapNotNull { type ->
        review.summary.byType[type]?.takeIf { it > 0 }?.let { type to it }
    }
    val most = counts.maxOf { it.second }
    PageFrame {
        Column(
            Modifier
                .padding(horizontal = spacing.screenEdge)
                .semantics(mergeDescendants = true) { heading() }
        ) {
            CountUp(if (active) total else 0) {
                Text(it.toString(), style = HeroNumber, color = scheme.primary)
            }
            Text(
                pluralStringResource(R.plurals.history_total_label, total),
                style = MaterialTheme.typography.headlineSmall,
                color = scheme.onBackground
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
            modifier = Modifier.padding(start = spacing.screenEdge, end = spacing.screenEdge, top = spacing.section)
        ) {
            counts.forEachIndexed { index, (type, count) ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    modifier = Modifier
                        .reveal(active, index + 1)
                        .semantics(mergeDescendants = true) {}
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(type.iconRes()), null, tint = scheme.primary)
                        Text(
                            stringResource(type.pluralLabelRes()),
                            style = MaterialTheme.typography.titleMedium,
                            color = scheme.onBackground,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = spacing.md)
                        )
                        Text(
                            count.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            color = scheme.onBackground
                        )
                    }
                    GrowingBar(count / most.toFloat(), active)
                }
            }
        }
    }
}

/** A bar that springs out to [fraction] of the width once its page arrives. */
@Composable
private fun GrowingBar(fraction: Float, active: Boolean) {
    val still = reduceMotion()
    var started by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(active) { if (active) started = true }
    val grown by animateFloatAsState(
        if (started || still) fraction else 0f,
        if (still) snap() else spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow),
        label = "bar"
    )
    Box(
        Modifier
            .fillMaxWidth(grown.coerceIn(MIN_BAR, 1f))
            .height(BAR_HEIGHT)
            .background(MaterialTheme.colorScheme.primary, CircleShape)
    )
}

@Composable
internal fun MonthsPage(review: YearReview, active: Boolean) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    val locale = locale()
    val stats = review.stats
    val busiest = stats.busiestMonth ?: return
    val peak = stats.perMonth[busiest.value - 1]
    val still = reduceMotion()
    PageFrame {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.screenEdge)
                // The sentence below says what the chart is for.
                .clearAndSetSemantics {}
        ) {
            stats.perMonth.forEachIndexed { index, count ->
                val month = Month.of(index + 1)
                val grown = remember { Animatable(if (still) 1f else 0f) }
                LaunchedEffect(active) {
                    if (!active || grown.value == 1f) return@LaunchedEffect
                    delay(index * MONTH_STAGGER_MS)
                    grown.animateTo(1f, hammockSpring())
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Box(Modifier.height(CHART_HEIGHT), contentAlignment = Alignment.BottomCenter) {
                        val height = (CHART_HEIGHT * (count / peak.toFloat()) * grown.value).coerceAtLeast(MARK_HEIGHT)
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(height)
                                .background(
                                    when {
                                        month == busiest -> scheme.primary
                                        count == 0 -> scheme.onBackground.copy(alpha = QUIET_ALPHA)
                                        else -> scheme.primary.copy(alpha = OTHER_MONTH_ALPHA)
                                    },
                                    CircleShape
                                )
                        )
                    }
                    Text(
                        month.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (month == busiest) scheme.primary else scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = spacing.sm)
                    )
                }
            }
        }
        Headline(
            stringResource(R.string.review_busiest, busiest.getDisplayName(TextStyle.FULL_STANDALONE, locale)),
            Modifier
                .padding(top = spacing.section)
                .reveal(active, 4)
        )
        Support(pluralStringResource(R.plurals.review_busiest_count, peak, peak), Modifier.reveal(active, 5))
    }
}

@Composable
internal fun TimePage(review: YearReview, active: Boolean) {
    val locale = locale()
    val numbers = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val hours = (review.minutesWatched / MINUTES_IN_HOUR).roundToInt()
    val pages = review.stats.pagesRead
    PageFrame(Arrangement.spacedBy(HammockTheme.spacing.section, Alignment.CenterVertically)) {
        if (hours > 0) {
            val days = (hours / HOURS_IN_DAY).roundToInt()
            BigFact(
                value = hours,
                format = numbers::format,
                label = pluralStringResource(R.plurals.review_hours, hours),
                support = if (days >= 2) pluralStringResource(R.plurals.review_hours_days, days, days) else null,
                active = active,
                order = 0
            )
        }
        if (pages > 0) {
            // As on the History tile: a sheet is about a tenth of a millimetre and holds two pages.
            val cm = (pages * CM_PER_PAGE).roundToInt()
            BigFact(
                value = pages,
                format = numbers::format,
                label = pluralStringResource(R.plurals.review_pages, pages),
                support = if (cm >= 1) stringResource(R.string.stats_pages_stack, numbers.format(cm)) else null,
                active = active,
                order = 2
            )
        }
    }
}

@Composable
private fun BigFact(
    value: Int,
    format: (Int) -> String,
    label: String,
    support: String?,
    active: Boolean,
    order: Int
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .reveal(active, order)
            .semantics(mergeDescendants = true) {}
    ) {
        Column(Modifier.padding(horizontal = HammockTheme.spacing.screenEdge)) {
            CountUp(if (active) value else 0) {
                Text(format(it), style = HeroNumber, color = scheme.primary, maxLines = 1)
            }
            Text(label, style = MaterialTheme.typography.headlineSmall, color = scheme.onBackground)
        }
        support?.let { Support(it) }
    }
}

@Composable
internal fun FavouritesPage(review: YearReview, active: Boolean) {
    val spacing = HammockTheme.spacing
    val favourites = review.favourites
    PageFrame {
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.screenEdge)
        ) {
            favourites.forEachIndexed { index, item ->
                // The best one leads, larger than the rest.
                FavouritePoster(
                    item,
                    Modifier
                        .weight(if (index == 0) LEAD_WEIGHT else 1f, fill = favourites.size > 1)
                        .widthIn(max = LEAD_MAX)
                        .reveal(active, index)
                )
            }
        }
        Headline(
            pluralStringResource(R.plurals.review_favourites, favourites.size),
            Modifier
                .padding(top = spacing.section, bottom = spacing.sm)
                .reveal(active, 3)
        )
        favourites.forEachIndexed { index, item -> FavouriteRow(item, Modifier.reveal(active, index + 4)) }
    }
}

@Composable
private fun FavouriteRow(item: MediaItem, modifier: Modifier) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    val rating = item.rating ?: 0
    val spoken = "${item.title}, ${stringResource(R.string.rating_stars_short, rating)}"
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.screenEdge, vertical = spacing.xs)
            .clearAndSetSemantics { contentDescription = spoken }
    ) {
        Text(
            item.title,
            style = MaterialTheme.typography.titleMedium,
            color = scheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = spacing.md)
        )
        repeat(rating) {
            Icon(painterResource(R.drawable.ic_star_filled), null, Modifier.size(STAR), tint = scheme.primary)
        }
    }
}

@Composable
private fun FavouritePoster(item: MediaItem, modifier: Modifier) {
    PosterImage(
        source = item.source,
        imageRef = item.imageRef,
        type = item.type,
        contentDescription = null,
        size = ImageUrls.Size.DETAIL,
        keepAspectRatio = false,
        modifier = modifier
            .aspectRatio(item.type.posterAspectRatio())
            .shadow(8.dp, HammockTheme.tokens.posterShape)
    )
}

/** What the year leaned towards: each thing named in large type, with one line about it. */
@Composable
internal fun TastePage(review: YearReview, active: Boolean) {
    val stats = review.stats
    val genre = stats.topGenre?.let {
        it.name to pluralStringResource(R.plurals.review_genre, it.count, it.count)
    }
    val creator = stats.topCreator?.let {
        it.name to pluralStringResource(R.plurals.review_creator, it.count, it.count)
    }
    val streak = stats.streak?.takeIf { it.weeks >= 2 }?.let {
        pluralStringResource(R.plurals.stats_streak_value, it.weeks, it.weeks) to stringResource(R.string.review_streak)
    }
    PageFrame(Arrangement.spacedBy(HammockTheme.spacing.section, Alignment.CenterVertically)) {
        listOfNotNull(genre, creator, streak).forEachIndexed { index, (name, about) ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .reveal(active, index * 2)
                    .semantics(mergeDescendants = true) {}
            ) {
                Headline(name)
                Support(about)
            }
        }
    }
}

@Composable
internal fun CardPage(review: YearReview, active: Boolean, layer: GraphicsLayer) {
    PageFrame {
        ShareCard(
            review,
            layer,
            Modifier
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = HammockTheme.spacing.screenEdge)
                .widthIn(max = CARD_MAX_WIDTH)
                .fillMaxWidth()
                .reveal(active, 0)
                .shadow(12.dp, HammockTheme.tokens.cardShape)
                .clip(HammockTheme.tokens.cardShape)
        )
    }
}

@Composable
private fun locale(): Locale = LocalConfiguration.current.locales[0]

private const val MONTH_STAGGER_MS = 45L
private const val MINUTES_IN_HOUR = 60f
private const val HOURS_IN_DAY = 24f
private const val CM_PER_PAGE = 0.005f
private const val LEAD_WEIGHT = 1.6f
private const val MIN_BAR = 0.02f
private const val OTHER_MONTH_ALPHA = 0.4f
private val BAR_HEIGHT = 10.dp
private val CHART_HEIGHT = 220.dp
private val LEAD_MAX = 220.dp
private val STAR = 18.dp
private val CARD_MAX_WIDTH = 420.dp
