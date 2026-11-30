package dev.kyralabs.pingogram.feature.miniapp

/** One-off side effects of [MiniAppViewModel], handled once by its route. */
sealed interface MiniAppEffect {
    /** The Mini App closed: its screen leaves. */
    data object Close : MiniAppEffect
}
