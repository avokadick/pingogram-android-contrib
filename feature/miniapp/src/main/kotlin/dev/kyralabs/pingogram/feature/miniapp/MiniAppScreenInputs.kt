package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.feature.miniapp.bridge.PageAnswers
import dev.kyralabs.pingogram.feature.miniapp.bridge.PageButton

/**
 * The screen after the system back press (`docs/adr/0044-mini-apps.md` point 4): a popup closes first, then the
 * question whether to close; the page gets it while it shows its back button; else closing asks first where the page
 * asked for that, or closes.
 */
internal fun MiniAppChrome.afterBack(): PageUpdate =
    when {
        popup != null -> afterPopupClosed(buttonId = null)
        asksToClose -> PageUpdate(copy(asksToClose = false))
        showsBackButton -> sends(answer(PageAnswers.buttonPressed(PageButton.Back)))
        else -> afterCloseRequest()
    }

/** The user closes the Mini App: where the page asked for it, the question whether to close shows first. */
internal fun MiniAppChrome.afterCloseRequest(): PageUpdate =
    if (confirmsClosing && !asksToClose) PageUpdate(copy(asksToClose = true)) else PageUpdate(this, closes = true)

/** [button] pressed: the page hears of it only while the button shows, and the main and secondary while active. */
internal fun MiniAppChrome.afterPress(button: PageButton): PageUpdate {
    val pressable =
        when (button) {
            PageButton.Main -> mainButton?.isActive == true
            PageButton.Secondary -> secondaryButton?.isActive == true
            PageButton.Back -> showsBackButton
            PageButton.Settings -> showsSettingsButton
        }
    return if (pressable) sends(answer(PageAnswers.buttonPressed(button))) else PageUpdate(this)
}

/** The popup closed by its button [buttonId], or dismissed (null). */
internal fun MiniAppChrome.afterPopupClosed(buttonId: String?): PageUpdate {
    if (popup == null) return PageUpdate(this)
    return PageUpdate(copy(popup = null), listOf(answer(PageAnswers.popupClosed(buttonId))))
}
