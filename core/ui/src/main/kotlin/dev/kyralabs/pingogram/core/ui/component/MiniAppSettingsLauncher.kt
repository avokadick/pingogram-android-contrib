package dev.kyralabs.pingogram.core.ui.component

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Opens Settings → Chats, where Mini Apps are turned on (`docs/adr/0044-mini-apps.md` point 1), from the snackbar a
 * bot's Mini App shows while they are off (`feature:chat`, `feature:profile`), which cannot depend on
 * `feature:settings`; the app provides this. Null in previews and tests, where the snackbar has no "Settings".
 */
val LocalMiniAppSettingsLauncher = staticCompositionLocalOf<(() -> Unit)?> { null }
