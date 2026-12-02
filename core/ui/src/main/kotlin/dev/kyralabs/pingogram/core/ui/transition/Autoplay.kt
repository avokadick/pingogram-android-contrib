package dev.kyralabs.pingogram.core.ui.transition

import androidx.compose.runtime.compositionLocalOf

/**
 * Whether GIFs play by themselves in the conversation (`docs/adr/0048-animated-content-plays-in-the-chat.md`): false
 * while power saving's "Stop autoplay" is in effect, when they show their still. The app's root provides it; true
 * where nothing does.
 */
val LocalAutoplay = compositionLocalOf { true }
