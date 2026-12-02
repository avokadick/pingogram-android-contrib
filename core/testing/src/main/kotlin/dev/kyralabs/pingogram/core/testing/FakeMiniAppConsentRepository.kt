package dev.kyralabs.pingogram.core.testing

import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.repository.MiniAppConsentRepository

/** [MiniAppConsentRepository] in memory, with no bot agreed to and no location answer at first. */
class FakeMiniAppConsentRepository : MiniAppConsentRepository {
    /** The bots agreed to. */
    val confirmed = mutableSetOf<Long>()

    override suspend fun isConfirmed(botUserId: Long) = botUserId in confirmed

    override suspend fun confirm(botUserId: Long): Outcome<Unit> {
        confirmed += botUserId
        return Outcome.Success(Unit)
    }

    /** What the user answered about each bot's location. */
    val locationAnswers = mutableMapOf<Long, Boolean>()

    /** The failure saving a location answer gives, while not null (nothing is then kept). */
    var locationFailure: DomainError? = null

    override suspend fun locationAccess(botUserId: Long) = locationAnswers[botUserId]

    override suspend fun setLocationAccess(
        botUserId: Long,
        allowed: Boolean,
    ): Outcome<Unit> {
        locationFailure?.let { return Outcome.Failure(it) }
        locationAnswers[botUserId] = allowed
        return Outcome.Success(Unit)
    }
}
