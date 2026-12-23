package app.hammock.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hammock.R
import app.hammock.domain.model.Maker
import app.hammock.domain.model.MediaKey
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Status
import app.hammock.ui.components.ScreenSection
import app.hammock.ui.home.PopularTile
import app.hammock.ui.search.ResultRow
import app.hammock.ui.search.ResultRowItem
import app.hammock.ui.search.SearchListPicker
import app.hammock.ui.search.SearchViewModel
import app.hammock.ui.theme.HammockTheme

/** Everything an item page needs to show its score, makers and "More like this". */
@Immutable
data class TitleExtrasUi(
    val state: TitleExtrasUiState = TitleExtrasUiState(),
    val adding: Set<MediaKey> = emptySet(),
    val onAdd: (ResultRow, Status) -> Unit = { _, _ -> },
    val onOpen: (ResultRow) -> Unit = {},
    val onChooseLists: (ResultRow) -> Unit = {},
    val onOpenMaker: (Maker, MediaType) -> Unit = { _, _ -> }
)

/**
 * Loads the extras for the item page being shown. Saving a title goes through [SearchViewModel],
 * so a tile here behaves exactly like one on Home: one tap saves, with Undo and Lists.
 */
@Composable
fun rememberTitleExtras(
    onOpenItem: (Long) -> Unit,
    onOpenTitle: (MediaMetadata) -> Unit,
    onOpenMaker: (Maker, MediaType) -> Unit,
    viewModel: TitleExtrasViewModel = hiltViewModel(),
    saver: SearchViewModel = hiltViewModel()
): TitleExtrasUi {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val adding by saver.addingKeys.collectAsStateWithLifecycle()
    val search by saver.uiState.collectAsStateWithLifecycle()
    SearchListPicker(search, saver)
    return TitleExtrasUi(
        state = state,
        adding = adding,
        onAdd = saver::add,
        onOpen = { row -> row.libraryId?.let(onOpenItem) ?: onOpenTitle(row.metadata) },
        onChooseLists = saver::openListPicker,
        onOpenMaker = onOpenMaker
    )
}

/** After finishing a movie: the next one in its series, ready to save or open. */
@Composable
internal fun NextInSeries(
    extras: TitleExtrasUi,
    next: ResultRow,
    modifier: Modifier = Modifier,
    beforeLeaving: () -> Unit = {}
) {
    ResultRowItem(
        row = next.copy(adding = next.key in extras.adding),
        onAdd = { status -> extras.onAdd(next, status) },
        onOpen = {
            beforeLeaving()
            extras.onOpen(next)
        },
        onChooseLists = {
            beforeLeaving()
            extras.onChooseLists(next)
        },
        modifier = modifier.testTag(NEXT_IN_SERIES_TAG)
    )
}

/** A row of titles like this one, each with a one-tap add. */
@Composable
internal fun MoreLikeThis(extras: TitleExtrasUi, index: Int, modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    ScreenSection(title = stringResource(R.string.detail_more_like_this), index = index, modifier = modifier) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.gutter),
            contentPadding = PaddingValues(horizontal = spacing.screenEdge),
            modifier = Modifier.testTag(MORE_LIKE_THIS_TAG)
        ) {
            items(
                extras.state.similar,
                key = { it.key.id },
                contentType = { "tile" }
            ) { row ->
                PopularTile(
                    row = row,
                    adding = row.key in extras.adding,
                    onAdd = { status -> extras.onAdd(row, status) },
                    onOpen = { extras.onOpen(row) },
                    onChooseLists = { extras.onChooseLists(row) }
                )
            }
        }
    }
}

const val MORE_LIKE_THIS_TAG = "more-like-this"
const val NEXT_IN_SERIES_TAG = "next-in-series"
