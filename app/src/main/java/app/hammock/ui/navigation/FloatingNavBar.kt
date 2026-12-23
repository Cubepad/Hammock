package app.hammock.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hammock.R
import app.hammock.domain.model.MediaType
import app.hammock.ui.components.filledIconRes
import app.hammock.ui.components.iconRes
import app.hammock.ui.components.pluralLabelRes
import app.hammock.ui.motion.reduceMotion
import app.hammock.ui.theme.HammockTheme

/** Room the floating bar takes at the bottom of a shelf, so content can scroll behind it and still be reached. */
val LocalFloatingBarInset = compositionLocalOf { 0.dp }

/** Height of the bar plus its gap above the system navigation. */
val FloatingBarSpace: Dp = 64.dp + 16.dp + 12.dp

/** How much of the screen's bottom content melts away over: from the middle of the bar to the edge. */
@Composable
fun floatingBarFade(): Dp = (LocalFloatingBarInset.current - BAR_MIDDLE_FROM_TOP).coerceAtLeast(0.dp)

/** From the top of [FloatingBarSpace] to the middle of the bar. */
private val BAR_MIDDLE_FROM_TOP = 48.dp

/** The bar's five places: Home, then one shelf per media type. */
enum class TopTab(val type: MediaType?) {
    HOME(null),
    MOVIES(MediaType.MOVIE),
    TV(MediaType.TV),
    GAMES(MediaType.GAME),
    BOOKS(MediaType.BOOK);

    companion object {
        fun of(type: MediaType): TopTab = entries.first { it.type == type }
    }
}

/**
 * Icon-only navigation floating above the content. The sunset indicator stretches towards the tab
 * you pick (its leading edge springs faster than its trailing edge) and the new icon pops in.
 * Each tab is announced by name to TalkBack.
 */
@Composable
fun FloatingNavBar(selected: TopTab, onSelect: (TopTab) -> Unit, modifier: Modifier = Modifier) {
    val index = selected.ordinal
    var previous by remember { mutableIntStateOf(index) }
    val movingRight = index >= previous
    LaunchedEffect(index) { previous = index }
    val still = reduceMotion()
    val fast = spring<Dp>(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium)
    val slow = spring<Dp>(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow)
    val left by animateDpAsState(
        targetValue = ITEM_WIDTH * index,
        animationSpec = if (still) {
            spring(stiffness = Spring.StiffnessHigh)
        } else if (movingRight) {
            slow
        } else {
            fast
        },
        label = "indicator-left"
    )
    val right by animateDpAsState(
        targetValue = ITEM_WIDTH * (index + 1),
        animationSpec = if (still) {
            spring(stiffness = Spring.StiffnessHigh)
        } else if (movingRight) {
            fast
        } else {
            slow
        },
        label = "indicator-right"
    )
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = scheme.surfaceContainerHigh,
        shadowElevation = 10.dp,
        modifier = modifier
    ) {
        Box(Modifier.padding(BAR_PADDING)) {
            Box(
                Modifier
                    .offset(x = left)
                    .width(right - left)
                    .height(ITEM_HEIGHT)
                    .clip(CircleShape)
                    .background(scheme.primary)
            )
            Row(Modifier.selectableGroup()) {
                TopTab.entries.forEach { tab ->
                    NavItem(tab, tab == selected) { onSelect(tab) }
                }
            }
        }
    }
}

@Composable
private fun NavItem(tab: TopTab, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val tint by animateColorAsState(if (selected) scheme.onPrimary else scheme.onSurfaceVariant, label = "tint")
    val bounce = remember { Animatable(1f) }
    val still = reduceMotion()
    LaunchedEffect(selected) {
        if (selected && !still) {
            bounce.snapTo(0.6f)
            bounce.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium))
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(ITEM_WIDTH, ITEM_HEIGHT)
            .clip(CircleShape)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            )
    ) {
        Icon(
            painter = painterResource(if (selected) tab.filledIconRes() else tab.iconRes()),
            contentDescription = stringResource(tab.labelRes()),
            tint = tint,
            modifier = Modifier.graphicsLayer {
                scaleX = bounce.value
                scaleY = bounce.value
            }
        )
    }
}

private fun TopTab.iconRes(): Int = type?.iconRes() ?: R.drawable.ic_home

private fun TopTab.filledIconRes(): Int = type?.filledIconRes() ?: R.drawable.ic_home_filled

private fun TopTab.labelRes(): Int = type?.pluralLabelRes() ?: R.string.nav_home

private val ITEM_WIDTH = 60.dp
private val ITEM_HEIGHT = 52.dp
private val BAR_PADDING = 6.dp

@PreviewLightDark
@Composable
private fun FloatingNavBarPreview() {
    HammockTheme {
        Surface {
            Box(Modifier.padding(24.dp)) { FloatingNavBar(TopTab.TV, {}) }
        }
    }
}
