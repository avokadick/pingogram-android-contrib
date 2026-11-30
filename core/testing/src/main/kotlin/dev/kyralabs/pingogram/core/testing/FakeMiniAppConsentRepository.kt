package dev.kyralabs.pingogram.core.testing

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.repository.MiniAppConsentRepository

/** [MiniAppConsentRepository] in memory, with no bot agreed to at first. */
class FakeMiniAppConsentRepository : MiniAppConsentRepository {
    /** The bots agreed to. */
    val confirmed = mutableSetOf<Long>()

    override suspend fun isConfirmed(botUserId: Long) = botUserId in confirmed

    override suspend fun confirm(botUserId: Long): Outcome<Unit> {
        confirmed += botUserId
        return Outcome.Success(Unit)
    }
}
