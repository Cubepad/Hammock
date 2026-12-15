package app.hammock.ui.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.hammock.AppIntents
import app.hammock.R
import app.hammock.data.remote.ImageUrls
import app.hammock.data.repository.MediaRepository
import app.hammock.data.repository.ProgressRepository
import app.hammock.domain.model.MediaType
import app.hammock.ui.components.onTheGo
import app.hammock.ui.components.progressText
import app.hammock.ui.theme.HammockDarkColors
import app.hammock.ui.theme.HammockLightColors
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first

/** One "Now" item as the widget draws it. */
data class NowWidgetEntry(
    val itemId: Long,
    val title: String,
    val label: String?,
    val fraction: Float?,
    val poster: Bitmap?,
    /** What the step button says aloud, or null when the item has no step (movies). */
    val step: String?,
    /** True when the step finishes the item rather than moving it on. */
    val stepFinishes: Boolean
)

@EntryPoint
@InstallIn(SingletonComponent::class)
interface NowWidgetEntryPoint {
    fun media(): MediaRepository
    fun progress(): ProgressRepository
}

/**
 * The home screen widget, on the app's sunset sky, styled like the app's grouped lists.
 * - Small: the thing you moved most recently, its poster filling the tile, with its progress.
 * - Bigger: up to three things on the go, one frosted row each, as many as the height fits.
 * Every item has the same one-tap step as the Continue cards (next episode, +10 pages, +5%), and
 * tapping anywhere else opens its page. It redraws when progress changes (see
 * [NowWidgetUpdater]) and once a day.
 */
class NowWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entries = load(context)
        provideContent {
            GlanceTheme(colors = WidgetColors) { Content(entries) }
        }
    }

    private suspend fun load(context: Context): List<NowWidgetEntry> {
        val deps = EntryPointAccessors.fromApplication(context, NowWidgetEntryPoint::class.java)
        val items = deps.media().observeLibrary().first()
        val progress = deps.progress().observeAllProgress().first()
        val counts = deps.progress().observeEpisodeCounts().first()
        val res = context.resources
        return onTheGo(items, progress, counts).take(MAX_ITEMS).map { (item, summary) ->
            val finishes = summary?.complete == true
            NowWidgetEntry(
                itemId = item.id,
                title = item.title,
                label = progressText(res, item, summary),
                fraction = summary?.fraction,
                poster = poster(context, ImageUrls.poster(item.source, item.imageRef, ImageUrls.Size.THUMB)),
                step = stepDescription(context, item.type, item.title, finishes),
                stepFinishes = finishes
            )
        }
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
        private const val POSTER_PX_WIDTH = 300
        private const val POSTER_PX_HEIGHT = 450

        suspend fun refresh(context: Context) = NowWidget().updateAll(context)
    }
}

class NowWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NowWidget()
}

/** The step button's spoken label, matching the Continue card's, or null for movies. */
private fun stepDescription(context: Context, type: MediaType, title: String, finishes: Boolean): String? {
    if (finishes) {
        val verb = when (type) {
            MediaType.BOOK -> R.string.detail_mark_read
            MediaType.GAME -> R.string.detail_mark_played
            else -> R.string.detail_mark_watched
        }
        return "${context.getString(verb)}: $title"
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

private val WidgetColors = ColorProviders(light = HammockLightColors, dark = HammockDarkColors)

/** Text and bars drawn over a poster always sit on the dark fade, in both themes. */
private val OnPoster = ColorProvider(Color.White)
private val OnPosterMuted = ColorProvider(Color(0xD9FFFFFF))
private val OnPosterTrack = ColorProvider(Color(0x4DFFFFFF))
private val OnPosterStep = ColorProvider(Color(0xFF4A1500))
private val Track = ColorProvider(day = Color(0x2625150F), night = Color(0x33F5DFD6))

@Composable
private fun Content(entries: List<NowWidgetEntry>) {
    val size = LocalSize.current
    val wide = size.width >= WIDE_WIDTH
    val hero = entries.firstOrNull()?.takeIf { !wide && it.poster != null }
    if (hero != null) {
        PosterHero(hero)
        return
    }
    // The app's signature: the sunset sky, rose at the top fading into the page colour.
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(WIDGET_CORNER)
            .background(ImageProvider(R.drawable.widget_sky))
            .padding(WIDGET_PADDING)
    ) {
        Header(entries.size)
        Spacer(GlanceModifier.height(HEADER_GAP))
        if (entries.isEmpty()) {
            Empty()
        } else {
            // As many rows as the height fits, at least one.
            val room = size.height - WIDGET_PADDING * 2 - HEADER_HEIGHT - HEADER_GAP
            val fits = ((room + ROW_GAP) / (ROW_MIN_HEIGHT + ROW_GAP)).toInt().coerceIn(1, entries.size)
            val shown = entries.take(fits)
            Column(GlanceModifier.fillMaxSize()) {
                shown.forEachIndexed { index, entry ->
                    if (index > 0) Spacer(GlanceModifier.height(ROW_GAP))
                    ItemRow(
                        entry = entry,
                        background = rowBackground(index, shown.size),
                        compact = !wide,
                        rowWidth = size.width - WIDGET_PADDING * 2,
                        modifier = GlanceModifier.defaultWeight()
                    )
                }
            }
        }
    }
}

/** "Now", big and bold like the app's headings, with how many things are on the go. */
@Composable
private fun Header(count: Int) {
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(HEADER_HEIGHT)
            .clickable(actionStartActivity(AppIntents.open(context)))
    ) {
        Text(
            context.getString(R.string.widget_now),
            style = TextStyle(
                color = GlanceTheme.colors.onBackground,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            ),
            modifier = GlanceModifier.defaultWeight()
        )
        if (count > 0) {
            Text(
                count.toString(),
                style = TextStyle(
                    color = GlanceTheme.colors.onPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier
                    .cornerRadius(12.dp)
                    .background(GlanceTheme.colors.primary)
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            )
        }
    }
}

/** Nothing on the go: the app's empty-state disc, a line, and a way into the app. */
@Composable
private fun Empty() {
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(ROW_CORNER)
            .background(ImageProvider(R.drawable.widget_row_single))
            .padding(12.dp)
            .clickable(actionStartActivity(AppIntents.open(context)))
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = GlanceModifier.size(DISC).background(ImageProvider(R.drawable.widget_disc))
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_bookmark),
                contentDescription = null,
                colorFilter = ColorFilter.tint(ColorProvider(R.color.widget_disc_icon)),
                modifier = GlanceModifier.size(20.dp)
            )
        }
        Spacer(GlanceModifier.width(ROW_GAP_H))
        Column(GlanceModifier.defaultWeight()) {
            Text(
                context.getString(R.string.widget_empty_title),
                maxLines = 1,
                style = TextStyle(
                    color = GlanceTheme.colors.onBackground,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            )
            Text(
                context.getString(R.string.widget_empty),
                maxLines = 3,
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp)
            )
        }
    }
}

/**
 * Small size: the poster is the widget. A dark fade at the bottom carries the title, where you
 * are and the progress bar, so the most colourful thing on screen gets all the room. The step
 * button sits in the top corner, clear of the text.
 */
@Composable
private fun PosterHero(entry: NowWidgetEntry) {
    val context = LocalContext.current
    val size = LocalSize.current
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(WIDGET_CORNER)
            .background(GlanceTheme.colors.surfaceVariant)
            .clickable(actionStartActivity(AppIntents.open(context, entry.itemId)))
            .semantics { contentDescription = entry.spoken() }
    ) {
        entry.poster?.let {
            Image(
                provider = ImageProvider(it),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.fillMaxSize()
            )
        }
        Image(
            provider = ImageProvider(R.drawable.widget_poster_fade),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = GlanceModifier.fillMaxSize()
        )
        Column(
            verticalAlignment = Alignment.Bottom,
            modifier = GlanceModifier.fillMaxSize().padding(WIDGET_PADDING)
        ) {
            Text(
                entry.title,
                maxLines = 2,
                style = TextStyle(color = OnPoster, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            )
            entry.label?.let {
                Text(it, maxLines = 1, style = TextStyle(color = OnPosterMuted, fontSize = 12.sp))
            }
            entry.fraction?.let { fraction ->
                Spacer(GlanceModifier.height(8.dp))
                Bar(fraction, size.width - WIDGET_PADDING * 2, GlanceTheme.colors.primaryContainer, OnPosterTrack)
            }
        }
        if (entry.step != null) {
            Box(contentAlignment = Alignment.TopEnd, modifier = GlanceModifier.fillMaxSize().padding(10.dp)) {
                StepButton(entry, R.drawable.widget_step_on_poster, OnPosterStep)
            }
        }
    }
}

/** One frosted row: poster, title, where you are, the bar, and the step button. */
@Composable
private fun ItemRow(
    entry: NowWidgetEntry,
    background: Int,
    compact: Boolean,
    rowWidth: Dp,
    modifier: GlanceModifier
) {
    val context = LocalContext.current
    val posterWidth = if (compact) COMPACT_POSTER_WIDTH else POSTER_WIDTH
    // Glance can't measure, so the bar's fill is sized against the text column's known width.
    val stepRoom = if (entry.step != null) ROW_GAP_H + STEP_SIZE else 0.dp
    val textWidth = rowWidth - ROW_PAD_START - ROW_PAD_END - posterWidth - ROW_GAP_H - stepRoom
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .background(ImageProvider(background))
            .padding(start = ROW_PAD_START, top = 8.dp, bottom = 8.dp, end = ROW_PAD_END)
            .clickable(actionStartActivity(AppIntents.open(context, entry.itemId)))
            .semantics { contentDescription = entry.spoken() }
    ) {
        Poster(entry, GlanceModifier.size(posterWidth, posterWidth * 1.5f))
        Spacer(GlanceModifier.width(ROW_GAP_H))
        Column(GlanceModifier.defaultWeight()) {
            Text(
                entry.title,
                maxLines = 1,
                style = TextStyle(
                    color = GlanceTheme.colors.onBackground,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            )
            entry.label?.let {
                Text(it, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp))
            }
            entry.fraction?.let { fraction ->
                Spacer(GlanceModifier.height(6.dp))
                Bar(fraction, textWidth, GlanceTheme.colors.primary, Track)
            }
        }
        if (entry.step != null) {
            Spacer(GlanceModifier.width(ROW_GAP_H))
            StepButton(entry, R.drawable.widget_step, ColorProvider(R.color.widget_step_icon))
        }
    }
}

/** The round step button: + to move on, a tick once the next step finishes the item. */
@Composable
private fun StepButton(entry: NowWidgetEntry, background: Int, tint: ColorProvider) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = GlanceModifier
            .size(STEP_SIZE)
            .background(ImageProvider(background))
            .clickable(actionRunCallback<StepAction>(actionParametersOf(StepAction.ItemIdKey to entry.itemId)))
            .semantics { contentDescription = entry.step.orEmpty() }
    ) {
        Image(
            provider = ImageProvider(if (entry.stepFinishes) R.drawable.ic_check else R.drawable.ic_add),
            contentDescription = null,
            colorFilter = ColorFilter.tint(tint),
            modifier = GlanceModifier.size(20.dp)
        )
    }
}

@Composable
private fun Poster(entry: NowWidgetEntry, modifier: GlanceModifier) {
    val styled = modifier.cornerRadius(POSTER_CORNER).background(GlanceTheme.colors.surfaceVariant)
    if (entry.poster != null) {
        Image(
            provider = ImageProvider(entry.poster),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = styled
        )
    } else {
        Box(styled) {}
    }
}

/** A thick, rounded progress bar; Glance's own indicator is a hairline with square ends. */
@Composable
private fun Bar(fraction: Float, width: Dp, fill: ColorProvider, track: ColorProvider) {
    val done = (width * fraction.coerceIn(0f, 1f)).coerceAtLeast(BAR_HEIGHT)
    Box(GlanceModifier.fillMaxWidth().height(BAR_HEIGHT).cornerRadius(BAR_HEIGHT / 2).background(track)) {
        Box(GlanceModifier.width(done).height(BAR_HEIGHT).cornerRadius(BAR_HEIGHT / 2).background(fill)) {}
    }
}

/** The grouped-list shape for row [index] of [count]: round outside, tight between rows. */
private fun rowBackground(index: Int, count: Int): Int = when {
    count == 1 -> R.drawable.widget_row_single
    index == 0 -> R.drawable.widget_row_top
    index == count - 1 -> R.drawable.widget_row_bottom
    else -> R.drawable.widget_row_middle
}

private fun NowWidgetEntry.spoken() = listOfNotNull(title, label).joinToString(", ")

/** From this width the rows get room for bigger posters and the small size stops being a poster. */
private val WIDE_WIDTH = 220.dp
private val WIDGET_CORNER = 28.dp
private val WIDGET_PADDING = 12.dp
private val HEADER_HEIGHT = 32.dp
private val HEADER_GAP = 8.dp
private val ROW_MIN_HEIGHT = 56.dp
private val ROW_GAP = 2.dp
private val ROW_GAP_H = 12.dp
private val ROW_CORNER = 20.dp
private val POSTER_CORNER = 8.dp
private val POSTER_WIDTH = 36.dp
private val COMPACT_POSTER_WIDTH = 28.dp
private val STEP_SIZE = 40.dp
private val DISC = 44.dp
private val BAR_HEIGHT = 6.dp
private val ROW_PAD_START = 8.dp
private val ROW_PAD_END = 10.dp
