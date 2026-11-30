package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.feature.miniapp.bridge.HapticFeedback
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppAnswer
import dev.kyralabs.pingogram.feature.miniapp.bridge.Requested

/** One-off side effects of [MiniAppViewModel], handled once by its route. */
sealed interface MiniAppEffect {
    /** The Mini App closed: its screen leaves. */
    data object Close : MiniAppEffect

    /** Send [answer] to the page. */
    data class Answer(
        val answer: MiniAppAnswer,
    ) : MiniAppEffect

    /** The page asked for what only the screen knows: its size, safe areas or theme; the screen answers. */
    data class Measure(
        val what: Requested,
    ) : MiniAppEffect

    /** Play [feedback]. */
    data class Haptic(
        val feedback: HapticFeedback,
    ) : MiniAppEffect

    /** The page tried to take a payment: a snackbar says Pingogram offers none (`REQUIREMENTS.md` §1.2). */
    data object NoPayments : MiniAppEffect
}
