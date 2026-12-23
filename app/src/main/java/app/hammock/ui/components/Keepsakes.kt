package app.hammock.ui.components

import android.text.format.DateFormat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hammock.R
import app.hammock.data.remote.ImageUrls
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.ui.motion.hammockSpring
import app.hammock.ui.motion.reduceMotion
import app.hammock.ui.theme.HammockTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/*
 * Keepsakes: Hammock draws each saved title as the thing it is, not as a bare poster. A movie is a
 * ticket, a book has pages and a ribbon, a game is a disc in its sleeve and a show carries its episode
 * strip. Finishing something prints a dated stamp on it. Discovery (popular, search) stays plain
 * posters: a title becomes a keepsake once it's yours.
 */

/** A saved title as its keepsake, with its title underneath (or on the stub, for tickets). */
@Composable
fun KeepsakeTile(item: MediaItem, onClick: () -> Unit, modifier: Modifier = Modifier, caption: String? = null) =
    WithItemMenu(item, modifier) { onHold -> KeepsakeTileContent(item, onClick, onHold, caption) }

@Composable
private fun KeepsakeTileContent(item: MediaItem, onClick: () -> Unit, onHold: (() -> Unit)?, caption: String?) {
    val spacing = HammockTheme.spacing
    val stamp = keepsakeStamp(item.type, item.status, item.finishedAt)
    val typeLabel = stringResource(item.type.labelRes())
    val description = listOfNotNull(item.title, typeLabel, stamp, caption).joinToString(", ")
    val click = Modifier
        .holdable(onClick, onHold)
        .semantics(mergeDescendants = true) { contentDescription = description }
    if (item.type == MediaType.MOVIE) {
        Ticket(item.source, item.imageRef, modifier = Modifier.width(TICKET_WIDTH).then(click)) {
            TileTitle(item.title, minLines = 2)
            Spacer(Modifier.height(spacing.xs))
            if (stamp != null) {
                KeepsakeStamp(stamp)
            } else {
                TileCaption(caption ?: item.year?.toString() ?: stringResource(R.string.keepsake_admit_one))
            }
        }
        return
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
        modifier = Modifier.width(TILE_WIDTH).then(click)
    ) {
        Box {
            KeepsakeArt(
                type = item.type,
                source = item.source,
                imageRef = item.imageRef,
                size = ImageUrls.Size.GRID,
                totalUnits = item.totalUnits,
                watched = if (item.status == Status.FINISHED) item.totalUnits else 0
            )
            if (stamp != null) {
                val side = STAMP_INSET + if (item.type == MediaType.TV) TICKET_PAD else 0.dp
                KeepsakeStamp(
                    stamp,
                    onImage = true,
                    wrap = true,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = side, end = side, bottom = artBottomInset(item.type, item.totalUnits))
                )
            }
        }
        TileTitle(item.title, Modifier.padding(top = spacing.xs))
        (caption ?: item.year?.toString())?.let { TileCaption(it) }
    }
}

/** Where a stamp sits above the bottom of a keepsake, so it lands on the cover, not the strip. */
private fun artBottomInset(type: MediaType, totalUnits: Int?): Dp = when (type) {
    MediaType.TV -> if (totalUnits != null && totalUnits > 0) {
        TICKET_PAD * 2 + STRIP_HEIGHT + 4.dp + STAMP_INSET
    } else {
        TICKET_PAD + STAMP_INSET
    }

    else -> STAMP_INSET
}

@Composable
private fun TileTitle(title: String, modifier: Modifier = Modifier, minLines: Int = 1) {
    Text(
        text = title,
        minLines = minLines,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = lines(2),
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
private fun TileCaption(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = lines(1),
        overflow = TextOverflow.Ellipsis
    )
}

/**
 * The object for one type, without words: a book with its pages, a game disc in its sleeve, a show with
 * its episode strip. Movies are a plain poster here; [Ticket] wraps them where there's a stub.
 */
@Composable
fun KeepsakeArt(
    type: MediaType,
    source: Source,
    imageRef: String?,
    size: ImageUrls.Size,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    reading: Boolean = false,
    totalUnits: Int? = null,
    watched: Int? = null,
    glow: Color? = null
) {
    // A coloured glow under the object, on the item page. The game's falls under its sleeve only.
    val lit = if (glow != null && type != MediaType.GAME) {
        modifier.shadow(GLOW, HammockTheme.tokens.posterShape, clip = false, ambientColor = glow, spotColor = glow)
    } else {
        modifier
    }
    when (type) {
        MediaType.BOOK -> BookObject(source, imageRef, size, contentDescription, reading, lit)

        MediaType.GAME -> GameSleeve(source, imageRef, size, contentDescription, reading, modifier, glow)

        // A box set: the poster framed like a ticket, with the season's episode strip along the bottom.
        MediaType.TV -> Surface(
            color = ticketColor(),
            shape = RoundedCornerShape(TICKET_CORNER),
            modifier = lit.fillMaxWidth()
        ) {
            Column(Modifier.padding(TICKET_PAD), verticalArrangement = Arrangement.spacedBy(TICKET_PAD)) {
                PosterImage(
                    source = source,
                    imageRef = imageRef,
                    type = type,
                    contentDescription = contentDescription,
                    size = size,
                    shape = RoundedCornerShape(TICKET_POSTER_CORNER),
                    modifier = Modifier.fillMaxWidth()
                )
                if (totalUnits != null && totalUnits > 0) {
                    EpisodeStrip(totalUnits, watched ?: 0, Modifier.padding(horizontal = 2.dp, vertical = 2.dp))
                }
            }
        }

        MediaType.MOVIE -> PosterImage(source, imageRef, type, contentDescription, size, lit.fillMaxWidth())
    }
}

/** A cinema ticket: the poster, a perforated tear line with notches, and a stub below it. */
@Composable
fun Ticket(
    source: Source,
    imageRef: String?,
    modifier: Modifier = Modifier,
    size: ImageUrls.Size = ImageUrls.Size.GRID,
    contentDescription: String? = null,
    stubPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
    stub: @Composable () -> Unit
) {
    val shape = remember { TicketShape() }
    Surface(color = ticketColor(), shape = shape, modifier = modifier) {
        Column {
            PosterImage(
                source = source,
                imageRef = imageRef,
                type = MediaType.MOVIE,
                contentDescription = contentDescription,
                size = size,
                shape = RoundedCornerShape(TICKET_POSTER_CORNER),
                modifier = Modifier
                    .padding(start = TICKET_PAD, top = TICKET_PAD, end = TICKET_PAD)
                    .fillMaxWidth()
            )
            Perforation()
            Column(Modifier.padding(stubPadding)) { stub() }
        }
    }
}

@Composable
private fun ticketColor(): Color = MaterialTheme.colorScheme.surfaceContainerHigh

/** The dashed tear line, centred on the ticket's notches. */
@Composable
private fun Perforation() {
    val color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(TICKET_PAD * 2)
    ) {
        val inset = (NOTCH_RADIUS + 4.dp).toPx()
        drawLine(
            color = color,
            start = Offset(inset, size.height / 2),
            end = Offset(size.width - inset, size.height / 2),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
        )
    }
}

/**
 * A rounded ticket with a half-circle bitten out of each side at the tear line. The tear line sits
 * just under the 2:3 poster, so it is worked out from the width alone.
 */
private class TicketShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        with(density) {
            val pad = TICKET_PAD.toPx()
            val tearY = pad + (size.width - 2 * pad) * POSTER_HEIGHT_RATIO + pad
            val radius = NOTCH_RADIUS.toPx()
            val body = Path().apply {
                addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(TICKET_CORNER.toPx())))
            }
            val notches = Path().apply {
                addOval(Rect(Offset(0f, tearY), radius))
                addOval(Rect(Offset(size.width, tearY), radius))
            }
            Outline.Generic(Path.combine(PathOperation.Difference, body, notches))
        }
}

/** The ticket's outline, for a shadow that follows its notches. */
val KeepsakeTicketShape: Shape = TicketShape()

/** A book: the cover with a spine crease, the page block showing at its edge, and a ribbon while reading. */
@Composable
private fun BookObject(
    source: Source,
    imageRef: String?,
    imageSize: ImageUrls.Size,
    contentDescription: String?,
    reading: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val paper = lerp(scheme.surfaceContainerHighest, scheme.onSurface, PAPER_MIX)
    val pageLine = scheme.outline.copy(alpha = 0.5f)
    val ribbon = scheme.primary
    // Pages, crease and ribbon grow with the book, so a large cover keeps the same proportions.
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val scale = (maxWidth / TILE_WIDTH).coerceIn(BOOK_MIN_SCALE, BOOK_MAX_SCALE)
        BookBody(source, imageRef, imageSize, contentDescription, reading, scale, paper, pageLine, ribbon)
    }
}

@Composable
private fun BookBody(
    source: Source,
    imageRef: String?,
    imageSize: ImageUrls.Size,
    contentDescription: String?,
    reading: Boolean,
    scale: Float,
    paper: Color,
    pageLine: Color,
    ribbon: Color
) {
    val pageDepth = PAGE_DEPTH * scale
    val rise = RIBBON_RISE * scale
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = rise)
            .drawBehind {
                // The page block, peeking out to the right of the cover.
                val depth = pageDepth.toPx()
                val inset = 3.dp.toPx()
                drawRoundRect(
                    color = paper,
                    topLeft = Offset(size.width / 2, inset),
                    size = Size(size.width / 2, size.height - inset * 2),
                    cornerRadius = CornerRadius(4.dp.toPx())
                )
                for (i in 1..PAGE_LINES) {
                    val x = size.width - depth * i / (PAGE_LINES + 1)
                    drawLine(pageLine, Offset(x, inset * 2), Offset(x, size.height - inset * 2), 0.75.dp.toPx())
                }
            }
    ) {
        PosterImage(
            source = source,
            imageRef = imageRef,
            type = MediaType.BOOK,
            contentDescription = contentDescription,
            size = imageSize,
            shape = BookCoverShape,
            modifier = Modifier
                .padding(end = pageDepth)
                .fillMaxWidth()
                .drawWithContent {
                    drawContent()
                    // The crease where the cover folds round the spine.
                    val x = (SPINE_CREASE * scale).toPx()
                    drawLine(Color.Black.copy(alpha = 0.28f), Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
                    drawLine(
                        Color.White.copy(alpha = 0.16f),
                        Offset(x + 2.dp.toPx(), 0f),
                        Offset(x + 2.dp.toPx(), size.height),
                        1.dp.toPx()
                    )
                }
        )
        if (reading) {
            // A bookmark ribbon standing out of the top, with a notched tail.
            Canvas(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = pageDepth + 14.dp * scale)
                    .size(RIBBON_WIDTH * scale, rise + 18.dp * scale)
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        layout(placeable.width, placeable.height) {
                            placeable.place(0, -rise.roundToPx())
                        }
                    }
            ) {
                val notch = 5.dp.toPx() * scale
                val path = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width / 2, notch)
                    lineTo(size.width, 0f)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(path, ribbon)
            }
        }
    }
}

private val BookCoverShape = RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 8.dp, bottomEnd = 8.dp)

/**
 * A game: its cover as a sleeve, with the disc peeking out of the open side. The disc takes its tint
 * from the cover and slides further out while you're playing.
 */
@Composable
private fun GameSleeve(
    source: Source,
    imageRef: String?,
    imageSize: ImageUrls.Size,
    contentDescription: String?,
    playing: Boolean,
    modifier: Modifier = Modifier,
    glow: Color? = null
) {
    val scheme = MaterialTheme.colorScheme
    val seed = rememberPosterSeed(source, imageRef)
    val base = seed?.let { lerp(scheme.surfaceContainerHighest, it, DISC_TINT) } ?: scheme.surfaceContainerHighest
    val disc = lerp(base, Color.White, DISC_LIFT)
    val hole = scheme.background
    val still = reduceMotion()
    val out = animateFloatAsState(
        targetValue = if (playing) DISC_OUT_PLAYING else DISC_OUT,
        animationSpec = if (still) snap() else hammockSpring(),
        label = "disc"
    )
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val sleeveWidth = maxWidth * SLEEVE_FRACTION
        Box(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    val sleeveRight = sleeveWidth.toPx()
                    val radius = sleeveRight * DISC_SIZE / 2
                    val center = Offset(sleeveRight + size.width * out.value - radius, size.height / 2)
                    drawDisc(center, radius, disc, hole)
                    // The sleeve's shadow falling across the disc.
                    val shadow = Path().apply { addOval(Rect(center, radius)) }
                    clipPath(shadow) {
                        drawRect(
                            Brush.horizontalGradient(
                                listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent),
                                startX = sleeveRight,
                                endX = sleeveRight + SLEEVE_SHADOW.toPx()
                            ),
                            topLeft = Offset(sleeveRight, 0f),
                            size = Size(SLEEVE_SHADOW.toPx(), size.height)
                        )
                    }
                }
        ) {
            PosterImage(
                source = source,
                imageRef = imageRef,
                type = MediaType.GAME,
                contentDescription = contentDescription,
                size = imageSize,
                shape = RoundedCornerShape(SLEEVE_CORNER),
                modifier = Modifier
                    .width(sleeveWidth)
                    .then(
                        if (glow != null) {
                            Modifier.shadow(
                                GLOW,
                                RoundedCornerShape(SLEEVE_CORNER),
                                clip = false,
                                ambientColor = glow,
                                spotColor = glow
                            )
                        } else {
                            Modifier
                        }
                    )
                    .drawWithContent {
                        drawContent()
                        // The open edge the disc slides out of.
                        val edge = SLEEVE_LIP.toPx()
                        drawRect(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.3f)),
                                startX = size.width - edge,
                                endX = size.width
                            ),
                            topLeft = Offset(size.width - edge, 0f),
                            size = Size(edge, size.height)
                        )
                    }
            )
        }
    }
}

/** A disc: tinted face, faint grooves, a sweep of sheen, the clear centre ring and the hole. */
private fun DrawScope.drawDisc(center: Offset, radius: Float, face: Color, hole: Color) {
    drawCircle(face, radius, center)
    val groove = if (face.luminance() > 0.5f) Color.Black.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.07f)
    for (fraction in DISC_GROOVES) {
        drawCircle(groove, radius * fraction, center, style = Stroke(width = 1.dp.toPx()))
    }
    drawCircle(
        Brush.sweepGradient(
            0f to Color.Transparent,
            0.08f to Color.White.copy(alpha = 0.22f),
            0.2f to Color.Transparent,
            0.55f to Color.Transparent,
            0.62f to Color.White.copy(alpha = 0.14f),
            0.74f to Color.Transparent,
            center = center
        ),
        radius,
        center
    )
    drawCircle(Color.White.copy(alpha = 0.18f), radius * DISC_RING, center)
    drawCircle(Color.Black.copy(alpha = 0.2f), radius * DISC_RING, center, style = Stroke(width = 1.dp.toPx()))
    drawCircle(hole, radius * DISC_HOLE, center)
}

/**
 * One block per episode, filled once watched. Long seasons squeeze into [MAX_STRIP] blocks that
 * each stand for a share of the episodes.
 */
@Composable
fun EpisodeStrip(
    total: Int,
    watched: Int,
    modifier: Modifier = Modifier,
    height: Dp = STRIP_HEIGHT,
    next: Boolean = false
) {
    if (total <= 0) return
    val scheme = MaterialTheme.colorScheme
    val blocks = total.coerceAtMost(MAX_STRIP)
    val filled = if (total <= MAX_STRIP) watched else (watched.toFloat() / total * blocks).toInt()
    Row(
        horizontalArrangement = Arrangement.spacedBy(STRIP_GAP),
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        repeat(blocks) { index ->
            val shape = RoundedCornerShape(height / 3)
            val base = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(shape)
            when {
                index < filled -> Box(base.background(scheme.primary))
                next && index == filled -> Box(base.border(1.5.dp, scheme.primary, shape))
                else -> Box(base.background(scheme.outlineVariant))
            }
        }
    }
}

/** The stamp on a finished keepsake: "Seen 13 Dec", "Read 2 Mar". */
@Composable
fun KeepsakeStamp(text: String, modifier: Modifier = Modifier, onImage: Boolean = false, wrap: Boolean = false) {
    val color = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(4.dp)
    Text(
        text = text.uppercase(LocalConfiguration.current.locales[0]),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp),
        color = color,
        // On a narrow tile the date drops under the verb (the date itself never splits) rather
        // than being cut off.
        maxLines = if (wrap) 2 else 1,
        textAlign = TextAlign.Center,
        modifier = modifier
            .then(
                if (onImage) {
                    Modifier.background(
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        shape
                    )
                } else {
                    Modifier
                }
            )
            .border(1.5.dp, color, shape)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

/** The stamp's words for a finished title, or null while it isn't finished. */
@Composable
fun keepsakeStamp(type: MediaType, status: Status?, finishedAt: Instant?): String? {
    if (status != Status.FINISHED) return null
    val locale = LocalConfiguration.current.locales[0]
    val date = finishedAt?.let {
        remember(it, locale) {
            val pattern = DateFormat.getBestDateTimePattern(locale, "dMMM")
            it.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(pattern, locale))
                .replace(' ', NO_BREAK_SPACE)
        }
    }
    return if (date != null) stringResource(type.stampRes(), date) else stringResource(type.stampPlainRes())
}

private const val NO_BREAK_SPACE = '\u00A0'

private fun MediaType.stampRes(): Int = when (this) {
    MediaType.MOVIE -> R.string.stamp_movie
    MediaType.TV -> R.string.stamp_tv
    MediaType.BOOK -> R.string.stamp_book
    MediaType.GAME -> R.string.stamp_game
}

private fun MediaType.stampPlainRes(): Int = when (this) {
    MediaType.MOVIE -> R.string.stamp_movie_plain
    MediaType.TV -> R.string.stamp_tv_plain
    MediaType.BOOK -> R.string.stamp_book_plain
    MediaType.GAME -> R.string.stamp_game_plain
}

/**
 * Finished books standing on a shelf: spines in each cover's own colour, thicker for longer books,
 * with the title running up the spine.
 */
@Composable
fun SpineShelf(items: List<MediaItem>, onOpenItem: (Long) -> Unit, modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    Column(modifier) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(SPINE_GAP),
            verticalAlignment = Alignment.Bottom,
            contentPadding = PaddingValues(horizontal = spacing.screenEdge)
        ) {
            items(items, key = { it.id }, contentType = { "spine" }) { item ->
                WithItemMenu(item) { onHold -> Spine(item, onClick = { onOpenItem(item.id) }, onHold = onHold) }
            }
        }
        Box(
            Modifier
                .padding(horizontal = spacing.screenEdge)
                .fillMaxWidth()
                .height(SHELF_PLANK)
                .clip(RoundedCornerShape(SHELF_PLANK / 2))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        )
    }
}

@Composable
private fun Spine(item: MediaItem, onClick: () -> Unit, onHold: (() -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val seed = rememberPosterSeed(item.source, item.imageRef) ?: scheme.primaryContainer
    val color = if (dark) lerp(seed, Color.Black, SPINE_DARKEN) else lerp(seed, Color.White, SPINE_LIGHTEN)
    val ink = if (color.luminance() > 0.4f) Color.Black.copy(alpha = 0.82f) else Color.White.copy(alpha = 0.92f)
    val stamp = keepsakeStamp(item.type, item.status, item.finishedAt)
    val description = listOfNotNull(item.title, stringResource(item.type.labelRes()), stamp).joinToString(", ")
    // Taller and thicker vary per book, but stay the same from visit to visit.
    val height =
        SPINE_MIN_HEIGHT + SPINE_STEP * (((item.id * SPINE_SPREAD) % SPINE_STEPS + SPINE_STEPS) % SPINE_STEPS).toInt()
    val width =
        item.totalUnits?.let { (SPINE_BASE + it / PAGES_PER_DP).coerceIn(SPINE_MIN, SPINE_MAX) } ?: SPINE_DEFAULT
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(width.dp)
            .height(height)
            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 1.dp, bottomEnd = 1.dp))
            .background(color)
            .holdable(onClick, onHold)
            .semantics(mergeDescendants = true) { contentDescription = description }
    ) {
        // Two printed bands near the ends of the spine.
        Column(Modifier.fillMaxSize().padding(vertical = 10.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(ink.copy(alpha = 0.35f)))
            Box(Modifier.fillMaxWidth().height(2.dp).background(ink.copy(alpha = 0.35f)))
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(vertical = 18.dp)
                .upTheSpine()
        )
    }
}

/** Lays text out along the spine: measured across the spine's height, then turned a quarter. */
private fun Modifier.upTheSpine(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints(maxWidth = constraints.maxHeight))
    layout(placeable.height, placeable.width) {
        placeable.placeWithLayer(
            x = (placeable.height - placeable.width) / 2,
            y = (placeable.width - placeable.height) / 2
        ) { rotationZ = 90f }
    }
}

private val TILE_WIDTH = 124.dp
private val GLOW = 28.dp
private val TICKET_WIDTH = 136.dp
private val TICKET_PAD = 6.dp
private val TICKET_CORNER = 14.dp
private val TICKET_POSTER_CORNER = 9.dp
private val NOTCH_RADIUS = 8.dp
private const val POSTER_HEIGHT_RATIO = 1.5f

private val PAGE_DEPTH = 5.dp
private const val PAGE_LINES = 3
private const val PAPER_MIX = 0.5f
private val SPINE_CREASE = 7.dp
private val RIBBON_RISE = 8.dp
private val RIBBON_WIDTH = 10.dp
private const val BOOK_MIN_SCALE = 0.8f
private const val BOOK_MAX_SCALE = 2.2f

private const val SLEEVE_FRACTION = 0.8f
private val SLEEVE_CORNER = 4.dp
private val SLEEVE_LIP = 5.dp
private val SLEEVE_SHADOW = 10.dp
private const val DISC_SIZE = 0.94f
private const val DISC_OUT = 0.13f
private const val DISC_OUT_PLAYING = 0.2f
private const val DISC_TINT = 0.5f
private const val DISC_LIFT = 0.08f
private const val DISC_RING = 0.3f
private const val DISC_HOLE = 0.1f
private val DISC_GROOVES = listOf(0.45f, 0.62f, 0.8f, 0.94f)

private val STRIP_HEIGHT = 7.dp
private val STRIP_GAP = 3.dp
private const val MAX_STRIP = 12

private val STAMP_INSET = 6.dp

private val SPINE_GAP = 3.dp
private val SHELF_PLANK = 8.dp
private val SPINE_MIN_HEIGHT = 136.dp
private val SPINE_STEP = 8.dp
private const val SPINE_STEPS = 5L
private const val SPINE_SPREAD = 37L
private const val SPINE_BASE = 24
private const val PAGES_PER_DP = 30
private const val SPINE_MIN = 26
private const val SPINE_MAX = 46
private const val SPINE_DEFAULT = 32
private const val SPINE_DARKEN = 0.35f
private const val SPINE_LIGHTEN = 0.2f

@PreviewLightDark
@Composable
private fun KeepsakesPreview() {
    val now = Instant.parse("2026-12-13T20:00:00Z")
    fun item(id: Long, type: MediaType, title: String, status: Status, units: Int? = null) = MediaItem(
        id = id, type = type, source = Source.TMDB, externalId = "$id", title = title, subtitle = null, year = 2026,
        imageRef = null, overview = null, genres = emptyList(), runtimeMinutes = 120, totalUnits = units,
        releaseDate = null, status = status, rating = null, note = null, addedAt = now, startedAt = null,
        finishedAt = if (status == Status.FINISHED) now else null, lastRefreshedAt = now
    )
    HammockTheme {
        Surface {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KeepsakeTile(item(1, MediaType.MOVIE, "Dune: Part Three", Status.FINISHED), onClick = {})
                    KeepsakeTile(item(2, MediaType.TV, "Lanterns", Status.WANT, units = 8), onClick = {})
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KeepsakeTile(item(3, MediaType.BOOK, "Atomic Habits", Status.WANT), onClick = {})
                    KeepsakeTile(item(4, MediaType.GAME, "Phantom Blade Zero", Status.FINISHED), onClick = {})
                }
                SpineShelf(
                    listOf(
                        item(5, MediaType.BOOK, "Rich Dad, Poor Dad", Status.FINISHED, 336),
                        item(6, MediaType.BOOK, "Dune", Status.FINISHED, 688)
                    ),
                    onOpenItem = {}
                )
            }
        }
    }
}
