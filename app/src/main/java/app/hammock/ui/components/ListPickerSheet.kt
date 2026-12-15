package app.hammock.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.hammock.R
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.ui.search.ListChoice
import app.hammock.ui.search.ListPickerState
import app.hammock.ui.theme.HammockTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListPickerSheet(
    state: ListPickerState,
    onToggle: (Long) -> Unit,
    onCreateList: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        ListPickerContent(state, onToggle, onCreateList, onSave)
    }
}

@Composable
internal fun ListPickerContent(
    state: ListPickerState,
    onToggle: (Long) -> Unit,
    onCreateList: (String) -> Unit,
    onSave: () -> Unit
) {
    val spacing = HammockTheme.spacing
    var newName by rememberSaveable { mutableStateOf("") }
    val create = {
        onCreateList(newName)
        newName = ""
    }
    Column(Modifier.navigationBarsPadding().padding(bottom = spacing.lg)) {
        Column(Modifier.padding(horizontal = spacing.xl)) {
            Text(
                text = stringResource(R.string.list_picker_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = state.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        LazyColumn(Modifier.padding(vertical = spacing.sm).weight(1f, fill = false)) {
            items(state.choices, key = { it.id }, contentType = { "list" }) { choice ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = HammockTheme.tokens.minTouchTarget)
                        .toggleable(value = choice.checked, role = Role.Checkbox, onValueChange = {
                            onToggle(choice.id)
                        })
                        .padding(horizontal = spacing.lg)
                        .testTag("list-choice-${choice.id}")
                ) {
                    Checkbox(checked = choice.checked, onCheckedChange = null)
                    Text(
                        text = choice.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = spacing.lg)
                    )
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier.padding(horizontal = spacing.xl)
        ) {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text(stringResource(R.string.list_picker_new_list)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (newName.isNotBlank()) create() }),
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = create, enabled = newName.isNotBlank()) {
                Text(stringResource(R.string.list_picker_create))
            }
        }
        Button(
            onClick = onSave,
            enabled = state.canSave,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xl)
                .padding(top = spacing.lg)
                .testTag("list-picker-save")
        ) {
            Text(stringResource(R.string.list_picker_save))
        }
    }
}

@PreviewLightDark
@Composable
private fun ListPickerPreview() {
    HammockTheme {
        androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            ListPickerContent(
                state = ListPickerState(
                    title = "Severance",
                    metadata = MediaMetadata(MediaType.TV, Source.TMDB, "1", "Severance"),
                    itemId = null,
                    choices = listOf(
                        ListChoice(1, "Want to", true),
                        ListChoice(2, "Cosy winter evenings", false),
                        ListChoice(3, "With Sam", true)
                    )
                ),
                onToggle = {},
                onCreateList = {},
                onSave = {}
            )
        }
    }
}
