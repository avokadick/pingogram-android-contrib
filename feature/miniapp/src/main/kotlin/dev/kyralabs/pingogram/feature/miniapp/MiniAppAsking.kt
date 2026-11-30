package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.common.result.map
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
 * point 3), or nothing where they agreed already and no link asks for write access: whose site it is, the bot's
 * privacy policy, and whether the bot asks to send them messages. Asking opens nothing: a button's address is its own,
 * and the others are ones Telegram gives without write access, as it does for any open.
 */
internal class MiniAppAsking(
    private val route: MiniAppRoute,
    private val source: MiniAppSource,
    private val repository: MiniAppRepository,
    private val consents: MiniAppConsentRepository,
    private val bots: BotInfoRepository,
) {
    suspend fun consent(options: MiniAppOptions): Outcome<MiniAppConsent?> {
        val asksWriteAccess = source == MiniAppSource.Link && route.requestsWriteAccess
        if (!asksWriteAccess && consents.isConfirmed(route.botUserId)) return Outcome.Success(null)
        return site(options).map { site -> MiniAppConsent(hostOf(site), privacyPolicy(), asksWriteAccess) }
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
