package dev.kyralabs.pingogram.feature.miniapp.bridge

import dev.kyralabs.pingogram.core.domain.model.MiniAppTheme
import org.json.JSONObject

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

    /**
     * The app's colors ([theme]), in answer to `web_app_request_theme` and whenever they change: `theme_params` with
     * the 15 fields of https://core.telegram.org/bots/webapps#themeparams, each `#rrggbb`, as TDLib's
     * `themeParameters` has them.
     */
    fun themeChanged(theme: MiniAppTheme) =
        with(theme) {
            val params =
                mapOf(
                    "bg_color" to background,
                    "text_color" to text,
                    "hint_color" to hint,
                    "link_color" to link,
                    "button_color" to button,
                    "button_text_color" to buttonText,
                    "secondary_bg_color" to secondaryBackground,
                    "header_bg_color" to headerBackground,
                    "bottom_bar_bg_color" to bottomBarBackground,
                    "accent_text_color" to accentText,
                    "section_bg_color" to sectionBackground,
                    "section_header_text_color" to sectionHeaderText,
                    "section_separator_color" to sectionSeparator,
                    "subtitle_text_color" to subtitleText,
                    "destructive_text_color" to destructiveText,
                ).mapValues { (_, argb) -> "#%06x".format(argb and RGB) }
            MiniAppAnswer("theme_changed", mapOf("theme_params" to JSONObject(params)))
        }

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

/** `#rrggbb` has no alpha. */
private const val RGB = 0xFFFFFF
