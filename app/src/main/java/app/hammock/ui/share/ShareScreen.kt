package app.hammock.ui.share

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hammock.R
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.Status
import app.hammock.ui.components.ChromeButton
import app.hammock.ui.components.HEADER_RANGE
import app.hammock.ui.components.MessageState
import app.hammock.ui.components.ScreenHeader
import app.hammock.ui.components.SkyScaffold
import app.hammock.ui.components.rememberHeaderCollapse
import app.hammock.ui.search.ResultRow
import app.hammock.ui.search.SearchField
import app.hammock.ui.search.SearchListPicker
import app.hammock.ui.search.SearchPhase
import app.hammock.ui.search.SearchResultsContent
import app.hammock.ui.search.SearchUiState
import app.hammock.ui.search.SearchViewModel
import app.hammock.ui.theme.HammockTheme

@Composable
fun ShareRoute(
    onBack: () -> Unit,
    onOpenItem: (Long) -> Unit,
    onOpenTitle: (MediaMetadata) -> Unit,
    /** The link named one exact title: its page takes this one's place. */
    onTarget: (ShareTarget) -> Unit,
    viewModel: ShareViewModel = hiltViewModel(),
    searchViewModel: SearchViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val search by searchViewModel.uiState.collectAsStateWithLifecycle()
    // Once only: coming back from a title's page keeps whatever you typed since.
    var started by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state) {
        state.target?.let(onTarget)
        val title = state.title
        if (title != null && !started) {
            started = true
            searchViewModel.findShared(title, state.shared)
        }
    }
    ShareScreen(
        state = state,
        search = search,
        query = searchViewModel.query,
        actions = ShareActions(
            onBack = onBack,
            onClear = searchViewModel::clearQuery,
            onRetry = searchViewModel::retry,
            onTry = searchViewModel::useRecent,
            onAdd = searchViewModel::add,
            onOpen = { row ->
                searchViewModel.rememberQuery()
                row.libraryId?.let(onOpenItem) ?: onOpenTitle(row.metadata)
            },
            onChooseLists = searchViewModel::openListPicker
        )
    )
    SearchListPicker(search, searchViewModel)
}

class ShareActions(
    val onBack: () -> Unit = {},
    val onClear: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onTry: (String) -> Unit = {},
    val onAdd: (ResultRow, Status) -> Unit = { _, _ -> },
    val onOpen: (ResultRow) -> Unit = {},
    val onChooseLists: (ResultRow) -> Unit = {}
)

/** What another app shared, already searched for: the likely title first, one tap from being saved. */
@Composable
fun ShareScreen(
    state: ShareUiState,
    search: SearchUiState,
    query: TextFieldState,
    actions: ShareActions,
    modifier: Modifier = Modifier
) {
    val spacing = HammockTheme.spacing
    val collapse = rememberHeaderCollapse(with(LocalDensity.current) { HEADER_RANGE.toPx() })
    val focus = remember { FocusRequester() }
    val nothingNamed = !state.looking && state.title == null
    LaunchedEffect(nothingNamed) { if (nothingNamed) focus.requestFocus() }
    SkyScaffold(
        collapse = collapse,
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        header = {
            ScreenHeader(
                title = stringResource(R.string.share_title),
                subtitle = null,
                collapse = collapse,
                leading = {
                    ChromeButton(R.drawable.ic_arrow_back, stringResource(R.string.action_back), actions.onBack)
                }
            )
            SearchField(
                query = query,
                type = null,
                onClear = actions.onClear,
                onFocusChange = {},
                focusRequester = focus,
                modifier = Modifier.padding(start = spacing.screenEdge, end = spacing.screenEdge, top = spacing.sm)
            )
            if (state.alternatives.isNotEmpty()) {
                Guesses(listOfNotNull(state.title) + state.alternatives, query.text.toString(), actions.onTry)
            }
        }
    ) {
        when {
            // The search below has not caught up with the title yet; keep showing that it is on its way.
            state.looking || (search.phase == SearchPhase.Idle && query.text.length >= SearchViewModel.MIN_QUERY_LENGTH)
            -> Results(SearchUiState(phase = SearchPhase.Loading), query, actions)

            search.phase == SearchPhase.Idle -> MessageState(
                icon = R.drawable.ic_search,
                title = stringResource(R.string.share_unknown_title),
                body = stringResource(if (nothingNamed) R.string.share_unknown_body else R.string.share_empty_body)
            )

            else -> Results(search, query, actions)
        }
    }
}

@Composable
private fun Results(search: SearchUiState, query: TextFieldState, actions: ShareActions) = SearchResultsContent(
    state = search,
    queryText = query.text.toString(),
    onRetry = actions.onRetry,
    onAdd = actions.onAdd,
    onOpen = actions.onOpen,
    onChooseLists = actions.onChooseLists
)

/** The other titles the share could have meant, when none of them was a sure match. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Guesses(titles: List<String>, current: String, onTry: (String) -> Unit) {
    val spacing = HammockTheme.spacing
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        contentPadding = PaddingValues(horizontal = spacing.screenEdge),
        modifier = Modifier
            .padding(top = spacing.sm)
            .testTag(ShareTestTags.GUESSES)
    ) {
        items(titles, key = { it }) { title ->
            ToggleButton(checked = title == current, onCheckedChange = { onTry(title) }) {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

object ShareTestTags {
    const val GUESSES = "share-guesses"
}
