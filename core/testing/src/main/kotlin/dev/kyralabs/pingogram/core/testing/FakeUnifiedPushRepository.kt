package dev.kyralabs.pingogram.core.testing

import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.UnifiedPushRegistration
import dev.kyralabs.pingogram.core.domain.repository.UnifiedPushRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * [UnifiedPushRepository] in memory: off, no distributor, no registrations at first; [failure] makes reading and saving
 * fail.
 */
class FakeUnifiedPushRepository : UnifiedPushRepository {
    override val enabled = MutableStateFlow(false)
    override val distributor = MutableStateFlow<String?>(null)
    override val registrations = MutableStateFlow<Map<Int, UnifiedPushRegistration>>(emptyMap())

    /** What reading and saving fail with; null succeeds. */
    var failure: DomainError? = null

    override suspend fun setEnabled(enabled: Boolean): Outcome<Unit> = save { this.enabled.value = enabled }

    override suspend fun currentDistributor(): Outcome<String?> =
        failure?.let { Outcome.Failure(it) } ?: Outcome.Success(distributor.value)

    override suspend fun currentRegistrations(): Outcome<Map<Int, UnifiedPushRegistration>> =
        failure?.let { Outcome.Failure(it) } ?: Outcome.Success(registrations.value)

    override suspend fun setDistributor(packageName: String?): Outcome<Unit> = save { distributor.value = packageName }

    override suspend fun setRegistration(
        slot: Int,
        registration: UnifiedPushRegistration?,
    ): Outcome<Unit> =
        save {
            registrations.update { if (registration == null) it - slot else it + (slot to registration) }
        }

    private inline fun save(change: () -> Unit): Outcome<Unit> {
        failure?.let { return Outcome.Failure(it) }
        change()
        return Outcome.Success(Unit)
    }
}
