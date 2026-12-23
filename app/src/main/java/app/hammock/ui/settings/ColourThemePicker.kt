package app.hammock.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.hammock.R
import app.hammock.domain.model.ColourTheme
import app.hammock.domain.model.CustomTheme
import app.hammock.domain.model.ThemePreset
import app.hammock.domain.model.ThemeRecipe
import app.hammock.ui.components.groupedShape
import app.hammock.ui.theme.HammockTheme
import app.hammock.ui.theme.ThemeSwatch
import app.hammock.ui.theme.recipeSwatch
import app.hammock.ui.theme.themeSwatch

/**
 * The colours the app wears: Hammock's sunset, the ready-made themes, the wallpaper's, the user's
 * own, and a way to make another. One of the user's own can be changed with the pencil while it's
 * on, or by holding it.
 */
@Composable
internal fun ColourThemePicker(
    selected: ColourTheme,
    custom: List<CustomTheme>,
    onSelect: (ColourTheme) -> Unit,
    onCreate: () -> Unit,
    onEdit: (CustomTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    val themes = remember(custom) {
        listOf(ColourTheme.Hammock) + ThemePreset.entries.map { ColourTheme.Preset(it) } + ColourTheme.Wallpaper +
            custom.map { ColourTheme.Custom(it) }
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
        modifier = modifier
            .fillMaxWidth()
            .clip(groupedShape(1, 2))
            .background(HammockTheme.cardColor)
            .padding(spacing.card)
    ) {
        // Always tall enough for the pencil, so the grid stays put when it comes and goes.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.heightIn(min = HammockTheme.tokens.minTouchTarget)
        ) {
            IconDisc(R.drawable.ic_palette)
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = spacing.lg)
            ) {
                Text(
                    stringResource(R.string.theme_colours),
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    selected.label(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected is ColourTheme.Custom) {
                IconButton(onClick = { onEdit(selected.theme) }) {
                    Icon(
                        painterResource(R.drawable.ic_edit),
                        contentDescription = stringResource(R.string.theme_edit_named, selected.theme.name),
                        tint = scheme.onSurfaceVariant
                    )
                }
            }
        }
        val columns = if (LocalDensity.current.fontScale >= LARGE_FONT) 3 else 4
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.md),
            modifier = Modifier
                .selectableGroup()
                .testTag(SettingsTestTags.COLOURS)
        ) {
            // The last place in the grid makes a new one.
            (themes + null).chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    row.forEach { theme ->
                        val place = Modifier.weight(1f)
                        if (theme == null) {
                            CreateTile(onCreate, place)
                        } else {
                            ColourThemeTile(
                                theme = theme,
                                selected = theme == selected,
                                onClick = { onSelect(theme) },
                                onEdit = (theme as? ColourTheme.Custom)?.let { { onEdit(it.theme) } },
                                modifier = place
                            )
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** One theme as a disc of its three colours. The one in use turns into a scalloped badge. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ColourThemeTile(
    theme: ColourTheme,
    selected: Boolean,
    onClick: () -> Unit,
    onEdit: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val dark = HammockTheme.tokens.isDark
    val context = LocalContext.current
    val swatch = remember(theme, dark, context) { themeSwatch(theme, dark, context) }
    val shape = if (selected) MaterialShapes.Cookie12Sided.toShape() else CircleShape
    Tile(
        label = theme.label(),
        emphasised = selected,
        modifier = modifier
            .clip(HammockTheme.tokens.posterShape)
            .combinedClickable(
                role = Role.RadioButton,
                onLongClick = onEdit,
                onLongClickLabel = onEdit?.let { stringResource(R.string.theme_edit) },
                onClick = onClick
            )
            .semantics { this.selected = selected }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(DISC)
                .then(
                    if (selected) {
                        Modifier.background(
                            scheme.primary,
                            shape
                        ).padding(RING).background(HammockTheme.cardColor, shape).padding(RING)
                    } else {
                        Modifier
                    }
                )
                .clip(shape)
                .drawBehind { drawSwatch(swatch) }
                .then(if (selected) Modifier else Modifier.border(1.dp, scheme.outlineVariant, CircleShape))
        ) {
            if (theme == ColourTheme.Wallpaper) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(BADGE)
                        .background(scheme.surface, CircleShape)
                ) {
                    Icon(
                        painterResource(R.drawable.ic_image),
                        contentDescription = null,
                        tint = scheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawSwatch(swatch: ThemeSwatch) {
    val half = Size(size.width / 2, size.height / 2)
    drawRect(swatch.main, size = Size(size.width, half.height))
    drawRect(swatch.accent, topLeft = Offset(0f, half.height), size = half)
    drawRect(swatch.quiet, topLeft = Offset(half.width, half.height), size = half)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CreateTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val wheel = remember { hueStops(HUE_STEPS, CREATE_VIBRANCY, CREATE_TONE) }
    Tile(
        label = stringResource(R.string.theme_create_short),
        emphasised = false,
        modifier = modifier
            .clip(HammockTheme.tokens.posterShape)
            .combinedClickable(role = Role.Button, onClick = onClick)
            .testTag(SettingsTestTags.CREATE_THEME)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(DISC)
                .background(Brush.sweepGradient(wheel), MaterialShapes.Cookie9Sided.toShape())
        ) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, tint = Color.White)
        }
    }
}

@Composable
private fun Tile(label: String, emphasised: Boolean, modifier: Modifier, disc: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(HammockTheme.spacing.sm),
        modifier = modifier.padding(vertical = HammockTheme.spacing.xs)
    ) {
        disc()
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (emphasised) scheme.primary else scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/** The whole colour wheel, ending where it starts. */
internal fun hueStops(steps: Int, vibrancy: Int, tone: Int): List<Color> =
    (0..steps).map { recipeSwatch(it * ThemeRecipe.FULL_TURN / steps, vibrancy, tone) }

@Composable
internal fun ColourTheme.label(): String = when (this) {
    ColourTheme.Hammock -> stringResource(R.string.theme_hammock)
    ColourTheme.Wallpaper -> stringResource(R.string.theme_wallpaper)
    is ColourTheme.Preset -> stringResource(preset.labelRes())
    is ColourTheme.Custom -> theme.name
}

@StringRes
private fun ThemePreset.labelRes(): Int = when (this) {
    ThemePreset.DUSK -> R.string.theme_dusk
    ThemePreset.BLOSSOM -> R.string.theme_blossom
    ThemePreset.CHERRY -> R.string.theme_cherry
    ThemePreset.HONEY -> R.string.theme_honey
    ThemePreset.PINE -> R.string.theme_pine
    ThemePreset.LAGOON -> R.string.theme_lagoon
    ThemePreset.MIDNIGHT -> R.string.theme_midnight
    ThemePreset.SLATE -> R.string.theme_slate
}

private val DISC = 60.dp
private val RING = 3.dp
private val BADGE = 30.dp
private const val LARGE_FONT = 1.5f
private const val HUE_STEPS = 12
private const val CREATE_VIBRANCY = 60
private const val CREATE_TONE = 48

@PreviewLightDark
@Composable
private fun ColourThemePickerPreview() {
    HammockTheme {
        ColourThemePicker(ColourTheme.Hammock, emptyList(), onSelect = {}, onCreate = {}, onEdit = {})
    }
}
