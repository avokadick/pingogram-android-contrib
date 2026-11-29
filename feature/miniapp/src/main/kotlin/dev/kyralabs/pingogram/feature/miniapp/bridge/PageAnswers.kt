package dev.kyralabs.pingogram.feature.miniapp.bridge

/** What the app tells a Mini App's page about the screen around it: presses, its size and its state. */
object PageAnswers {
    fun buttonPressed(button: PageButton) = MiniAppAnswer(button.pressedEvent)

    fun visibilityChanged(isVisible: Boolean) = MiniAppAnswer("visibility_changed", mapOf("is_visible" to isVisible))

    /** The [height] the page can draw in, in CSS pixels, without the bottom bar. */
    fun viewportChanged(
        height: Int,
        isStateStable: Boolean,
        isExpanded: Boolean = true,
    ) = MiniAppAnswer(
        "viewport_changed",
        mapOf("height" to height, "is_state_stable" to isStateStable, "is_expanded" to isExpanded),
    )

    /** The system's safe area, or with [content] the area the app's own bars leave the page. */
    fun safeAreaChanged(
        insets: MiniAppInsets,
        content: Boolean = false,
    ) = MiniAppAnswer(
        if (content) "content_safe_area_changed" else "safe_area_changed",
        with(insets) { mapOf("top" to top, "bottom" to bottom, "left" to left, "right" to right) },
    )

    /** The button pressed, by its id; null when the popup was dismissed. */
    fun popupClosed(buttonId: String?) = MiniAppAnswer("popup_closed", mapOf("button_id" to buttonId))

    fun fullscreenChanged(isFullscreen: Boolean) =
        MiniAppAnswer("fullscreen_changed", mapOf("is_fullscreen" to isFullscreen))

    fun fullscreenFailed(alreadyFullscreen: Boolean): MiniAppAnswer {
        val error = if (alreadyFullscreen) "ALREADY_FULLSCREEN" else UNSUPPORTED
        return MiniAppAnswer("fullscreen_failed", mapOf("error" to error))
    }
}

/** The buttons the app draws for a page, each with the event its press sends. */
enum class PageButton(
    val pressedEvent: String,
) {
    Main("main_button_pressed"),
    Secondary("secondary_button_pressed"),
    Back("back_button_pressed"),
    Settings("settings_button_pressed"),
}

internal const val UNSUPPORTED = "UNSUPPORTED"
