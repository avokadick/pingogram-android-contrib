package dev.kyralabs.pingogram.core.data.repository

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.LinkSubject
import dev.kyralabs.pingogram.core.domain.model.LinkTarget
import dev.kyralabs.pingogram.core.tdlib.TdlibClient
import org.drinkless.tdlib.TdApi

/**
 * Where a link to a bot's Mini App leads (`docs/adr/0044-mini-apps.md`; td_api.tl `internalLinkTypeMainWebApp` and
 * `internalLinkTypeWebApp`), for [TdlibLinkRepository]. Nothing is opened or added here.
 *
 * - The bot, by its username (`searchPublicChat`); someone who is no bot, or nobody, is [LinkTarget.NotFound].
 * - A bot restricted for the user is [LinkTarget.Restricted]: TDLib says to show an error, not to go on.
 * - A bot that can be added to the attachment menu and is not, which TDLib says to add after a disclaimer and the
 *   user's agreement, is [LinkTarget.MiniApp.addsToAttachmentMenu], whether it asks for write access too as
 *   `getAttachmentMenuBot` says: the Mini App screen asks, and adds it only once the user agreed.
 * - A main Mini App's link to a bot without one opens the bot's chat; a named Mini App is looked up (`searchWebApp`),
 *   none of that name being [LinkTarget.NotFound] of [LinkSubject.MiniApp].
 */
internal class MiniAppLinks(
    private val client: TdlibClient,
) {
    /** Where a link of [type] leads: a Mini App's link as found here, any other link [other]. */
    suspend fun resolveOr(
        type: TdApi.InternalLinkType,
        other: () -> LinkTarget,
    ): Outcome<LinkTarget> =
        when (type) {
            is TdApi.InternalLinkTypeMainWebApp -> {
                resolve(type.botUsername, shortName = "", type.startParameter.orEmpty())
            }

            is TdApi.InternalLinkTypeWebApp -> {
                resolve(type.botUsername, type.webAppShortName, type.startParameter.orEmpty())
            }

            else -> {
                Outcome.Success(other())
            }
        }

    /** The Mini App a link names: bot [botUsername]'s [shortName], or its main one where empty. */
    private suspend fun resolve(
        botUsername: String,
        shortName: String,
        startParameter: String,
    ): Outcome<LinkTarget> =
        when (val found = client.request(TdApi.SearchPublicChat(botUsername))) {
            is Outcome.Success -> {
                val bot = botOf(found.value)
                if (bot == null) {
                    Outcome.Success(LinkTarget.NotFound(LinkSubject.Username))
                } else {
                    target(found.value.id, bot, LinkTarget.MiniApp(bot.id, bot.name(), shortName, startParameter))
                }
            }

            is Outcome.Failure -> {
                found.orNotFound(LinkSubject.Username)
            }
        }

    /** The bot whose private chat [chat] is; null for a person, a group or a channel. */
    private suspend fun botOf(chat: TdApi.Chat): TdApi.User? {
        val userId = (chat.type as? TdApi.ChatTypePrivate)?.userId ?: return null
        val user = (client.request(TdApi.GetUser(userId)) as? Outcome.Success)?.value
        return user?.takeIf { it.type is TdApi.UserTypeBot }
    }

    private suspend fun target(
        chatId: Long,
        bot: TdApi.User,
        app: LinkTarget.MiniApp,
    ): Outcome<LinkTarget> {
        val type = bot.type as TdApi.UserTypeBot
        val restriction = bot.restrictionInfo?.restrictionReason.orEmpty()
        val toAddToMenu = type.canBeAddedToAttachmentMenu && !bot.addedToAttachmentMenu
        return when {
            restriction.isNotEmpty() -> Outcome.Success(LinkTarget.Restricted(restriction))
            toAddToMenu -> toAdd(app, chatId, type)
            else -> found(app, chatId, type)
        }
    }

    /** [app] of a bot to add to the attachment menu, with what adding it asks (`getAttachmentMenuBot`). */
    private suspend fun toAdd(
        app: LinkTarget.MiniApp,
        chatId: Long,
        type: TdApi.UserTypeBot,
    ): Outcome<LinkTarget> =
        when (val menu = client.request(TdApi.GetAttachmentMenuBot(app.botUserId))) {
            is Outcome.Success -> {
                val asks = menu.value.requestWriteAccess
                found(app.copy(addsToAttachmentMenu = true, requestsWriteAccess = asks), chatId, type)
            }

            is Outcome.Failure -> {
                menu
            }
        }

    /** A named [app] as `searchWebApp` finds it; a main one where the bot has one, else the bot's chat [chatId]. */
    private suspend fun found(
        app: LinkTarget.MiniApp,
        chatId: Long,
        type: TdApi.UserTypeBot,
    ): Outcome<LinkTarget> =
        when {
            app.shortName.isNotEmpty() -> named(app)
            type.hasMainWebApp -> Outcome.Success(app)
            else -> Outcome.Success(LinkTarget.Chat(chatId))
        }

    private suspend fun named(app: LinkTarget.MiniApp): Outcome<LinkTarget> =
        when (val found = client.request(TdApi.SearchWebApp(app.botUserId, app.shortName))) {
            is Outcome.Success -> {
                val asks = app.requestsWriteAccess || found.value.requestWriteAccess
                Outcome.Success(app.copy(requestsWriteAccess = asks))
            }

            is Outcome.Failure -> {
                found.orNotFound(LinkSubject.MiniApp)
            }
        }

    private fun TdApi.User.name() = listOf(firstName, lastName).filterNot { it.isNullOrBlank() }.joinToString(" ")
}
