package dev.kyralabs.pingogram.feature.miniapp

import android.os.SystemClock
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kyralabs.pingogram.core.domain.model.LinkTarget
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
 * [onOpenLinkTarget] above the Mini App. [onClose] leaves the screen once the Mini App closed.
 */
@Composable
internal fun MiniAppScreenRoute(
    onClose: () -> Unit,
    onOpenLinkTarget: (LinkTarget) -> Unit,
    viewModel: MiniAppViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val theme = miniAppTheme(MaterialTheme.colorScheme)
    val currentTheme by rememberUpdatedState(theme)
    var webView by remember { mutableStateOf<WebView?>(null) }
    var pageHeight by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current.density
    val haptics = LocalHapticFeedback.current
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val noPayments = stringResource(R.string.miniapp_no_payments)
    val linkUnavailable = stringResource(R.string.miniapp_link_unavailable)
    val close by rememberUpdatedState(onClose)
    val openTarget by rememberUpdatedState(onOpenLinkTarget)
    val uriHandler = LocalUriHandler.current
    var lastTap by remember { mutableLongStateOf(NEVER) }

    LaunchedEffect(viewModel) { viewModel.onEvent(MiniAppScreenEvent.Start(theme)) }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                MiniAppEffect.Close -> {
                    close()
                }

                is MiniAppEffect.Answer -> {
                    webView?.let { MiniAppBridge.send(it, effect.answer) }
                }

                is MiniAppEffect.Measure -> {
                    webView?.let { MiniAppBridge.send(it, measured(effect.what, pageHeight, density, currentTheme)) }
                }

                is MiniAppEffect.Haptic -> {
                    haptics.performHapticFeedback(effect.feedback.type())
                }

                MiniAppEffect.NoPayments -> {
                    scope.launch { snackbars.showSnackbar(noPayments) }
                }

                is MiniAppEffect.OpenLink -> {
                    if (isUserLink(lastTap, SystemClock.uptimeMillis())) uriHandler.openUri(effect.url)
                }

                is MiniAppEffect.OpenTarget -> {
                    openTarget(effect.target)
                }

                MiniAppEffect.LinkUnavailable -> {
                    scope.launch { snackbars.showSnackbar(linkUnavailable) }
                }
            }
        }
    }
    // The page hears of a new theme and a new size as they come, as it would ask for them.
    LaunchedEffect(theme, webView) { webView?.let { MiniAppBridge.send(it, PageAnswers.themeChanged(theme)) } }
    LaunchedEffect(pageHeight, webView) {
        webView?.let { MiniAppBridge.send(it, measured(Requested.Viewport, pageHeight, density, theme)) }
    }
    BackHandler { viewModel.onEvent(MiniAppScreenEvent.Back) }

    MiniAppScreen(
        state = state,
        title = viewModel.title,
        onEvent = viewModel::onEvent,
        onReload = { webView?.reload() },
        snackbarHostState = snackbars,
        page = { modifier ->
            val shown = state.page as? MiniAppPage.Shown ?: return@MiniAppScreen
            MiniAppWebView(
                url = shown.url,
                onWebView = { webView = it },
                onEvent = { viewModel.onEvent(MiniAppScreenEvent.Page(it)) },
                onLost = { viewModel.onEvent(MiniAppScreenEvent.ConfirmClose) },
                modifier =
                    modifier
                        .onSizeChanged { pageHeight = it.height }
                        .pointerInput(Unit) { awaitEachGesture { lastTap = awaitTap() } },
            )
        },
    )
}

/**
 * Whether a link the page opens at [now] follows the user's tap in it at [lastTap] (uptime milliseconds) closely enough
 * to be theirs: within a second, as Telegram allows `web_app_open_link` only right after a user's gesture.
 */
internal fun isUserLink(
    lastTap: Long,
    now: Long,
): Boolean = lastTap != NEVER && now - lastTap in 0..USER_LINK_MILLIS

/** Watches each touch on the page without taking it from the page: the time it went down. */
private suspend fun AwaitPointerEventScope.awaitTap(): Long {
    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    return SystemClock.uptimeMillis()
}

private const val NEVER = -1L
private const val USER_LINK_MILLIS = 1_000L
