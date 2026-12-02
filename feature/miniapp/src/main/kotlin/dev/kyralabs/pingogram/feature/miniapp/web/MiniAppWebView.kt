package dev.kyralabs.pingogram.feature.miniapp.web

import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import dagger.hilt.android.EntryPointAccessors
import dev.kyralabs.pingogram.core.domain.model.MiniAppUrl
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppEvent

/**
 * The page at [url] in a platform `WebView` (`docs/adr/0044-mini-apps.md` points 5 and 7): set up for Mini Apps, in the
 * active account's profile, with the bridge installed before it loads, its file inputs opening Android's pickers.
 * [onWebView] gets it to send answers to (null once it is gone); [onEvent] what the page posts. [onLost] where it
 * cannot go on: WebView lacks the bridge's features, or its renderer went away.
 */
@Composable
internal fun MiniAppWebView(
    url: MiniAppUrl,
    onWebView: (WebView?) -> Unit,
    onEvent: (MiniAppEvent) -> Unit,
    onLost: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val profiles =
        remember(context) {
            EntryPointAccessors.fromApplication(context.applicationContext, MiniAppEntryPoint::class.java).profiles()
        }
    val events by rememberUpdatedState(onEvent)
    val lost by rememberUpdatedState(onLost)
    val files = rememberMiniAppFiles()
    AndroidView(
        factory = { viewContext ->
            WebView(viewContext).also { webView ->
                configureForMiniApp(webView, files, onRenderProcessGone = { lost() })
                profiles.use(webView)
                if (MiniAppBridge.install(webView, url) { events(it) }) webView.loadUrl(url.url) else lost()
                onWebView(webView)
            }
        },
        modifier = modifier,
        onRelease = { webView ->
            onWebView(null)
            webView.destroy()
            profiles.closed()
        },
    )
}
