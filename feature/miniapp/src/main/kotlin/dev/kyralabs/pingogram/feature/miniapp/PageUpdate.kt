package dev.kyralabs.pingogram.feature.miniapp

/** What a page event changes: the [chrome], what is sent or done ([effects]), and whether the Mini App [closes]. */
internal data class PageUpdate(
    val chrome: MiniAppChrome,
    val effects: List<MiniAppEffect> = emptyList(),
    val closes: Boolean = false,
)
