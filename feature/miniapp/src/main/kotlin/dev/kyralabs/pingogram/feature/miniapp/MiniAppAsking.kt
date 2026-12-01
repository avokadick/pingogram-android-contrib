package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.common.result.map
import dev.kyralabs.pingogram.core.common.result.onSuccess
import dev.kyralabs.pingogram.core.domain.model.MiniAppOptions
import dev.kyralabs.pingogram.core.domain.repository.BotInfoRepository
import dev.kyralabs.pingogram.core.domain.repository.MiniAppConsentRepository
import dev.kyralabs.pingogram.core.domain.repository.MiniAppRepository
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import kotlinx.coroutines.flow.first
import java.net.URI
import java.net.URISyntaxException

/**
 * What the user is asked before the first open of a bot's Mini App on this account (`docs/adr/0044-mini-apps.md`
 * point 3), or nothing where they agreed already, no link asks for write access and none adds the bot to the account's
 * attachment menu: whose site it is, the bot's privacy policy, whether the bot asks to send them messages, and whether
 * opening adds it to the menu. Asking opens and adds nothing: a button's address is its own, and the others are ones
 * Telegram gives without write access, as it does for any open.
 */
internal class MiniAppAsking(
    private val route: MiniAppRoute,
    private val source: MiniAppSource,
    private val repository: MiniAppRepository,
    private val consents: MiniAppConsentRepository,
    private val bots: BotInfoRepository,
) {
    /** Whether the bot was added to the attachment menu here. */
    private var addedToMenu = false

    /**
     * Once the user agreed: adds a link's bot that Telegram adds to the attachment menu, letting it write to them where
     * they allowed [allowWriteAccess] ([MiniAppRepository.addToAttachmentMenu]), once; nothing for any other. A
     * failure leaves it to be added on the next try, without asking again.
     */
    suspend fun addToMenu(allowWriteAccess: Boolean): Outcome<Unit> {
        if (!route.addsToAttachmentMenu || addedToMenu) return Outcome.Success(Unit)
        return repository.addToAttachmentMenu(route.botUserId, allowWriteAccess).onSuccess { addedToMenu = true }
    }

    suspend fun consent(options: MiniAppOptions): Outcome<MiniAppConsent?> {
        val adds = route.addsToAttachmentMenu
        val asksWriteAccess = route.requestsWriteAccess && (source == MiniAppSource.Link || adds)
        if (!asksWriteAccess && !adds && consents.isConfirmed(route.botUserId)) return Outcome.Success(null)
        return site(options).map { site -> MiniAppConsent(hostOf(site), privacyPolicy(), asksWriteAccess, adds) }
    }

    private suspend fun site(options: MiniAppOptions): Outcome<String> {
        val (chatId, botUserId) = route.chatId to route.botUserId
        return when (source) {
            MiniAppSource.Button, MiniAppSource.Keyboard -> {
                Outcome.Success(route.url)
            }

            MiniAppSource.Main -> {
                repository.mainApp(chatId, botUserId, options, route.startParameter).map { it.url.url }
            }

            MiniAppSource.Link -> {
                repository.linkUrl(chatId, botUserId, route.shortName, options, route.startParameter).map { it.url }
            }
        }
    }

    /** The bot's privacy policy; null without one, or where it cannot be read now. */
    private suspend fun privacyPolicy(): String? =
        (bots.chatBots(route.botUserId).first() as? Outcome.Success)?.value?.bot?.privacyPolicyUrl
}

/** The host of [url] (`example.org`), or the address itself where it has none. */
internal fun hostOf(url: String): String =
    try {
        URI(url).host ?: url
    } catch (_: URISyntaxException) {
        url
    }
