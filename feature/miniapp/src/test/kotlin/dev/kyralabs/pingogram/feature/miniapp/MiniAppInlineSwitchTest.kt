package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.ChatBots
import dev.kyralabs.pingogram.core.domain.model.User
import dev.kyralabs.pingogram.core.domain.model.UserStatus
import dev.kyralabs.pingogram.core.domain.model.UserType
import dev.kyralabs.pingogram.core.domain.repository.BotInfoRepository
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.core.navigation.SwitchInlineRoute
import dev.kyralabs.pingogram.feature.miniapp.bridge.InlineQueryChatType
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppEvent
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * A page's inline query switch (`docs/adr/0044-mini-apps.md` point 6): with inline mode, the Mini App leaves and
 * "@bot query" goes to the chat it was opened from where the page names no chat types, else to the picker of the kinds
 * named; without, one snackbar a Mini App, nothing inserted, the Mini App staying; a failed read may be tried again.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MiniAppInlineSwitchTest {
    private val effects = mutableListOf<MiniAppEffect>()
    private val switches = mutableListOf<MiniAppEffect.SwitchInline>()
    private var bot: Outcome<User> = Outcome.Success(inlineBot())
    private var reads = 0

    private fun TestScope.inlineSwitch(source: String = MiniAppRoute.SOURCE_BUTTON) =
        MiniAppInlineSwitch(
            MiniAppRoute(BOT, CHAT, source),
            MiniAppBots(NoBotInfo) { reads++.let { bot } },
            this,
            { effects += it },
            { switches += it },
        )

    private fun switch(vararg types: InlineQueryChatType) = MiniAppEvent.SwitchInlineQuery("cats", types.toSet())

    @Test
    fun `without inline mode, the first switch shows the snackbar, nothing is inserted and the Mini App stays`() =
        runTest {
            bot = Outcome.Success(inlineBot(isInline = false))
            val inlineSwitch = inlineSwitch()

            assertTrue(inlineSwitch.handle(switch()))
            runCurrent()

            assertEquals(listOf<MiniAppEffect>(MiniAppEffect.NoInlineMode), effects)
            assertTrue(switches.isEmpty())
        }

    @Test
    fun `without inline mode, a second switch in the same Mini App shows nothing`() =
        runTest {
            bot = Outcome.Success(inlineBot(isInline = false))
            val inlineSwitch = inlineSwitch()

            inlineSwitch.handle(switch())
            runCurrent()
            assertTrue(inlineSwitch.handle(switch(InlineQueryChatType.Users)))
            runCurrent()

            assertEquals(listOf<MiniAppEffect>(MiniAppEffect.NoInlineMode), effects)
            assertTrue(switches.isEmpty())
            assertEquals(1, reads)
        }

    @Test
    fun `without chat types, the query goes to the chat that a button's or the menu's Mini App opened in`() =
        runTest {
            for (source in listOf(MiniAppRoute.SOURCE_BUTTON, MiniAppRoute.SOURCE_KEYBOARD)) {
                inlineSwitch(source).handle(switch())
            }
            runCurrent()

            val here = MiniAppEffect.SwitchInline(SwitchInlineRoute("@gif cats"), CHAT)
            assertEquals(listOf(here, here), switches)
            assertTrue(effects.isEmpty())
        }

    @Test
    fun `with chat types, the user picks a chat of those types`() =
        runTest {
            inlineSwitch().handle(switch(InlineQueryChatType.Users, InlineQueryChatType.Groups))
            runCurrent()

            val route = SwitchInlineRoute("@gif cats", users = true, bots = false, groups = true, channels = false)
            assertEquals(listOf(MiniAppEffect.SwitchInline(route, chatId = null)), switches)
        }

    @Test
    fun `a Mini App not opened from a chat lets the user pick any chat`() =
        runTest {
            for (source in listOf(MiniAppRoute.SOURCE_MAIN, MiniAppRoute.SOURCE_LINK)) {
                inlineSwitch(source).handle(switch())
            }
            runCurrent()

            val anywhere = MiniAppEffect.SwitchInline(SwitchInlineRoute("@gif cats"), chatId = null)
            assertEquals(listOf(anywhere, anywhere), switches)
        }

    @Test
    fun `one switch at a time, and a failed read shows its error and may be tried again`() =
        runTest {
            bot = Outcome.Failure(DomainError.Network)
            val inlineSwitch = inlineSwitch()

            inlineSwitch.handle(switch())
            inlineSwitch.handle(switch())
            runCurrent()
            assertEquals(listOf<MiniAppEffect>(MiniAppEffect.Failed(DomainError.Network)), effects)
            assertEquals(1, reads)

            bot = Outcome.Success(inlineBot())
            inlineSwitch.handle(switch())
            inlineSwitch.handle(switch())
            runCurrent()
            assertEquals(1, switches.size)
            assertEquals(2, reads)
        }

    @Test
    fun `other events are not switches`() =
        runTest {
            assertFalse(inlineSwitch().handle(MiniAppEvent.RequestPhone))
            runCurrent()

            assertEquals(0, reads)
        }

    /** The bot's info, which the switch does not read. */
    private object NoBotInfo : BotInfoRepository {
        override fun chatBots(chatId: Long): Flow<Outcome<ChatBots>> = flowOf(Outcome.Success(ChatBots.None))

        override suspend fun sendStartMessage(
            botUserId: Long,
            chatId: Long,
            parameter: String,
        ): Outcome<Unit> = error("Not used by Mini Apps")
    }

    private companion object {
        const val BOT = 20L
        const val CHAT = 10L
    }
}

/** Bot "@gif", with inline mode where [isInline]. */
internal fun inlineBot(isInline: Boolean = true) =
    User(
        id = 20L,
        firstName = "GIF",
        lastName = "",
        usernames = persistentListOf("gif"),
        phoneNumber = "",
        status = UserStatus.Empty,
        profilePhoto = null,
        isVerified = false,
        isScam = false,
        isFake = false,
        isPremium = false,
        isContact = false,
        isMutualContact = false,
        isSupport = false,
        type = UserType.Bot,
        haveAccess = true,
        isInlineBot = isInline,
    )
