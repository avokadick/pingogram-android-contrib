package dev.kyralabs.pingogram.feature.auth.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import dev.kyralabs.pingogram.core.ui.illustration.Illustration
import dev.kyralabs.pingogram.core.ui.illustration.Illustrations
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Welcome's hero picture (`docs/adr/0046-illustrations.md`, scene 09), in the mark's place above the wordmark;
 * decorative, so screen readers skip it.
 *
 * Held for about a second ([DEMO_HOLD_MILLIS]), it calls [onHold] with a `LongPress` haptic: the hidden way into the
 * demo for app store reviewers (`docs/adr/0034-demo-mode-for-store-review.md`), whose instructions name "the picture at
 * the top of the first screen". Nothing on screen shows it, and screen readers get no action for it. Never move the
 * picture or change the gesture without the owner's decision and the store instructions updated with it
 * (`docs/PLAY_STORE.md` §1).
 */
@Composable
internal fun WelcomeHero(onHold: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val currentOnHold by rememberUpdatedState(onHold)
    Illustration(
        scene = Illustrations.s09,
        modifier =
            Modifier
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        // Held without lifting or moving away for the whole time: a press, not a tap or a scroll.
                        // Only the timeout gives null: a lift, or a scroll that takes the pointer, ends the gesture.
                        val ended = withTimeoutOrNull(DEMO_HOLD_MILLIS) { waitForUpOrCancellation() != null }
                        if (ended == null) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentOnHold()
                        }
                    }
                }.clearAndSetSemantics { testTag = WELCOME_HERO_TAG },
    )
}

/** The picture's test tag: only a tag, so screen readers still get nothing from the decorative artwork. */
internal const val WELCOME_HERO_TAG = "welcome_hero"

/** How long the picture is held to open the demo's question: "about a second", as the store instructions say. */
private const val DEMO_HOLD_MILLIS = 1_000L
