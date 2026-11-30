package dev.kyralabs.pingogram.feature.miniapp

import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kyralabs.pingogram.feature.miniapp.bridge.PageAnswers
import dev.kyralabs.pingogram.feature.miniapp.bridge.Requested
import dev.kyralabs.pingogram.feature.miniapp.web.MiniAppBridge
import dev.kyralabs.pingogram.feature.miniapp.web.MiniAppWebView
import kotlinx.coroutines.launch

/**
 * A bot's Mini App (`docs/adr/0044-mini-apps.md`): [MiniAppScreen] around its page in a WebView, the system back press
 * going to [MiniAppViewModel] first, and the view model's effects done here: answers handed to the page (sizes and the
 * app's colors measured here, sent again when they change), haptics, the payments snackbar. [onClose] leaves the
 * screen once the Mini App closed.
 */
@Composable
internal fun MiniAppScreenRoute(
    onClose: () -> Unit,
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
    val close by rememberUpdatedState(onClose)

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
                modifier = modifier.onSizeChanged { pageHeight = it.height },
            )
        },
    )
}
