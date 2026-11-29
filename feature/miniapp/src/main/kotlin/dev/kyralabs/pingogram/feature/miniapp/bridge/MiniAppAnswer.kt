package dev.kyralabs.pingogram.feature.miniapp.bridge

import org.json.JSONObject

/**
 * An event the app sends a Mini App's page (`window.Telegram.WebView.receiveEvent`,
 * https://core.telegram.org/api/web-events): [eventType] with [fields] as a JSON object (a null value is left out), or
 * no data at all. Built by [PageAnswers], [RequestAnswers] and [MiniAppRefusals].
 */
class MiniAppAnswer(
    val eventType: String,
    fields: Map<String, Any?>? = null,
) {
    /** The JSON the page receives: the object, or `null`. */
    val json: String = fields?.let { map -> JSONObject().apply { map.forEach { (k, v) -> put(k, v) } } }.toString()

    /** The script that hands it to the page, every value escaped as JSON. */
    fun script(): String = "window.Telegram.WebView.receiveEvent(${JSONObject.quote(eventType)}, $json);"

    override fun equals(other: Any?) = other is MiniAppAnswer && other.eventType == eventType && other.json == json

    override fun hashCode() = 31 * eventType.hashCode() + json.hashCode()

    // The data may carry what the user typed into the page.
    override fun toString() = "MiniAppAnswer($eventType)"
}
