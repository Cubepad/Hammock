package app.hammock.ui.settings

import androidx.annotation.StringRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.hammock.R
import app.hammock.domain.model.CustomTheme
import app.hammock.domain.model.ThemeRecipe
import app.hammock.domain.rules.ThemeRules
import app.hammock.ui.motion.reduceMotion
import app.hammock.ui.theme.HammockTheme
import app.hammock.ui.theme.recipeColors
import app.hammock.ui.theme.recipeSwatch
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The theme maker, in a sheet over Settings. With [editing], it changes that theme instead of making one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ThemeMakerSheet(
    editing: CustomTheme?,
    start: ThemeRecipe,
    onSave: (name: String, recipe: ThemeRecipe) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: (() -> Unit) -> Unit = { then ->
        then()
        scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        ThemeMakerContent(
            editing = editing,
            start = start,
            onSave = { name, recipe -> close { onSave(name, recipe) } },
            onDelete = { close(onDelete) }
        )
    }
}

/**
 * Three sliders, with the app itself as the preview: a small Home in light and in dark, redrawn as
 * you slide. The dice rolls a new theme and the sliders glide to it. The name follows the colour
 * until you type your own.
 */
@Composable
internal fun ThemeMakerContent(
    editing: CustomTheme?,
    start: ThemeRecipe,
    onSave: (name: String, recipe: ThemeRecipe) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = HammockTheme.spacing
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val still = reduceMotion()
    var hue by rememberSaveable { mutableIntStateOf(start.hue) }
    var vibrancy by rememberSaveable { mutableIntStateOf(start.vibrancy) }
    var accent by rememberSaveable { mutableIntStateOf(start.accent) }
    // Null until the user types: the name is then the colour's.
    var typed by rememberSaveable { mutableStateOf(editing?.name) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var glide by remember { mutableStateOf<Job?>(null) }
    val recipe = ThemeRecipe(hue, vibrancy, accent)
    val colourName = stringResource(hueNameRes(hue, vibrancy))

    fun roll() {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        glide?.cancel()
        val from = ThemeRecipe(hue, vibrancy, accent)
        val to = ThemeRules.random(from)
        fun show(t: Float) {
            hue = between(from.hue, to.hue, t).coerceIn(0, MAX_HUE)
            vibrancy = between(from.vibrancy, to.vibrancy, t).coerceIn(0, ThemeRecipe.MAX_VIBRANCY)
            accent = between(from.accent, to.accent, t).coerceIn(ThemeRecipe.ACCENTS)
        }
        if (still) {
            show(1f)
        } else {
            glide = scope.launch {
                animate(0f, 1f, animationSpec = spring(ROLL_DAMPING, Spring.StiffnessMediumLow)) { t, _ -> show(t) }
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = spacing.xl)
            .padding(bottom = spacing.lg)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(if (editing == null) R.string.theme_create else R.string.theme_edit),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    stringResource(R.string.theme_create_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalIconButton(
                onClick = ::roll,
                modifier = Modifier
                    .size(HammockTheme.tokens.minTouchTarget)
                    .testTag(ThemeMakerTags.DICE)
            ) {
                Icon(painterResource(R.drawable.ic_casino), stringResource(R.string.theme_random))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.gutter)) {
            val light = remember(recipe) { recipeColors(recipe, dark = false) }
            val dark = remember(recipe) { recipeColors(recipe, dark = true) }
            MiniHome(light, dark = false, Modifier.weight(1f))
            MiniHome(dark, dark = true, Modifier.weight(1f))
        }
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            val hues = remember { hueStops(TRACK_STEPS, TRACK_VIBRANCY, TRACK_TONE) }
            val strengths = remember(hue) {
                (0..TRACK_STEPS).map { recipeSwatch(hue, it * ThemeRecipe.MAX_VIBRANCY / TRACK_STEPS) }
            }
            val accents = remember(hue, vibrancy) {
                val span = ThemeRecipe.ACCENTS.last - ThemeRecipe.ACCENTS.first
                (0..TRACK_STEPS).map {
                    recipeSwatch(hue + ThemeRecipe.ACCENTS.first + it * span / TRACK_STEPS, vibrancy)
                }
            }
            ColourSlider(
                label = stringResource(R.string.theme_colour),
                value = hue,
                valueText = colourName,
                range = 0..MAX_HUE,
                track = hues,
                thumb = recipeSwatch(hue, TRACK_VIBRANCY, TRACK_TONE),
                onChange = {
                    glide?.cancel()
                    hue = it
                },
                modifier = Modifier.testTag(ThemeMakerTags.COLOUR)
            )
            ColourSlider(
                label = stringResource(R.string.theme_vibrancy),
                value = vibrancy,
                valueText = stringResource(vibrancyNameRes(vibrancy)),
                range = 0..ThemeRecipe.MAX_VIBRANCY,
                track = strengths,
                thumb = recipeSwatch(hue, vibrancy),
                onChange = {
                    glide?.cancel()
                    vibrancy = it
                },
                modifier = Modifier.testTag(ThemeMakerTags.VIBRANCY)
            )
            ColourSlider(
                label = stringResource(R.string.theme_accent),
                value = accent,
                valueText = stringResource(hueNameRes(hue + accent, vibrancy)),
                range = ThemeRecipe.ACCENTS,
                track = accents,
                thumb = recipeSwatch(hue + accent, vibrancy),
                onChange = {
                    glide?.cancel()
                    accent = it
                },
                modifier = Modifier.testTag(ThemeMakerTags.ACCENT)
            )
        }
        OutlinedTextField(
            value = typed ?: colourName,
            onValueChange = { typed = it.take(ThemeRules.MAX_NAME) },
            label = { Text(stringResource(R.string.theme_name)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_edit), contentDescription = null) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(ThemeMakerTags.NAME)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (editing != null) {
                TextButton(onClick = { confirmDelete = true }) { Text(stringResource(R.string.theme_delete)) }
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { onSave(typed?.trim()?.ifEmpty { null } ?: colourName, recipe) },
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                modifier = Modifier
                    .height(SAVE_HEIGHT)
                    .testTag(ThemeMakerTags.SAVE)
            ) {
                Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(20.dp))
                Spacer(Modifier.size(spacing.sm))
                Text(stringResource(R.string.theme_save))
            }
        }
    }
    if (confirmDelete && editing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.list_delete_title, editing.name)) },
            text = { Text(stringResource(R.string.theme_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text(stringResource(R.string.theme_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

/** A slider whose track shows what each place on it gives, and whose thumb is filled with the choice. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColourSlider(
    label: String,
    value: Int,
    valueText: String,
    range: IntRange,
    track: List<Color>,
    thumb: Color,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val state = remember(range) {
        SliderState(value.toFloat(), trackRange = range.first.toFloat()..range.last.toFloat())
    }
    // The recipe is what counts; the slider only shows it, whoever moved it.
    if (state.value.roundToInt() != value) state.value = value.toFloat()
    Column {
        // The slider itself says its name and value, so these aren't read twice.
        Row(Modifier.clearAndSetSemantics { }) {
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .alignByBaseline()
            )
            Text(
                valueText,
                style = MaterialTheme.typography.labelLarge,
                color = scheme.primary,
                modifier = Modifier.alignByBaseline()
            )
        }
        Slider(
            state = state,
            onValueChange = { onChange(it.roundToInt()) },
            thumb = {
                Box(
                    Modifier
                        .size(THUMB)
                        .background(scheme.onSurface, CircleShape)
                        .padding(THUMB_RING)
                        .background(thumb, CircleShape)
                )
            },
            track = {
                // Material stops the track half a thumb short at each end. Drawing on past that lines it
                // up with the labels, while the colours stay under the values they stand for.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(TRACK)
                        .drawBehind {
                            val spill = THUMB.toPx() / 2
                            drawRoundRect(
                                Brush.horizontalGradient(track, startX = 0f, endX = size.width),
                                topLeft = Offset(-spill, 0f),
                                size = Size(size.width + spill * 2, size.height),
                                cornerRadius = CornerRadius(size.height / 2)
                            )
                        }
                )
            },
            modifier = modifier.semantics {
                contentDescription = label
                stateDescription = valueText
            }
        )
    }
}

private fun between(from: Int, to: Int, t: Float): Int = (from + (to - from) * t).roundToInt()

/** What people call a hue. With next to no vibrancy, every hue is a grey. */
@StringRes
internal fun hueNameRes(hue: Int, vibrancy: Int): Int {
    if (vibrancy < GREY_BELOW) return R.string.colour_grey
    val at = hue.mod(ThemeRecipe.FULL_TURN)
    return HueNames.first { at < it.first }.second
}

private val HueNames = listOf(
    14 to R.string.colour_rose,
    34 to R.string.colour_coral,
    62 to R.string.colour_tangerine,
    84 to R.string.colour_amber,
    108 to R.string.colour_gold,
    130 to R.string.colour_lime,
    155 to R.string.colour_green,
    180 to R.string.colour_emerald,
    208 to R.string.colour_teal,
    238 to R.string.colour_sky,
    270 to R.string.colour_blue,
    292 to R.string.colour_indigo,
    315 to R.string.colour_violet,
    338 to R.string.colour_orchid,
    360 to R.string.colour_pink
)

@StringRes
internal fun vibrancyNameRes(vibrancy: Int): Int = when {
    vibrancy < GREY_BELOW -> R.string.vibrancy_none
    vibrancy < 30 -> R.string.vibrancy_soft
    vibrancy < 55 -> R.string.vibrancy_balanced
    vibrancy < 80 -> R.string.vibrancy_bold
    else -> R.string.vibrancy_vivid
}

object ThemeMakerTags {
    const val DICE = "theme-dice"
    const val COLOUR = "theme-colour"
    const val VIBRANCY = "theme-vibrancy"
    const val ACCENT = "theme-accent"
    const val NAME = "theme-name"
    const val SAVE = "theme-save"
}

private const val MAX_HUE = ThemeRecipe.FULL_TURN - 1
private const val GREY_BELOW = 8
private const val TRACK_STEPS = 24
private const val TRACK_VIBRANCY = 65
private const val TRACK_TONE = 65
private const val ROLL_DAMPING = 0.8f
private val TRACK = 18.dp
private val THUMB = 30.dp
private val THUMB_RING = 4.dp
private val SAVE_HEIGHT = 52.dp

@PreviewLightDark
@Composable
private fun ThemeMakerPreview() {
    HammockTheme {
        Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) {
            ThemeMakerContent(null, ThemeRecipe(285, 62, 60), onSave = { _, _ -> }, onDelete = {})
        }
    }
}
