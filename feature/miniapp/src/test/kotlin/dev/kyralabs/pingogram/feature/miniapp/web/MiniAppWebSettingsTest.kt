package dev.kyralabs.pingogram.feature.miniapp.web

import android.net.Uri
import android.webkit.PermissionRequest
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** A Mini App's WebView: what it allows, and what it refuses the page. */
@RunWith(RobolectricTestRunner::class)
class MiniAppWebSettingsTest {
    private var gone = false
    private val webView = WebView(RuntimeEnvironment.getApplication()).also { configureForMiniApp(it) { gone = true } }

    @Test
    fun `JavaScript and storage on, files, content, location and mixed content off`() {
        val settings = webView.settings

        assertTrue(settings.javaScriptEnabled)
        assertTrue(settings.domStorageEnabled)
        assertFalse(settings.allowFileAccess)
        assertFalse(settings.allowContentAccess)
        assertEquals(WebSettings.MIXED_CONTENT_NEVER_ALLOW, settings.mixedContentMode)
    }

    @Test
    fun `the camera, microphone and location are refused the page`() {
        val request = Request()
        var allowed: Boolean? = null

        MiniAppChromeClient().onPermissionRequest(request)
        MiniAppChromeClient().onGeolocationPermissionsShowPrompt(ORIGIN) { _, allow, _ -> allowed = allow }

        assertTrue(request.denied)
        assertEquals(false, allowed)
    }

    @Test
    fun `the page stays on HTTPS`() {
        val client = MiniAppWebViewClient(onGone = {})

        assertFalse(client.shouldOverrideUrlLoading(webView, navigation("https://example.org/next")))
        assertTrue(client.shouldOverrideUrlLoading(webView, navigation("http://example.org/next")))
        assertTrue(client.shouldOverrideUrlLoading(webView, navigation("intent://scan/#Intent;end")))
    }

    @Test
    fun `a renderer that went away is the screen's to drop, not a crash`() {
        val handled = MiniAppWebViewClient { gone = true }.onRenderProcessGone(webView, detail = null)

        assertTrue(handled)
        assertTrue(gone)
    }

    private fun navigation(url: String) =
        object : WebResourceRequest {
            override fun getUrl(): Uri = Uri.parse(url)

            override fun isForMainFrame() = true

            override fun isRedirect() = false

            override fun hasGesture() = true

            override fun getMethod() = "GET"

            override fun getRequestHeaders() = emptyMap<String, String>()
        }

    private class Request : PermissionRequest() {
        var denied = false

        override fun getOrigin(): Uri = Uri.parse(ORIGIN)

        override fun getResources() = arrayOf(RESOURCE_VIDEO_CAPTURE)

        override fun grant(resources: Array<out String>?) = Unit

        override fun deny() {
            denied = true
        }
    }

    private companion object {
        const val ORIGIN = "https://example.org"
    }
}
