package app.hammock.ui.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.color.ColorProviders
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.unit.ColorProvider
import app.hammock.AppIntents
import app.hammock.R
import app.hammock.data.remote.ImageUrls
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.ProgressRepository
import app.hammock.data.repository.SettingsRepository
import app.hammock.domain.model.ColourTheme
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.ui.components.PosterSeeds
import app.hammock.ui.components.ProgressSummary
import app.hammock.ui.components.iconRes
import app.hammock.ui.components.onTheGo
import app.hammock.ui.theme.themeColors
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest

/** One "Now" item as the widget draws it. */
data class NowWidgetEntry(
    val itemId: Long,
    val type: MediaType,
    val title: String,
    val words: WidgetWords,
    val fraction: Float?,
    val poster: Bitmap?,
    /** The card's own colour, taken from the poster, or from the theme when there is none. */
    val colour: Int,
    /** What the step button says aloud, or null when the item has no step (movies, endless games). */
    val step: String?,
    /** True when the step finishes the item rather than moving it on. */
    val stepFinishes: Boolean
)

@EntryPoint
@InstallIn(SingletonComponent::class)
interface NowWidgetEntryPoint {
    fun media(): MediaRepository
    fun progress(): ProgressRepository
    fun settings(): SettingsRepository
}

/**
 * The home screen widget: the Continue card from Home. Each card is the item's whole poster on its
 * own colours, what comes next, and the same one-tap step as in the app (next episode, +10 pages,
 * +5%). Tapping anywhere else opens the item. The shape follows the widget's size:
 * - One row: [StripCard], poster, words and step in a line.
 * - Two by two: [SquareCard], the number large beside the poster.
 * - Taller than wide: [CoverCard], the poster over the words.
 * - Wide: [WideCard], and from three rows up the next two things on the go under it.
 *
 * It redraws when progress changes (see [NowWidgetUpdater]) and once a day.
 */
class NowWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entries = entries(context)
        val first = entries.first()
        val themes = EntryPointAccessors.fromApplication(context, NowWidgetEntryPoint::class.java)
            .settings().settings.map { it.colours }.distinctUntilChanged()
        val firstTheme = themes.first()
        provideContent {
            // Followed rather than read once: a second tap on the step must draw its own result.
            val now by entries.collectAsState(first)
            val theme by themes.collectAsState(firstTheme)
            val look = widgetLook(theme, context)
            CompositionLocalProvider(LocalWidgetLook provides look) {
                GlanceTheme(colors = look.colors) { Content(now) }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun entries(context: Context): Flow<List<NowWidgetEntry>> {
        val deps = EntryPointAccessors.fromApplication(context, NowWidgetEntryPoint::class.java)
        val shown = combine(
            deps.media().observeLibrary(),
            deps.progress().observeAllProgress(),
            deps.progress().observeEpisodeCounts(),
            deps.progress().observeReturned()
        ) { items, progress, counts, returned -> onTheGo(items, progress, counts, returned).take(MAX_ITEMS) }
            .distinctUntilChanged()
        val theme = deps.settings().settings.map { it.colours }.distinctUntilChanged()
        return combine(shown, theme, ::Pair)
            .mapLatest { (shown, theme) ->
                val fallback = themeColors(theme, dark = false, context).scheme.primary.toArgb()
                shown.map { (item, summary) -> entry(context, deps, item, summary, fallback) }
            }
            .flowOn(Dispatchers.Default)
    }

    private suspend fun entry(
        context: Context,
        deps: NowWidgetEntryPoint,
        item: MediaItem,
        summary: ProgressSummary?,
        fallback: Int
    ): NowWidgetEntry {
        val upNext = if (item.type == MediaType.TV) deps.progress().upNext(item.id) else null
        val words = widgetWords(context.resources, item, summary, upNext, LocalDate.now())
        val finishes = summary?.complete == true
        val poster = poster(context, ImageUrls.poster(item.source, item.imageRef, ImageUrls.Size.GRID))
        val seed = item.imageRef?.let { ref ->
            poster?.let { PosterSeeds.compute(PosterSeeds.key(item.source, ref), it.asImage()) }
        }
        return NowWidgetEntry(
            itemId = item.id,
            type = item.type,
            title = item.title,
            words = words,
            fraction = summary?.fraction,
            poster = poster,
            colour = cardColour(seed?.toArgb() ?: fallback),
            step = words.step?.let { stepDescription(context, item.type, item.title, finishes) },
            stepFinishes = finishes
        )
    }

    /** Posters come from Coil's disk cache when they have been seen in the app; small, software bitmaps. */
    private suspend fun poster(context: Context, url: String?): Bitmap? {
        url ?: return null
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(POSTER_PX_WIDTH, POSTER_PX_HEIGHT)
            .allowHardware(false)
            .build()
        val result = SingletonImageLoader.get(context).execute(request)
        return (result as? SuccessResult)?.image?.toBitmap()
    }

    companion object {
        private const val MAX_ITEMS = 3
        private const val POSTER_PX_WIDTH = 342
        private const val POSTER_PX_HEIGHT = 513

        suspend fun refresh(context: Context) = NowWidget().updateAll(context)
    }
}

class NowWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NowWidget()
}

/** The step button's spoken label, matching the Continue card's, or null for movies. */
private fun stepDescription(context: Context, type: MediaType, title: String, finishes: Boolean): String? {
    if (finishes) {
        return context.getString(R.string.action_finish_description, title)
    }
    return when (type) {
        MediaType.TV -> context.getString(R.string.shelf_step_tv_description, title)
        MediaType.BOOK -> context.getString(R.string.shelf_step_book_description, title)
        MediaType.GAME -> context.getString(R.string.shelf_step_game_description, title)
        MediaType.MOVIE -> null
    }
}

/**
 * The widget's step button: the same quick step as the Continue cards, run straight from the
 * home screen. The widget redraws itself once the change lands.
 */
class StepAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ItemIdKey] ?: return
        val deps = EntryPointAccessors.fromApplication(context, NowWidgetEntryPoint::class.java)
        val item = deps.media().getItem(id) ?: return
        deps.progress().quickStep(item)
        NowWidget.refresh(context)
    }

    companion object {
        val ItemIdKey = ActionParameters.Key<Long>("itemId")
    }
}

/** The app's colour theme as the widget wears it. The home screen picks light or dark itself. */
private class WidgetLook(
    val colors: ColorProviders,
    val skyTop: ColorProvider,
    val skyMiddle: ColorProvider,
    /** Words and icons on the white step button. */
    val onButton: ColorProvider
)

private fun widgetLook(theme: ColourTheme, context: Context): WidgetLook {
    val light = themeColors(theme, dark = false, context)
    val dark = themeColors(theme, dark = true, context)
    return WidgetLook(
        colors = ColorProviders(light = light.scheme, dark = dark.scheme),
        skyTop = ColorProvider(day = light.sunset.skyTop, night = dark.sunset.skyTop),
        skyMiddle = ColorProvider(day = light.sunset.skyMid, night = dark.sunset.skyMid),
        onButton = if (theme == ColourTheme.Hammock) OnButton else ColorProvider(light.scheme.onPrimaryContainer)
    )
}

private val LocalWidgetLook = staticCompositionLocalOf<WidgetLook> { error("No widget look") }

/** Cards are always dark enough for white, in both themes. */
private val OnCard = ColorProvider(Color.White)
private val OnCardSoft = ColorProvider(Color(0xE0FFFFFF))
private val OnButton = ColorProvider(Color(0xFF2A120A))

@Composable
private fun Content(entries: List<NowWidgetEntry>) {
    val size = LocalSize.current
    val first = entries.firstOrNull()
    when {
        first == null -> Empty(size)
        size.width >= WIDE_WIDTH && size.height >= STACK_HEIGHT && entries.size > 1 -> Stack(entries, size)
        else -> Card(first, size)
    }
}

/** The biggest size: the first item's card, and under it the next one or two. */
@Composable
private fun Stack(entries: List<NowWidgetEntry>, size: DpSize) {
    val rest = entries.drop(1)
    Column(GlanceModifier.fillMaxSize()) {
        Card(entries.first(), DpSize(size.width, size.height - STACK_ROW - STACK_GAP))
        Spacer(GlanceModifier.height(STACK_GAP))
        Row {
            val width = (size.width - STACK_GAP * (rest.size - 1)) / rest.size
            rest.forEachIndexed { index, entry ->
                if (index > 0) Spacer(GlanceModifier.width(STACK_GAP))
                Card(entry, DpSize(width, STACK_ROW))
            }
        }
    }
}

/** One item, laid out for [size]. */
@Composable
private fun Card(entry: NowWidgetEntry, size: DpSize) {
    val context = LocalContext.current
    Box(
        modifier = GlanceModifier
            .size(size.width, size.height)
            .cornerRadius(CARD_CORNER)
            .clickable(actionStartActivity(AppIntents.open(context, entry.itemId)))
            .semantics { contentDescription = entry.spoken(context) }
    ) {
        Image(
            provider = ImageProvider(backdrop(entry.poster, entry.colour, size.width / size.height)),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = GlanceModifier.fillMaxSize()
        )
        val wide = size.width >= WIDE_WIDTH
        // The number needs a readable column beside the poster.
        val square = entry.words.number != null && size.width >= SQUARE_WIDTH && size.height < size.width * TALL
        when {
            size.height < if (wide) WIDE_HEIGHT else SQUARE_HEIGHT -> StripCard(entry, size)
            wide -> WideCard(entry, size)
            square -> SquareCard(entry, size)
            size.height < COVER_HEIGHT -> StripCard(entry, size)
            else -> CoverCard(entry, size)
        }
    }
}

/** One row: the poster, then the title over where you are. Wide ones add the detail and centre the step. */
@Composable
private fun StripCard(entry: NowWidgetEntry, size: DpSize) {
    val wide = size.width >= WIDE_WIDTH
    val posterHeight = size.height - STRIP_PADDING * 2
    val posterWidth = posterHeight * POSTER_ASPECT
    val step = if (wide) minOf(STRIP_STEP, posterHeight) else SMALL_STEP
    val room = size.width - STRIP_PADDING * 2 - posterWidth - GAP
    // A short strip has no height to spare for the line.
    val bar = entry.fraction.takeIf { size.height >= STRIP_BAR_HEIGHT * widgetFontScale(LocalContext.current) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = GlanceModifier.fillMaxSize().padding(STRIP_PADDING)
    ) {
        Poster(entry, posterWidth, posterHeight)
        Spacer(GlanceModifier.width(GAP))
        if (wide) {
            val textWidth = if (entry.step != null) room - step - STRIP_STEP_GAP else room
            Column(GlanceModifier.defaultWeight()) {
                WidgetText(entry.title, WidgetTextStyle.Title, OnCard, textWidth)
                Spacer(GlanceModifier.height(2.dp))
                LineAndDetail(entry.words, textWidth)
                bar?.let {
                    Spacer(GlanceModifier.height(6.dp))
                    Bar(it, textWidth)
                }
            }
            StepButton(entry, step, step)
        } else {
            val textWidth = if (entry.step != null) room - step - 6.dp else room
            Column(GlanceModifier.defaultWeight()) {
                WidgetText(entry.title, WidgetTextStyle.SmallTitle, OnCard, room)
                Spacer(GlanceModifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(GlanceModifier.width(textWidth)) {
                        WidgetText(entry.words.line, WidgetTextStyle.Strong, OnCardSoft, textWidth, shrink = true)
                        bar?.let {
                            Spacer(GlanceModifier.height(6.dp))
                            Bar(it, textWidth)
                        }
                    }
                    if (entry.step != null) Spacer(GlanceModifier.width(6.dp))
                    StepButton(entry, step, step)
                }
            }
        }
    }
}

/** "S2 · E1  Ouroboros", with the detail left out when there is no real room for it. */
@Composable
private fun LineAndDetail(words: WidgetWords, width: Dp) {
    val used = widgetTextWidth(LocalContext.current, words.line, WidgetTextStyle.Strong) + 8.dp
    Row {
        WidgetText(words.line, WidgetTextStyle.Strong, OnCard, width)
        words.detail?.takeIf { width - used >= DETAIL_ROOM }?.let {
            Spacer(GlanceModifier.width(8.dp))
            WidgetText(it, WidgetTextStyle.Body, OnCardSoft, width - used)
        }
    }
}

/** Two by two: the whole poster, and beside it the season small, the episode large, and the step. */
@Composable
private fun SquareCard(entry: NowWidgetEntry, size: DpSize) {
    val scale = widgetFontScale(LocalContext.current)
    val inner = size.width - SQUARE_PADDING * 2
    val footer = TITLE_LINE * scale + (if (entry.fraction != null) BAR_HEIGHT + 3.dp else 0.dp)
    val height = size.height - SQUARE_PADDING - 8.dp - footer - 9.dp
    val posterWidth = minOf(height * POSTER_ASPECT, size.width * 0.49f)
    val column = inner - posterWidth - GAP
    Column(GlanceModifier.fillMaxSize().padding(start = SQUARE_PADDING, top = SQUARE_PADDING, end = SQUARE_PADDING)) {
        Row {
            Poster(entry, posterWidth, height)
            Spacer(GlanceModifier.width(GAP))
            Column(GlanceModifier.width(column).height(height)) {
                Spacer(GlanceModifier.height(3.dp))
                entry.words.unit?.let { WidgetText(it, WidgetTextStyle.Label, OnCardSoft, column, shrink = true) }
                entry.words.number?.let { WidgetText(it, WidgetTextStyle.Number, OnCard, column, shrink = true) }
                Spacer(GlanceModifier.defaultWeight())
                val left = height - NUMBER_BLOCK * scale
                StepButton(entry, column, minOf(column, left, MAX_ROUND_STEP))
            }
        }
        Spacer(GlanceModifier.height(8.dp))
        // In from the poster's edge by as much as its corner rounds off.
        Column(GlanceModifier.padding(start = 2.dp)) {
            WidgetText(entry.title, WidgetTextStyle.Title, OnCard, inner - 4.dp)
            entry.fraction?.let {
                Spacer(GlanceModifier.height(3.dp))
                Bar(it, inner - 4.dp)
            }
        }
    }
}

/** Taller than wide: the poster takes the width, and the words, the step and the line sit under it. */
@Composable
private fun CoverCard(entry: NowWidgetEntry, size: DpSize) {
    val scale = widgetFontScale(LocalContext.current)
    val inner = size.width - STRIP_PADDING * 2
    val step = if (entry.step != null) COVER_STEP else 0.dp
    val words = maxOf(COVER_WORDS * scale, step)
    val bar = if (entry.fraction != null) BAR_HEIGHT + 8.dp else 0.dp
    val textWidth = inner - 8.dp - (if (entry.step != null) step + 8.dp else 0.dp)
    Column(GlanceModifier.fillMaxSize().padding(STRIP_PADDING)) {
        Poster(entry, inner, size.height - STRIP_PADDING * 2 - 9.dp - words - bar)
        Spacer(GlanceModifier.height(9.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = GlanceModifier.fillMaxWidth().height(words).padding(horizontal = 4.dp)
        ) {
            Column(GlanceModifier.defaultWeight()) {
                WidgetText(entry.title, WidgetTextStyle.LargeTitle, OnCard, textWidth)
                WidgetText(entry.words.line, WidgetTextStyle.Body, OnCardSoft, textWidth)
            }
            StepButton(entry, step, step)
        }
        entry.fraction?.let {
            Spacer(GlanceModifier.height(8.dp))
            Row(GlanceModifier.padding(horizontal = 4.dp)) { Bar(it, inner - 8.dp) }
        }
    }
}

/** Wide: the poster at full height, what's next as the biggest words, and the step spelled out. */
@Composable
private fun WideCard(entry: NowWidgetEntry, size: DpSize) {
    val scale = widgetFontScale(LocalContext.current)
    val height = size.height - SQUARE_PADDING * 2
    val posterWidth = minOf(height * POSTER_ASPECT, size.width * 0.38f)
    val textWidth = size.width - SQUARE_PADDING * 2 - posterWidth - 16.dp - 2.dp
    val words = entry.words
    // With less height, first the detail goes and then the line, so nothing is ever squashed.
    val always = (WIDE_TITLE + WIDE_LEAD) * scale + (if (entry.step != null) PILL_HEIGHT + 12.dp else 0.dp)
    val withBar = always + (if (entry.fraction != null) BAR_HEIGHT + 10.dp else 0.dp)
    val showBar = withBar <= height
    val showDetail = (if (showBar) withBar else always) + WIDE_DETAIL * scale <= height
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = GlanceModifier.fillMaxSize().padding(SQUARE_PADDING)
    ) {
        Poster(entry, posterWidth, height)
        Spacer(GlanceModifier.width(16.dp))
        Column(GlanceModifier.width(textWidth)) {
            if (words.number != null) {
                WidgetText(entry.title, WidgetTextStyle.Button, OnCardSoft, textWidth)
                WidgetText(words.line, WidgetTextStyle.Lead, OnCard, textWidth, shrink = true)
            } else {
                // Nothing to count, so the title is the thing to read.
                WidgetText(words.line, WidgetTextStyle.Button, OnCardSoft, textWidth)
                WidgetText(entry.title, WidgetTextStyle.LargeTitle, OnCard, textWidth, maxLines = 2)
            }
            words.detail?.takeIf { showDetail }?.let { WidgetText(it, WidgetTextStyle.Body, OnCardSoft, textWidth) }
            entry.fraction?.takeIf { showBar }?.let {
                Spacer(GlanceModifier.height(10.dp))
                Bar(it, textWidth)
            }
            if (entry.step != null) Spacer(GlanceModifier.height(12.dp))
            StepButton(entry, textWidth, PILL_HEIGHT, words.step)
        }
    }
}

/**
 * The white step button: + to move on, a tick once the next step finishes the item. With [text] it
 * spells the step out when the words fit. Draws nothing for an item with no step.
 */
@Composable
private fun StepButton(entry: NowWidgetEntry, width: Dp, height: Dp, text: String? = null) {
    val step = entry.step ?: return
    val context = LocalContext.current
    val ink = LocalWidgetLook.current.onButton
    val shown = text?.takeIf { widgetTextWidth(context, it, WidgetTextStyle.Button) + PILL_EXTRAS <= width }
    Row(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
        modifier = GlanceModifier
            .size(width, height)
            .cornerRadius(minOf(width, height) / 2)
            .background(OnCard)
            .clickable(actionRunCallback<StepAction>(actionParametersOf(StepAction.ItemIdKey to entry.itemId)))
            .semantics { contentDescription = step }
    ) {
        Image(
            provider = ImageProvider(if (entry.stepFinishes) R.drawable.ic_check else R.drawable.ic_add),
            contentDescription = null,
            colorFilter = ColorFilter.tint(ink),
            modifier = GlanceModifier.size(if (shown != null) 20.dp else 24.dp)
        )
        if (shown != null) {
            Spacer(GlanceModifier.width(6.dp))
            WidgetText(shown, WidgetTextStyle.Button, ink, width)
        }
    }
}

/** The poster, cut to its slot. With no poster, the item's icon on a faint tile. */
@Composable
private fun Poster(entry: NowWidgetEntry, width: Dp, height: Dp) {
    val aspect = width / height
    val tile = GlanceModifier.size(width, height).cornerRadius(POSTER_CORNER)
    if (entry.poster != null) {
        // Nearly whole posters lose a little sky rather than the name at the bottom; wide cuts keep the faces.
        val bias = if (aspect < WIDE_CUT) 1f else FACE_BIAS
        Image(
            provider = ImageProvider(crop(entry.poster, aspect, bias)),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = tile
        )
    } else {
        Box(contentAlignment = Alignment.Center, modifier = tile.background(Color(0x26FFFFFF))) {
            Image(
                provider = ImageProvider(entry.type.iconRes()),
                contentDescription = null,
                colorFilter = ColorFilter.tint(OnCardSoft),
                modifier = GlanceModifier.size(minOf(28.dp, width / 2))
            )
        }
    }
}

/** The app's wavy progress line. */
@Composable
private fun Bar(fraction: Float, width: Dp) {
    val density = LocalContext.current.resources.displayMetrics.density
    Image(
        provider = ImageProvider(waveBar(fraction, width.value, BAR_HEIGHT.value, density)),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = GlanceModifier.size(width, BAR_HEIGHT)
    )
}

/** Nothing on the go: the theme's sky, a line, and a way into the app. */
@Composable
private fun Empty(size: DpSize) {
    val context = LocalContext.current
    val wide = size.width >= WIDE_WIDTH
    val low = size.height < SQUARE_HEIGHT
    val modifier = GlanceModifier.fillMaxSize().padding(EMPTY_PADDING)
    val inner = size.width - EMPTY_PADDING * 2
    Box(
        GlanceModifier
            .fillMaxSize()
            .cornerRadius(CARD_CORNER)
            .background(GlanceTheme.colors.background)
            .clickable(actionStartActivity(AppIntents.open(context)))
    ) {
        Sky(R.drawable.widget_sky_middle, LocalWidgetLook.current.skyMiddle)
        Sky(R.drawable.widget_sky_top, LocalWidgetLook.current.skyTop)
        if (wide || low) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
                EmptyDisc()
                Spacer(GlanceModifier.width(12.dp))
                Column { EmptyWords(inner - DISC - 12.dp, explain = wide) }
            }
        } else {
            Column(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
                EmptyDisc()
                Spacer(GlanceModifier.height(12.dp))
                EmptyWords(inner, explain = true)
            }
        }
    }
}

/** One band of the sky: a fade that takes its colour from the theme, so the home screen can swap it for dark. */
@Composable
private fun Sky(@DrawableRes band: Int, color: ColorProvider) = Image(
    provider = ImageProvider(band),
    contentDescription = null,
    contentScale = ContentScale.FillBounds,
    colorFilter = ColorFilter.tint(color),
    modifier = GlanceModifier.fillMaxSize()
)

@Composable
private fun EmptyDisc() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = GlanceModifier.size(DISC).cornerRadius(DISC / 2).background(GlanceTheme.colors.primaryContainer)
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_bookmark),
            contentDescription = null,
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimaryContainer),
            modifier = GlanceModifier.size(20.dp)
        )
    }
}

@Composable
private fun EmptyWords(width: Dp, explain: Boolean) {
    val context = LocalContext.current
    WidgetText(
        text = context.getString(R.string.widget_empty_title),
        style = WidgetTextStyle.Title,
        color = GlanceTheme.colors.onBackground,
        maxWidth = width,
        maxLines = 2,
        describe = true
    )
    if (explain) {
        WidgetText(
            text = context.getString(R.string.widget_empty),
            style = WidgetTextStyle.Label,
            color = GlanceTheme.colors.onSurfaceVariant,
            maxWidth = width,
            maxLines = 3,
            describe = true
        )
    }
}

/** "Loki, Up next, S2 · E1, Ouroboros". */
private fun NowWidgetEntry.spoken(context: Context) = listOfNotNull(
    title,
    context.getString(R.string.episode_up_next).takeIf { words.isNext },
    words.line,
    words.detail
).joinToString(", ")

private const val POSTER_ASPECT = 2f / 3f

/** From this many times taller than wide, the poster goes over the words instead of beside them. */
private const val TALL = 1.35f

/** A poster slot this wide for its height cuts a poster deeply. */
private const val WIDE_CUT = 0.85f
private const val FACE_BIAS = 0.22f

private val WIDE_WIDTH = 230.dp
private val WIDE_HEIGHT = 144.dp
private val SQUARE_WIDTH = 160.dp
private val SQUARE_HEIGHT = 130.dp
private val COVER_HEIGHT = 164.dp
private val STACK_HEIGHT = 270.dp
private val STACK_ROW = 102.dp
private val STACK_GAP = 6.dp

private val CARD_CORNER = 28.dp
private val POSTER_CORNER = 17.dp
private val STRIP_PADDING = 10.dp
private val SQUARE_PADDING = 12.dp
private val EMPTY_PADDING = 16.dp
private val GAP = 11.dp
private val DISC = 44.dp

private val SMALL_STEP = 40.dp
private val STRIP_STEP = 48.dp
private val STRIP_STEP_GAP = 14.dp
private val COVER_STEP = 44.dp
private val MAX_ROUND_STEP = 64.dp
private val PILL_HEIGHT = 46.dp

/** The pill's icon, gap and side padding around its words. */
private val PILL_EXTRAS = 50.dp

/** Tall enough for the wave. */
private val BAR_HEIGHT = 14.dp
private val STRIP_BAR_HEIGHT = 84.dp
private val DETAIL_ROOM = 48.dp

// Text heights at the normal font size; Glance can't measure, so the poster is sized around these.
private val TITLE_LINE = 23.dp
private val NUMBER_BLOCK = 66.dp
private val COVER_WORDS = 43.dp
private val WIDE_TITLE = 18.dp
private val WIDE_LEAD = 43.dp
private val WIDE_DETAIL = 17.dp
