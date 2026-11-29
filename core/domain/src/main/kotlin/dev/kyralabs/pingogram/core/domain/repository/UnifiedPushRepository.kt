package dev.kyralabs.pingogram.core.domain.repository

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.UnifiedPushRegistration
import kotlinx.coroutines.flow.Flow

/**
 * UnifiedPush (`foss` only, `docs/adr/0043-unifiedpush-for-foss.md`): whether new messages wake Pingogram through a
 * push distributor app, which one, and each account slot's registration with it. Off by default. The switch is backed
 * up; the distributor and the registrations name things on this phone and are not.
 */
interface UnifiedPushRepository {
    /** Whether it is on, then every change. Never fails: a setting that cannot be read counts as off. */
    val enabled: Flow<Boolean>

    /** Saves whether it is on; fails with `DomainError.Unknown` if it cannot be written (a full disk). */
    suspend fun setEnabled(enabled: Boolean): Outcome<Unit>

    /** The distributor app's package name, null while none is chosen; then every change. Fails if unreadable. */
    val distributor: Flow<String?>

    /**
     * The distributor app now, or `DomainError.Unknown` if the settings cannot be read: an unreadable file is never
     * taken for "none chosen", which would register anew.
     */
    suspend fun currentDistributor(): Outcome<String?>

    /** Saves the distributor app, or forgets it when [packageName] is null. */
    suspend fun setDistributor(packageName: String?): Outcome<Unit>

    /** Each account slot's registration, by the slot's index; then every change. Fails if unreadable. */
    val registrations: Flow<Map<Int, UnifiedPushRegistration>>

    /**
     * Each account slot's registration now, or `DomainError.Unknown` if the settings cannot be read: an unreadable file
     * is never taken for "no registration", which would make a new token and orphan the one the distributor has.
     */
    suspend fun currentRegistrations(): Outcome<Map<Int, UnifiedPushRegistration>>

    /** Saves the registration of the account slot [slot], or removes it when [registration] is null. */
    suspend fun setRegistration(
        slot: Int,
        registration: UnifiedPushRegistration?,
    ): Outcome<Unit>
}
