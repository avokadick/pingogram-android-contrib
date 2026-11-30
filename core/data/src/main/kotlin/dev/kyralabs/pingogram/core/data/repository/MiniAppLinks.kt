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
 * - A bot that can be added to the attachment menu and is not, which TDLib says to add after a disclaimer, is
 *   [LinkTarget.Unsupported] until Pingogram does that.
 * - A main Mini App's link to a bot without one opens the bot's chat; a named Mini App is looked up (`searchWebApp`),
 *   none of that name being [LinkTarget.NotFound] of [LinkSubject.MiniApp].
 */
internal class MiniAppLinks(
    private val client: TdlibClient,
) {
    /** Where [link] of [type] leads: a Mini App's link as found here, any other link [other]. */
    suspend fun resolveOr(
        link: String,
        type: TdApi.InternalLinkType,
        other: () -> LinkTarget,
    ): Outcome<LinkTarget> =
        when (type) {
            is TdApi.InternalLinkTypeMainWebApp -> {
                resolve(link, type.botUsername, shortName = "", type.startParameter.orEmpty())
            }

            is TdApi.InternalLinkTypeWebApp -> {
                resolve(link, type.botUsername, type.webAppShortName, type.startParameter.orEmpty())
            }

            else -> {
                Outcome.Success(other())
            }
        }

    /** The Mini App [link] names: bot [botUsername]'s [shortName], or its main one where empty. */
    private suspend fun resolve(
        link: String,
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
                    target(link, found.value.id, bot, LinkTarget.MiniApp(bot.id, bot.name(), shortName, startParameter))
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
        link: String,
        chatId: Long,
        bot: TdApi.User,
        app: LinkTarget.MiniApp,
    ): Outcome<LinkTarget> {
        val type = bot.type as TdApi.UserTypeBot
        val restriction = bot.restrictionInfo?.restrictionReason.orEmpty()
        val toAddToMenu = type.canBeAddedToAttachmentMenu && !bot.addedToAttachmentMenu
        return when {
            restriction.isNotEmpty() -> Outcome.Success(LinkTarget.Restricted(restriction))
            toAddToMenu -> Outcome.Success(LinkTarget.Unsupported(link))
            app.shortName.isNotEmpty() -> named(app)
            else -> Outcome.Success(if (type.hasMainWebApp) app else LinkTarget.Chat(chatId))
        }
    }

    private suspend fun named(app: LinkTarget.MiniApp): Outcome<LinkTarget> =
        when (val found = client.request(TdApi.SearchWebApp(app.botUserId, app.shortName))) {
            is Outcome.Success -> Outcome.Success(app.copy(requestsWriteAccess = found.value.requestWriteAccess))
            is Outcome.Failure -> found.orNotFound(LinkSubject.MiniApp)
        }

    private fun TdApi.User.name() = listOf(firstName, lastName).filterNot { it.isNullOrBlank() }.joinToString(" ")
}
