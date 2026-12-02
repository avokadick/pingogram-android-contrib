package dev.kyralabs.pingogram.feature.auth.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.unit.IntOffset
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kyralabs.pingogram.core.domain.model.PasskeyAssertion
import dev.kyralabs.pingogram.core.ui.component.StateCrossfade
import dev.kyralabs.pingogram.core.ui.link.rememberAppUriHandler
import dev.kyralabs.pingogram.core.ui.passkey.PasskeyCredentials
import dev.kyralabs.pingogram.core.ui.passkey.PasskeyResult
import dev.kyralabs.pingogram.core.ui.passkey.rememberPasskeyCredentials
import dev.kyralabs.pingogram.core.ui.text.errorMessage
import dev.kyralabs.pingogram.core.ui.text.isDebuggable
import dev.kyralabs.pingogram.core.ui.theme.SharedAxisDistance
import dev.kyralabs.pingogram.core.ui.transition.rememberSeekableSteps
import dev.kyralabs.pingogram.feature.auth.R
import dev.kyralabs.pingogram.feature.auth.ui.components.AppLanguageButton
import dev.kyralabs.pingogram.feature.auth.ui.components.AuthTopBar
import dev.kyralabs.pingogram.feature.auth.ui.components.ConnectionBanner
import dev.kyralabs.pingogram.feature.auth.ui.components.FloodWaitBanner
import dev.kyralabs.pingogram.feature.auth.ui.components.LocalAuthFloodWait
import dev.kyralabs.pingogram.feature.auth.ui.components.isAppLanguageListAvailable
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * The login flow destination: hoists [AuthViewModel], handles its effects (links, email, snackbars) and calls
 * [onAuthorized] once the account is logged in.
 */
@Composable
fun AuthRoute(
    onAuthorized: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val uriHandler = rememberAppUriHandler()
    val resources = LocalResources.current
    val context = LocalContext.current
    val showErrorDetails = isDebuggable()
    val haptics = LocalHapticFeedback.current
    val currentOnAuthorized by rememberUpdatedState(onAuthorized)
    val credentials = rememberPasskeyCredentials()
    val currentCredentials by rememberUpdatedState(credentials)
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is AuthEffect.OpenUrl -> {
                    uriHandler.tryOpen(effect.url)
                }

                AuthEffect.OpenAppLanguages -> {
                    context.openAppLanguages()
                }

                is AuthEffect.SendEmail -> {
                    uriHandler.tryOpen("mailto:${effect.address}?subject=${Uri.encode(effect.subject)}")
                }

                // Snackbars queue up; other effects must not wait for them.
                is AuthEffect.ShowError -> {
                    val message = errorMessage(resources, effect.error, showErrorDetails)
                    if (message.isNotEmpty()) launch { snackbarHostState.showSnackbar(message) }
                }

                AuthEffect.InputAccepted -> {
                    haptics.performFeedbackFromApi34(HapticFeedbackType.Confirm)
                }

                AuthEffect.InputRejected -> {
                    haptics.performFeedbackFromApi34(HapticFeedbackType.Reject)
                }

                is AuthEffect.GetPasskey -> {
                    val answer = { result: PasskeyResult<PasskeyAssertion> ->
                        viewModel.onEvent(AuthEvent.PasskeyAnswered(result))
                    }
                    launch { currentCredentials.signIn(effect.requestJson, answer) }
                }

                is AuthEffect.PasskeyNotUsed -> {
                    launch { snackbarHostState.showSnackbar(resources.getString(effect.problem.message)) }
                }

                AuthEffect.Authorized -> {
                    currentOnAuthorized()
                }
            }
        }
    }
    AuthScreen(
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        canUsePasskeys = credentials != null,
    )
    AuthDemoDialog(viewModel)
}

/** The demo's question, while the Welcome screen's logo was held (`docs/adr/0034-demo-mode-for-store-review.md`). */
@Composable
private fun AuthDemoDialog(viewModel: AuthViewModel) {
    val demoDialog by viewModel.demoDialog.collectAsStateWithLifecycle()
    if (demoDialog) {
        DemoDialog(
            onOpen = { viewModel.onEvent(AuthEvent.OpenDemo) },
            onDismiss = { viewModel.onEvent(AuthEvent.DismissDemoDialog) },
        )
    }
}

/**
 * Asks the password managers for a passkey that answers [requestJson] while Android's sheet shows, and hands the
 * answer to [onAnswer]: always, a cancelled wait (the screen leaving, a rotation) as cancelled, so the button never
 * stays busy; without password managers (before Android 14) as unavailable.
 */
private suspend fun PasskeyCredentials?.signIn(
    requestJson: String,
    onAnswer: (PasskeyResult<PasskeyAssertion>) -> Unit,
) {
    var result: PasskeyResult<PasskeyAssertion> = PasskeyResult.Cancelled
    try {
        result = this?.get(requestJson) ?: PasskeyResult.Unavailable
    } finally {
        onAnswer(result)
    }
}

/** What the snackbar says when signing in with a passkey did not happen. */
private val PasskeyProblem.message: Int
    @StringRes get() =
        when (this) {
            PasskeyProblem.NotFound -> R.string.auth_passkey_not_found
            PasskeyProblem.Unavailable -> R.string.auth_passkey_unavailable
            PasskeyProblem.Failed -> R.string.auth_passkey_failed
        }

/**
 * `Confirm` and `Reject` haptics exist from Android 14 (`docs/DESIGN_SYSTEM.md` §5); earlier versions get none rather
 * than a substitute.
 */
private fun HapticFeedback.performFeedbackFromApi34(type: HapticFeedbackType) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) performHapticFeedback(type)
}

/**
 * Every login step in one edge-to-edge [Scaffold]: back navigation and the connection status in the top bar, offline
 * and flood wait banners (while Telegram asks to wait, every step's badge shows an error too, [LocalAuthFloodWait]),
 * snackbars, and the current step, switched with a Material shared axis Y transition (`docs/DESIGN_SYSTEM.md` §5:
 * vertical flows). System back within the flow follows the predictive back gesture: the transition to the step back
 * leads to ([AuthUiState.backStep]) follows the gesture's progress, and [AuthEvent.Back] goes back once it completes
 * (`core:ui`'s [rememberSeekableSteps]; with animations off it previews nothing).
 */
@Composable
fun AuthScreen(
    state: AuthUiState,
    onEvent: (AuthEvent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    canUsePasskeys: Boolean = false,
) {
    val motion = MaterialTheme.motionScheme
    val steps =
        rememberSeekableSteps(
            current = state.step,
            backTo = state.backStep,
            key = { it::class },
            enabled = state.canGoBack,
            onBack = { onEvent(AuthEvent.Back) },
        )
    val spatial = motion.defaultSpatialSpec<IntOffset>()
    val enterFade = motion.defaultEffectsSpec<Float>()
    val exitFade = motion.fastEffectsSpec<Float>()
    val distance = with(LocalDensity.current) { SharedAxisDistance.roundToPx() }
    Scaffold(
        modifier = modifier,
        topBar = {
            AuthTopBar(
                connection = state.connection,
                onBack = if (state.canGoBack) ({ onEvent(AuthEvent.Back) }) else null,
                actions = {
                    // The language button only on Welcome, before anything else is asked (board 23).
                    StateCrossfade(
                        targetState = state.step == AuthStepUiState.Welcome && isAppLanguageListAvailable,
                        label = "AuthLanguage",
                    ) { shown ->
                        if (shown) AppLanguageButton(onClick = { onEvent(AuthEvent.OpenAppLanguages) })
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding(),
        ) {
            ConnectionBanner(isOffline = state.isOffline)
            FloodWaitBanner(seconds = state.floodWaitSeconds, totalSeconds = state.floodWaitTotalSeconds)
            CompositionLocalProvider(LocalAuthFloodWait provides (state.floodWaitSeconds != null)) {
                steps.transition.AnimatedContent(
                    transitionSpec = { sharedAxisY(spatial, enterFade, exitFade, distance) },
                ) { key ->
                    AuthStepContent(
                        step = steps.stepOf(key, state.step),
                        canSubmit = state.canSubmit,
                        pendingAction = state.pendingAction,
                        onEvent = onEvent,
                        canUsePasskeys = canUsePasskeys,
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthStepContent(
    step: AuthStepUiState,
    canSubmit: Boolean,
    pendingAction: AuthAction?,
    onEvent: (AuthEvent) -> Unit,
    canUsePasskeys: Boolean,
) {
    when (step) {
        AuthStepUiState.Loading, AuthStepUiState.Done -> {
            AuthProgressScreen(isLoggingOut = false)
        }

        AuthStepUiState.LoggingOut -> {
            AuthProgressScreen(isLoggingOut = true)
        }

        AuthStepUiState.Welcome -> {
            WelcomeScreen(onEvent = onEvent)
        }

        is AuthStepUiState.PhoneNumber -> {
            PhoneNumberScreen(step, canSubmit, pendingAction, onEvent, canUsePasskeys = canUsePasskeys)
        }

        is AuthStepUiState.QrCode -> {
            QrCodeScreen(step, pendingAction, onEvent)
        }

        is AuthStepUiState.Code -> {
            CodeScreen(step, canSubmit, pendingAction, onEvent)
        }

        is AuthStepUiState.Password -> {
            PasswordScreen(step, canSubmit, pendingAction, onEvent)
        }

        is AuthStepUiState.PasswordRecoveryCode -> {
            PasswordRecoveryCodeScreen(step, canSubmit, pendingAction, onEvent)
        }

        is AuthStepUiState.NewPassword -> {
            NewPasswordScreen(step, canSubmit, pendingAction, onEvent)
        }

        is AuthStepUiState.Registration -> {
            RegistrationScreen(step, canSubmit, pendingAction, onEvent)
        }

        is AuthStepUiState.EmailAddress -> {
            EmailAddressScreen(step, canSubmit, pendingAction, onEvent)
        }

        is AuthStepUiState.EmailCode -> {
            EmailCodeScreen(step, canSubmit, pendingAction, onEvent)
        }

        is AuthStepUiState.PremiumRequired -> {
            PremiumRequiredScreen(step, onEvent)
        }
    }
}

/** A login step by its screen: the transition switches screens, not the states of one screen. */
internal typealias StepKey = KClass<out AuthStepUiState>

/**
 * Material shared axis Y (`docs/DESIGN_SYSTEM.md` §5): going forward, the next step rises in from below while the
 * current one rises out, both by [distance] px and fading; going back, the reverse. Spatial and effects springs from
 * `MaterialTheme.motionScheme`.
 */

private fun AnimatedContentTransitionScope<StepKey>.sharedAxisY(
    spatial: FiniteAnimationSpec<IntOffset>,
    enterFade: FiniteAnimationSpec<Float>,
    exitFade: FiniteAnimationSpec<Float>,
    distance: Int,
): ContentTransform {
    val direction = if (targetState.order >= initialState.order) 1 else -1
    return (slideInVertically(spatial) { direction * distance } + fadeIn(enterFade)) togetherWith
        (slideOutVertically(spatial) { -direction * distance } + fadeOut(exitFade))
}

/** The position of a step in the flow, for the direction of transitions. */
private val StepKey.order: Int get() = StepOrder.indexOf(this)

private val StepOrder: List<StepKey> =
    listOf(
        AuthStepUiState.Loading::class,
        AuthStepUiState.Welcome::class,
        AuthStepUiState.PhoneNumber::class,
        AuthStepUiState.QrCode::class,
        AuthStepUiState.Code::class,
        AuthStepUiState.EmailAddress::class,
        AuthStepUiState.EmailCode::class,
        AuthStepUiState.PremiumRequired::class,
        AuthStepUiState.Password::class,
        AuthStepUiState.PasswordRecoveryCode::class,
        AuthStepUiState.NewPassword::class,
        AuthStepUiState.Registration::class,
        AuthStepUiState.LoggingOut::class,
        AuthStepUiState.Done::class,
    )

/**
 * Android's list of the app's languages (`Settings.ACTION_APP_LOCALE_SETTINGS`, Android 13 and later); nothing where
 * no app shows it.
 */
private fun Context.openAppLanguages() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val intent = Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.fromParts("package", packageName, null))
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No settings app shows it on this device; nothing else to do.
    }
}

private fun UriHandler.tryOpen(uri: String) {
    try {
        openUri(uri)
    } catch (_: IllegalArgumentException) {
        // No app can open it (no browser or email app); nothing else to do.
    }
}
