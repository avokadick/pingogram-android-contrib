package dev.kyralabs.pingogram.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import dev.kyralabs.pingogram.MainActivityUiState
import dev.kyralabs.pingogram.PageToOpen
import dev.kyralabs.pingogram.core.domain.model.LinkTarget
import dev.kyralabs.pingogram.core.navigation.ArchiveRoute
import dev.kyralabs.pingogram.core.navigation.AuthRoute
import dev.kyralabs.pingogram.core.navigation.ChatRoute
import dev.kyralabs.pingogram.core.navigation.ChatsRoute
import dev.kyralabs.pingogram.core.navigation.MainGraph
import dev.kyralabs.pingogram.core.navigation.NewChatRoute
import dev.kyralabs.pingogram.core.navigation.WidgetChatPickerRoute
import dev.kyralabs.pingogram.core.navigation.WidgetReplyRoute
import dev.kyralabs.pingogram.core.ui.theme.SharedAxisDistance
import dev.kyralabs.pingogram.core.ui.theme.fadeThroughEnter
import dev.kyralabs.pingogram.core.ui.theme.fadeThroughExit
import dev.kyralabs.pingogram.core.ui.theme.predictiveBackPopEnter
import dev.kyralabs.pingogram.core.ui.theme.predictiveBackPopExit
import dev.kyralabs.pingogram.core.ui.theme.sharedAxisXEnter
import dev.kyralabs.pingogram.core.ui.theme.sharedAxisXExit
import dev.kyralabs.pingogram.core.ui.transition.ProvideNavAnimatedVisibilityScope
import dev.kyralabs.pingogram.core.ui.transition.ProvideSharedTransitionScope
import dev.kyralabs.pingogram.feature.auth.navigation.authScreen
import dev.kyralabs.pingogram.feature.chat.navigation.navigateToScheduledMessages
import dev.kyralabs.pingogram.feature.chat.ui.share.ShareInbox
import dev.kyralabs.pingogram.feature.chats.navigation.ChatListHeaderActions
import dev.kyralabs.pingogram.feature.chats.navigation.GlobalSearchState
import dev.kyralabs.pingogram.feature.chats.navigation.searchScreen
import dev.kyralabs.pingogram.feature.contacts.navigation.navigateToEditContact
import dev.kyralabs.pingogram.feature.contacts.navigation.navigateToNewContact
import dev.kyralabs.pingogram.feature.feedback.navigation.feedbackScreen
import dev.kyralabs.pingogram.feature.media.navigation.ReturnFromPictureInPictureEffect
import dev.kyralabs.pingogram.feature.media.navigation.navigateToMediaViewer
import dev.kyralabs.pingogram.feature.media.navigation.navigateToNewStory
import dev.kyralabs.pingogram.feature.media.navigation.navigateToStoryViewer
import dev.kyralabs.pingogram.feature.miniapp.navigation.miniAppScreen
import dev.kyralabs.pingogram.ui.ChatsListDetail
import dev.kyralabs.pingogram.widget.widgetChatPicker
import dev.kyralabs.pingogram.widget.widgetReply

/**
 * The app's single `NavHost`: the login flow ([AuthRoute]) and the signed-in app ([MainGraph]). [uiState] (signed in
 * or out, never loading) picks the graph: the start destination when the `NavHost` first appears, and a reset of the
 * back stack whenever the two disagree (`REQUIREMENTS.md` FR-A8).
 *
 * Transitions follow `docs/DESIGN_SYSTEM.md` §5, built from the theme's expressive motion scheme:
 * - **Pushed screens** ([isPushed]: the conversation, the archive, search, settings pages) come in and go back with
 *   Material's shared axis on X ([sharedAxisXEnter], [sharedAxisXExit]), the screen below sliding the same way.
 * - **Tabs** switch with Material's fade-through, and so do the two graphs.
 * - **Full-screen destinations** ([isFullScreen]: the stories viewer, the QR code scanner) fade in and out on the
 *   default effects spring over the screen below, which stays as it is meanwhile.
 * - **The media viewer** is an overlay destination (`core:ui`'s `OverlayNavigator`, drawn by the shell's
 *   `OverlayHost`): the screen below stays composed under it, so a photo grows out of its bubble and shrinks back
 *   into it while nothing below composes anew.
 *
 * A predictive back gesture shrinks and dissolves any other screen it leaves over the one it goes back to
 * ([predictiveBackPopExit]), full-screen ones included; the viewers follow the gesture themselves.
 *
 * The `NavHost` sits in the app shell's `SharedTransitionLayout`, whose scope comes through
 * `LocalSharedTransitionScope` (`PingogramApp`, [ProvideSharedTransitionScope]), and each destination that shares
 * content provides its own animated visibility scope ([ProvideNavAnimatedVisibilityScope]): the conversation and the
 * media viewer share their photos, videos and GIFs (the container transform of `sharedMediaBounds`, morphing between
 * the media's corners in its bubble and the viewer's), the Chats tab's "New chat" button grows into the New chat
 * screen (`containerTransform`), and the shell's search button into search ([search], full screen or docked in the
 * Chats tab's list pane).
 *
 * The media viewer's Forward opens the forward sheet, a dialog destination of `feature:chat`, above it, and the viewer
 * shows what came of it ([mediaViewer]). What another app shares opens the share sheet, another, above any screen
 * ([share]). A user's profile ([profile]) is pushed above the conversation whose title, a sender's avatar or name, or a
 * mention opened it, growing out of the title's avatar (`avatarTransform`), and so is a group's or channel's info page
 * ([chatInfo]); on extra-large windows the Chats tab opens both beside the conversation instead. On expanded and wider
 * windows, a chat that search, a deep link or a profile opens shows in the Chats tab's detail pane ([navigateToChat]).
 *
 * [chatToOpen], a chat a notification asked for, opens above the chat list ([navigateToChatAboveList]) once the main
 * graph shows, and is reported to [onChatOpened]; signed out, it is dropped and reported too.
 *
 * The QR code scanner (from the Contacts tab, the user's QR code, or Active sessions' "Link desktop device") is full
 * screen; a Telegram link it read closes it and opens through [onOpenLinkTarget], the app's link dispatcher, as a
 * tapped link would. An invitation's join sheet is a dialog destination like the forward sheet ([chatInvite]).
 */
@Composable
internal fun PingogramNavHost(
    navController: NavHostController,
    uiState: MainActivityUiState,
    search: GlobalSearchState,
    modifier: Modifier = Modifier,
    headerActions: ChatListHeaderActions? = null,
    chatToOpen: ChatToOpen? = null,
    onChatOpened: () -> Unit = {},
    pageToOpen: PageToOpen? = null,
    onPageOpened: () -> Unit = {},
    onOpenLinkTarget: (LinkTarget) -> Unit = {},
    shares: ShareInbox? = null,
) {
    val motionScheme = MaterialTheme.motionScheme
    val axisDistance = with(LocalDensity.current) { SharedAxisDistance.roundToPx() }
    // Saved with the back stack, so after rotation or process death the restored back stack finds the same graph.
    val startSignedIn = rememberSaveable { uiState == MainActivityUiState.SignedIn }
    // Read by the callbacks when they run, so the graph is not built again as the window changes.
    val besideList = rememberChatBesideList()
    CloseChatTraceStart(navController)
    NavHost(
        navController = navController,
        startDestination = if (startSignedIn) MainGraph else AuthRoute,
        modifier = modifier,
        enterTransition = { enter(motionScheme, axisDistance) },
        exitTransition = { exit(motionScheme, axisDistance) },
        popEnterTransition = { popEnter(motionScheme, axisDistance) },
        popExitTransition = { popExit(motionScheme, axisDistance) },
        predictivePopEnterTransition = { predictiveBackPopEnter() },
        // Full-screen pages too (the QR code scanner, New story's picking): the gesture shrinks them as it does others.
        predictivePopExitTransition = { predictiveBackPopExit(motionScheme) },
    ) {
        // MainActivityUiState turns SignedIn on the same step, and the effect below leaves the flow then.
        // Navigating here as well could act on a login that a logout has already replaced.
        authScreen(onAuthorized = {})
        mainGraph(navController, search, besideList, onOpenLinkTarget, headerActions, shares)
    }
    SessionNavigationEffect(navController, uiState)
    OpenChatEffect(navController, uiState, chatToOpen, onChatOpened)
    OpenPageEffect(navController, uiState, pageToOpen, onPageOpened)
    ReturnFromPictureInPictureEffect(navController)
}

/**
 * A destination comes in: a full-screen one fades in over the screen below, a pushed one slides in on the shared axis
 * ([axisDistance] pixels), any other fades through.
 */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.enter(
    motionScheme: MotionScheme,
    axisDistance: Int,
): EnterTransition =
    when {
        targetState.destination.isFullScreen() -> fadeIn(motionScheme.defaultEffectsSpec())
        isPush() -> sharedAxisXEnter(motionScheme, axisDistance, forward = true)
        else -> fadeThroughEnter(motionScheme)
    }

/**
 * A destination is left for another: below a full-screen one it stays as it is meanwhile, until the `NavHost`'s
 * transition ends (the scope's `KeepUntilTransitionsFinished`); below a pushed one it slides away on the shared axis.
 */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.exit(
    motionScheme: MotionScheme,
    axisDistance: Int,
): ExitTransition =
    when {
        targetState.destination.isFullScreen() -> ExitTransition.KeepUntilTransitionsFinished
        isPush() -> sharedAxisXExit(motionScheme, axisDistance, forward = true)
        else -> fadeThroughExit(motionScheme)
    }

/**
 * Back to a destination: from a full-screen one it is there at once, below it; from a pushed one it slides back on the
 * shared axis.
 */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.popEnter(
    motionScheme: MotionScheme,
    axisDistance: Int,
): EnterTransition =
    when {
        initialState.destination.isFullScreen() -> EnterTransition.None
        isPop() -> sharedAxisXEnter(motionScheme, axisDistance, forward = false)
        else -> fadeThroughEnter(motionScheme)
    }

/** A destination is popped: a full-screen one fades out over the screen below, a pushed one slides back. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.popExit(
    motionScheme: MotionScheme,
    axisDistance: Int,
): ExitTransition =
    when {
        initialState.destination.isFullScreen() -> fadeOut(motionScheme.defaultEffectsSpec())
        isPop() -> sharedAxisXExit(motionScheme, axisDistance, forward = false)
        else -> fadeThroughExit(motionScheme)
    }

/** A screen is pushed above another of the signed-in app. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isPush(): Boolean =
    targetState.destination.isPushed() && initialState.destination.isInMainGraph()

/** A pushed screen goes back to another of the signed-in app. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isPop(): Boolean =
    initialState.destination.isPushed() && targetState.destination.isInMainGraph()

/**
 * A screen of the signed-in app pushed above a tab (the conversation, the archive, search, a settings page), as
 * opposed to a tab itself or a full-screen destination.
 */
private fun NavDestination.isPushed(): Boolean = isInMainGraph() && topLevelDestination() == null && !isFullScreen()

private fun NavGraphBuilder.mainGraph(
    navController: NavHostController,
    search: GlobalSearchState,
    besideList: State<Boolean>,
    onOpenLinkTarget: (LinkTarget) -> Unit,
    headerActions: ChatListHeaderActions?,
    shares: ShareInbox? = null,
) {
    navigation<MainGraph>(startDestination = TopLevelDestination.Start.route) {
        val openChat = { chatId: Long -> navController.navigate(ChatRoute(chatId)) { launchSingleTop = true } }
        // Full screen above everything, the list-detail layout too.
        val openMedia = { chatId: Long, messageId: Long -> navController.navigateToMediaViewer(chatId, messageId) }
        chatsTab(navController, search, headerActions, openChat, openMedia)
        contacts(navController, openChat)
        settings(navController)
        qrScanner(navController, onOpenLinkTarget)
        // A bot's Mini App, full screen above the screen it was opened from (docs/adr/0044-mini-apps.md).
        miniAppScreen(
            onClose = { navController.popBackStack() },
            onOpenLinkTarget = onOpenLinkTarget,
            onSwitchInline = { route, chatId -> navController.switchInline(route, chatId, shares) },
            onOpenPreparedMessage = { navController.navigate(it) },
        )
        // "Send feedback", from Settings → About (LocalFeedbackLauncher, provided by PingogramApp).
        feedbackScreen(onBack = { navController.popBackStack() })
        // Full-screen search, on compact and medium windows (expanded ones dock it in the Chats tab's list pane):
        // results push the conversation above it, as the archive does, and back returns to the results. In a window
        // that grew while it showed, they open beside the chat list.
        searchScreen(
            state = search,
            onBack = { navController.popBackStack() },
            onOpenChat = { chatId -> navController.navigateToChat(chatId, besideList = besideList.value) },
            onOpenMessage = { chatId, messageId ->
                navController.navigateToChat(chatId, messageId, besideList = besideList.value)
            },
        )
        archive(navController, openChat)
        newChatScreens(navController)
        chatScreens(navController, openMedia)
        profile(navController, besideList)
        chatInfo(navController, besideList)
        pollStatistics(navController)
        chatInvite(navController)
        chatFolderInvite(navController)
        oauthLogin(navController)
        mediaViewer(navController)
        stories(navController, shares)
        share(navController)
        // A Conversation widget's "Choose a chat" (board 33), a sheet above whatever shows.
        widgetChatPicker(onClose = { navController.popBackStack<WidgetChatPickerRoute>(inclusive = true) })
        // A Conversation widget's Reply (board 33), its small reply sheet above whatever shows.
        widgetReply(onClose = { navController.popBackStack<WidgetReplyRoute>(inclusive = true) })
    }
}

/**
 * Moves the back stack into the graph [uiState] calls for whenever the state or the destination changes: the main
 * graph once logged in; a new login flow for any other step, whether the user logged out here or on another device,
 * the session was revoked, or TDLib started over after `Closed`. Both moves replace the whole back stack, so Back
 * never leads into the other graph.
 */
@Composable
private fun SessionNavigationEffect(
    navController: NavHostController,
    uiState: MainActivityUiState,
) {
    val currentEntry by navController.currentBackStackEntryAsState()
    val destination = currentEntry?.destination
    LaunchedEffect(uiState, destination) {
        // No destination yet: the NavHost has not set its graph.
        if (destination == null) return@LaunchedEffect
        when (uiState) {
            MainActivityUiState.SignedIn -> if (!destination.isInMainGraph()) navController.navigateToMainGraph()
            MainActivityUiState.SignedOut -> if (!destination.isAuth()) navController.navigateToAuthGraph()
            MainActivityUiState.Loading -> Unit
        }
    }
}
