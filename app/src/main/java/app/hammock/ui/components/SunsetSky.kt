package app.hammock.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.hammock.ui.motion.reduceMotion
import app.hammock.ui.theme.HammockTheme
import app.hammock.ui.theme.SunsetColors
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Hammock's signature: a still sunset gradient behind each page's header, rose high up, apricot
 * towards the horizon, then easing into the page background. The last stretch follows a smooth
 * curve over many stops, so in dark mode the warm horizon melts into the page instead of ending
 * in a band. Purely decorative.
 */
@Composable
fun SunsetSky(modifier: Modifier = Modifier) {
    val sky = HammockTheme.sunset
    val background = MaterialTheme.colorScheme.background
    val stops = remember(sky, background) { skyStops(sky.skyTop, sky.skyMid, sky.horizon, background) }
    Box(modifier.background(Brush.verticalGradient(*stops)))
}

/**
 * The sky as many small stops: rose at the top, the middle band, the horizon, then the page
 * background. Each stretch between two colours is eased (smoothstep), so there's no corner where
 * one band meets the next: the horizon is a soft crest, not a line, and the last, longest stretch
 * melts into the page.
 */
internal fun skyStops(top: Color, mid: Color, horizon: Color, background: Color): Array<Pair<Float, Color>> {
    val keys = listOf(0f to top, MID_AT to mid, HORIZON_AT to horizon, 1f to background)
    return (0..SKY_STEPS).map { step ->
        val at = step / SKY_STEPS.toFloat()
        val i = keys.indexOfLast { it.first <= at }.coerceAtMost(keys.size - 2)
        val (from, start) = keys[i]
        val (to, end) = keys[i + 1]
        val t = ((at - from) / (to - from)).coerceIn(0f, 1f)
        at to lerp(start, end, t * t * (3f - 2f * t))
    }.toTypedArray()
}

private const val MID_AT = 0.28f
private const val HORIZON_AT = 0.46f
private const val SKY_STEPS = 48

/**
 * Collapses a header as content scrolls up and expands it only once the content is back at the
 * top. [fraction] is 0 when expanded and 1 when collapsed.
 */
class HeaderCollapse(rangePx: Float) : NestedScrollConnection {
    private var rangePx by mutableFloatStateOf(rangePx)

    var offset by mutableFloatStateOf(0f)
        private set

    val fraction: Float get() = if (rangePx <= 0f) 0f else (offset / rangePx).coerceIn(0f, 1f)

    /**
     * Lets a header whose folding part has its own height (it grows with large fonts) set how
     * much scroll folds it, keeping how far it has folded.
     */
    fun setRange(px: Float) {
        if (px <= 0f || px == rangePx) return
        val f = fraction
        rangePx = px
        offset = f * px
    }

    fun expand() {
        offset = 0f
    }

    /** Puts the header back to a saved [fraction] folded. */
    internal fun restore(fraction: Float) {
        offset = fraction.coerceIn(0f, 1f) * rangePx
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (available.y >= 0f) return Offset.Zero
        val old = offset
        offset = (offset - available.y).coerceIn(0f, rangePx)
        return Offset(0f, old - offset)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (available.y <= 0f) return Offset.Zero
        val old = offset
        offset = (offset - available.y).coerceIn(0f, rangePx)
        return Offset(0f, old - offset)
    }
}

/**
 * A [HeaderCollapse] that keeps how far it has folded across navigation, like the list under it
 * keeps its scroll. Otherwise coming back to a scrolled page shows the header open over content
 * that's cut off at its edge.
 */
@Composable
fun rememberHeaderCollapse(rangePx: Float): HeaderCollapse = rememberSaveable(
    rangePx,
    saver = Saver(save = { it.fraction }, restore = { f -> HeaderCollapse(rangePx).apply { restore(f) } })
) { HeaderCollapse(rangePx) }

@PreviewLightDark
@Composable
private fun SunsetSkyPreview() {
    HammockTheme {
        SunsetSky(
            Modifier
                .fillMaxWidth()
                .height(240.dp)
        )
    }
}
