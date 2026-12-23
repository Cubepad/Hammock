package app.hammock.ui.themepreview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hammock.R
import app.hammock.domain.model.ColourTheme
import app.hammock.domain.model.MediaType
import app.hammock.ui.theme.HammockTheme

/**
 * Developer screen that shows every colour role, text style and Hammock token, so the theme
 * can be checked on a device in light, dark and dynamic-colour modes. State here is purely
 * local display state, so it lives in rememberSaveable rather than a ViewModel.
 */
@Composable
fun ThemePreviewRoute() {
    val systemDark = isSystemInDarkTheme()
    var dark by rememberSaveable { mutableStateOf(systemDark) }
    var dynamic by rememberSaveable { mutableStateOf(false) }
    HammockTheme(darkTheme = dark, theme = if (dynamic) ColourTheme.Wallpaper else ColourTheme.Hammock) {
        ThemePreviewScreen(
            darkTheme = dark,
            dynamicColor = dynamic,
            onDarkThemeChange = { dark = it },
            onDynamicColorChange = { dynamic = it }
        )
    }
}

@Composable
fun ThemePreviewScreen(
    darkTheme: Boolean,
    dynamicColor: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = HammockTheme.spacing
    val colorRoles = colorRoles()
    val textStyles = textStyles()
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = spacing.screenEdge,
                    end = spacing.screenEdge,
                    top = innerPadding.calculateTopPadding() + spacing.lg,
                    bottom = innerPadding.calculateBottomPadding() + spacing.xxl
                ),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            item(key = "header", contentType = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(
                        text = stringResource(R.string.theme_preview_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.theme_preview_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item(key = "toggle-dark", contentType = "toggle") {
                SwitchRow(
                    label = stringResource(R.string.theme_preview_dark_mode),
                    checked = darkTheme,
                    onCheckedChange = onDarkThemeChange
                )
            }
            item(key = "toggle-dynamic", contentType = "toggle") {
                SwitchRow(
                    label = stringResource(R.string.theme_preview_dynamic_color),
                    checked = dynamicColor,
                    onCheckedChange = onDynamicColorChange
                )
            }

            item(key = "section-colors", contentType = "section") {
                SectionHeader(stringResource(R.string.theme_preview_section_colors))
            }
            items(colorRoles, key = { "color-${it.name}" }, contentType = { "swatch" }) {
                ColorSwatch(it)
            }

            item(key = "section-tints", contentType = "section") {
                SectionHeader(stringResource(R.string.theme_preview_section_tints))
            }
            item(key = "tints", contentType = "tints") { MediaTintRow() }

            item(key = "section-type", contentType = "section") {
                SectionHeader(stringResource(R.string.theme_preview_section_type))
            }
            items(textStyles, key = { "type-${it.first}" }, contentType = { "type" }) { (name, style) ->
                TypeSample(name, style)
            }

            item(key = "section-shapes", contentType = "section") {
                SectionHeader(stringResource(R.string.theme_preview_section_shapes))
            }
            item(key = "shapes", contentType = "shapes") { ShapeRow() }

            item(key = "section-spacing", contentType = "section") {
                SectionHeader(stringResource(R.string.theme_preview_section_spacing))
            }
            item(key = "spacing", contentType = "spacing") { SpacingScale() }

            item(key = "section-components", contentType = "section") {
                SectionHeader(stringResource(R.string.theme_preview_section_components))
            }
            item(key = "components", contentType = "components") { ComponentSamples() }
        }
        // Edge-to-edge: keep scrolled content from running under the status bar icons.
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(MaterialTheme.colorScheme.background.copy(alpha = STATUS_BAR_SCRIM_ALPHA))
        )
    }
}

private const val STATUS_BAR_SCRIM_ALPHA = 0.94f

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = HammockTheme.spacing.xl, bottom = HammockTheme.spacing.xs)
    )
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = HammockTheme.tokens.minTouchTarget)
                .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        // The row handles the toggle, so the switch itself is not separately clickable.
        Switch(checked = checked, onCheckedChange = null)
    }
}

private data class ColorRole(val name: String, val color: Color, val onName: String, val onColor: Color)

@Composable
private fun colorRoles(): List<ColorRole> {
    val c = MaterialTheme.colorScheme
    return listOf(
        ColorRole("primary", c.primary, "onPrimary", c.onPrimary),
        ColorRole("primaryContainer", c.primaryContainer, "onPrimaryContainer", c.onPrimaryContainer),
        ColorRole("secondary", c.secondary, "onSecondary", c.onSecondary),
        ColorRole("secondaryContainer", c.secondaryContainer, "onSecondaryContainer", c.onSecondaryContainer),
        ColorRole("tertiary", c.tertiary, "onTertiary", c.onTertiary),
        ColorRole("tertiaryContainer", c.tertiaryContainer, "onTertiaryContainer", c.onTertiaryContainer),
        ColorRole("error", c.error, "onError", c.onError),
        ColorRole("background", c.background, "onBackground", c.onBackground),
        ColorRole("surface", c.surface, "onSurfaceVariant", c.onSurfaceVariant),
        ColorRole("surfaceContainerLowest", c.surfaceContainerLowest, "onSurface", c.onSurface),
        ColorRole("surfaceContainerLow", c.surfaceContainerLow, "onSurface", c.onSurface),
        ColorRole("surfaceContainer", c.surfaceContainer, "onSurface", c.onSurface),
        ColorRole("surfaceContainerHigh", c.surfaceContainerHigh, "onSurface", c.onSurface),
        ColorRole("surfaceContainerHighest", c.surfaceContainerHighest, "onSurface", c.onSurface),
        ColorRole("outline", c.outline, "surface", c.surface),
        ColorRole("outlineVariant", c.outlineVariant, "onSurface", c.onSurface)
    )
}

private fun Color.hex(): String = "#%06X".format(toArgb() and 0xFFFFFF)

@Composable
private fun ColorSwatch(role: ColorRole) {
    Surface(
        color = role.color,
        contentColor = role.onColor,
        shape = MaterialTheme.shapes.medium,
        border =
            BorderStroke(
                width = Dp.Hairline,
                color = MaterialTheme.colorScheme.outlineVariant
            ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = HammockTheme.spacing.lg, vertical = HammockTheme.spacing.md)) {
            Text(text = role.name, style = MaterialTheme.typography.titleSmall)
            Text(
                text = "${role.color.hex()}  ·  ${role.onName} ${role.onColor.hex()}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun MediaTintRow() {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(HammockTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(HammockTheme.spacing.sm)
    ) {
        MediaType.entries.forEach { type ->
            MediaTypeChipSample(type)
        }
    }
}

@Composable
private fun MediaTypeChipSample(type: MediaType) {
    val tint = HammockTheme.mediaTints.forType(type)
    val label =
        when (type) {
            MediaType.MOVIE -> R.string.media_type_movie
            MediaType.TV -> R.string.media_type_tv
            MediaType.BOOK -> R.string.media_type_book
            MediaType.GAME -> R.string.media_type_game
        }
    Surface(color = tint.container, contentColor = tint.content, shape = CircleShape) {
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = HammockTheme.spacing.md, vertical = HammockTheme.spacing.xs)
        )
    }
}

@Composable
private fun textStyles(): List<Pair<String, TextStyle>> {
    val t = MaterialTheme.typography
    return listOf(
        "displayLarge" to t.displayLarge,
        "displayMedium" to t.displayMedium,
        "displaySmall" to t.displaySmall,
        "headlineLarge" to t.headlineLarge,
        "headlineMedium" to t.headlineMedium,
        "headlineSmall" to t.headlineSmall,
        "titleLarge" to t.titleLarge,
        "titleMedium" to t.titleMedium,
        "titleSmall" to t.titleSmall,
        "bodyLarge" to t.bodyLarge,
        "bodyMedium" to t.bodyMedium,
        "bodySmall" to t.bodySmall,
        "labelLarge" to t.labelLarge,
        "labelMedium" to t.labelMedium,
        "labelSmall" to t.labelSmall
    )
}

@Composable
private fun TypeSample(
    name: String,
    style: TextStyle
) {
    Column {
        Text(
            text = stringResource(
                R.string.theme_preview_type_spec,
                name,
                style.fontSize.value.toInt(),
                style.lineHeight.value.toInt(),
                style.fontWeight?.weight ?: 400
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(R.string.theme_preview_sample_text),
            style = style,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun ShapeRow() {
    val shapes = MaterialTheme.shapes
    val samples: List<Pair<String, Shape>> =
        listOf(
            "extraSmall" to shapes.extraSmall,
            "small" to shapes.small,
            "medium" to shapes.medium,
            "large" to shapes.large,
            "extraLarge" to shapes.extraLarge,
            stringResource(
                R.string.theme_preview_poster_corner,
                HammockTheme.tokens.posterCorner.value
                    .toInt()
            ) to
                HammockTheme.tokens.posterShape
        )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(HammockTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(HammockTheme.spacing.md)
    ) {
        samples.forEach { (name, shape) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(SHAPE_SAMPLE_SIZE)
                        .background(MaterialTheme.colorScheme.primaryContainer, shape)
                )
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private val SHAPE_SAMPLE_SIZE = 72.dp

@Composable
private fun SpacingScale() {
    val s = HammockTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(s.sm)) {
        listOf(
            "xs" to s.xs,
            "sm" to s.sm,
            "md" to s.md,
            "lg" to s.lg,
            "xl" to s.xl,
            "xxl" to s.xxl
        ).forEach { (name, dp) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(width = dp, height = s.lg)
                        .background(MaterialTheme.colorScheme.tertiary, MaterialTheme.shapes.extraSmall)
                )
                Spacer(Modifier.width(s.md))
                Text(
                    text = stringResource(R.string.theme_preview_dp, name, dp.value.toInt()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ComponentSamples() {
    val s = HammockTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(s.md)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(s.sm),
            verticalArrangement = Arrangement.spacedBy(s.sm)
        ) {
            Button(onClick = {}) { Text(stringResource(R.string.theme_preview_sample_button)) }
            FilledTonalButton(onClick = {}) { Text(stringResource(R.string.theme_preview_sample_tonal)) }
            OutlinedButton(onClick = {}) { Text(stringResource(R.string.theme_preview_sample_outlined)) }
        }
        LinearWavyProgressIndicator(progress = { SAMPLE_PROGRESS }, modifier = Modifier.fillMaxWidth())
        Card(
            colors = CardDefaults.cardColors(containerColor = HammockTheme.cardColor),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.width(POSTER_CARD_WIDTH)
        ) {
            Box(
                Modifier
                    .padding(s.sm)
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, HammockTheme.tokens.posterShape)
            )
            Text(
                text = stringResource(R.string.theme_preview_poster_card),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = s.sm, end = s.sm, bottom = s.sm)
            )
        }
    }
}

private const val SAMPLE_PROGRESS = 0.6f
private val POSTER_CARD_WIDTH = 140.dp

@PreviewLightDark
@Composable
private fun ThemePreviewScreenPreview() {
    val dark = isSystemInDarkTheme()
    HammockTheme(darkTheme = dark) {
        ThemePreviewScreen(darkTheme = dark, dynamicColor = false, onDarkThemeChange = {}, onDynamicColorChange = {})
    }
}

@Preview(name = "Font scale 200%", fontScale = 2f)
@Composable
private fun ThemePreviewScreenLargeFontPreview() {
    HammockTheme(darkTheme = false) {
        ThemePreviewScreen(darkTheme = false, dynamicColor = false, onDarkThemeChange = {}, onDynamicColorChange = {})
    }
}
