package dev.kyralabs.pingogram.feature.miniapp

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import com.github.takahirom.roborazzi.captureRoboImage
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.domain.model.ThemeMode
import dev.kyralabs.pingogram.core.ui.illustration.LocalIllustrationStill
import dev.kyralabs.pingogram.core.ui.theme.PingogramTheme
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppPopup
import dev.kyralabs.pingogram.feature.miniapp.bridge.PopupButton
import dev.kyralabs.pingogram.feature.miniapp.bridge.PopupButtonType
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Goldens of the Mini App screen (`docs/TESTING.md`) around an empty page: its buttons and the page's colors in light
 * and dark, full screen, the page's popup, the question whether to close, write access, the phone number and the
 * location (each also at 200%), asking before the first open (with and without a privacy policy, and at 200%), a
 * failure, an insecure address, and the page with buttons at 200% font scale. Brand colors.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = COMPACT)
class MiniAppScreenshotTest {
    @Test
    fun contentLight() = capture(ThemeMode.Light, previewContent)

    @Test
    fun contentDark() = capture(ThemeMode.Dark, previewContent)

    @Test
    fun fullscreenDark() =
        capture(ThemeMode.Dark, previewContent.copy(chrome = previewContent.chrome.copy(isFullscreen = true)))

    @Test
    fun failedLight() = capture(ThemeMode.Light, MiniAppUiState(MiniAppPage.Failed(DomainError.Network)))

    @Test
    fun insecureDark() = capture(ThemeMode.Dark, MiniAppUiState(MiniAppPage.Insecure))

    @Test
    fun popupLight() = capture(ThemeMode.Light, withPopup)

    @Test
    fun closeQuestionDark() =
        capture(ThemeMode.Dark, previewContent.copy(chrome = previewContent.chrome.copy(asksToClose = true)))

    @Test
    fun askingLight() = capture(ThemeMode.Light, previewAsking)

    @Test
    fun askingWithoutPolicyDark() =
        capture(
            ThemeMode.Dark,
            MiniAppUiState(MiniAppPage.Asking(MiniAppConsent("pizza.example.org", null, asksWriteAccess = false))),
        )

    @Test
    @Config(fontScale = 2f)
    fun askingFontScale200() = capture(ThemeMode.Light, previewAsking)

    /** A link to a bot Telegram adds to the attachment menu: the dialog says opening adds it there. */
    @Test
    fun askingAttachmentMenuLight() =
        capture(
            ThemeMode.Light,
            MiniAppUiState(
                MiniAppPage.Asking(
                    MiniAppConsent("pizza.example.org", null, asksWriteAccess = true, addsToAttachmentMenu = true),
                ),
            ),
        )

    /** The page asks whether the bot may write to the user: Pingogram's own dialog. */
    @Test
    fun writeAccessLight() = capture(ThemeMode.Light, previewContent.copy(question = MiniAppQuestion.WriteAccess))

    @Test
    @Config(fontScale = 2f)
    fun writeAccessFontScale200() = capture(ThemeMode.Dark, previewContent.copy(question = MiniAppQuestion.WriteAccess))

    /** The page asks for the user's phone number: Pingogram's own dialog, "Share" as its button. */
    @Test
    fun phoneDark() = capture(ThemeMode.Dark, previewContent.copy(question = MiniAppQuestion.Phone))

    @Test
    @Config(fontScale = 2f)
    fun phoneFontScale200() = capture(ThemeMode.Light, previewContent.copy(question = MiniAppQuestion.Phone))

    /** The page asks for the location: Pingogram's own dialog, "Don't allow" as its refusal. */
    @Test
    fun locationLight() = capture(ThemeMode.Light, previewContent.copy(question = MiniAppQuestion.Location))

    @Test
    @Config(fontScale = 2f)
    fun locationFontScale200() = capture(ThemeMode.Dark, previewContent.copy(question = MiniAppQuestion.Location))

    /** At 200% font scale (`REQUIREMENTS.md` §6.3): the title ellipsizes, the buttons grow and never clip. */
    @Test
    @Config(fontScale = 2f)
    fun contentFontScale200() = capture(ThemeMode.Light, previewContent)

    private fun capture(
        themeMode: ThemeMode,
        state: MiniAppUiState,
    ) = captureRoboImage {
        // The illustrations' still frame, as the goldens record it.
        CompositionLocalProvider(LocalIllustrationStill provides true) {
            PingogramTheme(themeMode = themeMode, dynamicColor = false) {
                MiniAppScreen(state, title = "Pizza Bot", onEvent = {}, onReload = {}, page = { Box(it) })
            }
        }
    }
}

/** The page's popup with a destructive button, one the app names, and a title. */
internal val withPopup =
    previewContent.copy(
        chrome =
            previewContent.chrome.copy(
                popup =
                    MiniAppPopup(
                        "Empty the cart?",
                        "All 3 pizzas will be removed.",
                        persistentListOf(
                            PopupButton("empty", PopupButtonType.Destructive, "Empty cart"),
                            PopupButton("keep", PopupButtonType.Cancel, null),
                        ),
                    ),
            ),
    )

/** A compact phone in portrait (`docs/TESTING.md`). */
const val COMPACT = "w411dp-h891dp-xxhdpi"
