package app.hammock.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import app.hammock.R
import app.hammock.data.remote.ImageUrls
import app.hammock.domain.model.MediaItem
import app.hammock.ui.motion.springyClickable
import app.hammock.ui.theme.HammockTheme

/**
 * Poster with title underneath, and optionally a progress label and wavy bar. TalkBack reads the
 * card as one item: title, type and progress.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PosterCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    progressText: String? = null,
    progressFraction: Float? = null,
    caption: String? = null,
    size: ImageUrls.Size = ImageUrls.Size.GRID,
    /** Crop every poster to 2:3, so a grid of mixed types lines up. */
    uniform: Boolean = false
) {
    val spacing = HammockTheme.spacing
    val typeLabel = stringResource(item.type.labelRes())
    val description = listOfNotNull(item.title, typeLabel, progressText ?: caption).joinToString(", ")
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
        modifier = modifier
            .springyClickable(onClickLabel = stringResource(R.string.action_open), onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
    ) {
        PosterImage(
            source = item.source,
            imageRef = item.imageRef,
            type = item.type,
            contentDescription = null,
            size = size,
            keepAspectRatio = !uniform,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (uniform) Modifier.aspectRatio(UNIFORM_ASPECT) else Modifier)
        )
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = lines(2),
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = spacing.xs)
        )
        val secondary = progressText ?: caption
        if (secondary != null) {
            Text(
                text = secondary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = lines(1),
                overflow = TextOverflow.Ellipsis
            )
        }
        if (progressFraction != null) {
            LinearWavyProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.xs)
            )
        }
    }
}

private const val UNIFORM_ASPECT = 2f / 3f
