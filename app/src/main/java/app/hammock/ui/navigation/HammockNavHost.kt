package app.hammock.ui.navigation

import android.content.Context
import android.view.RoundedCorner
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.hammock.Arrival
import app.hammock.R
import app.hammock.data.repository.MediaRepository
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.ui.calendar.CalendarRoute
import app.hammock.ui.common.AppMessage
import app.hammock.ui.common.AppMessenger
import app.hammock.ui.detail.ItemDetailRoute
import app.hammock.ui.detail.TitleExtrasUi
import app.hammock.ui.detail.TitleRoute
import app.hammock.ui.detail.rememberTitleExtras
import app.hammock.ui.history.HistoryRoute
import app.hammock.ui.home.HomeRoute
import app.hammock.ui.lists.ListDetailRoute
import app.hammock.ui.lists.ListsRoute
import app.hammock.ui.motion.LocalEntranceEnabled
import app.hammock.ui.motion.reduceMotion
import app.hammock.ui.review.YearReviewRoute
import app.hammock.ui.settings.AboutScreen
import app.hammock.ui.settings.LicencesScreen
import app.hammock.ui.settings.SettingsRoute
import app.hammock.ui.share.ShareRoute
import app.hammock.ui.share.ShareViewModel
import app.hammock.ui.shelf.ShelfRoute
import app.hammock.ui.studio.StudioRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** Home, the first tab and the start screen. */
@Serializable
data object HomeDestination

/**
 * One shelf per media type. Each tab has its own route class so Navigation keeps a separate back
 * stack and saved state per tab; [type] is the [MediaType] name the shelf's view models read.
 */
sealed interface ShelfDestination {
    val type: String
}

@Serializable
data class MoviesShelf(override val type: String = MediaType.MOVIE.name) : ShelfDestination

@Serializable
data class TvShelf(override val type: String = MediaType.TV.name) : ShelfDestination

@Serializable
data class GamesShelf(override val type: String = MediaType.GAME.name) : ShelfDestination

@Serializable
data class BooksShelf(override val type: String = MediaType.BOOK.name) : ShelfDestination

fun MediaType.shelfDestination(): ShelfDestination = when (this) {
    MediaType.MOVIE -> MoviesShelf()
    MediaType.TV -> TvShelf()
    MediaType.GAME -> GamesShelf()
    MediaType.BOOK -> BooksShelf()
}

private fun NavDestination.topTab(): TopTab? = when {
    hasRoute<HomeDestination>() -> TopTab.HOME
    hasRoute<MoviesShelf>() -> TopTab.MOVIES
    hasRoute<TvShelf>() -> TopTab.TV
    hasRoute<GamesShelf>() -> TopTab.GAMES
    hasRoute<BooksShelf>() -> TopTab.BOOKS
    else -> null
}

private fun TopTab.destination(): Any = type?.shelfDestination() ?: HomeDestination

@Serializable
data object ListsDestination

@Serializable
data object HistoryDestination

/** The year in review. The field name matches [YearReviewViewModel]'s key. */
@Serializable
data class YearReviewDestination(val year: Int)

@Serializable
data object CalendarDestination

@Serializable
data object SettingsDestination

@Serializable
data object LicencesDestination

@Serializable
data object AboutDestination

@Serializable
data class ListDetailDestination(val listId: Long)

@Serializable
data class ItemDetailDestination(val itemId: Long)

/** A title that isn't saved yet, from search or Popular. Field names match [TitleViewModel]'s keys. */
@Serializable
data class TitleDestination(
    val type: String,
    val source: String,
    val externalId: String,
    val title: String,
    val subtitle: String? = null,
    val year: String? = null,
    val imageRef: String? = null
)

private fun MediaMetadata.titleDestination() = TitleDestination(
    type = type.name,
    source = source.name,
    externalId = externalId,
    title = title,
    subtitle = subtitle,
    year = year?.toString(),
    imageRef = imageRef
)

/**
 * Everything by a studio or on a network. [type] is the kind of title it was opened from. Field
 * names match [StudioViewModel]'s keys.
 */
@Serializable
data class StudioDestination(val id: Long, val name: String, val kind: String, val type: String)

/** What another app shared. Field names match [ShareViewModel]'s keys. */
@Serializable
data class SharedDestination(val text: String? = null, val subject: String? = null)

/** App-wide messages (undo after removing an item). */
@HiltViewModel
class AppViewModel @Inject constructor(private val messenger: AppMessenger, private val media: MediaRepository) :
    ViewModel() {
    val messages: SharedFlow<AppMessage> get() = messenger.flow

    fun undo(message: AppMessage) {
        when (message) {
            is AppMessage.Removed -> viewModelScope.launch { media.restore(message.removed) }
            is AppMessage.Done -> viewModelScope.launch { message.undo() }
        }
    }
}

/**
 * The app shell: Home and the four media-type shelves behind a floating, icon-only navigation bar
 * (Home, Movies, TV shows, Games, Books). Lists, item pages, History and Settings are secondary pages
 * without the bar. Moves between screens use Navigation Compose's default crossfade, which the
 * system's predictive back gesture drives.
 */
@Composable
fun HammockApp(
    modifier: Modifier = Modifier,
    arrival: Arrival? = null,
    appViewModel: AppViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    // Opened from a notification or the widget: show that item, with Home behind it for back.
    LaunchedEffect(arrival) {
        if (arrival is Arrival.Item) navController.navigate(ItemDetailDestination(arrival.id))
    }
    // A share opens its own page with nothing behind it, so back returns to the app it came from.
    val start: Any = remember(arrival) {
        (arrival as? Arrival.Shared)?.let { SharedDestination(it.text, it.subject) } ?: HomeDestination
    }
    var homeArrival by remember(arrival) { mutableStateOf(arrival) }
    val activity = LocalActivity.current
    val goBack: () -> Unit = {
        if (navController.previousBackStackEntry == null) activity?.finish() else navController.popBackStack()
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollSignals = remember { mutableStateMapOf<TopTab, Int>() }
    // Only while on screen: a share runs in its own copy of this screen, and its messages are not
    // for the one waiting behind it.
    LifecycleStartEffect(appViewModel) {
        val collecting = lifecycleScope.launch {
            appViewModel.messages.collect { message ->
                scope.launch { showMessage(context, snackbarHostState, message, appViewModel::undo) }
            }
        }
        onStopOrDispose { collecting.cancel() }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentTab = backStackEntry?.destination?.topTab()
    val still = reduceMotion()
    val barInset = FloatingBarSpace + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val shelfTab: @Composable (MediaType) -> Unit = { type ->
        ShelfRoute(
            snackbarHostState = snackbarHostState,
            scrollToTopSignal = scrollSignals[TopTab.of(type)] ?: 0,
            onOpenItem = { navController.navigate(ItemDetailDestination(it)) },
            onOpenTitle = { navController.navigate(it.titleDestination()) },
            onOpenLists = { navController.navigate(ListsDestination) }
        )
    }

    val titleExtras: @Composable () -> TitleExtrasUi = {
        rememberTitleExtras(
            onOpenItem = { navController.navigate(ItemDetailDestination(it)) },
            onOpenTitle = { navController.navigate(it.titleDestination()) },
            onOpenMaker = { maker, type ->
                navController.navigate(StudioDestination(maker.id, maker.name, maker.kind.name, type.name))
            }
        )
    }

    Box(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        CompositionLocalProvider(LocalFloatingBarInset provides barInset) {
            Box(Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = start,
                    // Tabs are peers, so moving between them (including back to Home) is a plain
                    // crossfade. Pages use Google's full-screen back motion. See PageMotion. The
                    // system gesture drives both through NavHost.
                    enterTransition = {
                        when {
                            still -> fadeIn()
                            betweenTabs() -> PageMotion.tabEnter
                            else -> PageMotion.enter
                        }
                    },
                    exitTransition = {
                        when {
                            still -> fadeOut()
                            betweenTabs() -> ExitTransition.KeepUntilTransitionsFinished
                            else -> PageMotion.exit
                        }
                    },
                    popEnterTransition = { popEnter(still) },
                    popExitTransition = { popExit(still) },
                    predictivePopEnterTransition = { popEnter(still) },
                    predictivePopExitTransition = { popExit(still) }
                ) {
                    screen<HomeDestination> {
                        HomeRoute(
                            snackbarHostState = snackbarHostState,
                            scrollToTopSignal = scrollSignals[TopTab.HOME] ?: 0,
                            onOpenItem = { navController.navigate(ItemDetailDestination(it)) },
                            onOpenTitle = { navController.navigate(it.titleDestination()) },
                            onOpenLists = { navController.navigate(ListsDestination) },
                            onOpenList = { navController.navigate(ListDetailDestination(it)) },
                            onOpenHistory = { navController.navigate(HistoryDestination) },
                            onOpenCalendar = { navController.navigate(CalendarDestination) },
                            onOpenSettings = { navController.navigate(SettingsDestination) },
                            arrival = homeArrival,
                            onArrived = { homeArrival = null }
                        )
                    }
                    screen<MoviesShelf> { shelfTab(MediaType.MOVIE) }
                    screen<TvShelf> { shelfTab(MediaType.TV) }
                    screen<GamesShelf> { shelfTab(MediaType.GAME) }
                    screen<BooksShelf> { shelfTab(MediaType.BOOK) }
                    screen<ListsDestination> {
                        ListsRoute(
                            onBack = dropUnlessResumed(block = goBack),
                            onOpenList = { navController.navigate(ListDetailDestination(it)) }
                        )
                    }
                    screen<ListDetailDestination> {
                        ListDetailRoute(
                            onBack = dropUnlessResumed(block = goBack),
                            onOpenItem = { navController.navigate(ItemDetailDestination(it)) }
                        )
                    }
                    screen<HistoryDestination> {
                        HistoryRoute(
                            onBack = dropUnlessResumed(block = goBack),
                            onOpenItem = { navController.navigate(ItemDetailDestination(it)) },
                            onOpenReview = { navController.navigate(YearReviewDestination(it)) }
                        )
                    }
                    screen<YearReviewDestination> {
                        YearReviewRoute(
                            onBack = dropUnlessResumed(block = goBack),
                            snackbarHostState = snackbarHostState
                        )
                    }
                    screen<CalendarDestination> {
                        CalendarRoute(
                            onBack = dropUnlessResumed(block = goBack),
                            onOpenItem = { navController.navigate(ItemDetailDestination(it)) }
                        )
                    }
                    screen<SettingsDestination> {
                        SettingsRoute(
                            snackbarHostState = snackbarHostState,
                            onBack = dropUnlessResumed(block = goBack),
                            onOpenLicences = { navController.navigate(LicencesDestination) },
                            onOpenAbout = { navController.navigate(AboutDestination) }
                        )
                    }
                    screen<AboutDestination> {
                        AboutScreen(onBack = dropUnlessResumed(block = goBack))
                    }
                    screen<LicencesDestination> {
                        LicencesScreen(onBack = dropUnlessResumed(block = goBack))
                    }
                    screen<ItemDetailDestination> {
                        ItemDetailRoute(
                            onBack = dropUnlessResumed(block = goBack),
                            extras = titleExtras()
                        )
                    }
                    screen<TitleDestination> {
                        TitleRoute(
                            onBack = dropUnlessResumed(block = goBack),
                            onSaved = { id ->
                                navController.navigate(ItemDetailDestination(id)) {
                                    popUpTo<TitleDestination> { inclusive = true }
                                }
                            },
                            extras = titleExtras()
                        )
                    }
                    screen<SharedDestination> {
                        ShareRoute(
                            onBack = dropUnlessResumed(block = goBack),
                            onOpenItem = { navController.navigate(ItemDetailDestination(it)) },
                            onOpenTitle = { navController.navigate(it.titleDestination()) },
                            onTarget = { target ->
                                val page = target.libraryId?.let(::ItemDetailDestination)
                                    ?: target.metadata.titleDestination()
                                navController.navigate(page) { popUpTo<SharedDestination> { inclusive = true } }
                            }
                        )
                    }
                    screen<StudioDestination> {
                        StudioRoute(
                            onBack = dropUnlessResumed(block = goBack),
                            onOpenItem = { navController.navigate(ItemDetailDestination(it)) },
                            onOpenTitle = { navController.navigate(it.titleDestination()) }
                        )
                    }
                }

                // Lists fade out completely under the floating bar, so nothing shows around or below it.
                AnimatedVisibility(
                    visible = currentTab != null,
                    enter = PageMotion.barEnter,
                    exit = PageMotion.barExit,
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    val background = MaterialTheme.colorScheme.background
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(barInset + BAR_GAP)
                            .background(
                                Brush.verticalGradient(
                                    0f to background.copy(alpha = 0f),
                                    BAR_SCRIM_SOLID_FROM to background,
                                    1f to background
                                )
                            )
                    )
                }

                AnimatedVisibility(
                    visible = currentTab != null,
                    // The bar fades in with the screen it belongs to, after the page above has
                    // faded out, so it never sits on top of a page that is leaving.
                    enter = PageMotion.barEnter,
                    exit = PageMotion.barExit,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = BAR_GAP)
                ) {
                    // Keep showing the last tab while the bar slides away.
                    var shown by remember { mutableStateOf(TopTab.HOME) }
                    if (currentTab != null) shown = currentTab
                    FloatingNavBar(
                        selected = shown,
                        onSelect = { tab ->
                            if (tab == currentTab) {
                                scrollSignals[tab] = (scrollSignals[tab] ?: 0) + 1
                            } else {
                                navController.navigate(tab.destination()) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    )
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    snackbar = { DismissibleSnackbar(it) { AppSnackbar(it) } },
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .then(
                                if (currentTab != null) {
                                    Modifier.padding(bottom = barInset)
                                } else {
                                    Modifier.navigationBarsPadding()
                                }
                            )
                )
            }
        }
    }
}

/**
 * A destination on its own opaque page. While a page (not a tab) is smaller than the screen, its
 * corners are rounded like the display's own, the way the system rounds a window going back. They
 * are fully round from the first frame: at full size the display's corners hide them.
 */
private inline fun <reified T : Any> NavGraphBuilder.screen(noinline content: @Composable () -> Unit) {
    composable<T> { entry ->
        val isPage = entry.destination.topTab() == null
        // A tab only cascades its content in when the app opens on it, never during a switch.
        val cascade = remember { isPage || transition.currentState == EnterExitState.Visible }
        val rounded = if (isPage) displayCornerRadius() else 0.dp
        val corner by transition.animateDp(
            transitionSpec = {
                val arriving = targetState == EnterExitState.Visible
                if (arriving) PageMotion.scale() else snap()
            },
            label = "page-corner"
        ) { if (it == EnterExitState.Visible) 0.dp else rounded }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // The easing can round to a hair past its end, and a negative corner crashes Compose.
                    val radius = corner.coerceAtLeast(0.dp)
                    clip = radius > 0.dp
                    shape = RoundedCornerShape(radius)
                }
                .background(MaterialTheme.colorScheme.background)
        ) {
            CompositionLocalProvider(LocalEntranceEnabled provides cascade, content = content)
        }
    }
}

/** The display's corner radius, or [MIN_PAGE_CORNER] on a screen with square or barely round corners. */
@Composable
private fun displayCornerRadius(): Dp {
    val view = LocalView.current
    val density = LocalDensity.current
    return remember(view, density) {
        val radius = view.rootWindowInsets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0
        with(density) { radius.toDp() }.coerceAtLeast(MIN_PAGE_CORNER)
    }
}

/** True when both ends of the move are tabs on the floating bar. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.betweenTabs() =
    initialState.destination.topTab() != null && targetState.destination.topTab() != null

private fun AnimatedContentTransitionScope<NavBackStackEntry>.popEnter(still: Boolean) = when {
    still -> fadeIn()
    betweenTabs() -> PageMotion.tabPopEnter
    else -> PageMotion.popEnter
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.popExit(still: Boolean) = when {
    still -> fadeOut()
    betweenTabs() -> PageMotion.tabPopExit
    else -> PageMotion.popExit
}

/**
 * Moves between screens. Pages use a fade-through, tabs a crossfade. The page numbers are Google's motion spec for predictive
 * back on full-screen surfaces (developer.android.com, "Predictive back" design guide):
 * - the leaving screen scales from 100% to 90% and has faded out by 35% of the way;
 * - the arriving screen fades in from 35% and settles from 110% to 100%;
 * - scale follows the system's own back curve, (0.1, 0.1, 0, 1).
 *
 * During a back swipe the system drives these by the finger (NavHost seeks them with the gesture's
 * progress); letting go plays the rest, and cancelling plays them backwards. A tap on back or the
 * arrow plays the same thing on its own, so back always looks one way. Going forward is the mirror
 * image: the new screen grows in from 90% while the old one fades and grows slightly.
 *
 * Between tabs, whichever tab is on top fades over the other one, which stays solid underneath, so
 * the crossfade never dips towards the background halfway through.
 */
private object PageMotion {
    private const val DURATION_MS = 350
    private const val FADE_OUT_MS = DURATION_MS * 35 / 100
    private const val FADE_IN_MS = DURATION_MS - FADE_OUT_MS
    private const val TAB_MS = 220
    private const val SMALL = 0.9f
    private const val LARGE = 1.1f
    private val SystemBack = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

    fun <T> scale() = tween<T>(DURATION_MS, easing = SystemBack)
    private fun <T> fadeOutSpec() = tween<T>(FADE_OUT_MS, easing = LinearEasing)
    private fun <T> fadeInSpec() = tween<T>(FADE_IN_MS, delayMillis = FADE_OUT_MS, easing = LinearEasing)

    val popExit: ExitTransition = scaleOut(scale(), targetScale = SMALL) + fadeOut(fadeOutSpec())
    val popEnter: EnterTransition = scaleIn(scale(), initialScale = LARGE) + fadeIn(fadeInSpec())
    val exit: ExitTransition = scaleOut(scale(), targetScale = LARGE) + fadeOut(fadeOutSpec())
    val enter: EnterTransition = scaleIn(scale(), initialScale = SMALL) + fadeIn(fadeInSpec())

    val tabEnter: EnterTransition = fadeIn(tween(TAB_MS))
    val tabPopEnter: EnterTransition = EnterTransition.None
    val tabPopExit: ExitTransition = fadeOut(tween(TAB_MS))

    val barEnter: EnterTransition =
        slideInVertically(tween(FADE_IN_MS, delayMillis = FADE_OUT_MS, easing = SystemBack)) { it / 2 } +
            fadeIn(fadeInSpec())
    val barExit: ExitTransition = fadeOut(fadeOutSpec())
}

private val MIN_PAGE_CORNER = 28.dp
private val BAR_GAP = 12.dp
private const val BAR_SCRIM_SOLID_FROM = 0.45f

private suspend fun showMessage(
    context: Context,
    host: SnackbarHostState,
    message: AppMessage,
    onUndo: (AppMessage) -> Unit
) {
    val undo = context.getString(R.string.action_undo)
    val visuals = when (message) {
        is AppMessage.Removed -> AppSnackbarVisuals(
            context.getString(R.string.removed_item, message.removed.item.title),
            undo
        )

        is AppMessage.Done -> AppSnackbarVisuals(
            message.text(context),
            undo,
            secondaryLabel = message.secondary?.let { context.getString(it.label) },
            onSecondary = message.secondary?.onClick
        )
    }
    if (host.showSnackbar(visuals) == SnackbarResult.ActionPerformed) onUndo(message)
}

/** A snackbar with Undo and, optionally, a second action beside it. */
private class AppSnackbarVisuals(
    override val message: String,
    override val actionLabel: String,
    val secondaryLabel: String? = null,
    val onSecondary: (() -> Unit)? = null
) : SnackbarVisuals {
    override val withDismissAction = false
    override val duration = SnackbarDuration.Long
}

/**
 * Lets a snackbar be put away: tap it, or flick it sideways or down. Its buttons still work as
 * before, since they take their own taps first.
 */
@Composable
private fun DismissibleSnackbar(data: SnackbarData, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val offset = remember(data) { Animatable(Offset.Zero, Offset.VectorConverter) }
    val dismiss = stringResource(R.string.action_dismiss)
    Box(
        Modifier
            .graphicsLayer {
                translationX = offset.value.x
                translationY = offset.value.y
                // Fades as it is pushed away; drawn per operation so the shadow isn't cropped.
                compositingStrategy = CompositingStrategy.ModulateAlpha
                alpha = 1f - (offset.value.getDistance() / (size.width * 0.6f)).coerceIn(0f, 0.9f)
            }
            .pointerInput(data) {
                detectDragGestures(
                    onDragEnd = {
                        val pushed = abs(offset.value.x) > size.width * SWIPE_AWAY || offset.value.y > size.height
                        if (pushed) {
                            data.dismiss()
                        } else {
                            scope.launch { offset.animateTo(Offset.Zero, spring()) }
                        }
                    },
                    onDragCancel = { scope.launch { offset.animateTo(Offset.Zero, spring()) } }
                ) { change, drag ->
                    change.consume()
                    // Sideways freely; downwards only, so it can't be dragged up over the content.
                    val next = offset.value + drag
                    scope.launch { offset.snapTo(Offset(next.x, next.y.coerceAtLeast(0f))) }
                }
            }
            .clickable(
                interactionSource = null,
                indication = null,
                onClickLabel = dismiss,
                onClick = data::dismiss
            )
    ) { content() }
}

private const val SWIPE_AWAY = 0.3f

/** Draws [AppSnackbarVisuals] with both of its actions; anything else as a plain snackbar. */
@Composable
private fun AppSnackbar(data: SnackbarData) {
    val visuals = data.visuals as? AppSnackbarVisuals
    val secondary = visuals?.secondaryLabel
    if (visuals == null || secondary == null) {
        Snackbar(data, shape = MaterialTheme.shapes.large)
        return
    }
    val actionColors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor)
    Snackbar(
        // The margin Material gives its own snackbars, which this overload leaves out.
        modifier = Modifier.padding(12.dp),
        shape = MaterialTheme.shapes.large,
        action = {
            Row {
                TextButton(
                    onClick = {
                        visuals.onSecondary?.invoke()
                        data.dismiss()
                    },
                    colors = actionColors
                ) { Text(secondary) }
                TextButton(onClick = data::performAction, colors = actionColors) { Text(visuals.actionLabel) }
            }
        }
    ) { Text(visuals.message) }
}
