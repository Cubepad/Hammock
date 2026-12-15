package app.hammock.ui.calendar

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hammock.R
import app.hammock.data.remote.ImageUrls
import app.hammock.domain.model.MediaType
import app.hammock.domain.rules.Release
import app.hammock.domain.rules.ReleaseDay
import app.hammock.ui.components.ChromeButton
import app.hammock.ui.components.EmptyState
import app.hammock.ui.components.GroupedGap
import app.hammock.ui.components.HEADER_RANGE
import app.hammock.ui.components.HammockCard
import app.hammock.ui.components.MediaRowCard
import app.hammock.ui.components.MediaTypeChip
import app.hammock.ui.components.Pill
import app.hammock.ui.components.PosterImage
import app.hammock.ui.components.ScreenHeader
import app.hammock.ui.components.SkyScaffold
import app.hammock.ui.components.groupedShape
import app.hammock.ui.components.lines
import app.hammock.ui.components.rememberHeaderCollapse
import app.hammock.ui.motion.entrance
import app.hammock.ui.motion.hammockSpring
import app.hammock.ui.motion.reduceMotion
import app.hammock.ui.motion.springyClickable
import app.hammock.ui.theme.HammockTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale
import kotlinx.coroutines.launch

object CalendarTestTags {
    const val CONTENT = "calendar-content"
    const val MONTH = "calendar-month"
    const val PREVIOUS = "calendar-previous"
    const val NEXT = "calendar-next"

    fun day(date: LocalDate) = "calendar-day-$date"
}

@Composable
fun CalendarRoute(
    onBack: () -> Unit,
    onOpenItem: (Long) -> Unit,
    viewModel: CalendarViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CalendarScreen(state, onBack = onBack, onOpenItem = onOpenItem, onShowMonth = viewModel::showMonth)
}

/**
 * The release calendar: a month grid where release days carry the poster of what comes out, and
 * under it that month's releases day by day. Tapping a day jumps to it; swiping the month or
 * using the arrows moves between months.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CalendarScreen(
    state: CalendarUiState,
    onBack: () -> Unit,
    onOpenItem: (Long) -> Unit,
    onShowMonth: (YearMonth) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = HammockTheme.spacing
    val rangePx = with(LocalDensity.current) { HEADER_RANGE.toPx() }
    val collapse = rememberHeaderCollapse(rangePx)
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val total = state.upcoming.days.sumOf { it.releases.size }
    var selected by rememberSaveable(state.month) { mutableStateOf<String?>(null) }
    SkyScaffold(
        collapse = collapse,
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        header = {
            ScreenHeader(
                title = stringResource(R.string.calendar_title),
                subtitle = if (state.isEmpty || state.loading) {
                    null
                } else {
                    pluralStringResource(R.plurals.calendar_subtitle, total, total)
                },
                collapse = collapse,
                leading = { ChromeButton(R.drawable.ic_arrow_back, stringResource(R.string.action_back), onBack) }
            )
        }
    ) {
        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }

            state.isEmpty -> EmptyState(
                icon = R.drawable.ic_calendar_month,
                title = stringResource(R.string.calendar_empty_title),
                body = stringResource(R.string.calendar_empty_body)
            )

            else -> {
                val days = state.upcoming.daysIn(state.month)
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        start = spacing.screenEdge,
                        end = spacing.screenEdge,
                        top = spacing.sm,
                        bottom =
                            spacing.section + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    ),
                    verticalArrangement = Arrangement.spacedBy(GroupedGap),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(CalendarTestTags.CONTENT)
                ) {
                    item(key = "month", contentType = "month") {
                        MonthCard(
                            state = state,
                            days = days,
                            selected = selected?.let(LocalDate::parse),
                            onShowMonth = onShowMonth,
                            onPickDay = { date ->
                                selected = date.toString()
                                val index = dayHeadingIndex(days, date)
                                if (index != null) scope.launch { listState.animateScrollToItem(index) }
                            },
                            modifier = Modifier.entrance(0)
                        )
                    }
                    if (days.isEmpty()) {
                        item(key = "none-${state.month}", contentType = "none") {
                            Text(
                                stringResource(R.string.calendar_empty_month),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = spacing.section, start = spacing.lg, end = spacing.lg)
                            )
                        }
                    }
                    days.forEachIndexed { dayIndex, day ->
                        item(key = "day-${day.date}", contentType = "heading") {
                            DayHeading(
                                date = day.date,
                                today = state.today,
                                highlighted = selected == day.date.toString(),
                                modifier = Modifier
                                    .padding(top = spacing.section, bottom = spacing.sm - GroupedGap)
                                    .animateItem()
                            )
                        }
                        itemsIndexed(
                            day.releases,
                            key = { _, release ->
                                "${day.date}-${release.item.id}-${release.episode?.season}-${release.episode?.episode}"
                            },
                            contentType = { _, _ -> "row" }
                        ) { index, release ->
                            ReleaseRow(
                                release = release,
                                shape = groupedShape(index, day.releases.size),
                                onOpen = { onOpenItem(release.item.id) },
                                modifier = Modifier
                                    .animateItem()
                                    .then(if (dayIndex == 0) Modifier.entrance(index + 1) else Modifier)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Where [date]'s heading sits in the list: after the month card, each day's heading and rows. */
private fun dayHeadingIndex(days: List<ReleaseDay>, date: LocalDate): Int? {
    var index = 1
    days.forEach {
        if (it.date == date) return index
        index += 1 + it.releases.size
    }
    return null
}

/** The month: its name between arrows, the weekday initials, and the grid of days. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MonthCard(
    state: CalendarUiState,
    days: List<ReleaseDay>,
    selected: LocalDate?,
    onShowMonth: (YearMonth) -> Unit,
    onPickDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val locale = locale()
    val threshold = with(LocalDensity.current) { SWIPE_THRESHOLD.toPx() }
    val still = reduceMotion()
    val title = remember(state.month, locale) {
        state.month.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "LLLLy"), locale))
    }
    HammockCard(
        modifier
            .testTag(CalendarTestTags.MONTH)
            .pointerInput(state.previousMonth, state.nextMonth) {
                var dragged = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = {
                        val target = when {
                            dragged < -threshold -> state.nextMonth
                            dragged > threshold -> state.previousMonth
                            else -> null
                        }
                        target?.let(onShowMonth)
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        dragged += amount
                    }
                )
            }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MonthArrow(
                icon = R.drawable.ic_chevron_left,
                description = stringResource(R.string.calendar_previous_month),
                target = state.previousMonth,
                onShowMonth = onShowMonth,
                modifier = Modifier.testTag(CalendarTestTags.PREVIOUS)
            )
            Text(
                title,
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            MonthArrow(
                icon = R.drawable.ic_chevron_right,
                description = stringResource(R.string.calendar_next_month),
                target = state.nextMonth,
                onShowMonth = onShowMonth,
                modifier = Modifier.testTag(CalendarTestTags.NEXT)
            )
        }
        // The new month slides in from the side you moved towards.
        AnimatedContent(
            targetState = state.month,
            transitionSpec = {
                if (still) {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                } else {
                    val later = targetState.isAfter(initialState)
                    (slideInHorizontally(hammockSpring()) { if (later) it / 3 else -it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally(hammockSpring()) { if (later) -it / 3 else it / 3 } + fadeOut())
                }
            },
            label = "month"
        ) { month ->
            MonthGrid(
                month = month,
                days = if (month == state.month) days else state.upcoming.daysIn(month),
                today = state.today,
                selected = selected,
                onPickDay = onPickDay
            )
        }
    }
}

@Composable
private fun MonthArrow(
    icon: Int,
    description: String,
    target: YearMonth?,
    onShowMonth: (YearMonth) -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(onClick = { target?.let(onShowMonth) }, enabled = target != null, modifier = modifier) {
        Icon(painterResource(icon), description)
    }
}

/** Weekday initials, then the month's weeks; the week starts on the locale's first day. */
@Composable
private fun MonthGrid(
    month: YearMonth,
    days: List<ReleaseDay>,
    today: LocalDate,
    selected: LocalDate?,
    onPickDay: (LocalDate) -> Unit
) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    val locale = locale()
    val firstDay = remember(locale) { WeekFields.of(locale).firstDayOfWeek }
    val byDate = remember(days) { days.associateBy { it.date } }
    val lead = (month.atDay(1).dayOfWeek.value - firstDay.value + DAYS_IN_WEEK) % DAYS_IN_WEEK
    val cells = lead + month.lengthOfMonth()
    val weeks = (cells + DAYS_IN_WEEK - 1) / DAYS_IN_WEEK
    Column(verticalArrangement = Arrangement.spacedBy(CELL_GAP)) {
        Row(horizontalArrangement = Arrangement.spacedBy(CELL_GAP), modifier = Modifier.clearAndSetSemantics {}) {
            repeat(DAYS_IN_WEEK) { i ->
                Text(
                    firstDay.plus(i.toLong()).getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = spacing.xs)
                )
            }
        }
        repeat(weeks) { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(CELL_GAP)) {
                repeat(DAYS_IN_WEEK) { column ->
                    val dayOfMonth = week * DAYS_IN_WEEK + column - lead + 1
                    if (dayOfMonth < 1 || dayOfMonth > month.lengthOfMonth()) {
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(CELL_RATIO)
                        )
                    } else {
                        val date = month.atDay(dayOfMonth)
                        DayCell(
                            date = date,
                            day = byDate[date],
                            today = today,
                            selected = selected == date,
                            onPick = { onPickDay(date) },
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(CELL_RATIO)
                        )
                    }
                }
            }
        }
    }
}

/**
 * One day. A release day is filled with the poster of what comes out, with the day number on a
 * shade at its foot and "+2" when more come out that day. Today is ringed in the accent; days
 * already gone are faint.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DayCell(
    date: LocalDate,
    day: ReleaseDay?,
    today: LocalDate,
    selected: Boolean,
    onPick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val past = date.isBefore(today)
    val isToday = date == today
    val shape = RoundedCornerShape(CELL_CORNER)
    val still = reduceMotion()
    val lift by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = if (still) snap() else hammockSpring(),
        label = "lift"
    )
    val dayName = remember(date) { date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)) }
    val lead = day?.releases?.first()
    val described = if (day != null) {
        pluralStringResource(R.plurals.calendar_day_releases, day.releases.size, dayName, day.releases.size)
    } else {
        dayName
    }
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = lift
                scaleY = lift
            }
            .clip(shape)
            .then(
                when {
                    selected -> Modifier.border(2.dp, scheme.onSurface, shape)
                    isToday -> Modifier.border(2.dp, scheme.primary, shape)
                    else -> Modifier
                }
            )
            .then(
                if (day != null) {
                    Modifier.springyClickable(
                        onClickLabel = stringResource(R.string.calendar_show_day),
                        pressedScale = 0.92f,
                        onClick = onPick
                    )
                } else {
                    Modifier
                }
            )
            .semantics(mergeDescendants = true) {
                contentDescription = described
                this.selected = selected
            }
            .testTag(CalendarTestTags.day(date))
    ) {
        if (lead != null) {
            PosterImage(
                source = lead.item.source,
                imageRef = lead.item.imageRef,
                type = lead.item.type,
                contentDescription = null,
                size = ImageUrls.Size.THUMB,
                keepAspectRatio = false,
                shape = shape,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Shade))
            )
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 6.dp, bottom = 4.dp)
            )
            if (day.releases.size > 1) {
                Text(
                    "+${day.releases.size - 1}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onPrimary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(scheme.primary)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        } else {
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    isToday -> scheme.primary
                    past -> scheme.onSurfaceVariant.copy(alpha = 0.45f)
                    else -> scheme.onSurfaceVariant
                },
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

/** A day's heading: the full date, and how far off it is when that's soon. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DayHeading(date: LocalDate, today: LocalDate, highlighted: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val locale = locale()
    val title = remember(date, locale) {
        date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale))
    }
    val days = ChronoUnit.DAYS.between(today, date).toInt()
    val relative = when {
        days == 0 -> stringResource(R.string.calendar_today)
        days == 1 -> stringResource(R.string.calendar_tomorrow)
        days < RELATIVE_DAYS -> pluralStringResource(R.plurals.calendar_in_days, days, days)
        else -> null
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth()) {
        Text(
            title,
            style = MaterialTheme.typography.titleLargeEmphasized,
            color = if (highlighted) scheme.primary else scheme.onSurface,
            maxLines = lines(1),
            modifier = Modifier
                .weight(1f, fill = false)
                .semantics { heading() }
        )
        relative?.let {
            Pill(
                it,
                Modifier.padding(start = HammockTheme.spacing.sm),
                container = if (days <= 1) scheme.primaryContainer else scheme.surfaceContainerHigh,
                content = if (days <= 1) scheme.onPrimaryContainer else scheme.onSurfaceVariant
            )
        }
    }
}

/** One release: the title, and what comes out (an episode, a premiere, or the release itself). */
@Composable
private fun ReleaseRow(
    release: Release,
    shape: Shape,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val item = release.item
    val episode = release.episode
    val meta = when {
        episode != null -> {
            val number = stringResource(R.string.progress_episode, episode.season, episode.episode)
            episode.title?.takeIf { it.isNotBlank() }?.let { stringResource(R.string.calendar_episode, number, it) }
                ?: number
        }

        item.type == MediaType.TV -> stringResource(R.string.calendar_premiere)

        else -> stringResource(R.string.calendar_release_day)
    }
    MediaRowCard(
        source = item.source,
        imageRef = item.imageRef,
        type = item.type,
        title = item.title,
        meta = meta,
        supporting = item.subtitle,
        shape = shape,
        modifier = modifier.springyClickable(
            onClickLabel = stringResource(R.string.action_open),
            pressedScale = 0.97f,
            onClick = onOpen
        ),
        extra = { MediaTypeChip(item.type) }
    )
}

@Composable
private fun locale(): Locale = LocalConfiguration.current.locales[0]

private const val DAYS_IN_WEEK = 7
private const val RELATIVE_DAYS = 14
private const val CELL_RATIO = 0.72f
private val CELL_GAP = 4.dp
private val CELL_CORNER = 10.dp
private val SWIPE_THRESHOLD = 72.dp
private val Shade = Color(0xCC140B08)
