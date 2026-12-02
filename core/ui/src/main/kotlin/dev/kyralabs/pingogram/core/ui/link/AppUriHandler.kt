package dev.kyralabs.pingogram.core.ui.link

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.TextLinkStyles

// Links open through the app's handler (`:app`'s, which opens Pingogram's own links in the app and removes tracking
// parameters from the others, REQUIREMENTS.md FR-X8) in every window. Compose gives each dialog, sheet and popup
// window a LocalUriHandler of its own, the platform's; a CompositionLocal of ours is inherited by them all. This file
// is the only one that reads LocalUriHandler or builds a LinkAnnotation.Url (detekt PingogramPlatformLinks).

/** The app's link handler, set once at the app's root; null in previews and tests, where the window's opens links. */
val LocalAppUriHandler = staticCompositionLocalOf<UriHandler?> { null }

/**
 * Makes the window's handler where this is called, the app's at its root, the one [content] opens links with in every
 * window ([LocalAppUriHandler]). Once, at the app's root.
 */
@Composable
fun ProvideAppUriHandler(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAppUriHandler provides LocalUriHandler.current, content = content)
}

/** The handler a link opens with: the app's, in whichever window; the window's own where none is set. */
@Composable
fun rememberAppUriHandler(): UriHandler = LocalAppUriHandler.current ?: LocalUriHandler.current

/** The window's own handler, the platform's: only for the app's handler, which falls back on it. */
@Composable
fun rememberPlatformUriHandler(): UriHandler = LocalUriHandler.current

/**
 * Opens a tapped [LinkAnnotation.Url] with [rememberAppUriHandler]; other links are left to their own listeners. A link
 * no app opens does nothing, as a link Compose opens itself does.
 */
@Composable
fun rememberAppLinkListener(): LinkInteractionListener {
    val handler = rememberAppUriHandler()
    return remember(handler) {
        LinkInteractionListener { link ->
            val url = (link as? LinkAnnotation.Url)?.url ?: return@LinkInteractionListener
            try {
                handler.openUri(url)
            } catch (_: IllegalArgumentException) {
                // No app opens it (no browser): nothing else to do.
            }
        }
    }
}

/**
 * The listener of links in text that is edited rather than tapped (a text field's, whose links are only restyled):
 * tapping one does nothing.
 */
val LinksNotTapped = LinkInteractionListener { }

/**
 * A link to [url] in [styles] that opens through [listener] ([rememberAppLinkListener], or the caller's own), never
 * through the window's handler.
 */
fun appLink(
    url: String,
    styles: TextLinkStyles?,
    listener: LinkInteractionListener,
): LinkAnnotation.Url = LinkAnnotation.Url(url, styles, listener)
