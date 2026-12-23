package app.hammock.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.hammock.data.remote.ImageUrls
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.ui.motion.reduceMotion
import app.hammock.ui.theme.HammockTheme
import coil3.compose.AsyncImage
import coil3.decode.DataSource
import coil3.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Poster frame: 2:3 for movies, TV and books, 3:4 for game covers. */
fun MediaType.posterAspectRatio(): Float = if (this == MediaType.GAME) 3f / 4f else 2f / 3f

/**
 * Every cover in the app goes through here: a fixed frame, the poster corner, and a placeholder
 * with the media-type icon while loading or when there is no image. [size] picks the requested
 * resolution so lists never load large images.
 *
 * @param contentDescription usually the title; pass null when a parent already describes the item.
 */
@Composable
fun PosterImage(
    source: Source,
    imageRef: String?,
    type: MediaType,
    contentDescription: String?,
    size: ImageUrls.Size,
    modifier: Modifier = Modifier,
    keepAspectRatio: Boolean = true,
    shape: Shape = HammockTheme.tokens.posterShape
) {
    val url = remember(source, imageRef, size) { ImageUrls.poster(source, imageRef, size) }
    var loaded by remember(url) { mutableStateOf(false) }
    // Images already in memory appear at once; new ones "develop" like a photo: colour floods in
    // as the picture settles from a slight zoom.
    var instant by remember(url) { mutableStateOf(false) }
    val still = reduceMotion()
    // Read only while drawing, so a poster fading in redraws its picture without recomposing the tile.
    val develop = animateFloatAsState(
        targetValue = if (loaded) 1f else 0f,
        animationSpec = if (instant || still) snap() else tween(DEVELOP_MS, easing = FastOutSlowInEasing),
        label = "develop"
    )
    val developing by remember { derivedStateOf { develop.value < 1f } }
    val tint = HammockTheme.mediaTints.forType(type)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Box(
        modifier = modifier
            .then(if (keepAspectRatio) Modifier.aspectRatio(type.posterAspectRatio()) else Modifier)
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(tint.container, MaterialTheme.colorScheme.surfaceContainerHigh))
            )
            .then(
                if (contentDescription != null) {
                    Modifier.semantics {
                        this.contentDescription = contentDescription
                        role = Role.Image
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (developing) {
            Icon(
                painter = painterResource(type.iconRes()),
                contentDescription = null,
                tint = tint.content.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxSize(PLACEHOLDER_ICON_FRACTION)
            )
            if (url != null && !loaded && !still) LoadingSheen()
        }
        if (url != null) {
            val request = remember(url) { ImageRequest.Builder(context).data(url).build() }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { state ->
                    instant = state.result.dataSource == DataSource.MEMORY_CACHE
                    loaded = true
                    // Work out this poster's colours now, so its page opens already in them.
                    val key = imageRef?.let { PosterSeeds.key(source, it) }
                    if (key != null && !PosterSeeds.contains(key)) {
                        scope.launch(Dispatchers.Default) { PosterSeeds.compute(key, state.result.image) }
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val shown = develop.value
                        alpha = (shown * 1.6f).coerceAtMost(1f)
                        colorFilter = if (shown >= 1f) {
                            null
                        } else {
                            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(shown) })
                        }
                        val zoom = 1f + DEVELOP_ZOOM * (1f - shown)
                        scaleX = zoom
                        scaleY = zoom
                    }
            )
        }
    }
}

/** A soft band of light sweeping across while a poster loads. */
@Composable
private fun LoadingSheen() {
    val sweep = rememberInfiniteTransition(label = "sheen")
    val x by sweep.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(SHEEN_MS, easing = LinearEasing)),
        label = "sheen-x"
    )
    val light = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.35f)
    Box(
        Modifier
            .fillMaxSize()
            .drawWithCache {
                val width = size.width
                onDrawBehind {
                    val start = width * x
                    drawRect(
                        Brush.linearGradient(
                            listOf(Color.Transparent, light, Color.Transparent),
                            start = Offset(start - width * 0.5f, 0f),
                            end = Offset(start + width * 0.5f, size.height)
                        )
                    )
                }
            }
    )
}

private const val DEVELOP_MS = 650
private const val DEVELOP_ZOOM = 0.08f
private const val SHEEN_MS = 1400
private const val PLACEHOLDER_ICON_FRACTION = 0.36f

@PreviewLightDark
@Composable
private fun PosterImagePlaceholderPreview() {
    HammockTheme {
        Surface {
            Row(Modifier.padding(HammockTheme.spacing.lg)) {
                MediaType.entries.forEach { type ->
                    PosterImage(
                        source = Source.TMDB,
                        imageRef = null,
                        type = type,
                        contentDescription = type.name,
                        size = ImageUrls.Size.GRID,
                        modifier = Modifier.width(72.dp).padding(end = HammockTheme.spacing.sm)
                    )
                }
            }
        }
    }
}
