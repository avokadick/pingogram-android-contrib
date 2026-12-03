package dev.kyralabs.pingogram.feature.miniapp.bridge

import dev.kyralabs.pingogram.feature.miniapp.bridge.HapticFeedback.Impact
import dev.kyralabs.pingogram.feature.miniapp.bridge.HapticFeedback.ImpactStyle
import dev.kyralabs.pingogram.feature.miniapp.bridge.HapticFeedback.Notification
import dev.kyralabs.pingogram.feature.miniapp.bridge.HapticFeedback.NotificationType
import kotlinx.collections.immutable.toImmutableList
import org.json.JSONException
import org.json.JSONObject

/**
 * Turns what a Mini App's page posts (`postEvent(eventType, eventData)`, https://core.telegram.org/api/web-events) into
 * a [MiniAppEvent]. Unknown events, malformed JSON and payloads missing a required field are ignored (null): the page
 * is another party's code, so nothing it sends can fail the app.
 */
object MiniAppEventParser {
    fun parse(
        eventType: String,
        eventData: String?,
    ): MiniAppEvent? {
        val parser = PARSERS[eventType] ?: refusal(eventType) ?: return null
        return try {
            parser(payload(eventData))
        } catch (_: JSONException) {
            null
        }
    }

    /** A request in [MiniAppRefusals], answered with its documented failure. */
    private fun refusal(eventType: String): Parser? {
        if (eventType !in MiniAppRefusals) return null
        return { data -> MiniAppEvent.Unsupported(MiniAppRefusals.answer(eventType, data)) }
    }

    /** The payload as an object; `null` or nothing is an empty one. */
    private fun payload(eventData: String?): JSONObject =
        if (eventData.isNullOrBlank() || eventData.trim() == "null") JSONObject() else JSONObject(eventData)
}

private typealias Parser = (JSONObject) -> MiniAppEvent?

private val PARSERS: Map<String, Parser> =
    mapOf(
        "web_app_close" to { _ -> MiniAppEvent.Close },
        "web_app_ready" to { _ -> MiniAppEvent.Ready },
        "web_app_expand" to { _ -> MiniAppEvent.Expand },
        "web_app_request_viewport" to { _ -> MiniAppEvent.Request(Requested.Viewport) },
        "web_app_request_theme" to { _ -> MiniAppEvent.Request(Requested.Theme) },
        "web_app_request_safe_area" to { _ -> MiniAppEvent.Request(Requested.SafeArea) },
        "web_app_request_content_safe_area" to { _ -> MiniAppEvent.Request(Requested.ContentSafeArea) },
        "web_app_open_popup" to { it.popup()?.let(MiniAppEvent::OpenPopup) },
        "web_app_setup_main_button" to { MiniAppEvent.SetupMainButton(it.button()) },
        "web_app_setup_secondary_button" to {
            val position = enumOf(it.optString("position"), SecondaryButtonPosition.Left)
            MiniAppEvent.SetupSecondaryButton(it.button(), position)
        },
        "web_app_setup_back_button" to { MiniAppEvent.SetupBackButton(it.getBoolean("is_visible")) },
        "web_app_setup_settings_button" to { MiniAppEvent.SetupSettingsButton(it.getBoolean("is_visible")) },
        "web_app_setup_closing_behavior" to { MiniAppEvent.SetupClosingBehavior(it.getBoolean("need_confirmation")) },
        "web_app_set_header_color" to { it.headerColor()?.let { MiniAppEvent.SetColor(ColorArea.Header, it) } },
        "web_app_set_background_color" to { it.color(ColorArea.Background) },
        "web_app_set_bottom_bar_color" to { it.color(ColorArea.BottomBar) },
        "web_app_trigger_haptic_feedback" to { it.haptic()?.let(MiniAppEvent::Haptic) },
        "web_app_request_fullscreen" to { _ -> MiniAppEvent.Fullscreen(isFullscreen = true) },
        "web_app_exit_fullscreen" to { _ -> MiniAppEvent.Fullscreen(isFullscreen = false) },
        "web_app_open_link" to { MiniAppEvent.OpenLink(it.getString("url")) },
        "web_app_open_tg_link" to { MiniAppEvent.OpenTelegramLink(it.getString("path_full")) },
        "web_app_data_send" to { MiniAppEvent.SendData(it.getString("data")) },
        "web_app_invoke_custom_method" to {
            val params = it.optJSONObject("params") ?: JSONObject()
            MiniAppEvent.InvokeCustomMethod(it.getString("req_id"), it.getString("method"), params.toString())
        },
        "web_app_request_write_access" to { _ -> MiniAppEvent.RequestWriteAccess },
        "web_app_request_phone" to { _ -> MiniAppEvent.RequestPhone },
        "web_app_switch_inline_query" to {
            val types = it.optJSONArray("chat_types")
            val chatTypes = List(types?.length() ?: 0) { i -> enumOrNull<InlineQueryChatType>(types?.optString(i)) }
            MiniAppEvent.SwitchInlineQuery(it.getString("query"), chatTypes.filterNotNull().toSet())
        },
        "web_app_send_prepared_message" to { MiniAppEvent.SendPreparedMessage(it.getString("id")) },
        "web_app_open_invoice" to { MiniAppEvent.OpenInvoice(it.getString("slug")) },
        "web_app_check_location" to { _ -> MiniAppEvent.Location(request = false) },
        "web_app_request_location" to { _ -> MiniAppEvent.Location(request = true) },
        "web_app_open_location_settings" to { _ -> MiniAppEvent.OpenLocationSettings },
    )

/** The popup, or null where a button is invalid, there are not one to three of them, or there is no message. */
private fun JSONObject.popup(): MiniAppPopup? {
    val array = getJSONArray("buttons")
    val buttons = List(array.length()) { array.getJSONObject(it).popupButton() }.filterNotNull()
    val message = getString("message")
    val valid = message.isNotBlank() && buttons.size == array.length() && buttons.size in 1..MAX_POPUP_BUTTONS
    val title = optString("title").takeIf { it.isNotBlank() }
    return if (valid) MiniAppPopup(title, message, buttons.toImmutableList()) else null
}

/** A popup's button; only ok, close and cancel may leave their text to the app. */
private fun JSONObject.popupButton(): PopupButton? {
    val type = enumOrNull<PopupButtonType>(optString("type", "default"))
    val text = optString("text").takeIf { it.isNotBlank() }
    return type?.takeIf { text != null || it in NAMED_BY_APP }?.let { PopupButton(optString("id"), it, text) }
}

private val NAMED_BY_APP = setOf(PopupButtonType.Ok, PopupButtonType.Close, PopupButtonType.Cancel)
private const val MAX_POPUP_BUTTONS = 3

private fun JSONObject.button() =
    MiniAppButton(
        isVisible = optBoolean("is_visible", false),
        isActive = optBoolean("is_active", true),
        text = optString("text").trim(),
        color = rgbOrNull(optString("color")),
        textColor = rgbOrNull(optString("text_color")),
        isProgressVisible = optBoolean("is_progress_visible", false),
        hasShineEffect = optBoolean("has_shine_effect", false),
    )

private fun JSONObject.headerColor(): PageColor? =
    when (optString("color_key")) {
        "bg_color" -> PageColor.ThemeBackground
        "secondary_bg_color" -> PageColor.ThemeSecondaryBackground
        else -> rgb("color")
    }

private fun JSONObject.rgb(key: String): PageColor? = rgbOrNull(optString(key))?.let(PageColor::Rgb)

private fun JSONObject.color(area: ColorArea) = rgb("color")?.let { MiniAppEvent.SetColor(area, it) }

/** `#rrggbb` (or `#rgb`), as `0xRRGGBB`; anything else is no color. */
private fun rgbOrNull(hex: String): Int? {
    val digits = hex.removePrefix("#")
    val full =
        when {
            !hex.startsWith("#") || digits.any { it.digitToIntOrNull(radix = 16) == null } -> return null
            digits.length == SHORT_HEX -> digits.map { "$it$it" }.joinToString("")
            else -> digits
        }
    return if (full.length == LONG_HEX) full.toInt(radix = 16) else null
}

private const val SHORT_HEX = 3
private const val LONG_HEX = 6

private fun JSONObject.haptic(): HapticFeedback? =
    when (getString("type")) {
        "impact" -> enumOrNull<ImpactStyle>(optString("impact_style"))?.let(::Impact)
        "notification" -> enumOrNull<NotificationType>(optString("notification_type"))?.let(::Notification)
        "selection_change" -> HapticFeedback.SelectionChange
        else -> null
    }

/** The constant named [name] in snake case (`selection_change`, `left`), ignoring case. */
private inline fun <reified E : Enum<E>> enumOrNull(name: String?): E? =
    enumValues<E>().firstOrNull { it.name.equals(name?.replace("_", ""), ignoreCase = true) }

private inline fun <reified E : Enum<E>> enumOf(
    name: String?,
    default: E,
): E = enumOrNull<E>(name) ?: default
