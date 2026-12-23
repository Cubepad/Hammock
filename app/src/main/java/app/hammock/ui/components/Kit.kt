package app.hammock.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import app.hammock.data.remote.ImageUrls
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.ui.motion.entrance
import app.hammock.ui.motion.springyClickable
import app.hammock.ui.theme.HammockTheme
import kotlin.math.roundToInt

/*
 * Hammock's building blocks. Every screen is put together from these, so the app reads as one thing.
 *
 * - Paper and cards: the page is the warm background. Grouped content sits on a [HammockCard]
 *   (card colour, 24 dp corners, 16 dp inside, no shadow). Rows of media use [MediaRowCard].
 * - Lists of rows (Tonight, search results, a list's rows, History, Settings) are grouped: the rows
 *   stack with a 2 dp gap, the group keeps the 24 dp outer corners and the inner corners are tight
 *   ([groupedShape]). Plain rows that aren't media use [ListRow].
 * - One feature per screen: the single most important item gets a [FeatureCard], its own poster
 *   blurred behind white text, 32 dp corners. Nothing else sits on an image.
 * - Accent: the primary colour marks actions, selection and progress. Information (counts, years,
 *   lengths, genres, "in your library") is a neutral [Pill]. The sunset gradient appears only in the
 *   sky, the selected tab and the search badge.
 * - Headings: [ScreenHeader] names a screen; [SectionHeader] names a section on the page; a card
 *   names itself with [CardTitle]. Sentence case everywhere, no eyebrow labels.
 * - Header buttons are [ChromeButton]s, on every screen.
 */

/** The one content card. */
@Composable
fun HammockCard(
    modifier: Modifier = Modifier,
    color: Color = HammockTheme.cardColor,
    content: @Composable ColumnScope.() -> Unit
) {
    // Like a Surface, the card sets the colour for icons and text inside that don't choose their own.
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Column(
            modifier
                .fillMaxWidth()
                .clip(HammockTheme.tokens.cardShape)
                .background(color)
                .padding(HammockTheme.spacing.card),
            verticalArrangement = Arrangement.spacedBy(HammockTheme.spacing.gutter),
            content = content
        )
    }
}

/** A card's own title. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CardTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMediumEmphasized,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.semantics { heading() }
    )
}

/**
 * The line limit for text that may wrap. From 150% font size up it doubles, so large text wraps
 * onto more lines instead of being cut off.
 */
@Composable
@ReadOnlyComposable
fun lines(base: Int): Int = if (LocalDensity.current.fontScale >= LARGE_FONT_SCALE) base * 2 else base

/** A section heading on the page, with an optional count and something at the end. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = SECTION_HEADER_HEIGHT)
    ) {
        // The title takes what the count leaves; only then does it shorten.
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = lines(1),
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .semantics { heading() }
            )
            if (count != null) Pill(count.toString(), Modifier.padding(start = HammockTheme.spacing.sm))
        }
        trailing()
    }
}

/**
 * A section of a scrolling page: its [SectionHeader] inset to the page edge, then its content,
 * rising in on first show ([index] staggers sections).
 */
@Composable
fun ScreenSection(
    title: String,
    index: Int,
    modifier: Modifier = Modifier,
    count: Int? = null,
    trailing: @Composable RowScope.() -> Unit = {},
    content: @Composable () -> Unit
) {
    val spacing = HammockTheme.spacing
    Column(modifier.entrance(index), verticalArrangement = Arrangement.spacedBy(spacing.gutter)) {
        SectionHeader(title, Modifier.padding(horizontal = spacing.screenEdge), count = count, trailing = trailing)
        content()
    }
}

/**
 * One choice from a few, as a connected button group: the selected one fills with the accent.
 * [description] is what TalkBack reads when the label is terse ("1 h").
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ChoiceGroup(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    description: @Composable (T) -> String? = { null }
) {
    // At large font sizes four labels can't share one row, so the group breaks into rows of two.
    val large = LocalDensity.current.fontScale >= LARGE_FONT_SCALE && options.size > 2
    val rows = if (large) options.chunked(2) else listOf(options)
    Column(
        modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        rows.forEach { row -> ChoiceRow(row, selected, onSelect, label, description) }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> ChoiceRow(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    description: @Composable (T) -> String?
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        options.forEachIndexed { index, option ->
            val spoken = description(option)
            ToggleButton(
                checked = option == selected,
                onCheckedChange = { if (it) onSelect(option) },
                // A step above both the page and the card, so unselected choices stay visible on either.
                colors = ToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = HammockTheme.spacing.sm),
                modifier = Modifier
                    .weight(1f)
                    .then(if (spoken != null) Modifier.semantics { contentDescription = spoken } else Modifier)
            ) {
                Text(
                    label(option),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** A small rounded label for information: a count, a year, a length, a genre. */
@Composable
fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val spacing = HammockTheme.spacing
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .background(container, CircleShape)
            .padding(horizontal = spacing.md, vertical = spacing.xs)
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = content, modifier = Modifier.size(PILL_ICON))
            Spacer(Modifier.width(spacing.xs))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1)
    }
}

/** The round button used in every header: back, lists, more. */
@Composable
fun ChromeButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = HammockTheme.skyButtonColor
) {
    FilledIconButton(
        onClick = onClick,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = container,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = modifier
    ) {
        Icon(painterResource(icon), contentDescription)
    }
}

/** A header button with a word on it, for a place worth finding at a glance (Lists). */
@Composable
fun ChromePill(@DrawableRes icon: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = HammockTheme.tokens.minTouchTarget)
            .springyClickable(pressedScale = 0.94f, onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .height(PILL_HEIGHT)
                .background(HammockTheme.skyButtonColor, CircleShape)
                .padding(start = spacing.md, end = spacing.lg)
        ) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(spacing.sm))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

private val PILL_HEIGHT = 40.dp

/**
 * The header of a screen.
 *
 * Tab pages (no [leading]) put the large title on the same row as their buttons, with the summary
 * under it; scrolling shrinks the title and fades the summary, from 112 to 64 dp.
 *
 * Secondary pages (with a [leading] back button) follow the large top bar pattern: the back button
 * and any buttons sit on a 64 dp top row, the large title and summary sit under it, lined up with the
 * back button's edge. Scrolling folds the large title away and a small title fades in on the top row.
 *
 * All of it happens while laying out and drawing, so scrolling never recomposes it.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String?,
    collapse: HeaderCollapse,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    if (leading == null) {
        TabHeader(title, subtitle, collapse, modifier, actions)
    } else {
        PageHeader(title, subtitle, collapse, modifier, leading, actions)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TabHeader(
    title: String,
    subtitle: String?,
    collapse: HeaderCollapse,
    modifier: Modifier,
    actions: @Composable RowScope.() -> Unit
) {
    val spacing = HammockTheme.spacing
    Column(
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                // With large fonts the summary wraps, so the open header grows to fit it.
                val expanded =
                    maxOf(HEADER_EXPANDED.toPx(), measurable.minIntrinsicHeight(constraints.maxWidth).toFloat())
                val height = lerp(expanded, HEADER_COLLAPSED.toPx(), collapse.fraction).roundToInt()
                val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                layout(placeable.width, height) { placeable.place(0, 0) }
            }
            .padding(horizontal = spacing.screenEdge)
    ) {
        // The buttons line up with the title, not with the title and summary together, and keep a
        // clear gap from it.
        Row(verticalAlignment = Alignment.CenterVertically) {
            LargeTitle(title, collapse, Modifier.weight(1f))
            Spacer(Modifier.width(spacing.lg))
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), content = actions)
        }
        // The summary folds away as well as fading, so the collapsed bar centres the title row
        // on its own instead of leaving room for an invisible line. With no summary (an empty
        // shelf, or one still loading) its line stays, so the title sits at one height on every tab.
        Text(
            text = subtitle.orEmpty(),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val height = lerp(placeable.height.toFloat(), 0f, collapse.fraction).roundToInt()
                    layout(placeable.width, height) { placeable.place(0, 0) }
                }
                .graphicsLayer {
                    clip = true
                    alpha = 1f - collapse.fraction * 1.5f
                }
                .then(if (subtitle == null) Modifier.clearAndSetSemantics { } else Modifier)
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PageHeader(
    title: String,
    subtitle: String?,
    collapse: HeaderCollapse,
    modifier: Modifier,
    leading: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit
) {
    val spacing = HammockTheme.spacing
    Column(modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(HEADER_COLLAPSED)
                .padding(horizontal = spacing.screenEdge)
        ) {
            leading()
            // The small title arrives once the large one has mostly folded away, just as bold as it.
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = spacing.md)
                    .graphicsLayer {
                        alpha =
                            ((collapse.fraction - SMALL_TITLE_FROM) / (1f - SMALL_TITLE_FROM)).coerceIn(0f, 1f)
                    }
                    .clearAndSetSemantics { }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), content = actions)
        }
        Column(
            Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    // The scroll that folds the header away matches the block's own height, so the
                    // content moves exactly with the finger.
                    collapse.setRange(placeable.height.toFloat())
                    val height = lerp(placeable.height.toFloat(), 0f, collapse.fraction).roundToInt()
                    layout(placeable.width, height) { placeable.place(0, 0) }
                }
                .graphicsLayer {
                    clip = true
                    alpha = 1f - collapse.fraction * 1.5f
                }
                .padding(start = spacing.screenEdge, end = spacing.screenEdge, top = spacing.xs)
        ) {
            LargeTitle(title, collapse = null)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LargeTitle(title: String, collapse: HeaderCollapse?, modifier: Modifier = Modifier) {
    Text(
        text = title,
        // Trimmed to the letters themselves, so the title centres on the buttons beside it.
        style = MaterialTheme.typography.displaySmallEmphasized.copy(
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)
        ),
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        // Already display-sized: with large fonts it steps down to fit rather than cutting off.
        autoSize = TextAutoSize.StepBased(
            minFontSize = HEADER_TITLE_MIN,
            maxFontSize = MaterialTheme.typography.displaySmallEmphasized.fontSize
        ),
        modifier = modifier
            .graphicsLayer {
                if (collapse != null) {
                    val scale = 1f - TITLE_SHRINK * collapse.fraction
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
            }
            .semantics { heading() }
    )
}

/**
 * A sky-topped screen: the sunset gradient behind the status bar and [header], then [content] on
 * the plain background. Shelves and list pages all use it. With [bottomFade], the content also melts
 * into the page over that much of the bottom, for screens that run on under the floating bar.
 */
@Composable
fun SkyScaffold(
    collapse: HeaderCollapse,
    modifier: Modifier = Modifier,
    bottomFade: Dp = 0.dp,
    header: @Composable ColumnScope.() -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    // The sky runs on past the header into the top of the content, so it fades out behind the
    // first section instead of stopping at the header's edge.
    var headerHeight by remember { mutableIntStateOf(0) }
    val fade = with(LocalDensity.current) { SKY_FADE.roundToPx() }
    Box(
        modifier
            .fillMaxSize()
            .nestedScroll(collapse)
    ) {
        SunsetSky(
            Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val height = headerHeight + fade
                    val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                    layout(placeable.width, height) { placeable.place(0, 0) }
                }
        )
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .onSizeChanged { headerHeight = it.height }
                    .statusBarsPadding()
                    .padding(bottom = HammockTheme.spacing.lg),
                content = header
            )
            // Once the header has folded and the list runs under it, the list fades into the sky
            // over a short band instead of stopping at a hard edge.
            val fadePx = with(LocalDensity.current) { CONTENT_FADE.toPx() }
            val bottomPx = with(LocalDensity.current) { bottomFade.toPx() }
            Box(
                Modifier
                    .weight(1f)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        val strength = collapse.fraction
                        if (strength > 0f) {
                            drawRect(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 1f - strength),
                                    1f to Color.Black,
                                    endY = fadePx
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                        if (bottomPx > 0f) {
                            val top = size.height - bottomPx
                            drawRect(
                                Brush.verticalGradient(
                                    0f to Color.Black,
                                    1f to Color.Transparent,
                                    startY = top,
                                    endY = size.height
                                ),
                                topLeft = Offset(0f, top),
                                blendMode = BlendMode.DstIn
                            )
                        }
                    },
                content = content
            )
        }
    }
}

/**
 * The feature card: the item's own poster, blurred and shaded towards the poster's colour, behind
 * white content. One per screen at most. It is [featureHeight] tall, and grows when its words need more
 * room (a two-line title), so nothing inside is ever squashed.
 */
@Composable
fun FeatureCard(
    source: Source,
    imageRef: String?,
    type: MediaType,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val seed = rememberPosterSeed(source, imageRef)
    val shade by animateColorAsState(
        seed?.let { lerp(FeatureShade, it, SHADE_TINT) } ?: FeatureShade,
        tween(SHADE_MS),
        label = "shade"
    )
    val shape = HammockTheme.tokens.featureShape
    Box(
        // Content is at least as tall as the card, so filling it still centres things.
        propagateMinConstraints = true,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = featureHeight())
            .clip(shape)
            .border(1.dp, OnFeature.copy(alpha = 0.14f), shape)
    ) {
        PosterImage(
            source = source,
            imageRef = imageRef,
            type = type,
            contentDescription = null,
            size = ImageUrls.Size.THUMB,
            keepAspectRatio = false,
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    scaleX = BACKDROP_ZOOM
                    scaleY = BACKDROP_ZOOM
                }
                .blur(BACKDROP_BLUR)
        )
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.horizontalGradient(listOf(shade.copy(alpha = 0.45f), shade.copy(alpha = 0.86f))))
        )
        content()
    }
}

/**
 * The sharp poster on a feature card. With [keepsake], a book in progress shows its pages and
 * ribbon, and a game sits in its case.
 */
@Composable
fun FeaturePoster(source: Source, imageRef: String?, type: MediaType, keepsake: Boolean = false) {
    if (keepsake && (type == MediaType.BOOK || type == MediaType.GAME)) {
        KeepsakeArt(
            type = type,
            source = source,
            imageRef = imageRef,
            size = ImageUrls.Size.GRID,
            reading = true,
            modifier = Modifier.width(FEATURE_POSTER)
        )
        return
    }
    PosterImage(
        source = source,
        imageRef = imageRef,
        type = type,
        contentDescription = null,
        size = ImageUrls.Size.GRID,
        modifier = Modifier
            .width(FEATURE_POSTER)
            .shadow(12.dp, HammockTheme.tokens.posterShape)
    )
}

/** The one button style on a feature card: a white pill with an icon and a short label. */
@Composable
fun FeatureButton(
    text: String,
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String? = null,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(FEATURE_BUTTON_HEIGHT)
            .clip(CircleShape)
            .background(OnFeature)
            .springyClickable(
                role = Role.Button,
                pressedScale = 0.92f,
                ripple = true,
                onLongClick = onLongClick,
                onLongClickLabel = onLongClickLabel,
                onClick = onClick
            )
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(start = HammockTheme.spacing.md, end = HammockTheme.spacing.lg)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = FeatureShade, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(HammockTheme.spacing.xs))
        Text(text, style = MaterialTheme.typography.labelLarge, color = FeatureShade, maxLines = 1)
    }
}

/**
 * A media item as a row card: poster, title, a meta line, an optional supporting line or extra
 * content, and controls at the end. Search results and list rows both use it.
 */
@Composable
fun MediaRowCard(
    source: Source,
    imageRef: String?,
    type: MediaType,
    title: String,
    meta: String?,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    color: Color = HammockTheme.cardColor,
    shape: Shape = HammockTheme.tokens.cardShape,
    extra: @Composable ColumnScope.() -> Unit = {},
    trailing: @Composable ColumnScope.() -> Unit = {}
) {
    // On the usual card, text is onSurface with muted secondary lines; on an accent container
    // (the Tonight pick) both follow that container's own content colour, so contrast holds.
    val onSurface = MaterialTheme.colorScheme.onSurface
    val content = contentColorFor(color).takeIf { it != Color.Unspecified } ?: onSurface
    val secondary = if (content == onSurface) MaterialTheme.colorScheme.onSurfaceVariant else content
    CompositionLocalProvider(LocalContentColor provides content) {
        MediaRowContent(
            source, imageRef, type, title, meta, modifier, supporting, color, shape, secondary, extra, trailing
        )
    }
}

@Composable
private fun MediaRowContent(
    source: Source,
    imageRef: String?,
    type: MediaType,
    title: String,
    meta: String?,
    modifier: Modifier,
    supporting: String?,
    color: Color,
    shape: Shape,
    secondary: Color,
    extra: @Composable ColumnScope.() -> Unit,
    trailing: @Composable ColumnScope.() -> Unit
) {
    val spacing = HammockTheme.spacing
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(color)
            .padding(spacing.md)
    ) {
        // Poster and text are read together; the controls stay separately focusable.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) {}
        ) {
            PosterImage(
                source = source,
                imageRef = imageRef,
                type = type,
                contentDescription = null,
                size = ImageUrls.Size.THUMB,
                modifier = Modifier.width(ROW_POSTER)
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                modifier = Modifier
                    .weight(1f)
                    .padding(start = spacing.md)
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = LocalContentColor.current,
                    maxLines = lines(2),
                    overflow = TextOverflow.Ellipsis
                )
                if (!meta.isNullOrEmpty()) {
                    Text(
                        meta,
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondary,
                        maxLines = lines(1),
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!supporting.isNullOrBlank()) {
                    Text(
                        supporting,
                        style = MaterialTheme.typography.bodySmall,
                        color = secondary,
                        maxLines = lines(2),
                        overflow = TextOverflow.Ellipsis
                    )
                }
                extra()
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, content = trailing)
    }
}

/**
 * The shape of row [index] of [count] in a grouped list: the group keeps the card's outer corners
 * and the corners between rows are tight, so the rows read as one block split by hairline gaps.
 */
@Composable
fun groupedShape(index: Int, count: Int): Shape {
    val outer = HammockTheme.tokens.cardCorner
    val top = if (index == 0) outer else GROUPED_INNER_CORNER
    val bottom = if (index == count - 1) outer else GROUPED_INNER_CORNER
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/** Rows of a grouped list, stacked with the group's hairline gap. */
@Composable
fun GroupedColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(GroupedGap), content = content)
}

/**
 * A plain row for settings and similar lists: an optional icon on a soft tonal disc, a title with
 * an optional line under it, and something at the end (a value, a chevron). With [checked] set, the
 * row is a switch: tapping anywhere on it flips the value and TalkBack reads it as one switch.
 */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    @DrawableRes icon: Int? = null,
    shape: Shape = HammockTheme.tokens.cardShape,
    checked: Boolean? = null,
    onClickLabel: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    val action = when {
        onClick == null -> Modifier
        checked != null -> Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = { onClick() })
        else -> Modifier.clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(HammockTheme.cardColor)
            .then(action)
            .heightIn(min = LIST_ROW_MIN_HEIGHT)
            .padding(horizontal = spacing.card, vertical = spacing.md)
    ) {
        if (icon != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(LIST_ROW_ICON_DISC)
                    .background(scheme.secondaryContainer, CircleShape)
            ) {
                Icon(painterResource(icon), contentDescription = null, tint = scheme.onSecondaryContainer)
            }
            Spacer(Modifier.width(spacing.lg))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
            supporting?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = spacing.md)
        ) {
            trailing()
            if (checked != null) Switch(checked = checked, onCheckedChange = null)
        }
    }
}

/** The gap between rows of a grouped list. */
val GroupedGap = 2.dp
private val GROUPED_INNER_CORNER = 6.dp
private val LIST_ROW_MIN_HEIGHT = 72.dp
private val LIST_ROW_ICON_DISC = 40.dp

/** Text and icons on a feature card: white on the dark shade in both themes. */
val OnFeature = Color.White

/** The dark shade on feature cards before the poster's colour mixes in. */
val FeatureShade = Color(0xFF140B08)

/** Poster (104 × 156 dp) plus the card padding, with a little room. */
val FEATURE_HEIGHT = 196.dp

/** The feature card's height: taller at large font sizes so the title, progress and button all fit. */
@Composable
@ReadOnlyComposable
fun featureHeight(): Dp =
    if (LocalDensity.current.fontScale >= LARGE_FONT_SCALE) FEATURE_HEIGHT * FEATURE_LARGE_FACTOR else FEATURE_HEIGHT
private const val FEATURE_LARGE_FACTOR = 1.6f
private val FEATURE_POSTER = 104.dp
private val FEATURE_BUTTON_HEIGHT = 40.dp
private val ROW_POSTER = 64.dp
private val PILL_ICON = 16.dp
private val SECTION_HEADER_HEIGHT = 32.dp
private const val LARGE_FONT_SCALE = 1.5f
private val HEADER_TITLE_MIN = 24.sp
private val HEADER_EXPANDED = 112.dp
private val SKY_FADE = 176.dp
private val CONTENT_FADE = 28.dp
private const val SMALL_TITLE_FROM = 0.6f
val HEADER_COLLAPSED = 64.dp
val HEADER_RANGE = HEADER_EXPANDED - HEADER_COLLAPSED
private val BACKDROP_BLUR = 24.dp
private const val BACKDROP_ZOOM = 1.4f
private const val TITLE_SHRINK = 0.2f
private const val SHADE_TINT = 0.3f
private const val SHADE_MS = 260
