package app.hammock.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.hammock.R
import app.hammock.ui.theme.HammockTheme

/**
 * Calm full-width message (empty, offline, no matches) with an icon in an Expressive cookie shape.
 * Never a blank screen.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MessageState(
    @DrawableRes icon: Int,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    val spacing = HammockTheme.spacing
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xxl, vertical = spacing.xxl)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(BADGE_SIZE)) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(containerColor, MaterialShapes.Cookie9Sided.toShape())
            )
            Icon(
                painterResource(icon),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(ICON_SIZE)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(top = spacing.sm)
                .semantics { heading() }
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null) {
            FilledTonalButton(onClick = onAction, modifier = Modifier.padding(top = spacing.sm)) { Text(actionLabel) }
        }
    }
}

/**
 * The empty or idle state of a screen: the type's icon on a sunset disc, standing in front of two
 * faint poster outlines (the shelf it will fill), a title, one line and one clear action.
 * Meant to sit above real content (popular titles, recent searches) where there is some.
 */
@Composable
fun EmptyState(
    @DrawableRes icon: Int,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    @DrawableRes actionIcon: Int? = null,
    onAction: () -> Unit = {}
) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xl, vertical = spacing.lg)
    ) {
        // The type's icon on a sunset disc, ringed by a soft halo of the same colour.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(HALO_SIZE)
                .background(scheme.primaryContainer.copy(alpha = HALO_ALPHA), CircleShape)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(DISC_SIZE)
                    .shadow(DISC_SHADOW, CircleShape, ambientColor = scheme.primary, spotColor = scheme.primary)
                    .background(
                        Brush.linearGradient(listOf(scheme.primaryContainer, scheme.secondaryContainer)),
                        CircleShape
                    )
            ) {
                Icon(
                    painterResource(icon),
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(DISC_ICON)
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(top = spacing.lg)
                .semantics { heading() }
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = spacing.xs)
        )
        if (actionLabel != null) {
            Button(onClick = onAction, modifier = Modifier.padding(top = spacing.lg)) {
                if (actionIcon != null) {
                    Icon(painterResource(actionIcon), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(spacing.sm))
                }
                Text(actionLabel)
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun EmptyStatePreview() {
    HammockTheme {
        Surface {
            EmptyState(
                icon = R.drawable.ic_menu_book,
                title = "No books yet",
                body = "Find one to start your shelf.",
                actionLabel = "Search books",
                actionIcon = R.drawable.ic_search
            )
        }
    }
}

private val BADGE_SIZE = 88.dp
private val ICON_SIZE = 36.dp
private val DISC_SIZE = 104.dp
private val HALO_SIZE = 140.dp
private const val HALO_ALPHA = 0.35f
private val DISC_ICON = 44.dp
private val DISC_SHADOW = 12.dp
