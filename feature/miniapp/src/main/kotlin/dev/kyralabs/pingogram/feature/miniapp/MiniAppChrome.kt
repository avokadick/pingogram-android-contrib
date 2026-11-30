package dev.kyralabs.pingogram.feature.miniapp

import androidx.compose.runtime.Immutable
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppButton
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppPopup
import dev.kyralabs.pingogram.feature.miniapp.bridge.PageColor
import dev.kyralabs.pingogram.feature.miniapp.bridge.SecondaryButtonPosition

/**
 * What the page asked of the screen around it (`docs/adr/0044-mini-apps.md` point 4): its buttons, colors (its data, as
 * a wallpaper's are, ADR 0041), full screen, a popup, and whether closing asks first.
 */
@Immutable
data class MiniAppChrome(
    val isReady: Boolean = false,
    val mainButton: MiniAppButton? = null,
    val secondaryButton: MiniAppButton? = null,
    val secondaryPosition: SecondaryButtonPosition = SecondaryButtonPosition.Left,
    val showsBackButton: Boolean = false,
    val showsSettingsButton: Boolean = false,
    val confirmsClosing: Boolean = false,
    val headerColor: PageColor? = null,
    val backgroundColor: PageColor? = null,
    val bottomBarColor: PageColor? = null,
    val isFullscreen: Boolean = false,
    val popup: MiniAppPopup? = null,
    val asksToClose: Boolean = false,
)
