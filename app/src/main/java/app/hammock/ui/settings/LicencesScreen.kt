package app.hammock.ui.settings

import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.hammock.R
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The licences Hammock ships with, each with its full text in res/raw. */
enum class LicenceKind(@StringRes val nameRes: Int) {
    APACHE(R.string.licence_apache),
    MIT(R.string.licence_mit),
    OFL(R.string.licence_ofl)
}

/** Something Hammock is built with, who makes it, and the text of its licence. */
data class Credit(val name: String, val by: String, val licence: LicenceKind, @RawRes val text: Int)

/** Every library in the release build, grouped as their makers publish them. */
val LibraryCredits = listOf(
    Credit(
        "AndroidX and Jetpack Compose",
        "The Android Open Source Project",
        LicenceKind.APACHE,
        R.raw.license_apache_2_0
    ),
    Credit("Material 3 for Compose", "The Android Open Source Project", LicenceKind.APACHE, R.raw.license_apache_2_0),
    Credit(
        "Room, DataStore, WorkManager and Glance",
        "The Android Open Source Project",
        LicenceKind.APACHE,
        R.raw.license_apache_2_0
    ),
    Credit("Dagger and Hilt", "The Dagger Authors", LicenceKind.APACHE, R.raw.license_apache_2_0),
    Credit(
        "Kotlin, kotlinx.coroutines and kotlinx.serialization",
        "JetBrains",
        LicenceKind.APACHE,
        R.raw.license_apache_2_0
    ),
    Credit("Retrofit", "Square", LicenceKind.APACHE, R.raw.license_apache_2_0),
    Credit("OkHttp", "Square", LicenceKind.APACHE, R.raw.license_apache_2_0),
    Credit("Coil", "Coil Contributors", LicenceKind.APACHE, R.raw.license_apache_2_0),
    Credit("MaterialKolor", "Jordon de Hoog", LicenceKind.MIT, R.raw.license_materialkolor_mit),
    Credit("Reorderable", "Calvin Liang", LicenceKind.APACHE, R.raw.license_apache_2_0)
)

/** Fonts and icons bundled in the app. */
val AssetCredits = listOf(
    Credit("DM Sans", "The DM Sans Project Authors", LicenceKind.OFL, R.raw.license_dm_sans_ofl),
    Credit("Figtree", "The Figtree Project Authors", LicenceKind.OFL, R.raw.license_figtree_ofl),
    Credit("Material Symbols and Material Icons", "Google", LicenceKind.APACHE, R.raw.license_apache_2_0)
)

object LicencesTestTags {
    const val CONTENT = "licences-content"
    const val TEXT = "licences-text"
}

/** Licences: what Hammock is built with; tap one to read its licence in full. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LicencesScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    val rangePx = with(LocalDensity.current) { HEADER_RANGE.toPx() }
    val collapse = rememberHeaderCollapse(rangePx)
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val all = LibraryCredits + AssetCredits
    SkyScaffold(
        collapse = collapse,
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        header = {
            ScreenHeader(
                title = stringResource(R.string.licences_title),
                subtitle = null,
                collapse = collapse,
                leading = { ChromeButton(R.drawable.ic_arrow_back, stringResource(R.string.action_back), onBack) }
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
                .testTag(LicencesTestTags.CONTENT)
        ) {
            creditGroup(R.string.licences_libraries, LibraryCredits, first = true) { open = it.name }
            creditGroup(R.string.licences_fonts_icons, AssetCredits, first = false) { open = it.name }
        }
    }
    all.firstOrNull { it.name == open }?.let { credit ->
        LicenceSheet(credit, onDismiss = { open = null })
    }
}

private fun LazyListScope.creditGroup(
    @StringRes title: Int,
    credits: List<Credit>,
    first: Boolean,
    onOpen: (Credit) -> Unit
) {
    item(key = "heading-$title", contentType = "heading") {
        val spacing = HammockTheme.spacing
        SectionHeader(
            stringResource(title),
            Modifier.padding(top = if (first) 0.dp else spacing.section, bottom = spacing.sm - GroupedGap)
        )
    }
    itemsIndexed(credits, key = { _, it -> it.name }, contentType = { _, _ -> "credit" }) { index, credit ->
        ListRow(
            title = credit.name,
            supporting = "${credit.by}\n${stringResource(credit.licence.nameRes)}",
            shape = groupedShape(index, credits.size),
            onClickLabel = stringResource(R.string.licences_read),
            onClick = { onOpen(credit) },
            modifier = Modifier.entrance(if (first) index else 0)
        )
    }
}

/** The full text of one licence, in a sheet that scrolls. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LicenceSheet(credit: Credit, onDismiss: () -> Unit) {
    val spacing = HammockTheme.spacing
    val context = LocalContext.current
    val text by produceState("", credit.text) {
        value = withContext(Dispatchers.IO) {
            reflow(context.resources.openRawResource(credit.text).bufferedReader().use { it.readText() })
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.screenEdge)
                .padding(bottom = spacing.section)
                .testTag(LicencesTestTags.TEXT)
        ) {
            Text(
                credit.name,
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                stringResource(credit.licence.nameRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = spacing.lg)
            )
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Licence files are wrapped for an 80-column terminal; on a phone those breaks land mid-sentence.
 * Joins the lines of each paragraph and keeps the blank lines between paragraphs.
 */
internal fun reflow(text: String): String = text
    .lines()
    .joinToString("\n") { it.trim() }
    .split(Regex("\n{2,}"))
    .joinToString("\n\n") { paragraph -> paragraph.lines().joinToString(" ").trim() }
    .trim()
