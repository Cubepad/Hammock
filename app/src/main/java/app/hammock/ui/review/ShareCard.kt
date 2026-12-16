package app.hammock.ui.review

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.hammock.R
import app.hammock.domain.rules.YearReview
import app.hammock.ui.components.MediaTypeNavOrder
import app.hammock.ui.components.SunsetSky
import app.hammock.ui.components.nameRes
import app.hammock.ui.components.pluralLabelRes
import app.hammock.ui.theme.HammockTheme

/**
 * The card you can share, recorded into [layer] as it is drawn, so the picture that leaves the
 * phone is the one on screen. It is always laid out at [CARD_WIDTH] by [CARD_HEIGHT] pixels and
 * then scaled to fit, and always in Hammock's own daylight sunset, so it looks the same from any
 * phone, in any mode and at any font size.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ShareCard(review: YearReview, layer: GraphicsLayer, modifier: Modifier = Modifier) {
    val total = review.summary.total
    val title = stringResource(R.string.review_card_title, review.year)
    val finished = pluralStringResource(R.plurals.review_card_total, total, total)
    val counts = MediaTypeNavOrder.mapNotNull { type ->
        review.summary.byType[type]?.takeIf { it > 0 }?.let { type to it }
    }
    val spoken = stringResource(R.string.review_card_description, title, finished)
    Box(
        modifier
            .clearAndSetSemantics { contentDescription = spoken }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(Constraints.fixed(CARD_WIDTH, CARD_HEIGHT))
                val scale = constraints.maxWidth / CARD_WIDTH.toFloat()
                layout(constraints.maxWidth, (CARD_HEIGHT * scale).toInt()) {
                    placeable.placeWithLayer(0, 0) {
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
                }
            }
    ) {
        CompositionLocalProvider(LocalDensity provides Density(CARD_DENSITY, fontScale = 1f)) {
            HammockTheme(darkTheme = false) {
                val scheme = MaterialTheme.colorScheme
                val spacing = HammockTheme.spacing
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            layer.record { this@drawWithContent.drawContent() }
                            drawLayer(layer)
                        }
                        .background(scheme.background)
                ) {
                    SunsetSky(Modifier.fillMaxSize())
                    Column(Modifier.fillMaxSize().padding(vertical = spacing.xl)) {
                        Column(Modifier.padding(horizontal = spacing.xl)) {
                            Text(
                                title,
                                style = MaterialTheme.typography.displayMediumEmphasized,
                                color = scheme.onBackground,
                                maxLines = 1
                            )
                            Text(finished, style = MaterialTheme.typography.titleMedium, color = scheme.onBackground)
                        }
                        // Edge to edge: the ropes run off the card, as they do off the app's icon.
                        PosterHammock(
                            review.posters,
                            play = false,
                            still = true,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(spacing.xl),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.xl)
                        ) {
                            counts.forEach { (type, count) ->
                                Column {
                                    Text(
                                        count.toString(),
                                        style = MaterialTheme.typography.headlineMediumEmphasized,
                                        color = scheme.primary
                                    )
                                    Text(
                                        stringResource(type.pluralLabelRes()),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = scheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        CardFooter(review)
                    }
                }
            }
        }
    }
}

/** Where the card came from, and whose posters are on it. */
@Composable
private fun CardFooter(review: YearReview) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing.xl, end = spacing.xl, top = spacing.lg)
    ) {
        Icon(
            painterResource(R.drawable.ic_notification),
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onBackground,
            modifier = Modifier.padding(start = spacing.xs)
        )
        Spacer(Modifier.weight(1f))
        val sources = review.posters.map { it.source }.distinct().map { stringResource(it.nameRes()) }
        if (sources.isNotEmpty()) {
            Text(
                stringResource(R.string.review_card_credit, sources.joinToString(", ")),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 4:5, the tallest shape most apps show without cropping. */
const val CARD_WIDTH = 1080
const val CARD_HEIGHT = 1350
private const val CARD_DENSITY = 3f
