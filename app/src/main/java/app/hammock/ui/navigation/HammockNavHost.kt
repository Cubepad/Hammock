package app.hammock.ui.navigation

import android.content.Context
import androidx.activity.BackEventCompat
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.hammock.R
import app.hammock.data.repository.MediaRepository
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.MediaType
import app.hammock.ui.calendar.CalendarRoute
import app.hammock.ui.common.AppMessage
import app.hammock.ui.common.AppMessenger
import app.hammock.ui.detail.ItemDetailRoute
import app.hammock.ui.detail.TitleRoute
import app.hammock.ui.history.HistoryRoute
import app.hammock.ui.home.HomeRoute
import app.hammock.ui.lists.ListDetailRoute
import app.hammock.ui.lists.ListsRoute
import app.hammock.ui.motion.reduceMotion
import app.hammock.ui.settings.AboutScreen
import app.hammock.ui.settings.LicencesScreen
import app.hammock.ui.settings.SettingsRoute
import app.hammock.ui.shelf.ShelfRoute
import app.hammock.ui.theme.HammockTheme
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
 * without the bar. Pages arrive with a spring; the system back gesture shrinks the page towards the
 * edge you swipe from, rounding its corners, and lets go of it when you commit.
 */
@Composable
fun HammockApp(
    modifier: Modifier = Modifier,
    openItemId: Long? = null,
    appViewModel: AppViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    // Opened from a notification or the widget: show that item, with Home behind it for back.
    LaunchedEffect(openItemId) {
        if (openItemId != null) navController.navigate(ItemDetailDestination(openItemId))
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scrollSignals = remember { mutableStateMapOf<TopTab, Int>() }
    LaunchedEffect(appViewModel) {
        appViewModel.messages.collect { message ->
            launch { showMessage(context, snackbarHostState, message, appViewModel::undo) }
        }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentTab = backStackEntry?.destination?.topTab()
    val still = reduceMotion()
    // True while a page (not a tab) is on top, or was just left by going back: the screen coming
    // into view under it starts dimmed. Without the second half a plain back (arrow or flick)
    // would skip the dim, since the stack has already changed by the time the screen draws.
    val leaving = remember(navController) { LeavingPage() }
    DisposableEffect(navController) {
        val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
            leaving.moved(isPage = destination.topTab() == null)
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }
    val pageOnTop = { navController.currentBackStackEntry?.destination?.topTab() == null || leaving.leftPage }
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

    Box(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        CompositionLocalProvider(LocalFloatingBarInset provides barInset) {
            Box(Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = HomeDestination,
                    // Tabs swap with a quick fade-through; pages slide in along a shared axis.
                    // Only pages get the predictive-back card (see screen()); tabs just fade.
                    enterTransition = {
                        when {
                            still -> fadeIn()

                            betweenTabs() -> tabIn()

                            else -> slideInHorizontally(axisSpring()) { (it * AXIS_SHIFT).toInt() } +
                                fadeIn(tween(ENTER_MS, delayMillis = AXIS_FADE_DELAY_MS))
                        }
                    },
                    exitTransition = {
                        when {
                            still -> fadeOut()

                            betweenTabs() -> tabOut()

                            else -> slideOutHorizontally(axisSpring()) { -(it * AXIS_PARALLAX).toInt() } +
                                fadeOut(tween(EXIT_MS))
                        }
                    },
                    popEnterTransition = {
                        when {
                            still -> fadeIn()

                            betweenTabs() -> tabIn()

                            // Back from a page, by arrow, button or a quick flick: the same
                            // animation as a slow swipe, so going back always looks one way.
                            else -> backEnter()
                        }
                    },
                    popExitTransition = {
                        when {
                            still -> fadeOut()
                            betweenTabs() -> tabOut()
                            else -> backExit(BackEventCompat.EDGE_LEFT)
                        }
                    },
                    predictivePopEnterTransition = {
                        when {
                            still -> fadeIn()

                            // Back from a shelf to Home: a plain fade, no card.
                            betweenTabs() -> fadeIn(tween(PREDICTIVE_MS, easing = LinearEasing))

                            // The page below waits a little to the left and slides home as you
                            // swipe, while its dim layer lifts (see screen()): a small parallax.
                            else -> backEnter()
                        }
                    },
                    predictivePopExitTransition = { swipeEdge ->
                        when {
                            still -> fadeOut()
                            betweenTabs() -> fadeOut(tween(PREDICTIVE_MS, easing = LinearEasing))
                            else -> backExit(swipeEdge)
                        }
                    }
                ) {
                    screen<HomeDestination>(pageOnTop) {
                        HomeRoute(
                            snackbarHostState = snackbarHostState,
                            scrollToTopSignal = scrollSignals[TopTab.HOME] ?: 0,
                            onOpenItem = { navController.navigate(ItemDetailDestination(it)) },
                            onOpenTitle = { navController.navigate(it.titleDestination()) },
                            onOpenLists = { navController.navigate(ListsDestination) },
                            onOpenList = { navController.navigate(ListDetailDestination(it)) },
                            onOpenHistory = { navController.navigate(HistoryDestination) },
                            onOpenCalendar = { navController.navigate(CalendarDestination) },
                            onOpenSettings = { navController.navigate(SettingsDestination) }
                        )
                    }
                    screen<MoviesShelf>(pageOnTop) { shelfTab(MediaType.MOVIE) }
                    screen<TvShelf>(pageOnTop) { shelfTab(MediaType.TV) }
                    screen<GamesShelf>(pageOnTop) { shelfTab(MediaType.GAME) }
                    screen<BooksShelf>(pageOnTop) { shelfTab(MediaType.BOOK) }
                    screen<ListsDestination>(pageOnTop) {
                        ListsRoute(
                            onBack = dropUnlessResumed { navController.popBackStack() },
                            onOpenList = { navController.navigate(ListDetailDestination(it)) }
                        )
                    }
                    screen<ListDetailDestination>(pageOnTop) {
                        ListDetailRoute(
                            onBack = dropUnlessResumed { navController.popBackStack() },
                            onOpenItem = { navController.navigate(ItemDetailDestination(it)) }
                        )
                    }
                    screen<HistoryDestination>(pageOnTop) {
                        HistoryRoute(
                            onBack = dropUnlessResumed { navController.popBackStack() },
                            onOpenItem = { navController.navigate(ItemDetailDestination(it)) }
                        )
                    }
                    screen<CalendarDestination>(pageOnTop) {
                        CalendarRoute(
                            onBack = dropUnlessResumed { navController.popBackStack() },
                            onOpenItem = { navController.navigate(ItemDetailDestination(it)) }
                        )
                    }
                    screen<SettingsDestination>(pageOnTop) {
                        SettingsRoute(
                            snackbarHostState = snackbarHostState,
                            onBack = dropUnlessResumed { navController.popBackStack() },
                            onOpenLicences = { navController.navigate(LicencesDestination) },
                            onOpenAbout = { navController.navigate(AboutDestination) }
                        )
                    }
                    screen<AboutDestination>(pageOnTop) {
                        AboutScreen(onBack = dropUnlessResumed { navController.popBackStack() })
                    }
                    screen<LicencesDestination>(pageOnTop) {
                        LicencesScreen(onBack = dropUnlessResumed { navController.popBackStack() })
                    }
                    screen<ItemDetailDestination>(pageOnTop) {
                        ItemDetailRoute(onBack = dropUnlessResumed { navController.popBackStack() })
                    }
                    screen<TitleDestination>(pageOnTop) {
                        TitleRoute(
                            onBack = dropUnlessResumed { navController.popBackStack() },
                            onSaved = { id ->
                                navController.navigate(ItemDetailDestination(id)) {
                                    popUpTo<TitleDestination> { inclusive = true }
                                }
                            }
                        )
                    }
                }

                // Lists fade out under the floating bar instead of running into it.
                AnimatedVisibility(
                    visible = currentTab != null,
                    enter = fadeIn(tween(BAR_IN_MS, delayMillis = BAR_DELAY_MS)),
                    exit = fadeOut(tween(EXIT_MS)),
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
                                    BAR_SCRIM_SOLID_FROM to background.copy(alpha = BAR_SCRIM_ALPHA),
                                    1f to background.copy(alpha = BAR_SCRIM_ALPHA)
                                )
                            )
                    )
                }

                AnimatedVisibility(
                    visible = currentTab != null,
                    // The bar only comes back once the page going back has mostly gone, so it
                    // never sits on top of the shrinking card.
                    enter = slideInVertically(tween(BAR_IN_MS, BAR_DELAY_MS, EaseOutCubic)) { it * 2 } +
                        fadeIn(tween(BAR_IN_MS, delayMillis = BAR_DELAY_MS)),
                    exit = slideOutVertically(tween(EXIT_MS)) { it * 2 } + fadeOut(tween(EXIT_MS)),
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
 * A destination on its own opaque page.
 * - Leaving (most visibly under the back gesture), its corners round off and it casts a shadow, so
 *   it reads as a card lifting off the page below.
 * - Coming back into view, a dim layer over it lifts as it settles.
 */
private inline fun <reified T : Any> NavGraphBuilder.screen(
    noinline pageOnTop: () -> Boolean,
    noinline content: @Composable () -> Unit
) {
    composable<T> { entry ->
        // Tabs never become a card: only pages round off, cast a shadow and dim what's below.
        val isPage = entry.destination.topTab() == null
        // The corner arrives almost at once, so the card shape reads from the start of the gesture.
        val corner by transition.animateDp(transitionSpec = { tween(PREDICTIVE_MS / 10) }, label = "page-corner") {
            if (it == EnterExitState.PostExit && isPage) PAGE_CORNER else 0.dp
        }
        val dim by transition.animateFloat(
            transitionSpec = { tween(BACK_MS, easing = BackEase) },
            label = "page-dim"
        ) { if (it == EnterExitState.PreEnter && pageOnTop()) 1f else 0f }
        val scrim = if (HammockTheme.tokens.isDark) DARK_DIM else LIGHT_DIM
        val shape = RoundedCornerShape(corner)
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    this.shape = shape
                    clip = true
                    shadowElevation = if (corner > 0.dp) PAGE_SHADOW.toPx() else 0f
                }
                .background(MaterialTheme.colorScheme.background)
                .drawWithContent {
                    drawContent()
                    if (dim > 0f) drawRect(Color.Black.copy(alpha = scrim * dim))
                }
        ) { content() }
    }
}

private fun <T> axisSpring() = spring<T>(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)

/**
 * The page going back, like the system's own back animation: it becomes a card (see screen()),
 * shrinks and drifts towards the finger, and fades out over the last stretch. During a swipe the
 * finger drives it; after a tap on back or a quick flick it plays through on its own. Either way
 * it is the same motion.
 */
private fun backExit(swipeEdge: Int): ExitTransition {
    val direction = if (swipeEdge == BackEventCompat.EDGE_RIGHT) -1 else 1
    return scaleOut(tween(BACK_MS, easing = BackEase), targetScale = BACK_SCALE) +
        slideOutHorizontally(tween(BACK_MS, easing = BackEase)) { direction * it / BACK_DRIFT } +
        fadeOut(tween(BACK_FADE_MS, delayMillis = BACK_MS - BACK_FADE_MS, easing = LinearEasing))
}

/** The page underneath slides out from a little to the left as the card leaves, its dim lifting. */
private fun backEnter(): EnterTransition =
    slideInHorizontally(tween(BACK_MS, easing = BackEase)) { -(it * BACK_PARALLAX).toInt() }

/** Remembers whether the screen just navigated away from was a page. */
private class LeavingPage {
    var leftPage = false
        private set
    private var onPage = false

    fun moved(isPage: Boolean) {
        leftPage = onPage
        onPage = isPage
    }
}

/** True when both ends of the navigation are tabs on the floating bar. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.betweenTabs() =
    initialState.destination.topTab() != null && targetState.destination.topTab() != null

/** Fade-through between tabs: the old one fades out fast, the new one fades in with a slight settle. */
private fun tabIn() = fadeIn(tween(TAB_IN_MS, delayMillis = TAB_OUT_MS)) +
    scaleIn(tween(TAB_IN_MS, delayMillis = TAB_OUT_MS), initialScale = TAB_SCALE)

private fun tabOut() = fadeOut(tween(TAB_OUT_MS))

private const val ENTER_MS = 260
private const val EXIT_MS = 180
private const val TAB_IN_MS = 210
private const val TAB_OUT_MS = 90
private const val TAB_SCALE = 0.98f
private const val AXIS_SHIFT = 0.08f
private const val AXIS_PARALLAX = 0.04f
private const val AXIS_FADE_DELAY_MS = 40
private val BAR_GAP = 12.dp
private const val BAR_SCRIM_SOLID_FROM = 0.55f
private const val BAR_SCRIM_ALPHA = 0.92f
private const val PREDICTIVE_MS = 300
private const val BACK_MS = 320
private const val BAR_IN_MS = 240
private const val BAR_DELAY_MS = 200
private const val BACK_FADE_MS = 110
private const val BACK_PARALLAX = 0.08f

/**
 * Decelerates gently: the card answers the finger at once but keeps moving with it all the way,
 * instead of doing nearly all of its shrinking in the first few millimetres.
 */
private val BackEase = CubicBezierEasing(0.2f, 0f, 0.2f, 1f)
private const val BACK_SCALE = 0.9f
private const val BACK_DRIFT = 24
private const val LIGHT_DIM = 0.18f
private const val DARK_DIM = 0.45f
private val PAGE_CORNER = 28.dp
private val PAGE_SHADOW = 8.dp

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
