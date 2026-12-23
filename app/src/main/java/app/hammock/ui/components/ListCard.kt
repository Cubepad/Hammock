package app.hammock.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.hammock.R
import app.hammock.data.remote.ImageUrls
import app.hammock.domain.model.MediaList
import app.hammock.domain.model.MediaListSummary
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.PosterRef
import app.hammock.domain.model.Source
import app.hammock.ui.motion.springyClickable
import app.hammock.ui.theme.HammockTheme
import java.time.Instant

/** A list with its name, item count and up to four overlapping posters. Holding it can open a menu. */
@Composable
fun ListCard(
    summary: MediaListSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null
) {
    val spacing = HammockTheme.spacing
    val count = pluralStringResource(R.plurals.list_item_count, summary.itemCount, summary.itemCount)
    Surface(
        color = HammockTheme.cardColor,
        shape = HammockTheme.tokens.cardShape,
        modifier = modifier
            .springyClickable(
                pressedScale = 0.96f,
                onLongClick = onLongClick,
                onLongClickLabel = onLongClick?.let { stringResource(R.string.list_more_actions) },
                onClick = onClick
            )
            .semantics(mergeDescendants = true) { contentDescription = "${summary.list.name}, $count" }
    ) {
        Column(Modifier.padding(spacing.card), verticalArrangement = Arrangement.spacedBy(spacing.gutter)) {
            OverlappingPosters(summary.posters)
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (summary.list.isDefault) {
                        Icon(
                            painterResource(R.drawable.ic_bookmark_filled),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(18.dp)
                                .padding(end = spacing.xs)
                        )
                    }
                    Text(
                        text = summary.list.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = lines(2),
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = count,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OverlappingPosters(posters: List<PosterRef>) {
    val width = THUMB_WIDTH
    BoxWithConstraints(Modifier.fillMaxWidth().height(width * 1.5f)) {
        // The fan closes up on a narrow card, so the last poster never runs into the card's padding.
        val step = ((maxWidth - width) / (posters.size - 1).coerceAtLeast(1)).coerceIn(0.dp, OVERLAP)
        if (posters.isEmpty()) {
            // An empty list shows its bookmark on a soft sunset wash, not a blank poster slot.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(HammockTheme.tokens.posterShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = EMPTY_WASH))
            ) {
                Icon(
                    painterResource(R.drawable.ic_bookmark),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(EMPTY_ICON)
                )
            }
        }
        posters.forEachIndexed { index, poster ->
            PosterImage(
                source = poster.source,
                imageRef = poster.imageRef,
                type = poster.type,
                contentDescription = null,
                size = ImageUrls.Size.THUMB,
                modifier = Modifier
                    .offset(x = step * index)
                    // Newest first and on top.
                    .zIndex((posters.size - index).toFloat())
                    .width(width)
                    .background(HammockTheme.cardColor, HammockTheme.tokens.posterShape)
                    .padding(2.dp)
            )
        }
    }
}

private val THUMB_WIDTH = 64.dp
private val OVERLAP = 28.dp
private val EMPTY_ICON = 32.dp
private const val EMPTY_WASH = 0.35f

/** A dashed tile that starts a new list; sits after the lists so one list never stands alone. */
@Composable
fun NewListCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    val corner = HammockTheme.tokens.cardCorner
    val label = stringResource(R.string.lists_new)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.sm, Alignment.CenterVertically),
        modifier = modifier
            .heightIn(min = NEW_LIST_MIN_HEIGHT)
            .drawBehind {
                val stroke = 2.dp.toPx()
                drawRoundRect(
                    color = scheme.outline,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(corner.toPx()),
                    style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f)))
                )
            }
            .clip(HammockTheme.tokens.cardShape)
            .springyClickable(pressedScale = 0.96f, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = label }
            .padding(spacing.card)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .background(scheme.primaryContainer, CircleShape)
        ) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, tint = scheme.onPrimaryContainer)
        }
        Text(label, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
    }
}

private val NEW_LIST_MIN_HEIGHT = 168.dp

@PreviewLightDark
@Composable
private fun ListCardPreview() {
    HammockTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ListCard(
                    MediaListSummary(
                        MediaList(1, "Want to", "bookmark", 0, true, Instant.EPOCH),
                        12,
                        List(4) { PosterRef(MediaType.MOVIE, null, "Poster $it", Source.TMDB) }
                    ),
                    onClick = {},
                    modifier = Modifier.width(180.dp)
                )
                ListCard(
                    MediaListSummary(
                        MediaList(2, "A list with a very long name for cosy evenings", "list", 1, false, Instant.EPOCH),
                        0,
                        emptyList()
                    ),
                    onClick = {},
                    modifier = Modifier.width(180.dp)
                )
            }
        }
    }
}
