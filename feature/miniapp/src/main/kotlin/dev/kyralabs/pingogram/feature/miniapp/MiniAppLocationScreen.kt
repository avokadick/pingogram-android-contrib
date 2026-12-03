package dev.kyralabs.pingogram.feature.miniapp

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * The screen side of [MiniAppLocation]: its question shows as one of the screen's ([questions]); Android's permission
 * request and the ⋮ menu's "Location" are in [state]; its snackbars go through [onEffect].
 */
internal class MiniAppLocationScreen(
    private val questions: MiniAppQuestions,
    private val state: MutableStateFlow<MiniAppUiState>,
    private val onEffect: (MiniAppEffect) -> Unit,
) : MiniAppLocation.Screen {
    override fun showQuestion() = questions.ask(MiniAppQuestion.Location)

    override fun hideQuestion() = questions.close(MiniAppQuestion.Location)

    override fun askPermission(asks: Boolean) = state.update { it.copy(asksLocationPermission = asks) }

    override fun noLocation(reason: NoLocationReason) =
        onEffect(
            when (reason) {
                NoLocationReason.LocationOff -> MiniAppEffect.LocationOff
                NoLocationReason.NoFix -> MiniAppEffect.NoLocationFix
            },
        )

    override fun asked() = state.update { it.copy(showsLocationItem = true) }
}

/** Hands [event], the screen's about the location, to this handler; a tap goes to [taps]. */
internal fun MiniAppLocation.on(
    event: MiniAppScreenEvent.ForLocation,
    taps: MiniAppTaps,
) = when (event) {
    MiniAppScreenEvent.Tapped -> taps.tapped()
    MiniAppScreenEvent.LocationSettings -> change()
    MiniAppScreenEvent.LocationPermissionAnswered -> permissionAnswered()
    MiniAppScreenEvent.Background -> stop()
}
