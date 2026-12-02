package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.common.result.map
import dev.kyralabs.pingogram.core.domain.model.User
import dev.kyralabs.pingogram.core.domain.repository.BotInfoRepository
import dev.kyralabs.pingogram.core.domain.repository.UserRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * What a Mini App reads of its bot (`docs/adr/0044-mini-apps.md`): its privacy policy, shown before the first open
 * (point 3), and its username where it has inline mode, for the page's inline query switch (point 6). [user] reads a
 * user ([UserRepository.getUser]).
 */
internal class MiniAppBots(
    private val info: BotInfoRepository,
    private val user: suspend (userId: Long) -> Outcome<User>,
) {
    @Inject
    constructor(info: BotInfoRepository, users: UserRepository) : this(info, users::getUser)

    /** Bot [botUserId]'s privacy policy; null without one, or where it cannot be read now. */
    suspend fun privacyPolicy(botUserId: Long): String? =
        (info.chatBots(botUserId).first() as? Outcome.Success)?.value?.bot?.privacyPolicyUrl

    /** Bot [botUserId]'s username where it has inline mode ([User.isInlineBot]); null where it has none, or no name. */
    suspend fun inlineUsername(botUserId: Long): Outcome<String?> =
        user(botUserId).map { bot -> bot.usernames.firstOrNull()?.takeIf { bot.isInlineBot } }
}
