package dev.kyralabs.pingogram.feature.miniapp.web

import android.content.Intent
import android.net.Uri
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient.FileChooserParams
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** A Mini App's WebView: what it allows, and what it refuses the page. */
@RunWith(RobolectricTestRunner::class)
class MiniAppWebSettingsTest {
    private var gone = false
    private val picks = mutableListOf<FilePick>()
    private var answer: ((List<Uri>?) -> Unit)? = null
    private val files =
        MiniAppFiles { pick, onPicked ->
            picks += pick
            answer = onPicked
        }
    private val webView =
        WebView(RuntimeEnvironment.getApplication()).also { configureForMiniApp(it, files) { gone = true } }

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

        MiniAppChromeClient(files).onPermissionRequest(request)
        MiniAppChromeClient(files).onGeolocationPermissionsShowPrompt(ORIGIN) { _, allow, _ -> allowed = allow }

        assertTrue(request.denied)
        assertEquals(false, allowed)
    }

    @Test
    fun `a file input opens the picker for its types, and only the files picked reach the page`() {
        val received = mutableListOf<List<Uri>?>()
        val photo = Uri.parse("content://media/picker/0/photo/1")

        val handled =
            MiniAppChromeClient(files).onShowFileChooser(
                webView,
                { received += it?.toList() },
                Chooser(FileChooserParams.MODE_OPEN_MULTIPLE, "image/*"),
            )
        answer?.invoke(listOf(photo))

        assertTrue(handled)
        assertEquals(listOf(FilePick.Media(MediaKind.Images, multiple = true)), picks)
        assertEquals(listOf(listOf(photo)), received)
    }

    @Test
    fun `a pick the user cancels tells the page there is no file`() {
        var received: Array<Uri>? = arrayOf()

        MiniAppChromeClient(files).onShowFileChooser(webView, { received = it }, Chooser(FileChooserParams.MODE_OPEN))
        answer?.invoke(null)

        assertEquals(listOf(FilePick.Documents(listOf("*/*"), multiple = false)), picks)
        assertNull(received)
    }

    @Test
    fun `a save dialog is not offered`() {
        val handled =
            MiniAppChromeClient(files).onShowFileChooser(webView, {}, Chooser(FileChooserParams.MODE_SAVE))

        assertFalse(handled)
        assertTrue(picks.isEmpty())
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

    private class Chooser(
        private val chooserMode: Int,
        private vararg val accept: String,
    ) : FileChooserParams() {
        override fun getMode() = chooserMode

        override fun getAcceptTypes() = arrayOf(*accept)

        override fun isCaptureEnabled() = false

        override fun getTitle(): CharSequence? = null

        override fun getFilenameHint(): String? = null

        override fun createIntent(): Intent = Intent()
    }

    private companion object {
        const val ORIGIN = "https://example.org"
    }
}
