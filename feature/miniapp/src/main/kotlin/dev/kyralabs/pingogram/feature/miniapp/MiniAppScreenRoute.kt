package dev.kyralabs.pingogram.feature.miniapp

import android.content.res.Resources
import android.os.SystemClock
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kyralabs.pingogram.core.domain.model.LinkTarget
import dev.kyralabs.pingogram.core.navigation.PreparedMessageRoute
import dev.kyralabs.pingogram.core.navigation.SwitchInlineRoute
import dev.kyralabs.pingogram.core.ui.link.rememberAppUriHandler
import dev.kyralabs.pingogram.core.ui.text.errorMessage
import dev.kyralabs.pingogram.core.ui.text.isDebuggable
import dev.kyralabs.pingogram.feature.miniapp.bridge.PageAnswers
import dev.kyralabs.pingogram.feature.miniapp.bridge.Requested
import dev.kyralabs.pingogram.feature.miniapp.web.MiniAppBridge
import dev.kyralabs.pingogram.feature.miniapp.web.MiniAppWebView
import kotlinx.coroutines.launch

/**
 * A bot's Mini App (`docs/adr/0044-mini-apps.md`): [MiniAppScreen] around its page in a WebView, the system back press
 * going to [MiniAppViewModel] first, and the view model's effects done here: answers handed to the page (sizes and the
 * app's colors measured here, sent again when they change), haptics, the payments snackbar, the page's links: a web
 * link opens in the browser only within a second of the user's tap in the page, a Telegram link's target through
 * [onOpenLinkTarget] above the Mini App. [onClose] leaves the screen once the Mini App closed; [onSwitchInline] leaves
 * it for an inline query switch, "@bot query" going into the composer of chat `chatId`, or of the chat the user picks
 * where it is null; [onOpenPreparedMessage] opens the sheet of a prepared message above it. Android's location
 * permission is asked here once the user allowed the bot the location, and the location is not looked for once the
 * Mini App leaves the front, a configuration change aside.
 */
@Composable
internal fun MiniAppScreenRoute(
    onClose: () -> Unit,
    onOpenLinkTarget: (LinkTarget) -> Unit,
    onSwitchInline: (route: SwitchInlineRoute, chatId: Long?) -> Unit,
    onOpenPreparedMessage: (PreparedMessageRoute) -> Unit,
    viewModel: MiniAppViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val theme = miniAppTheme(MaterialTheme.colorScheme)
    val currentTheme by rememberUpdatedState(theme)
    val host = remember { MiniAppPageHost() }
    val density = LocalDensity.current.density
    val snackbars = remember { SnackbarHostState() }
    val actions = routeActions(snackbars, onClose, onOpenLinkTarget, onSwitchInline, onOpenPreparedMessage)

    LaunchedEffect(viewModel) { viewModel.onEvent(MiniAppScreenEvent.Start(theme)) }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            host.handle(effect, { measured(it, host.height, density, currentTheme) }, actions)
        }
    }
    // The page hears of a new theme and a new size as they come, as it would ask for them.
    LaunchedEffect(theme, host.webView) { host.send(PageAnswers.themeChanged(theme)) }
    LaunchedEffect(host.height, host.webView) { host.send(measured(Requested.Viewport, host.height, density, theme)) }
    BackHandler { viewModel.onEvent(MiniAppScreenEvent.Back) }
    val activity = LocalActivity.current
    MiniAppLeaveEffect({ activity?.isChangingConfigurations == true }) {
        viewModel.onEvent(MiniAppScreenEvent.Background)
    }
    MiniAppLocationPermission(state.asksLocationPermission) {
        viewModel.onEvent(MiniAppScreenEvent.LocationPermissionAnswered)
    }

    MiniAppScreen(
        state = state,
        title = viewModel.title,
        onEvent = viewModel::onEvent,
        onReload = host::reload,
        snackbarHostState = snackbars,
        page = { modifier ->
            val shown = state.page as? MiniAppPage.Shown ?: return@MiniAppScreen
            MiniAppWebView(
                url = shown.url,
                onWebView = { host.webView = it },
                onEvent = { viewModel.onEvent(MiniAppScreenEvent.Page(it)) },
                onLost = { viewModel.onEvent(MiniAppScreenEvent.ConfirmClose) },
                modifier =
                    modifier
                        .onSizeChanged { host.height = it.height }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                host.lastTap = awaitTap()
                                viewModel.onEvent(MiniAppScreenEvent.Tapped)
                            }
                        },
            )
        },
    )
}

/**
 * The route's own actions: closing, a link's target, the browser, haptics, its snackbars, inline switches and the sheet
 * of a prepared message.
 */
@Composable
private fun routeActions(
    snackbars: SnackbarHostState,
    onClose: () -> Unit,
    onOpenLinkTarget: (LinkTarget) -> Unit,
    onSwitchInline: (route: SwitchInlineRoute, chatId: Long?) -> Unit,
    onOpenPreparedMessage: (PreparedMessageRoute) -> Unit,
): MiniAppRouteActions {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val uriHandler = rememberAppUriHandler()
    val resources = LocalResources.current
    val showDetails = isDebuggable()
    val close by rememberUpdatedState(onClose)
    val openTarget by rememberUpdatedState(onOpenLinkTarget)
    val switchInline by rememberUpdatedState(onSwitchInline)
    val openPreparedMessage by rememberUpdatedState(onOpenPreparedMessage)
    return remember(snackbars, haptics, uriHandler, resources) {
        MiniAppRouteActions(
            close = { close() },
            openTarget = { openTarget(it) },
            openLink = uriHandler::openUri,
            haptic = haptics::performHapticFeedback,
            snackbar = { effect ->
                val text = snackbarText(effect, resources, showDetails)
                if (text.isNotEmpty()) scope.launch { snackbars.showSnackbar(text) }
            },
            openScreen = { effect ->
                when (effect) {
                    is MiniAppEffect.SwitchInline -> switchInline(effect.route, effect.chatId)
                    is MiniAppEffect.OpenPreparedMessage -> openPreparedMessage(effect.route)
                    else -> Unit
                }
            },
        )
    }
}

/**
 * What the snackbar of [effect] says: no payments, a link Pingogram does not open, no inline mode, a prepared message
 * Pingogram cannot show, no location for the page, or what failed.
 */
private fun snackbarText(
    effect: MiniAppEffect,
    resources: Resources,
    showDetails: Boolean,
): String =
    when (effect) {
        MiniAppEffect.NoPayments -> resources.getString(R.string.miniapp_no_payments)
        MiniAppEffect.LinkUnavailable -> resources.getString(R.string.miniapp_link_unavailable)
        MiniAppEffect.NoInlineMode -> resources.getString(R.string.miniapp_no_inline_mode)
        MiniAppEffect.LocationOff -> resources.getString(R.string.miniapp_location_off)
        MiniAppEffect.NoLocationFix -> resources.getString(R.string.miniapp_no_location_fix)
        is MiniAppEffect.Failed -> errorMessage(resources, effect.error, showDetails)
        MiniAppEffect.PreparedMessageUnsupported -> resources.getString(R.string.miniapp_prepared_message_unsupported)
        is MiniAppEffect.PreparedMessageFailed -> effect.notice
        else -> ""
    }

/** Watches each touch on the page without taking it from the page: the time it went down. */
private suspend fun AwaitPointerEventScope.awaitTap(): Long {
    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    return SystemClock.uptimeMillis()
}
