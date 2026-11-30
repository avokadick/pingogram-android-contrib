package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.feature.miniapp.bridge.ColorArea
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppAnswer
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppButton
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppEvent
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppRefusals
import dev.kyralabs.pingogram.feature.miniapp.bridge.PageAnswers
import dev.kyralabs.pingogram.feature.miniapp.bridge.RequestAnswers

/**
 * The screen after page event [event] (https://core.telegram.org/api/web-events). Whatever the page waits for is
 * answered: refusals with their documented answer, an invoice unpaid with a snackbar, no location (ADR 0044 point 6).
 * Until the user can decide them in Pingogram's own dialogs, write access and the phone number answer cancelled and
 * custom methods unsupported; data, inline queries and prepared messages do nothing yet. A web link opens only if it
 * is `https` or `http`; a Telegram link is resolved by the view model.
 */
internal fun MiniAppChrome.after(event: MiniAppEvent): PageUpdate =
    when (event) {
        MiniAppEvent.Close -> PageUpdate(this, closes = true)

        MiniAppEvent.Ready -> PageUpdate(copy(isReady = true))

        is MiniAppEvent.Request -> sends(MiniAppEffect.Measure(event.what))

        is MiniAppEvent.OpenPopup -> PageUpdate(if (popup == null) copy(popup = event.popup) else this)

        is MiniAppEvent.SetupMainButton -> PageUpdate(copy(mainButton = event.button.shown()))

        is MiniAppEvent.SetupSecondaryButton -> PageUpdate(withSecondary(event))

        is MiniAppEvent.SetupBackButton -> PageUpdate(copy(showsBackButton = event.isVisible))

        is MiniAppEvent.SetupSettingsButton -> PageUpdate(copy(showsSettingsButton = event.isVisible))

        is MiniAppEvent.SetupClosingBehavior -> PageUpdate(copy(confirmsClosing = event.needsConfirmation))

        is MiniAppEvent.SetColor -> PageUpdate(withColor(event))

        is MiniAppEvent.Haptic -> sends(MiniAppEffect.Haptic(event.feedback))

        is MiniAppEvent.Fullscreen -> fullscreen(event.isFullscreen)

        is MiniAppEvent.OpenInvoice -> refuseInvoice(event.slug)

        is MiniAppEvent.Location -> sends(answer(MiniAppRefusals.locationUnavailable(event.request)))

        is MiniAppEvent.Unsupported -> event.answer?.let { sends(answer(it)) } ?: PageUpdate(this)

        MiniAppEvent.RequestWriteAccess -> sends(answer(RequestAnswers.writeAccessRequested(allowed = false)))

        MiniAppEvent.RequestPhone -> sends(answer(RequestAnswers.phoneRequested(sent = false)))

        is MiniAppEvent.InvokeCustomMethod -> refuseMethod(event.requestId)

        is MiniAppEvent.OpenLink -> openWebLink(event.url)

        MiniAppEvent.Expand,
        is MiniAppEvent.OpenTelegramLink,
        is MiniAppEvent.SendData,
        is MiniAppEvent.SwitchInlineQuery,
        is MiniAppEvent.SendPreparedMessage,
        -> PageUpdate(this)
    }

/** A web address the browser may open, `https` or `http`, goes to the screen; any other scheme does nothing. */
private fun MiniAppChrome.openWebLink(url: String): PageUpdate {
    val web = WEB_SCHEMES.any { url.startsWith(it, ignoreCase = true) }
    return if (web) sends(MiniAppEffect.OpenLink(url)) else PageUpdate(this)
}

private val WEB_SCHEMES = listOf("https://", "http://")

/** A button the page set up, or null where it hides it: not visible, or without text. */
private fun MiniAppButton.shown() = takeIf { it.isVisible && it.text.isNotBlank() }

private fun MiniAppChrome.withSecondary(event: MiniAppEvent.SetupSecondaryButton) =
    copy(secondaryButton = event.button.shown(), secondaryPosition = event.position)

/** An invoice is closed unpaid at once, and a snackbar says why. */
private fun MiniAppChrome.refuseInvoice(slug: String) =
    sends(answer(MiniAppRefusals.invoiceCancelled(slug)), MiniAppEffect.NoPayments)

private fun MiniAppChrome.refuseMethod(requestId: String) =
    sends(answer(RequestAnswers.customMethodInvoked(requestId, result = null, error = UNSUPPORTED)))

private fun MiniAppChrome.withColor(event: MiniAppEvent.SetColor) =
    when (event.area) {
        ColorArea.Header -> copy(headerColor = event.color)
        ColorArea.Background -> copy(backgroundColor = event.color)
        ColorArea.BottomBar -> copy(bottomBarColor = event.color)
    }

/** Full screen on or off; asking for full screen while in it fails, as documented. */
private fun MiniAppChrome.fullscreen(on: Boolean): PageUpdate {
    if (on && isFullscreen) return sends(answer(PageAnswers.fullscreenFailed(alreadyFullscreen = true)))
    return PageUpdate(copy(isFullscreen = on), listOf(answer(PageAnswers.fullscreenChanged(on))))
}

internal fun answer(answer: MiniAppAnswer) = MiniAppEffect.Answer(answer)

/** The screen as it is, with [effects]. */
internal fun MiniAppChrome.sends(vararg effects: MiniAppEffect) = PageUpdate(this, effects.toList())

private const val UNSUPPORTED = "UNSUPPORTED"
