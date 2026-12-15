package app.hammock.ui.motion

import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.hammock.ui.theme.HammockTheme
import kotlinx.coroutines.delay

/** Bouncy but settled: Hammock's spring for things the finger moves. */
fun <T> hammockSpring() = spring<T>(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)

/** True when motion should be skipped: the user turned animations off, or this is a preview. */
@Composable
fun reduceMotion(): Boolean = HammockTheme.tokens.reduceMotion || LocalInspectionMode.current

/**
 * True while TalkBack (or another touch-exploration service) is on. Animations that cycle through
 * content, like the "Pick for me" shuffle, skip straight to the result so only it is announced.
 */
@Composable
fun screenReaderOn(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AccessibilityManager::class.java) }
    var on by remember { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { on = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return on
}

/**
 * Clickable that sinks a little under the finger and springs back. Posters skip the ripple
 * ([ripple] false): the bounce is their feedback.
 */
@Composable
fun Modifier.springyClickable(
    onClickLabel: String? = null,
    role: Role = Role.Button,
    pressedScale: Float = 0.94f,
    ripple: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    onClick: () -> Unit
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val still = reduceMotion()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !still) pressedScale else 1f,
        animationSpec = hammockSpring(),
        label = "press"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .combinedClickable(
            interactionSource = interaction,
            indication = if (ripple) ripple() else null,
            onClickLabel = onClickLabel,
            role = role,
            onLongClick = onLongClick,
            onLongClickLabel = onLongClickLabel,
            onClick = onClick
        )
}

/**
 * False while a screen arrives by crossfade (a tab switch): its content must already be in place,
 * or the fade would show every item twice, once here and once sliding in.
 */
val LocalEntranceEnabled = staticCompositionLocalOf { true }

/**
 * Rises and fades in once when first shown, a little after the item before it, so sections and
 * grids arrive as a gentle cascade. It doesn't play again when you come back to the screen: the
 * back gesture previews that screen, so it has to be complete from the first frame.
 */
@Composable
fun Modifier.entrance(index: Int): Modifier {
    if (reduceMotion()) return this
    val enabled = LocalEntranceEnabled.current
    var played by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (played || !enabled) 1f else 0f) }
    val rise = with(LocalDensity.current) { ENTRANCE_RISE.toPx() }
    LaunchedEffect(Unit) {
        played = true
        if (progress.value == 1f) return@LaunchedEffect
        delay(index.coerceIn(0, MAX_STAGGERED) * STAGGER_MS)
        progress.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow))
    }
    return graphicsLayer {
        // Shadows, glows and stamps reach past an item's edge; fading in a layer would crop them.
        compositingStrategy = CompositingStrategy.ModulateAlpha
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * rise
        val s = 0.96f + 0.04f * p
        scaleX = s
        scaleY = s
    }
}

private val ENTRANCE_RISE = 28.dp
private const val STAGGER_MS = 45L
private const val MAX_STAGGERED = 8
