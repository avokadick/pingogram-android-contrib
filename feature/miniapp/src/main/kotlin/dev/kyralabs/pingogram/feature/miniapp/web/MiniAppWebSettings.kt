package dev.kyralabs.pingogram.feature.miniapp.web

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * Sets [webView] up for a Mini App (`docs/adr/0044-mini-apps.md` points 5–6): JavaScript and DOM storage on, as pages
 * need; file and content access, geolocation and mixed content off; Safe Browsing left on (WebView's default). The
 * page's own requests for the camera, microphone and location are refused, its file inputs open Android's pickers
 * through [files], and it navigates over HTTPS only. Should its renderer crash or be killed for memory,
 * [onRenderProcessGone] lets the screen drop this WebView, which can no longer be used, instead of the app crashing
 * with it.
 */
@SuppressLint("SetJavaScriptEnabled") // A Mini App is a JavaScript page; only MiniAppBridge's listener reaches the app.
internal fun configureForMiniApp(
    webView: WebView,
    files: MiniAppFiles,
    onRenderProcessGone: () -> Unit,
) {
    webView.settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        allowFileAccess = false
        allowContentAccess = false
        setGeolocationEnabled(false)
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        javaScriptCanOpenWindowsAutomatically = false
        setSupportMultipleWindows(false)
    }
    webView.webChromeClient = MiniAppChromeClient(files)
    webView.webViewClient = MiniAppWebViewClient(onRenderProcessGone)
}

/**
 * Refuses what a page asks of the device itself: the camera, microphone and other media, and location. A file input
 * opens Android's picker for it through [files] (not a save dialog, which WebView does not offer).
 */
internal class MiniAppChromeClient(
    private val files: MiniAppFiles,
) : WebChromeClient() {
    override fun onPermissionRequest(request: PermissionRequest) = request.deny()

    override fun onGeolocationPermissionsShowPrompt(
        origin: String?,
        callback: GeolocationPermissions.Callback?,
    ) {
        callback?.invoke(origin, false, false)
    }

    override fun onShowFileChooser(
        webView: WebView?,
        filePathCallback: ValueCallback<Array<Uri>>,
        fileChooserParams: FileChooserParams,
    ): Boolean {
        val mode = fileChooserParams.mode
        if (mode == FileChooserParams.MODE_SAVE) return false
        val pick = filePickFor(fileChooserParams.acceptTypes, multiple = mode == FileChooserParams.MODE_OPEN_MULTIPLE)
        files.pick(pick) { picked -> filePathCallback.onReceiveValue(picked?.toTypedArray()) }
        return true
    }
}

/** Keeps the page on HTTPS (any other address is not loaded), and survives its renderer going away. */
internal class MiniAppWebViewClient(
    private val onGone: () -> Unit,
) : WebViewClient() {
    override fun shouldOverrideUrlLoading(
        view: WebView,
        request: WebResourceRequest,
    ): Boolean = request.url.scheme != HTTPS

    override fun onRenderProcessGone(
        view: WebView,
        detail: RenderProcessGoneDetail?,
    ): Boolean {
        onGone()
        return true
    }
}

private const val HTTPS = "https"
