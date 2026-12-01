package dev.kyralabs.pingogram.core.domain.repository

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.FoundMiniApp
import dev.kyralabs.pingogram.core.domain.model.MainMiniApp
import dev.kyralabs.pingogram.core.domain.model.MessageTopic
import dev.kyralabs.pingogram.core.domain.model.MiniAppLaunch
import dev.kyralabs.pingogram.core.domain.model.MiniAppOptions
import dev.kyralabs.pingogram.core.domain.model.MiniAppUrl
import dev.kyralabs.pingogram.core.domain.model.ReplyTarget
import kotlinx.coroutines.flow.Flow

/**
 * Bots' Mini Apps (`REQUIREMENTS.md` FR-X30, `docs/adr/0044-mini-apps.md`): the address each entry point opens, the
 * launch TDLib keeps alive until it closes, and the one answer a keyboard button's Mini App may send. Every call comes
 * from the user's tap; nothing here opens a page.
 */
interface MiniAppRepository {
    /**
     * Opens bot [botUserId]'s Mini App at [url] from an inline keyboard button or the bot's menu button in chat
     * [chatId] (td_api.tl `openWebApp`), in [topic] and replying to [replyTo] where the page sends a message; TDLib
     * keeps the launch alive until [close]. Not in secret chats.
     */
    suspend fun open(
        chatId: Long,
        botUserId: Long,
        url: String,
        options: MiniAppOptions,
        topic: MessageTopic? = null,
        replyTo: ReplyTarget? = null,
    ): Outcome<MiniAppLaunch>

    /** Ends launch [launchId] (td_api.tl `closeWebApp`); every launch is closed, whatever closed its screen. */
    suspend fun close(launchId: Long): Outcome<Unit>

    /** The launches whose page sent its message, which must close now (td_api.tl `updateWebAppMessageSent`). */
    val messageSent: Flow<Long>

    /**
     * The address of bot [botUserId]'s Mini App at [url] opened from a reply keyboard button or an inline results'
     * button (td_api.tl `getWebAppUrl`).
     */
    suspend fun url(
        botUserId: Long,
        url: String,
        options: MiniAppOptions,
    ): Outcome<MiniAppUrl>

    /**
     * Sends [data] to bot [botUserId] as the answer of the reply keyboard button [buttonText] that opened its Mini App
     * (td_api.tl `sendWebAppData`), which Telegram shows in the chat.
     */
    suspend fun sendData(
        botUserId: Long,
        buttonText: String,
        data: String,
    ): Outcome<Unit>

    /**
     * The answer of bot [botUserId]'s backend to its Mini App's custom [method] with [parameters] (both the page's, the
     * parameters JSON), through Telegram (td_api.tl `sendWebAppCustomRequest`): the result's JSON.
     */
    suspend fun customRequest(
        botUserId: Long,
        method: String,
        parameters: String,
    ): Outcome<String>

    /**
     * Bot [botUserId]'s main Mini App opened in chat [chatId] (its profile's "Open app", a `?startapp` link with
     * [startParameter]) (td_api.tl `getMainWebApp`).
     */
    suspend fun mainApp(
        chatId: Long,
        botUserId: Long,
        options: MiniAppOptions,
        startParameter: String = "",
    ): Outcome<MainMiniApp>

    /** Bot [botUserId]'s Mini App named [shortName] in a `t.me/bot/app` link, or null without one (`searchWebApp`). */
    suspend fun search(
        botUserId: Long,
        shortName: String,
    ): Outcome<FoundMiniApp?>

    /**
     * The address of the Mini App a `t.me/bot/app` link names, opened in chat [chatId] with [startParameter], allowing
     * the bot to send messages where the user ticked [allowWriteAccess] (td_api.tl `getWebAppLinkUrl`).
     */
    suspend fun linkUrl(
        chatId: Long,
        botUserId: Long,
        shortName: String,
        options: MiniAppOptions,
        startParameter: String = "",
        allowWriteAccess: Boolean = false,
    ): Outcome<MiniAppUrl>

    /**
     * Adds bot [botUserId] to the account's attachment menu, letting it send messages where the user ticked
     * [allowWriteAccess] (td_api.tl `toggleBotIsAddedToAttachmentMenu`): what TDLib asks before opening a link to such
     * a bot, once the user agreed. Telegram's apps show the menu; Pingogram has none.
     */
    suspend fun addToAttachmentMenu(
        botUserId: Long,
        allowWriteAccess: Boolean,
    ): Outcome<Unit>

    /**
     * Bot [botUserId]'s permission to send the user messages, when its Mini App asked (`web_app_request_write_access`).
     * Without [allow], whether it already has it (td_api.tl `canBotSendMessages`): a failure where it has not, or the
     * check failed. With [allow], gives it (`allowBotToSendMessages`): only after the user's "Allow" in Pingogram's own
     * dialog.
     */
    suspend fun writeAccess(
        botUserId: Long,
        allow: Boolean,
    ): Outcome<Unit>
}
