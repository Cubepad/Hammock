package app.hammock.ui.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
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
    val poster: Bitmap?
)

@EntryPoint
@InstallIn(SingletonComponent::class)
interface NowWidgetEntryPoint {
    fun media(): MediaRepository
    fun progress(): ProgressRepository
}

/**
 * The home screen widget, on the app's sunset sky. Small: the one thing you moved most recently,
 * its poster filling the tile, with its progress.
 * Medium: up to three things on the go, one row each. Tapping an item opens its page.
 * It refreshes whenever progress changes (see [NowWidgetUpdater]) and once a day.
 */
class NowWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, MEDIUM))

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
        return onTheGo(items, progress, counts).take(MAX_ITEMS).map { (item, summary) ->
            NowWidgetEntry(
                itemId = item.id,
                title = item.title,
                label = progressText(context.resources, item, summary),
                fraction = summary?.fraction,
                poster = poster(context, ImageUrls.poster(item.source, item.imageRef, ImageUrls.Size.THUMB))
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
        val SMALL = DpSize(120.dp, 120.dp)
        val MEDIUM = DpSize(250.dp, 170.dp)
        private const val MAX_ITEMS = 3
        private const val POSTER_PX_WIDTH = 300
        private const val POSTER_PX_HEIGHT = 450

        suspend fun refresh(context: Context) = NowWidget().updateAll(context)
    }
}

class NowWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NowWidget()
}

private val WidgetColors = ColorProviders(light = HammockLightColors, dark = HammockDarkColors)

/** Text and bars drawn over a poster always sit on the dark fade, in both themes. */
private val OnPoster = ColorProvider(Color.White)
private val OnPosterMuted = ColorProvider(Color(0xD9FFFFFF))
private val OnPosterTrack = ColorProvider(Color(0x4DFFFFFF))
private val Track = ColorProvider(day = Color(0x2625150F), night = Color(0x33F5DFD6))

@Composable
private fun Content(entries: List<NowWidgetEntry>) {
    val medium = LocalSize.current.width >= NowWidget.MEDIUM.width
    val hero = entries.firstOrNull()?.takeIf { !medium && it.poster != null }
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
            .padding(horizontal = WIDGET_PADDING, vertical = WIDGET_PADDING_TOP)
    ) {
        Header(entries.size)
        Spacer(GlanceModifier.height(10.dp))
        when {
            entries.isEmpty() -> Empty()

            medium -> Column(GlanceModifier.fillMaxSize()) {
                entries.forEachIndexed { index, entry ->
                    if (index > 0) Spacer(GlanceModifier.height(10.dp))
                    ListRow(entry, GlanceModifier.defaultWeight())
                }
            }

            else -> SmallRow(entries.first())
        }
    }
}

/** "Now", big and bold like the app's headings, with how many things are on the go. */
@Composable
private fun Header(count: Int) {
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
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

@Composable
private fun Empty() {
    val context = LocalContext.current
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = GlanceModifier.fillMaxSize().clickable(actionStartActivity(AppIntents.open(context)))
    ) {
        Text(
            context.getString(R.string.widget_empty),
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp)
        )
    }
}

/**
 * Small size: the poster is the widget. A dark fade at the bottom carries the title, where you
 * are and the progress bar, so the most colourful thing on screen gets all the room.
 */
@Composable
private fun PosterHero(entry: NowWidgetEntry) {
    val context = LocalContext.current
    val size = LocalSize.current
    Box(
        contentAlignment = Alignment.BottomStart,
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
        Column(GlanceModifier.fillMaxWidth().padding(WIDGET_PADDING)) {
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
    }
}

/** Small size without a poster to show: a compact row on the sky. */
@Composable
private fun SmallRow(entry: NowWidgetEntry) {
    val width = LocalSize.current.width - WIDGET_PADDING * 2
    ItemRow(entry, GlanceModifier.fillMaxSize(), posterWidth = 44.dp, textWidth = width - 44.dp - ROW_GAP)
}

/** Medium size: one row per item, a portrait poster beside its details. */
@Composable
private fun ListRow(entry: NowWidgetEntry, modifier: GlanceModifier) {
    val width = LocalSize.current.width - WIDGET_PADDING * 2
    ItemRow(entry, modifier, posterWidth = LIST_POSTER_WIDTH, textWidth = width - LIST_POSTER_WIDTH - ROW_GAP)
}

@Composable
private fun ItemRow(entry: NowWidgetEntry, modifier: GlanceModifier, posterWidth: Dp, textWidth: Dp) {
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(actionStartActivity(AppIntents.open(context, entry.itemId)))
            .semantics { contentDescription = entry.spoken() }
    ) {
        Poster(entry, GlanceModifier.size(posterWidth, posterWidth * 1.5f))
        Spacer(GlanceModifier.width(ROW_GAP))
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

private fun NowWidgetEntry.spoken() = listOfNotNull(title, label).joinToString(", ")

private val WIDGET_CORNER = 28.dp
private val WIDGET_PADDING = 16.dp
private val WIDGET_PADDING_TOP = 14.dp
private val POSTER_CORNER = 8.dp
private val LIST_POSTER_WIDTH = 36.dp
private val ROW_GAP = 12.dp
private val BAR_HEIGHT = 6.dp
