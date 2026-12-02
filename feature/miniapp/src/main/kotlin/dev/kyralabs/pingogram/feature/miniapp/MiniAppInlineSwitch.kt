package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.core.navigation.SwitchInlineRoute
import dev.kyralabs.pingogram.feature.miniapp.bridge.InlineQueryChatType
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * A page's inline query switch (`web_app_switch_inline_query`, `docs/adr/0044-mini-apps.md` point 6), which the bridge
 * answers with nothing:
 *
 * - **The bot has inline mode**: the Mini App ends ([onSwitch]), and "@bot query" goes into a composer, never sent:
 *   that of the chat it was opened from (a button's) where the page names no chat types; otherwise, or where it was
 *   not opened from a chat (the bot's main Mini App, a link), that of the chat the user picks among the kinds named,
 *   all of them where none are.
 * - **It has none**: a snackbar ([MiniAppEffect.NoInlineMode]), once a Mini App; the Mini App stays open, nothing is
 *   inserted, and the page's further switches do nothing.
 * - **The bot could not be read** (offline): the error's snackbar; the page may switch again.
 */
internal class MiniAppInlineSwitch(
    private val route: MiniAppRoute,
    private val bots: MiniAppBots,
    private val scope: CoroutineScope,
    private val onEffect: (MiniAppEffect) -> Unit,
    private val onSwitch: (MiniAppEffect.SwitchInline) -> Unit,
) {
    /** Whether a switch is under way, or done: the Mini App ends with it. */
    private var switching = false

    /** Whether the snackbar said the bot has no inline mode. */
    private var saidNoInlineMode = false

    /** Handles [event] where it is an inline query switch; false for any other. */
    fun handle(event: MiniAppEvent): Boolean {
        if (event !is MiniAppEvent.SwitchInlineQuery) return false
        if (!switching && !saidNoInlineMode) switch(event)
        return true
    }

    private fun switch(event: MiniAppEvent.SwitchInlineQuery) {
        switching = true
        scope.launch {
            when (val found = bots.inlineUsername(route.botUserId)) {
                is Outcome.Failure -> {
                    switching = false
                    onEffect(MiniAppEffect.Failed(found.error))
                }

                is Outcome.Success -> {
                    found.value?.let { onSwitch(switchOf(it, event)) } ?: noInlineMode()
                }
            }
        }
    }

    private fun noInlineMode() {
        switching = false
        saidNoInlineMode = true
        onEffect(MiniAppEffect.NoInlineMode)
    }

    private fun switchOf(
        username: String,
        event: MiniAppEvent.SwitchInlineQuery,
    ): MiniAppEffect.SwitchInline {
        val types = event.chatTypes
        val any = types.isEmpty()
        val fromChat = route.source in FROM_CHAT && route.chatId != 0L
        val picked =
            SwitchInlineRoute(
                text = "@$username ${event.query}",
                users = any || InlineQueryChatType.Users in types,
                bots = any || InlineQueryChatType.Bots in types,
                groups = any || InlineQueryChatType.Groups in types,
                channels = any || InlineQueryChatType.Channels in types,
            )
        return MiniAppEffect.SwitchInline(picked, route.chatId.takeIf { any && fromChat })
    }

    private companion object {
        /**
         * The sources of a Mini App opened in a chat: [MiniAppRoute.SOURCE_BUTTON], an inline keyboard button or the
         * bot's menu button, and [MiniAppRoute.SOURCE_KEYBOARD], a reply keyboard button or the inline results' button.
         */
        val FROM_CHAT = setOf(MiniAppRoute.SOURCE_BUTTON, MiniAppRoute.SOURCE_KEYBOARD)
    }
}
