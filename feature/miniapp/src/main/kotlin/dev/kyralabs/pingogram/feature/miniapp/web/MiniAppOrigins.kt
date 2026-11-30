package dev.kyralabs.pingogram.feature.miniapp.web

import dev.kyralabs.pingogram.core.domain.model.MiniAppUrl
import java.net.URI
import java.net.URISyntaxException

/**
 * Which pages the bridge listens to (`docs/adr/0044-mini-apps.md` point 5): the main frame only, over HTTPS, and only
 * the launch address's origin where Telegram requires the same origin.
 */
internal object MiniAppOrigins {
    /** Every origin: the listener itself keeps to [accepts]. */
    private const val ANY = "*"

    /** The origin rules the bridge is installed for: the launch's origin where it must be the same, else any. */
    fun rules(url: MiniAppUrl): Set<String> = setOf(if (url.requireSameOrigin) origin(url.url) ?: ANY else ANY)

    /** Whether a message from [sourceOrigin], in the main frame or not ([isMainFrame]), comes from the page itself. */
    fun accepts(
        url: MiniAppUrl,
        sourceOrigin: String,
        isMainFrame: Boolean,
    ): Boolean {
        val source = origin(sourceOrigin) ?: return false
        return isMainFrame && source.startsWith(HTTPS) && (!url.requireSameOrigin || source == origin(url.url))
    }

    /** `scheme://host[:port]` of [address], lowercase; null where it has none. */
    private fun origin(address: String): String? =
        try {
            val uri = URI(address)
            val port = if (uri.port == -1) "" else ":${uri.port}"
            if (uri.scheme == null || uri.host == null) null else "${uri.scheme}://${uri.host}$port".lowercase()
        } catch (_: URISyntaxException) {
            null
        }

    private const val HTTPS = "https://"
}
