package app.hammock.ui.search

import androidx.compose.runtime.Composable
import app.hammock.ui.components.ListPickerSheet

/** The list picker sheet, while one is open. */
@Composable
fun SearchListPicker(search: SearchUiState, searchViewModel: SearchViewModel) {
    search.listPicker?.let { picker ->
        ListPickerSheet(
            state = picker,
            onToggle = searchViewModel::toggleList,
            onCreateList = searchViewModel::createList,
            onSave = searchViewModel::saveListPicker,
            onDismiss = searchViewModel::dismissListPicker
        )
    }
}
