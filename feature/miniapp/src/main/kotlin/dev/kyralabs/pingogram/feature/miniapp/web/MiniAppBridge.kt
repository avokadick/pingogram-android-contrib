package dev.kyralabs.pingogram.feature.miniapp.web

import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import dev.kyralabs.pingogram.core.domain.model.MiniAppUrl
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppAnswer
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppEvent
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppEventParser
import org.json.JSONException
import org.json.JSONObject

/**
 * The page's side of the bridge (`docs/adr/0044-mini-apps.md` point 5, https://core.telegram.org/api/web-events):
 * `window.TelegramWebviewProxy.postEvent`, which Telegram's script looks for by that name, is defined by a
 * document-start script before the page's own scripts run, and forwards each event to a web message listener, which
 * knows the sender's origin and frame. Never `addJavascriptInterface`, which tells neither.
 */
internal object MiniAppBridge {
    /** Whether this WebView can host the bridge: without both features, Mini Apps do not open. */
    fun isSupported(): Boolean =
        WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) &&
            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)

    /**
     * Installs the bridge on [webView] for the page at [url], before it loads; [onEvent] gets what the page posts.
     * False, and nothing installed, where [isSupported] is not.
     */
    fun install(
        webView: WebView,
        url: MiniAppUrl,
        onEvent: (MiniAppEvent) -> Unit,
    ): Boolean {
        if (!isSupported()) return false
        val rules = MiniAppOrigins.rules(url)
        // Each call sits in its own feature check, as lint's RequiresFeature reads them.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            WebViewCompat.addWebMessageListener(webView, LISTENER, rules) { _, message, sourceOrigin, isMainFrame, _ ->
                val fromPage = MiniAppOrigins.accepts(url, sourceOrigin.toString(), isMainFrame)
                if (fromPage) message.data?.let(::event)?.let(onEvent)
            }
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(webView, SCRIPT, rules)
        }
        return true
    }

    /** Hands [answer] to the page. */
    fun send(
        webView: WebView,
        answer: MiniAppAnswer,
    ) = webView.evaluateJavascript(answer.script(), null)

    /**
     * The event in a message the script posted (`{"eventType": …, "eventData": …}`), its data `null` or the page's
     * JSON; null when it is not one.
     */
    fun event(message: String): MiniAppEvent? =
        try {
            val json = JSONObject(message)
            MiniAppEventParser.parse(json.getString("eventType"), json.optString("eventData"))
        } catch (_: JSONException) {
            null
        }

    /** The listener's name on the page: the script's only way out. */
    const val LISTENER = "pingogramMiniAppBridge"

    /** Defines the proxy the page's Telegram script posts to, before any of the page's scripts run. */
    val SCRIPT =
        """
        (function () {
          var bridge = window.$LISTENER;
          if (!bridge) return;
          window.TelegramWebviewProxy = Object.freeze({
            postEvent: function (eventType, eventData) {
              bridge.postMessage(JSON.stringify({
                eventType: String(eventType),
                eventData: eventData === undefined || eventData === null ? null : String(eventData)
              }));
            }
          });
        })();
        """.trimIndent()
}
