package app.hammock.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hammock.BuildConfig
import app.hammock.R
import app.hammock.domain.model.AppSettings
import app.hammock.domain.model.ColourTheme
import app.hammock.domain.model.ThemeMode
import app.hammock.domain.model.ThemeRecipe
import app.hammock.domain.rules.ThemeRules
import app.hammock.ui.components.ChromeButton
import app.hammock.ui.components.GroupedGap
import app.hammock.ui.components.HEADER_RANGE
import app.hammock.ui.components.HeaderCollapse
import app.hammock.ui.components.ListRow
import app.hammock.ui.components.ScreenHeader
import app.hammock.ui.components.SectionHeader
import app.hammock.ui.components.SkyScaffold
import app.hammock.ui.components.groupedShape
import app.hammock.ui.components.rememberHeaderCollapse
import app.hammock.ui.motion.entrance
import app.hammock.ui.theme.HammockTheme
import app.hammock.ui.theme.SunsetColors
import app.hammock.ui.theme.themeColors
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.launch

object SettingsTestTags {
    const val CONTENT = "settings-content"
    const val THEME = "settings-theme"
    const val COLOURS = "settings-colours"
    const val CREATE_THEME = "settings-create-theme"
    const val RELEASE_ALERTS = "settings-release-alerts"
    const val EXPORT = "settings-export"
    const val IMPORT = "settings-import"
    const val LICENCES = "settings-licences"
    const val ABOUT = "settings-about"
}

/** Everything Settings can ask for. */
data class SettingsActions(
    val onBack: () -> Unit = {},
    val onTheme: (ThemeMode) -> Unit = {},
    val onColours: (ColourTheme) -> Unit = {},
    /** Saves a theme and puts it on; a null id is a new one. */
    val onSaveTheme: (id: String?, name: String, recipe: ThemeRecipe) -> Unit = { _, _, _ -> },
    val onDeleteTheme: (id: String) -> Unit = {},
    val onReleaseAlerts: (Boolean) -> Unit = {},
    val onExport: () -> Unit = {},
    val onImport: () -> Unit = {},
    val onConfirmImport: () -> Unit = {},
    val onDismissImport: () -> Unit = {},
    val onOpenLicences: () -> Unit = {},
    val onOpenAbout: () -> Unit = {}
)

@Composable
fun SettingsRoute(
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onOpenLicences: () -> Unit,
    onOpenAbout: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { res ->
            launch { snackbarHostState.showSnackbar(context.getString(res), withDismissAction = true) }
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(JSON)) { uri ->
        uri?.let(viewModel::export)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::readImport)
    }
    // Release alerts need permission to notify; it's asked for when they're turned on.
    val notificationLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                viewModel.setReleaseAlerts(true)
            } else {
                scope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(R.string.settings_release_alerts_denied),
                        actionLabel = context.getString(R.string.settings_open_system),
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        )
                    }
                }
            }
        }
    SettingsScreen(
        state = state,
        actions = SettingsActions(
            onBack = onBack,
            onTheme = viewModel::setTheme,
            onColours = viewModel::setColours,
            onSaveTheme = viewModel::saveTheme,
            onDeleteTheme = viewModel::deleteTheme,
            onReleaseAlerts = { on ->
                val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
                if (!on || allowed) {
                    viewModel.setReleaseAlerts(on)
                } else {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onExport = { exportLauncher.launch(viewModel.exportFileName()) },
            onImport = { importLauncher.launch(arrayOf(JSON, "application/octet-stream", "text/*")) },
            onConfirmImport = viewModel::confirmImport,
            onDismissImport = viewModel::dismissImport,
            onOpenLicences = onOpenLicences,
            onOpenAbout = onOpenAbout
        )
    )
}

/**
 * Settings, as grouped rows with icons: how the app looks, release alerts, your library (export
 * and import), and About (a page about the app and its sources, and the licences), then the version.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(state: SettingsUiState, actions: SettingsActions, modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    val rangePx = with(LocalDensity.current) { HEADER_RANGE.toPx() }
    val collapse = rememberHeaderCollapse(rangePx)
    var making by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    SkyScaffold(
        collapse = collapse,
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        header = {
            ScreenHeader(
                title = stringResource(R.string.settings_title),
                subtitle = null,
                collapse = collapse,
                leading = {
                    ChromeButton(R.drawable.ic_arrow_back, stringResource(R.string.action_back), actions.onBack)
                }
            )
        }
    ) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = spacing.screenEdge,
                end = spacing.screenEdge,
                top = spacing.sm,
                bottom = spacing.section + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            ),
            verticalArrangement = Arrangement.spacedBy(GroupedGap),
            modifier = Modifier
                .fillMaxSize()
                .testTag(SettingsTestTags.CONTENT)
        ) {
            heading(R.string.settings_appearance, first = true)
            item(key = "theme") {
                ThemePicker(state.settings.theme, state.settings.colours, actions.onTheme, Modifier.entrance(0))
            }
            item(key = "colours") {
                ColourThemePicker(
                    selected = state.settings.colours,
                    custom = state.settings.customThemes,
                    onSelect = actions.onColours,
                    onCreate = { making = true },
                    onEdit = {
                        editingId = it.id
                        making = true
                    },
                    modifier = Modifier.entrance(1)
                )
            }
            heading(R.string.settings_notifications)
            item(key = "alerts") {
                ListRow(
                    title = stringResource(R.string.settings_release_alerts),
                    supporting = stringResource(R.string.settings_release_alerts_body),
                    icon = R.drawable.ic_notifications,
                    checked = state.settings.releaseAlerts,
                    onClick = { actions.onReleaseAlerts(!state.settings.releaseAlerts) },
                    modifier = Modifier
                        .entrance(2)
                        .testTag(SettingsTestTags.RELEASE_ALERTS)
                )
            }
            heading(R.string.settings_library)
            item(key = "export") {
                ListRow(
                    title = stringResource(R.string.settings_export),
                    supporting = stringResource(R.string.settings_export_body),
                    icon = R.drawable.ic_upload,
                    shape = groupedShape(0, 2),
                    onClick = if (state.working) null else actions.onExport,
                    modifier = Modifier
                        .entrance(3)
                        .testTag(SettingsTestTags.EXPORT)
                ) { if (state.working) LoadingIndicator(Modifier.size(WORKING_INDICATOR)) else Chevron() }
            }
            item(key = "import") {
                ListRow(
                    title = stringResource(R.string.settings_import),
                    supporting = stringResource(R.string.settings_import_body),
                    icon = R.drawable.ic_download,
                    shape = groupedShape(1, 2),
                    onClick = if (state.working) null else actions.onImport,
                    modifier = Modifier
                        .entrance(4)
                        .testTag(SettingsTestTags.IMPORT)
                ) { if (!state.working) Chevron() }
            }
            heading(R.string.settings_about)
            item(key = "about") {
                ListRow(
                    title = stringResource(R.string.settings_about_app),
                    supporting = stringResource(R.string.settings_about_app_body),
                    icon = R.drawable.ic_info,
                    shape = groupedShape(0, 2),
                    onClick = actions.onOpenAbout,
                    modifier = Modifier
                        .entrance(5)
                        .testTag(SettingsTestTags.ABOUT)
                ) { Chevron() }
            }
            item(key = "licences") {
                ListRow(
                    title = stringResource(R.string.settings_licences),
                    supporting = stringResource(R.string.settings_licences_body),
                    icon = R.drawable.ic_article,
                    shape = groupedShape(1, 2),
                    onClick = actions.onOpenLicences,
                    modifier = Modifier
                        .entrance(6)
                        .testTag(SettingsTestTags.LICENCES)
                ) { Chevron() }
            }
            item(key = "version") {
                Text(
                    text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = spacing.section)
                )
            }
        }
    }
    if (making) {
        // Held on to, so the sheet still says what it's editing while it closes after a delete.
        val editing = remember { state.settings.customThemes.firstOrNull { it.id == editingId } }
        val start = remember {
            editing?.recipe
                ?: ThemeRules.random((state.settings.colours as? ColourTheme.Made)?.recipe ?: SunsetRecipe)
        }
        ThemeMakerSheet(
            editing = editing,
            start = start,
            onSave = { name, recipe -> actions.onSaveTheme(editing?.id, name, recipe) },
            onDelete = { editing?.let { actions.onDeleteTheme(it.id) } },
            onDismiss = {
                making = false
                editingId = null
            }
        )
    }
    state.pendingImport?.let { pending ->
        ImportDialog(pending, onConfirm = actions.onConfirmImport, onDismiss = actions.onDismissImport)
    }
}

private fun LazyListScope.heading(@StringRes title: Int, first: Boolean = false) {
    item(key = "heading-$title", contentType = "heading") {
        val spacing = HammockTheme.spacing
        SectionHeader(
            stringResource(title),
            Modifier.padding(top = if (first) 0.dp else spacing.section, bottom = spacing.sm - GroupedGap)
        )
    }
}

/**
 * Theme: the first row of Appearance. Three small previews of the theme's sky (the system's own choice is
 * half light, half dark); the one in use has an outline and a check.
 */
@Composable
private fun ThemePicker(
    selected: ThemeMode,
    colours: ColourTheme,
    onSelect: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = HammockTheme.spacing
    val context = LocalContext.current
    val light = remember(colours, context) { themeColors(colours, dark = false, context).sunset }
    val dark = remember(colours, context) { themeColors(colours, dark = true, context).sunset }
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.md),
        modifier = modifier
            .fillMaxWidth()
            .clip(groupedShape(0, 2))
            .background(HammockTheme.cardColor)
            .padding(spacing.card)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconDisc(R.drawable.ic_contrast)
            Text(
                stringResource(R.string.settings_theme),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .padding(start = spacing.lg)
                    .semantics { heading() }
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier
                .selectableGroup()
                .testTag(SettingsTestTags.THEME)
        ) {
            ThemeMode.entries.forEach { mode ->
                ThemeTile(mode, light, dark, mode == selected, { onSelect(mode) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ThemeTile(
    mode: ThemeMode,
    light: SunsetColors,
    dark: SunsetColors,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    val outline by animateColorAsState(if (selected) scheme.primary else Color.Transparent, label = "theme-outline")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
        modifier = modifier
            .clip(RoundedCornerShape(TILE_CORNER))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = spacing.xs)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(TILE_HEIGHT)
                .border(2.dp, outline, RoundedCornerShape(TILE_CORNER))
                .padding(4.dp)
                .clip(RoundedCornerShape(TILE_CORNER - 4.dp))
                // A hairline edge, so a dark swatch's corners don't vanish into a dark card.
                .border(1.dp, scheme.outlineVariant, RoundedCornerShape(TILE_CORNER - 4.dp))
        ) {
            when (mode) {
                ThemeMode.LIGHT -> SkySwatch(light, Modifier.fillMaxSize())

                ThemeMode.DARK -> SkySwatch(dark, Modifier.fillMaxSize())

                ThemeMode.SYSTEM -> Row(Modifier.fillMaxSize()) {
                    SkySwatch(light, Modifier.weight(1f).fillMaxHeight())
                    SkySwatch(dark, Modifier.weight(1f).fillMaxHeight())
                }
            }
            if (selected) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(CHECK_SIZE)
                        .background(scheme.primary, CircleShape)
                ) {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        Text(
            stringResource(mode.labelRes()),
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant
        )
    }
}

/** A tiny sky: the theme's sunset gradient with its sun sitting on the horizon. */
@Composable
private fun SkySwatch(colors: SunsetColors, modifier: Modifier = Modifier) {
    Box(
        modifier.drawBehind {
            drawRect(Brush.verticalGradient(listOf(colors.skyTop, colors.skyMid, colors.horizon)))
            drawCircle(
                Brush.radialGradient(
                    listOf(colors.sunCore, colors.sunGlow.copy(alpha = 0f)),
                    center = Offset(size.width / 2, size.height * 0.92f),
                    radius = size.minDimension * 0.5f
                ),
                radius = size.minDimension * 0.5f,
                center = Offset(size.width / 2, size.height * 0.92f)
            )
            drawRect(colors.waveBack, topLeft = Offset(0f, size.height * 0.8f))
        }
    )
}

@StringRes
private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.settings_theme_system
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.DARK -> R.string.settings_theme_dark
}

/** The icon on a soft tonal disc, as on every settings row. */
@Composable
internal fun IconDisc(@DrawableRes icon: Int) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

/** The end of a row that opens something. */
@Composable
internal fun Chevron() {
    Icon(
        painterResource(R.drawable.ic_chevron_right),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Asks before an import replaces the library, saying what's in the file. */
@Composable
private fun ImportDialog(pending: PendingImport, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val exported = remember(pending, locale) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(locale)
            .format(pending.backup.exportedAt.atZone(ZoneId.systemDefault()))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_import_confirm_title)) },
        text = {
            Text(
                stringResource(
                    R.string.settings_import_confirm_body,
                    pluralStringResource(R.plurals.settings_import_items, pending.itemCount, pending.itemCount),
                    pluralStringResource(R.plurals.settings_import_lists, pending.listCount, pending.listCount),
                    exported
                )
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.settings_import_replace)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

/** Roughly the sunset, as a recipe: where a first roll of the dice jumps away from. */
private val SunsetRecipe = ThemeRecipe(hue = 45, vibrancy = 75, accent = -100)

private const val JSON = "application/json"
private val WORKING_INDICATOR = 32.dp
private val TILE_HEIGHT = 72.dp
private val TILE_CORNER = 16.dp
private val CHECK_SIZE = 22.dp

@PreviewLightDark
@Composable
private fun SettingsScreenPreview() {
    HammockTheme {
        SettingsScreen(
            state = SettingsUiState(AppSettings(theme = ThemeMode.DARK, releaseAlerts = true)),
            actions = SettingsActions()
        )
    }
}
