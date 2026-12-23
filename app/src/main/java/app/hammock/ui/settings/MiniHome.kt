package app.hammock.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hammock.R
import app.hammock.domain.model.MediaType
import app.hammock.ui.components.filledIconRes
import app.hammock.ui.components.skyStops
import app.hammock.ui.theme.ThemeColors

/**
 * Hammock's Home, small, in [colors]: the sky, the search bar, a show in progress, posters and the
 * floating bar. It shows what a theme does to the app rather than to a page of grey bars.
 */
@Composable
internal fun MiniHome(colors: ThemeColors, dark: Boolean, modifier: Modifier = Modifier) {
    val scheme = colors.scheme
    val card = if (dark) scheme.surfaceContainer else scheme.surfaceContainerLowest
    val sky = colors.sunset
    val name = stringResource(if (dark) R.string.settings_theme_dark else R.string.settings_theme_light)
    val spoken = stringResource(R.string.theme_preview_spoken, name)
    Box(
        modifier
            .height(HEIGHT)
            .clip(RoundedCornerShape(24.dp))
            .background(scheme.background)
            .border(1.dp, scheme.outlineVariant, RoundedCornerShape(24.dp))
            .clearAndSetSemantics { contentDescription = spoken }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(SKY)
                .background(
                    Brush.verticalGradient(*skyStops(sky.skyTop, sky.skyMid, sky.horizon, scheme.background))
                )
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = scheme.onBackground,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Dot(18.dp, if (dark) scheme.onSurface.copy(alpha = 0.12f) else card)
            }
            // Search.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(card, CircleShape)
                    .border(1.dp, scheme.outlineVariant, CircleShape)
                    .padding(4.dp)
            ) {
                Dot(16.dp, scheme.primary)
                Line(0.55f, scheme.onSurfaceVariant.copy(alpha = 0.6f))
            }
            // A show in progress.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(card, RoundedCornerShape(14.dp))
                    .padding(8.dp)
            ) {
                Poster(MediaType.TV, scheme.primaryContainer, scheme.onPrimaryContainer, Modifier.width(34.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Line(0.9f, scheme.onSurface)
                    Line(0.6f, scheme.onSurfaceVariant)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(scheme.surfaceContainerHighest, CircleShape)
                    ) { Line(0.6f, scheme.primary, 4.dp) }
                }
                Dot(20.dp, scheme.secondaryContainer) {
                    Icon(
                        painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        tint = scheme.onSecondaryContainer,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val tints = colors.mediaTints
                listOf(MediaType.MOVIE, MediaType.BOOK, MediaType.GAME).forEach {
                    val tint = tints.forType(it)
                    Poster(it, tint.container, tint.content, Modifier.weight(1f))
                }
            }
        }
        // The floating bar.
        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
                .background(scheme.surfaceContainerHigh, CircleShape)
                .padding(4.dp)
                .padding(end = 6.dp)
        ) {
            Dot(20.dp, scheme.primary) { Dot(7.dp, scheme.onPrimary) }
            repeat(3) { Dot(7.dp, scheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun Poster(type: MediaType, container: Color, content: Color, modifier: Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .aspectRatio(2f / 3f)
            .background(container, RoundedCornerShape(7.dp))
    ) {
        Icon(
            painterResource(type.filledIconRes()),
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun Line(fraction: Float, color: Color, height: Dp = 6.dp) {
    Box(
        Modifier
            .fillMaxWidth(fraction)
            .height(height)
            .background(color, CircleShape)
    )
}

@Composable
private fun Dot(size: Dp, color: Color, content: @Composable BoxScope.() -> Unit = {}) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .background(color, CircleShape),
        content = content
    )
}

private val HEIGHT = 252.dp
private val SKY = 140.dp
