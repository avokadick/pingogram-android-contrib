package dev.kyralabs.pingogram.feature.miniapp

import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * The user's taps in a Mini App's page, for what the page may do only right after one (`docs/adr/0044-mini-apps.md`
 * point 6): open the location settings, or ask for the location again after the user dismissed the question.
 */
internal class MiniAppTaps(
    private val time: TimeSource = TimeSource.Monotonic,
) {
    private var last: TimeMark? = null

    /** The user tapped the page now. */
    fun tapped() {
        last = time.markNow()
    }

    /** Whether the user tapped the page within the last 10 seconds. */
    fun recent(): Boolean = last?.let { it.elapsedNow() <= WINDOW } == true

    private companion object {
        val WINDOW = 10.seconds
    }
}
