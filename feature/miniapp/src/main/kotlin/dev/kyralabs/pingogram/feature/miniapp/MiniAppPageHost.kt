package dev.kyralabs.pingogram.feature.miniapp

import android.os.SystemClock
import android.webkit.WebView
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import dev.kyralabs.pingogram.core.domain.model.LinkTarget
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppAnswer
import dev.kyralabs.pingogram.feature.miniapp.bridge.Requested
import dev.kyralabs.pingogram.feature.miniapp.web.MiniAppBridge

/** The page the route shows: its WebView once made, the height it draws in, and when the user last tapped in it. */
@Stable
internal class MiniAppPageHost {
    var webView: WebView? by mutableStateOf(null)
    var height by mutableIntStateOf(0)
    var lastTap by mutableLongStateOf(NEVER)

    /** Hands [answer] to the page, once there is one. */
    fun send(answer: MiniAppAnswer) {
        webView?.let { MiniAppBridge.send(it, answer) }
    }

    fun reload() {
        webView?.reload()
    }
}

/** What the route does for the view model's effects besides talking to the page ([handle]). */
internal class MiniAppRouteActions(
    val close: () -> Unit,
    val openTarget: (LinkTarget) -> Unit,
    val openLink: (String) -> Unit,
    val haptic: (HapticFeedbackType) -> Unit,
    /**
     * The snackbar of [MiniAppEffect.NoPayments], [MiniAppEffect.LinkUnavailable], [MiniAppEffect.NoInlineMode],
     * [MiniAppEffect.LocationOff], [MiniAppEffect.NoLocationFix], [MiniAppEffect.Failed],
     * [MiniAppEffect.PreparedMessageUnsupported] or [MiniAppEffect.PreparedMessageFailed].
     */
    val snackbar: (MiniAppEffect) -> Unit,
    /**
     * The screen of [MiniAppEffect.SwitchInline], which the Mini App leaves for, or of
     * [MiniAppEffect.OpenPreparedMessage], whose sheet opens above it.
     */
    val openScreen: (MiniAppEffect) -> Unit,
)

/**
 * Does [effect]: an answer handed to the page, or what it asked [measure]d; a haptic; a snackbar; a Telegram link's
 * target opened; a web link opened only within a second of the user's tap in the page ([isUserLink]); closing.
 */
internal fun MiniAppPageHost.handle(
    effect: MiniAppEffect,
    measure: (Requested) -> MiniAppAnswer,
    actions: MiniAppRouteActions,
) = when (effect) {
    MiniAppEffect.Close -> actions.close()

    is MiniAppEffect.Answer -> send(effect.answer)

    is MiniAppEffect.Measure -> send(measure(effect.what))

    is MiniAppEffect.Haptic -> actions.haptic(effect.feedback.type())

    MiniAppEffect.NoPayments,
    MiniAppEffect.LinkUnavailable,
    MiniAppEffect.NoInlineMode,
    MiniAppEffect.LocationOff,
    MiniAppEffect.NoLocationFix,
    is MiniAppEffect.Failed,
    MiniAppEffect.PreparedMessageUnsupported,
    is MiniAppEffect.PreparedMessageFailed,
    -> actions.snackbar(effect)

    is MiniAppEffect.SwitchInline,
    is MiniAppEffect.OpenPreparedMessage,
    -> actions.openScreen(effect)

    is MiniAppEffect.OpenLink -> openIfTapped(effect.url, actions.openLink)

    is MiniAppEffect.OpenTarget -> actions.openTarget(effect.target)
}

/** Opens [url] only if the user just tapped in the page; a page cannot open the browser on its own. */
private fun MiniAppPageHost.openIfTapped(
    url: String,
    open: (String) -> Unit,
) {
    if (isUserLink(lastTap, SystemClock.uptimeMillis())) open(url)
}

/**
 * Whether a link the page opens at [now] follows the user's tap in it at [lastTap] (uptime milliseconds) closely enough
 * to be theirs: within a second, as Telegram allows `web_app_open_link` only right after a user's gesture.
 */
internal fun isUserLink(
    lastTap: Long,
    now: Long,
): Boolean = lastTap != NEVER && now - lastTap in 0..USER_LINK_MILLIS

private const val NEVER = -1L
private const val USER_LINK_MILLIS = 1_000L
