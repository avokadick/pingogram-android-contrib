package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.core.domain.model.DeviceLocation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/**
 * One fix of the device's location for a Mini App's page (`docs/adr/0044-mini-apps.md` point 6): the first within
 * [PRECISE_METERS], else the most accurate found within [SETTLE], else the first found until [GIVE_UP]; null for none,
 * where nothing came by then or no provider is left. The search [locate] starts runs only while this waits, and stops
 * with it: never more than one fix.
 */
internal suspend fun oneFix(locate: () -> Flow<DeviceLocation>): DeviceLocation? {
    var best: DeviceLocation? = null
    val precise =
        withTimeoutOrNull(SETTLE) {
            locate().onEach { best = moreAccurate(best, it) }.firstOrNull { it.isPrecise() }
        }
    return precise ?: best ?: withTimeoutOrNull(GIVE_UP - SETTLE) { locate().firstOrNull() }
}

private fun DeviceLocation.isPrecise() = accuracyMeters?.let { it <= PRECISE_METERS } == true

/** The more accurate of [best] and [fix]; one without an accuracy counts as the least accurate. */
private fun moreAccurate(
    best: DeviceLocation?,
    fix: DeviceLocation,
): DeviceLocation = if (best == null || fix.accuracy() < best.accuracy()) fix else best

private fun DeviceLocation.accuracy() = accuracyMeters ?: Float.MAX_VALUE

/** A fix this close is good enough at once. */
private const val PRECISE_METERS = 50f

/** How long a better fix is waited for. */
private val SETTLE = 10.seconds

/** How long any fix is waited for. */
private val GIVE_UP = 30.seconds
