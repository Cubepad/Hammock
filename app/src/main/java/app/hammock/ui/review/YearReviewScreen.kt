package app.hammock.ui.review

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hammock.R
import app.hammock.domain.rules.ReviewPage
import app.hammock.domain.rules.YearReview
import app.hammock.ui.components.ChromeButton
import app.hammock.ui.components.EmptyState
import app.hammock.ui.components.SunsetSky
import app.hammock.ui.motion.reduceMotion
import app.hammock.ui.theme.HammockTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object YearReviewTestTags {
    const val PAGER = "review-pager"
    const val NEXT = "review-next"
}

@Composable
fun YearReviewRoute(
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    viewModel: YearReviewViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sharing by remember { mutableStateOf(false) }
    val failed = stringResource(R.string.review_share_failed)
    YearReviewScreen(
        state = state,
        sharing = sharing,
        onBack = onBack,
        onShare = { review, title, layer ->
            if (!sharing) {
                sharing = true
                scope.launch {
                    try {
                        val bitmap = layer.toImageBitmap().asAndroidBitmap()
                        val uri = ShareImage.save(context, bitmap, "hammock-${review.year}.png")
                        if (uri != null) {
                            ShareImage.share(context, uri, title)
                        } else {
                            scope.launch { snackbarHostState.showSnackbar(failed) }
                        }
                    } finally {
                        sharing = false
                    }
                }
            }
        }
    )
}

/**
 * The year in review: a handful of full-screen pages, each saying one thing, ending in a card to
 * share. The reader sets the pace (swipe, tap either side, or use the button); nothing moves on by
 * itself. Each page plays its entrance once, when it arrives.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YearReviewScreen(
    state: YearReviewUiState,
    onBack: () -> Unit,
    onShare: (YearReview, String, GraphicsLayer) -> Unit,
    modifier: Modifier = Modifier,
    sharing: Boolean = false
) {
    Box(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // One sky behind every page, so it stays put while the pages move over it.
        SunsetSky(Modifier.fillMaxSize())
        val review = state.review
        when {
            state.loading -> LoadingIndicator(Modifier.align(Alignment.Center))

            review == null -> Box(Modifier.fillMaxSize().statusBarsPadding()) {
                EmptyState(
                    icon = R.drawable.ic_history,
                    title = stringResource(R.string.review_empty_title),
                    body = stringResource(R.string.review_empty_body)
                )
                CloseButton(
                    onBack,
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(HammockTheme.spacing.sm)
                )
            }

            else -> Story(review, onBack, onShare, sharing)
        }
    }
}

@Composable
private fun CloseButton(onBack: () -> Unit, modifier: Modifier = Modifier) =
    ChromeButton(R.drawable.ic_close, stringResource(R.string.review_close), onBack, modifier)

@Composable
private fun Story(
    review: YearReview,
    onBack: () -> Unit,
    onShare: (YearReview, String, GraphicsLayer) -> Unit,
    sharing: Boolean
) {
    val spacing = HammockTheme.spacing
    val pager = rememberPagerState { review.pages.size }
    val scope = rememberCoroutineScope()
    val card = rememberGraphicsLayer()
    val cardTitle = stringResource(R.string.review_card_title, review.year)
    val last = pager.currentPage == review.pages.lastIndex
    fun go(to: Int) {
        if (to in review.pages.indices) scope.launch { pager.animateScrollToPage(to) }
    }
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = spacing.screenEdge, end = spacing.sm, top = spacing.xs)
        ) {
            PageMarks(pager, Modifier.weight(1f))
            CloseButton(onBack)
        }
        HorizontalPager(
            state = pager,
            key = { review.pages[it] },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                // A shortcut for the thumb; TalkBack and keyboards have the button and page scrolling.
                .pointerInput(review.pages.size) {
                    detectTapGestures { at ->
                        go(pager.currentPage + if (at.x < size.width * BACK_ZONE) -1 else 1)
                    }
                }
                .testTag(YearReviewTestTags.PAGER)
        ) { index ->
            val active = pager.currentPage == index
            when (review.pages[index]) {
                ReviewPage.OPENING -> OpeningPage(review, active)
                ReviewPage.TOTALS -> TotalsPage(review, active)
                ReviewPage.MONTHS -> MonthsPage(review, active)
                ReviewPage.TIME -> TimePage(review, active)
                ReviewPage.FAVOURITES -> FavouritesPage(review, active)
                ReviewPage.TASTE -> TastePage(review, active)
                ReviewPage.CARD -> CardPage(review, active, card)
            }
        }
        StoryButton(
            last = last,
            enabled = !sharing,
            onClick = { if (last) onShare(review, cardTitle, card) else go(pager.currentPage + 1) },
            modifier = Modifier
                .padding(horizontal = spacing.screenEdge, vertical = spacing.lg)
                .fillMaxWidth()
                .testTag(YearReviewTestTags.NEXT)
        )
    }
}

/** One mark per page, filled up to the one you're on. */
@Composable
private fun PageMarks(pager: PagerState, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val spoken = stringResource(R.string.review_page_of, pager.currentPage + 1, pager.pageCount)
    Row(
        horizontalArrangement = Arrangement.spacedBy(HammockTheme.spacing.xs),
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken }
    ) {
        repeat(pager.pageCount) { index ->
            val color by animateColorAsState(
                if (index <= pager.currentPage) scheme.primary else scheme.onBackground.copy(alpha = QUIET_ALPHA),
                label = "mark"
            )
            Box(
                Modifier
                    .weight(1f)
                    .height(MARK_HEIGHT)
                    .background(color, CircleShape)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StoryButton(last: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        enabled = enabled,
        contentPadding = ButtonDefaults.MediumContentPadding,
        modifier = modifier.heightIn(min = ButtonDefaults.MediumContainerHeight)
    ) {
        AnimatedContent(last, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "button") { share ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (share) {
                    Icon(painterResource(R.drawable.ic_share), null, Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                }
                Text(
                    stringResource(if (share) R.string.review_share else R.string.review_next),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

/** Rises into place with a small overshoot once its page arrives, [order] beats after the first. Plays once. */
@Composable
internal fun Modifier.reveal(active: Boolean, order: Int): Modifier {
    if (reduceMotion()) return this
    var played by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (played) 1f else 0f) }
    val rise = with(LocalDensity.current) { RISE.toPx() }
    LaunchedEffect(active) {
        if (progress.value == 1f || (!active && !played)) return@LaunchedEffect
        if (!played) {
            played = true
            delay(order * BEAT_MS)
        }
        progress.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessLow))
    }
    return graphicsLayer {
        compositingStrategy = CompositingStrategy.ModulateAlpha
        alpha = (progress.value * 1.5f).coerceIn(0f, 1f)
        translationY = (1f - progress.value) * rise
    }
}

internal val MARK_HEIGHT = 4.dp
internal const val QUIET_ALPHA = 0.18f
private const val BACK_ZONE = 0.3f
private const val BEAT_MS = 110L
private val RISE = 48.dp
