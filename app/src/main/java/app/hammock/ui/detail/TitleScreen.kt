package app.hammock.ui.detail

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed
import app.hammock.R
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.domain.model.Status
import app.hammock.ui.components.AddAsMenu
import app.hammock.ui.components.CardTitle
import app.hammock.ui.components.HammockCard
import app.hammock.ui.components.ListPickerSheet
import app.hammock.ui.motion.entrance
import app.hammock.ui.search.NoticeCard
import app.hammock.ui.search.SourceNotice
import app.hammock.ui.theme.HammockTheme

@Composable
fun TitleRoute(
    onBack: () -> Unit,
    onSaved: (Long) -> Unit,
    extras: TitleExtrasUi = TitleExtrasUi(),
    viewModel: TitleViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Once it's saved, the full item page takes over. It can also be saved from another page's
    // "More like this" while this one waits underneath, so this waits until it's really in front:
    // a back gesture that is only peeking at this page must not navigate.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state.libraryId) { state.libraryId?.let { id -> lifecycle.withResumed { onSaved(id) } } }
    TitleScreen(
        state = state,
        onBack = onBack,
        onAdd = viewModel::add,
        onChooseLists = viewModel::openListPicker,
        onRetry = viewModel::load,
        extras = extras
    )
    state.listPicker?.let { picker ->
        ListPickerSheet(
            state = picker,
            onToggle = viewModel::toggleList,
            onCreateList = viewModel::createList,
            onSave = viewModel::saveListPicker,
            onDismiss = viewModel::dismissListPicker
        )
    }
}

/**
 * A title you're only looking at: the same hero and poster colours as a saved item's page, a card
 * to save it, and what the source says about it.
 */
@Composable
fun TitleScreen(
    state: TitleUiState,
    onBack: () -> Unit,
    onAdd: (Status) -> Unit,
    onChooseLists: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    extras: TitleExtrasUi = TitleExtrasUi()
) {
    val meta = state.metadata
    val spacing = HammockTheme.spacing
    val scheme = rememberPosterColorScheme(meta.source, meta.imageRef)
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        val listState = rememberLazyListState()
        val cards = Modifier.padding(horizontal = spacing.screenEdge)
        val tracker = remember { HeroTitleTracker() }
        Box(
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + spacing.section
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.xl),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "hero") {
                    val score = meta.score ?: extras.state.score
                    Hero(meta.copy(score = score).heroInfo(), listState, tracker, extras = extras)
                }
                item(key = "save") { SaveCard(state, onAdd, onChooseLists, cards.entrance(1)) }
                item(key = "about") { About(state, onRetry, cards.entrance(2)) }
                if (extras.state.similar.isNotEmpty()) {
                    item(key = "similar") { MoreLikeThis(extras, index = 3) }
                }
            }
            DetailTopBar(
                title = meta.title,
                solid = rememberBarSolid(listState, tracker),
                onBack = onBack,
                tracker = tracker
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SaveCard(state: TitleUiState, onAdd: (Status) -> Unit, onChooseLists: () -> Unit, modifier: Modifier) {
    val spacing = HammockTheme.spacing
    var choosing by remember { mutableStateOf(false) }
    Column(modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = { onAdd(Status.WANT) },
                enabled = !state.adding,
                contentPadding = ButtonDefaults.MediumContentPadding,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = ButtonDefaults.MediumContainerHeight)
                    .testTag(TitleTestTags.ADD)
            ) {
                if (state.adding) {
                    LoadingIndicator(Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = null)
                }
                Text(
                    stringResource(R.string.search_add_to_want),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = spacing.sm)
                )
            }
            FilledTonalButton(
                onClick = onChooseLists,
                contentPadding = ButtonDefaults.MediumContentPadding,
                modifier = Modifier.heightIn(min = ButtonDefaults.MediumContainerHeight)
            ) {
                Icon(painterResource(R.drawable.ic_playlist_add), contentDescription = null)
                Text(stringResource(R.string.title_lists), modifier = Modifier.padding(start = spacing.sm))
            }
        }
        // Already on it, or done? Add it straight in as that.
        Box {
            TextButton(onClick = { choosing = true }, enabled = !state.adding) {
                Text(stringResource(R.string.title_add_as_other))
                Icon(
                    painterResource(R.drawable.ic_expand_more),
                    contentDescription = null,
                    modifier = Modifier
                        .padding(start = spacing.xs)
                        .size(ButtonDefaults.IconSize)
                )
            }
            AddAsMenu(choosing, state.metadata.type, onDismiss = { choosing = false }, onPick = onAdd)
        }
    }
}

/** The source's description and genres; a spinner while they load, a calm notice if they can't. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun About(state: TitleUiState, onRetry: () -> Unit, modifier: Modifier) {
    val meta = state.metadata
    AnimatedContent(
        targetState = when {
            state.loadingDetails -> 0
            state.failure != null && meta.overview.isNullOrBlank() -> 1
            else -> 2
        },
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "about",
        modifier = modifier
    ) { phase ->
        when (phase) {
            0 -> Box(
                Modifier
                    .fillMaxWidth()
                    .padding(HammockTheme.spacing.xl),
                contentAlignment = Alignment.Center
            ) { LoadingIndicator() }

            1 -> NoticeCard(SourceNotice(meta.source, requireNotNull(state.failure)), onRetry)

            else -> meta.overview?.takeIf { it.isNotBlank() }?.let { Overview(it, meta.source) }
                ?: Box(Modifier.fillMaxWidth())
        }
    }
}

object TitleTestTags {
    const val ADD = "title-add"
}

@PreviewLightDark
@Composable
private fun TitlePreview() {
    HammockTheme {
        TitleScreen(
            state = TitleUiState(
                metadata = MediaMetadata(
                    MediaType.MOVIE, Source.TMDB, "1", "A Quiet Harbour", subtitle = "Northlight Pictures",
                    year = 2025, overview = "Two sisters reopen their late father's boatyard.",
                    genres = listOf("Drama"), runtimeMinutes = 112
                ),
                loadingDetails = false
            ),
            onBack = {},
            onAdd = {},
            onChooseLists = {},
            onRetry = {}
        )
    }
}
