package app.hammock.ui.lists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.hammock.R
import app.hammock.domain.model.ListViewSettings
import app.hammock.domain.model.RuntimeLimit
import app.hammock.domain.model.Status
import app.hammock.ui.components.ChoiceGroup
import app.hammock.ui.components.MediaTypeNavOrder
import app.hammock.ui.components.pluralLabelRes
import app.hammock.ui.theme.HammockTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterSheet(
    settings: ListViewSettings,
    genres: List<String>,
    onChange: ((ListViewSettings) -> ListViewSettings) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        FilterSheetContent(settings, genres, onChange, onClear, onDismiss)
    }
}

/** Filters apply as you tap; Done just closes the sheet. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun FilterSheetContent(
    settings: ListViewSettings,
    genres: List<String>,
    onChange: ((ListViewSettings) -> ListViewSettings) -> Unit,
    onClear: () -> Unit,
    onDone: () -> Unit
) {
    val spacing = HammockTheme.spacing
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = spacing.xl)
            .padding(bottom = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.md)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.filter_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            TextButton(onClick = onClear, enabled = settings.hasFilters) { Text(stringResource(R.string.filter_clear)) }
        }

        SectionLabel(stringResource(R.string.filter_type))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            MediaTypeNavOrder.forEach { type ->
                ToggleButton(
                    checked = type in settings.types,
                    onCheckedChange = { on ->
                        onChange { it.copy(types = if (on) it.types + type else it.types - type) }
                    }
                ) { Text(stringResource(type.pluralLabelRes())) }
            }
        }

        SectionLabel(stringResource(R.string.filter_status))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Status.entries.forEach { status ->
                ToggleButton(
                    checked = status in settings.statuses,
                    onCheckedChange = { on ->
                        onChange {
                            it.copy(
                                statuses = if (on) {
                                    it.statuses + status
                                } else {
                                    it.statuses -
                                        status
                                }
                            )
                        }
                    }
                ) { Text(stringResource(status.labelRes())) }
            }
        }

        SectionLabel(stringResource(R.string.filter_runtime))
        val runtimeOptions: List<RuntimeLimit?> = listOf(null) + RuntimeLimit.entries
        ChoiceGroup(
            options = runtimeOptions,
            selected = settings.runtime,
            onSelect = { limit -> onChange { it.copy(runtime = limit) } },
            label = { stringResource(it.labelRes()) }
        )

        if (genres.isNotEmpty()) {
            SectionLabel(stringResource(R.string.filter_genre))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                genres.forEach { genre ->
                    ToggleButton(
                        checked = settings.genre.equals(genre, ignoreCase = true),
                        onCheckedChange = { on -> onChange { it.copy(genre = if (on) genre else null) } }
                    ) { Text(genre) }
                }
            }
        }

        Button(onClick = onDone, modifier = Modifier.fillMaxWidth().padding(top = spacing.sm)) {
            Text(stringResource(R.string.action_done))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(top = HammockTheme.spacing.sm)
            .semantics { heading() }
    )
}

fun Status.labelRes(): Int = when (this) {
    Status.WANT -> R.string.status_want
    Status.IN_PROGRESS -> R.string.status_in_progress
    Status.FINISHED -> R.string.status_finished
    Status.DROPPED -> R.string.status_dropped
}

private fun RuntimeLimit?.labelRes(): Int = when (this) {
    null -> R.string.filter_runtime_any
    RuntimeLimit.UNDER_1H -> R.string.filter_runtime_1h
    RuntimeLimit.UNDER_2H -> R.string.filter_runtime_2h
    RuntimeLimit.UNDER_3H -> R.string.filter_runtime_3h
}
