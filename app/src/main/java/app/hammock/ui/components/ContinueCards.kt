package app.hammock.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.hammock.R
import app.hammock.data.repository.ProgressRepository
import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaType
import app.hammock.ui.motion.hammockSpring
import app.hammock.ui.motion.springyClickable
import app.hammock.ui.theme.HammockTheme
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

/** Something in progress with what its Continue card shows about where you are. */
data class InProgressEntry(val item: MediaItem, val summary: ProgressSummary?)

/**
 * Everything in progress, all in sight: the most recent as the big feature card, the rest as
 * compact rows underneath, each with its own one-tap step.
 */
@Composable
fun NowStack(
    entries: List<InProgressEntry>,
    onOpenItem: (Long) -> Unit,
    onQuickStep: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = HammockTheme.spacing
    val first = entries.firstOrNull() ?: return
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.gutter),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.screenEdge)
    ) {
        key(first.item.id) {
            ContinueCard(first, onOpen = { onOpenItem(first.item.id) }, onQuickStep = { onQuickStep(first.item) })
        }
        val rest = entries.drop(1)
        if (rest.isNotEmpty()) {
            GroupedColumn {
                rest.forEachIndexed { index, entry ->
                    key(entry.item.id) {
                        NowRow(
                            entry,
                            shape = groupedShape(index, rest.size),
                            onOpen = { onOpenItem(entry.item.id) },
                            onQuickStep = { onQuickStep(entry.item) }
                        )
                    }
                }
            }
        }
    }
}

/** One more thing in progress, as a row: where you are, what's left, a thin progress line and the step. */
@Composable
private fun NowRow(entry: InProgressEntry, shape: Shape, onOpen: () -> Unit, onQuickStep: () -> Unit) {
    val item = entry.item
    val scheme = MaterialTheme.colorScheme
    val where = listOfNotNull(
        progressLabel(item, entry.summary),
        // Once nothing's left, "All caught up" and the full bar already say 100%.
        entry.summary?.takeIf { item.type != MediaType.GAME && !it.complete }?.fraction?.let {
            stringResource(R.string.progress_percent, (it * 100).roundToInt())
        }
    ).joinToString(", ").ifEmpty { null }
    val fraction by animateFloatAsState(entry.summary?.fraction ?: 0f, hammockSpring(), label = "row-progress")
    MediaRowCard(
        source = item.source,
        imageRef = item.imageRef,
        type = item.type,
        title = item.title,
        meta = where,
        supporting = leftLabel(item, entry.summary),
        shape = shape,
        modifier = Modifier
            .springyClickable(
                onClickLabel = stringResource(R.string.action_open),
                pressedScale = 0.97f,
                onClick = onOpen
            )
            .testTag(NowTestTags.row(item.id)),
        extra = {
            if (entry.summary?.fraction != null) {
                LinearProgressIndicator(
                    progress = { fraction },
                    color = scheme.primary,
                    trackColor = scheme.outlineVariant,
                    drawStopIndicator = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = HammockTheme.spacing.xs)
                )
            }
        }
    ) {
        stepLabel(item, entry.summary)?.let { step ->
            FilledTonalIconButton(
                onClick = onQuickStep,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer
                ),
                modifier = Modifier.testTag(NowTestTags.step(item.id))
            ) {
                Icon(painterResource(step.icon), contentDescription = "${step.text}. ${step.description}")
            }
        }
    }
}

object NowTestTags {
    fun row(id: Long) = "now-row-$id"

    fun step(id: Long) = "now-step-$id"
}

/**
 * One thing in progress as the shelf's feature card: the poster, the title, where you are, the
 * progress line, and a one-tap step (next episode, ten pages, five percent).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ContinueCard(
    entry: InProgressEntry,
    onOpen: () -> Unit,
    onQuickStep: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = HammockTheme.spacing
    val item = entry.item
    val progressText = progressLabel(item, entry.summary)
    val percent = entry.summary?.fraction?.let { (it * 100).roundToInt() }
    val detail = listOfNotNull(
        progressText,
        percent?.takeIf {
            item.type != MediaType.GAME && entry.summary?.complete != true
        }?.let { stringResource(R.string.progress_percent, it) }
    ).joinToString(", ")
    val left = leftLabel(item, entry.summary)
    val label = listOfNotNull(stringResource(item.type.continueRes()), item.title, detail, left).joinToString(", ")
    val fraction by animateFloatAsState(entry.summary?.fraction ?: 0f, hammockSpring(), label = "progress")
    FeatureCard(
        source = item.source,
        imageRef = item.imageRef,
        type = item.type,
        modifier = modifier.springyClickable(
            onClickLabel = stringResource(R.string.action_open),
            pressedScale = 0.97f,
            onClick = onOpen
        )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .padding(spacing.card)
        ) {
            FeaturePoster(item.source, item.imageRef, item.type, keepsake = true)
            // Title, progress and the step sit together beside the poster, centred, with no dead gap.
            Column(
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = spacing.lg)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = label }
                ) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = OnFeature,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (detail.isNotEmpty()) {
                        Text(detail, style = MaterialTheme.typography.bodyMedium, color = OnFeature.copy(alpha = 0.85f))
                    }
                    left?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = OnFeature.copy(alpha = 0.75f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (entry.summary?.fraction != null) {
                    LinearWavyProgressIndicator(
                        progress = { fraction },
                        color = OnFeature,
                        trackColor = OnFeature.copy(alpha = 0.22f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = spacing.gutter)
                    )
                }
                stepLabel(item, entry.summary)?.let { step ->
                    Spacer(Modifier.height(spacing.lg))
                    FeatureButton(
                        text = step.text,
                        icon = step.icon,
                        description = step.description,
                        onClick = onQuickStep
                    )
                }
            }
        }
    }
}

/** The step button's words, what it says aloud, and its icon. */
private data class StepLabel(val text: String, val description: String, @DrawableRes val icon: Int)

/**
 * The step for a card: the next episode, pages or percent, or, once there's nothing left to step
 * through, "Finish" to stamp it. Null for movies
 * and for games with no percent.
 */
@Composable
private fun stepLabel(item: MediaItem, summary: ProgressSummary?): StepLabel? {
    if (summary?.complete == true) {
        return StepLabel(
            stringResource(R.string.action_finish),
            stringResource(R.string.action_finish_description, item.title),
            R.drawable.ic_check
        )
    }
    // A game with its progress turned off has nothing to step.
    if (item.type == MediaType.GAME && summary != null && summary.percent == null) return null
    val (text, description) = item.type.quickStepLabel() ?: return null
    return StepLabel(text, stringResource(description, item.title), R.drawable.ic_add)
}

/** The quick step's short label and its spoken description, or null for movies. */
@Composable
private fun MediaType.quickStepLabel(): Pair<String, Int>? = when (this) {
    MediaType.TV -> stringResource(R.string.shelf_step_tv) to R.string.shelf_step_tv_description

    MediaType.BOOK ->
        pluralStringResource(R.plurals.shelf_step_book, ProgressRepository.BOOK_STEP, ProgressRepository.BOOK_STEP) to
            R.string.shelf_step_book_description

    MediaType.GAME ->
        stringResource(R.string.shelf_step_game, ProgressRepository.GAME_STEP) to R.string.shelf_step_game_description

    MediaType.MOVIE -> null
}

/** "Continue watching", "Continue reading" or "Continue playing". */
fun MediaType.continueRes(): Int = when (this) {
    MediaType.MOVIE, MediaType.TV -> R.string.shelf_continue_watching
    MediaType.BOOK -> R.string.shelf_continue_reading
    MediaType.GAME -> R.string.shelf_continue_playing
}
