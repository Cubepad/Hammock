package app.hammock.ui.review

import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.hammock.data.remote.ImageUrls
import app.hammock.domain.model.MediaItem
import app.hammock.ui.components.PosterImage
import app.hammock.ui.components.posterAspectRatio
import app.hammock.ui.motion.reduceMotion
import app.hammock.ui.theme.HammockTheme
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The year's posters resting in a hammock, after the app's own icon. Once [play] turns true they
 * drop in one after another, and the cloth gives a little under each. With [still] (or reduced
 * motion) everything is already in place. Decorative: the words around it say what matters.
 */
@Composable
fun PosterHammock(items: List<MediaItem>, play: Boolean, modifier: Modifier = Modifier, still: Boolean = false) {
    val settled = still || reduceMotion()
    // 0 is an empty hammock, 1 carries every poster.
    val load = remember { Animatable(if (settled) 1f else 0f) }
    val drops = remember(items.size) { List(items.size) { Animatable(if (settled) 1f else 0f) } }
    LaunchedEffect(play, drops, settled) {
        if (settled || !play) return@LaunchedEffect
        delay(FIRST_DROP_MS)
        drops.forEachIndexed { index, drop ->
            launch { drop.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow)) }
            delay(LAND_MS)
            // The cloth takes the weight as each one lands; a new landing redirects the same spring.
            launch { load.animateTo((index + 1f) / drops.size, spring(0.4f, Spring.StiffnessLow)) }
            delay(BETWEEN_DROPS_MS)
        }
    }
    val sunset = HammockTheme.sunset
    val scheme = MaterialTheme.colorScheme
    val deep = if (HammockTheme.tokens.isDark) scheme.primaryContainer else scheme.primary
    // The palest orange of either scheme, for light catching the hem.
    val pale = if (HammockTheme.tokens.isDark) scheme.onPrimaryContainer else scheme.primaryContainer
    val rimColor = lerp(sunset.sunCore, pale, RIM_LIGHT)
    val shadow = scheme.scrim.copy(alpha = SHADOW_ALPHA)
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val shape = remember(width, height) { HammockShape(width, height) }
        val posterHeight = maxHeight * POSTER_FRACTION
        val middle = (items.size - 1) / 2f
        val inside = remember { Path() }
        Box(
            Modifier
                .fillMaxSize()
                // Cut off along the rim, so nothing shows below the cloth where it narrows at the ends.
                .drawWithContent {
                    shape.aboveRim(inside, load.value)
                    clipPath(inside) { this@drawWithContent.drawContent() }
                }
        ) {
            items.forEachIndexed { index, item ->
                val fromMiddle = if (middle == 0f) 0f else abs(index - middle) / middle
                // The middle one stands tallest, like the sun in the icon.
                val h = posterHeight * (1f - SIDE_SHRINK * fromMiddle)
                val w = h * item.type.posterAspectRatio()
                val at = if (items.size == 1) 0.5f else lerp(POSTERS_FROM, 1f - POSTERS_FROM, index / (items.size - 1f))
                val wPx = with(density) { w.toPx() }
                val hPx = with(density) { h.toPx() }
                PosterImage(
                    source = item.source,
                    imageRef = item.imageRef,
                    type = item.type,
                    contentDescription = null,
                    size = ImageUrls.Size.GRID,
                    keepAspectRatio = false,
                    modifier = Modifier
                        .zIndex(1f - fromMiddle)
                        .offset {
                            val rest = shape.rimY(at, load.value) + shape.tuck - hPx
                            val drop = drops[index].value
                            IntOffset((width * at - wPx / 2f).roundToInt(), (rest - (1f - drop) * height).roundToInt())
                        }
                        .graphicsLayer { alpha = (drops[index].value * 3f).coerceIn(0f, 1f) }
                        .shadow(6.dp, HammockTheme.tokens.posterShape)
                        .width(w)
                        .height(h)
                )
            }
        }
        val path = remember { Path() }
        val shadowPaint = remember(shadow, shape) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = deep.toArgb()
                setShadowLayer(shape.tuck * 0.6f, 0f, -shape.tuck * 0.12f, shadow.toArgb())
            }
        }
        Canvas(
            Modifier
                .fillMaxSize()
                .zIndex(2f)
        ) {
            val weight = load.value
            val rope = Stroke(width = shape.rope, cap = StrokeCap.Round)
            val left = Offset(shape.left, shape.anchorY)
            val right = Offset(shape.right, shape.anchorY)
            drawLine(sunset.sunCore, Offset(0f, shape.ropeTop), left, rope.width, StrokeCap.Round)
            drawLine(sunset.sunCore, Offset(width, shape.ropeTop), right, rope.width, StrokeCap.Round)
            shape.cloth(path, weight)
            drawIntoCanvas { it.nativeCanvas.drawPath(path.asAndroidPath(), shadowPaint) }
            drawPath(
                path,
                Brush.verticalGradient(
                    listOf(sunset.sunCore, deep),
                    startY = shape.anchorY,
                    endY = shape.anchorY + shape.sag(weight) + shape.depth
                )
            )
            shape.rim(path, weight)
            drawPath(path, rimColor, style = rope)
        }
    }
}

/** The hammock's geometry: a cloth between two ropes, its rim and its belly both simple curves. */
private class HammockShape(width: Float, height: Float) {
    val left = width * INSET
    val right = width * (1f - INSET)
    val anchorY = height * 0.60f
    val ropeTop = height * 0.34f
    val depth = height * 0.22f
    val tuck = height * 0.07f
    val rope = height * 0.014f
    private val fullSag = height * 0.15f

    fun sag(load: Float) = fullSag * (EMPTY_SAG + (1f - EMPTY_SAG) * load)

    /** The rim's height at [at], a fraction of the whole width. */
    fun rimY(at: Float, load: Float): Float {
        val t = ((at - INSET) / (1f - 2 * INSET)).coerceIn(0f, 1f)
        return anchorY + 4f * sag(load) * t * (1f - t)
    }

    fun rim(path: Path, load: Float) {
        path.rewind()
        path.moveTo(left, anchorY)
        // A quadratic curve dips half as far as its control point.
        path.quadraticTo((left + right) / 2f, anchorY + 2f * sag(load), right, anchorY)
    }

    /** Everything above the rim, from well overhead down to the middle of the hem. */
    fun aboveRim(path: Path, load: Float) {
        rim(path, load)
        path.lineTo(right + left, anchorY)
        path.lineTo(right + left, -anchorY)
        path.lineTo(0f, -anchorY)
        path.lineTo(0f, anchorY)
        path.close()
    }

    fun cloth(path: Path, load: Float) {
        rim(path, load)
        path.quadraticTo((left + right) / 2f, anchorY + 2f * (sag(load) + depth), left, anchorY)
        path.close()
    }

    private companion object {
        const val INSET = 0.07f
        const val EMPTY_SAG = 0.35f
    }
}

private fun lerp(from: Float, to: Float, t: Float) = from + (to - from) * t

private const val FIRST_DROP_MS = 250L
private const val LAND_MS = 170L
private const val BETWEEN_DROPS_MS = 60L
private const val POSTER_FRACTION = 0.62f
private const val SIDE_SHRINK = 0.2f
private const val POSTERS_FROM = 0.27f
private const val RIM_LIGHT = 0.5f
private const val SHADOW_ALPHA = 0.45f
