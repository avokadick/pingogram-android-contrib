package dev.kyralabs.pingogram.feature.chat.ui.bot

import dev.kyralabs.pingogram.core.domain.model.ChatType
import dev.kyralabs.pingogram.core.domain.repository.ChatRepository
import dev.kyralabs.pingogram.core.domain.repository.MiniAppSettingsRepository
import dev.kyralabs.pingogram.core.domain.repository.UserRepository
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.feature.chat.ui.ChatEffect
import kotlinx.coroutines.flow.first

/**
 * What a bot's Mini App button in chat [chatId] does (`docs/adr/0044-mini-apps.md` point 2): while Settings' "Mini
 * Apps" is on and the chat is not secret, the Mini App screen, titled with the bot's name ([ChatEffect.OpenMiniApp]),
 * which asks before the first open; otherwise a snackbar: that Mini Apps are off, with "Settings"
 * ([ChatEffect.MiniAppsOff]), or that they can't open in a secret chat ([ChatEffect.MiniAppsUnsupported]). A bot
 * restricted for the user shows Telegram's reason instead ([ChatEffect.MiniAppRestricted]) and is never asked for
 * its Mini App, as TDLib requires.
 */
internal class MiniAppOpener(
    private val chatId: Long,
    private val settings: MiniAppSettingsRepository,
    private val chats: ChatRepository,
    private val users: UserRepository,
) {
    /** Bot [botUserId]'s Mini App at [url], opened the way [source] names (`MiniAppRoute.SOURCE_…`). */
    suspend fun open(
        botUserId: Long,
        source: String,
        url: String,
        buttonText: String = "",
    ): ChatEffect {
        val secret = chats.chat(chatId).first()?.type is ChatType.Secret
        val off = !settings.enabled.first()
        if (secret || off) return if (secret) ChatEffect.MiniAppsUnsupported else ChatEffect.MiniAppsOff
        val bot = users.user(botUserId).first()
        val restriction = bot?.restrictionReason.orEmpty()
        val name = listOfNotNull(bot?.firstName, bot?.lastName).filter { it.isNotBlank() }.joinToString(" ")
        return if (restriction.isNotEmpty()) {
            ChatEffect.MiniAppRestricted(restriction)
        } else {
            ChatEffect.OpenMiniApp(
                MiniAppRoute(botUserId, chatId, source, url = url, buttonText = buttonText, botName = name),
            )
        }
    }
}
