package dev.kyralabs.pingogram.feature.miniapp.bridge

import kotlinx.collections.immutable.ImmutableList

/**
 * What a Mini App's page asks of the app through `TelegramWebviewProxy.postEvent`
 * (https://core.telegram.org/api/web-events), parsed by [MiniAppEventParser]. Requests the app refuses are
 * [Unsupported], with the documented failure answer (`docs/adr/0044-mini-apps.md` point 6).
 */
sealed interface MiniAppEvent {
    /** `web_app_close`. */
    data object Close : MiniAppEvent

    /** `web_app_ready`: the page is drawn. */
    data object Ready : MiniAppEvent

    /** `web_app_expand`. */
    data object Expand : MiniAppEvent

    /** `web_app_request_viewport`, `web_app_request_theme`, `web_app_request_safe_area`, `…_content_safe_area`. */
    data class Request(
        val what: Requested,
    ) : MiniAppEvent

    /** `web_app_open_popup`: at most three buttons. */
    data class OpenPopup(
        val popup: MiniAppPopup,
    ) : MiniAppEvent

    /** `web_app_setup_main_button`. */
    data class SetupMainButton(
        val button: MiniAppButton,
    ) : MiniAppEvent

    /** `web_app_setup_secondary_button`, placed at [position] beside the main button. */
    data class SetupSecondaryButton(
        val button: MiniAppButton,
        val position: SecondaryButtonPosition,
    ) : MiniAppEvent

    /** `web_app_setup_back_button`. */
    data class SetupBackButton(
        val isVisible: Boolean,
    ) : MiniAppEvent

    /** `web_app_setup_settings_button`: the top bar's menu shows the bot's settings. */
    data class SetupSettingsButton(
        val isVisible: Boolean,
    ) : MiniAppEvent

    /** `web_app_setup_closing_behavior`: ask before closing. */
    data class SetupClosingBehavior(
        val needsConfirmation: Boolean,
    ) : MiniAppEvent

    /** `web_app_set_header_color`, `web_app_set_background_color`, `web_app_set_bottom_bar_color` (ADR 0041: data). */
    data class SetColor(
        val area: ColorArea,
        val color: PageColor,
    ) : MiniAppEvent

    /** `web_app_trigger_haptic_feedback`. */
    data class Haptic(
        val feedback: HapticFeedback,
    ) : MiniAppEvent

    /** `web_app_request_fullscreen` ([isFullscreen]) and `web_app_exit_fullscreen`. */
    data class Fullscreen(
        val isFullscreen: Boolean,
    ) : MiniAppEvent

    /** `web_app_open_link`: opens in the browser only after a tap in the page. */
    data class OpenLink(
        val url: String,
    ) : MiniAppEvent {
        override fun toString() = "OpenLink(…)"
    }

    /** `web_app_open_tg_link`: `https://t.me` + [pathFull], the Mini App kept open. */
    data class OpenTelegramLink(
        val pathFull: String,
    ) : MiniAppEvent {
        override fun toString() = "OpenTelegramLink(…)"
    }

    /** `web_app_data_send`: a keyboard button's Mini App's one answer, then it closes. */
    data class SendData(
        val data: String,
    ) : MiniAppEvent {
        override fun toString() = "SendData(…)"
    }

    /** `web_app_invoke_custom_method`: [params] is the page's JSON, passed to Telegram as it is. */
    data class InvokeCustomMethod(
        val requestId: String,
        val method: String,
        val params: String,
    ) : MiniAppEvent {
        override fun toString() = "InvokeCustomMethod($requestId, $method, …)"
    }

    /** `web_app_request_write_access`. */
    data object RequestWriteAccess : MiniAppEvent

    /** `web_app_request_phone`. */
    data object RequestPhone : MiniAppEvent

    /** `web_app_switch_inline_query`: [chatTypes] empty means the current chat. */
    data class SwitchInlineQuery(
        val query: String,
        val chatTypes: Set<InlineQueryChatType>,
    ) : MiniAppEvent {
        override fun toString() = "SwitchInlineQuery(…, $chatTypes)"
    }

    /** `web_app_send_prepared_message`. */
    data class SendPreparedMessage(
        val id: String,
    ) : MiniAppEvent

    /** `web_app_open_invoice`: answered unpaid at once, Pingogram takes no payments. */
    data class OpenInvoice(
        val slug: String,
    ) : MiniAppEvent

    /** `web_app_check_location`, `web_app_request_location`. */
    data class Location(
        val request: Boolean,
    ) : MiniAppEvent

    /** `web_app_open_location_settings`: the page asks to change the user's location answer for its bot. */
    data object OpenLocationSettings : MiniAppEvent

    /** A request in [MiniAppRefusals], answered at once with [answer] where the page waits for one. */
    data class Unsupported(
        val answer: MiniAppAnswer?,
    ) : MiniAppEvent
}

/** What a [MiniAppEvent.Request] asks for. */
enum class Requested { Viewport, Theme, SafeArea, ContentSafeArea }

/** A popup the page asks for (`web_app_open_popup`). */
data class MiniAppPopup(
    val title: String?,
    val message: String,
    val buttons: ImmutableList<PopupButton>,
)

/** One of a popup's buttons: [text] is null for [PopupButtonType.Ok], `Close` and `Cancel`, named by the app. */
data class PopupButton(
    val id: String,
    val type: PopupButtonType,
    val text: String?,
)

enum class PopupButtonType { Ok, Close, Cancel, Default, Destructive }

/**
 * The main or secondary button as the page sets it up; [text] blank hides it. [color] and [textColor] are the page's
 * (RGB), null for the app's.
 */
data class MiniAppButton(
    val isVisible: Boolean,
    val isActive: Boolean,
    val text: String,
    val color: Int?,
    val textColor: Int?,
    val isProgressVisible: Boolean,
    val hasShineEffect: Boolean,
)

enum class SecondaryButtonPosition { Left, Right, Top, Bottom }

enum class ColorArea { Header, Background, BottomBar }

/** A color the page sets: its own [Rgb], or one of the theme's it names. */
sealed interface PageColor {
    data class Rgb(
        val rgb: Int,
    ) : PageColor

    data object ThemeBackground : PageColor

    data object ThemeSecondaryBackground : PageColor
}

sealed interface HapticFeedback {
    data class Impact(
        val style: ImpactStyle,
    ) : HapticFeedback

    data class Notification(
        val type: NotificationType,
    ) : HapticFeedback

    data object SelectionChange : HapticFeedback

    enum class ImpactStyle { Light, Medium, Heavy, Rigid, Soft }

    enum class NotificationType { Error, Success, Warning }
}

enum class InlineQueryChatType { Users, Bots, Groups, Channels }
