package dev.kyralabs.pingogram.core.data.repository

import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.FoundMiniApp
import dev.kyralabs.pingogram.core.domain.model.MainMiniApp
import dev.kyralabs.pingogram.core.domain.model.MessageTopic
import dev.kyralabs.pingogram.core.domain.model.MiniAppLaunch
import dev.kyralabs.pingogram.core.domain.model.MiniAppMode
import dev.kyralabs.pingogram.core.domain.model.MiniAppOptions
import dev.kyralabs.pingogram.core.domain.model.MiniAppTheme
import dev.kyralabs.pingogram.core.domain.model.MiniAppUrl
import dev.kyralabs.pingogram.core.domain.model.MiniAppUserAction
import dev.kyralabs.pingogram.core.domain.model.ReplyTarget
import dev.kyralabs.pingogram.core.tdlib.TdError
import dev.kyralabs.pingogram.core.tdlib.TdResult
import dev.kyralabs.pingogram.core.testing.FakeTdlibClient
import dev.kyralabs.pingogram.core.testing.TdApiFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.drinkless.tdlib.TdApi
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * [TdlibMiniAppRepository] on a [FakeTdlibClient]: each entry point's request with the app's colors and the platform
 * `android`, closing a launch, the launches whose page sent its message, and a link to a Mini App that does not exist.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TdlibMiniAppRepositoryTest {
    private val client = FakeTdlibClient()

    private fun TestScope.repository() = TdlibMiniAppRepository(client, backgroundScope)

    private val webAppUrl = TdApi.WebAppUrl(URL, true)

    @Test
    fun `a button opens its Mini App in the chat's topic, replying, with the app's colors without alpha`() =
        runTest {
            client.on(TdApi.OpenWebApp::class, TdResult.Success(TdApi.WebAppInfo(LAUNCH, webAppUrl)))

            val launch =
                repository().open(CHAT, BOT, "https://example.org/app", OPTIONS, MessageTopic.Forum(3), ReplyTarget(77))

            assertEquals(Outcome.Success(MiniAppLaunch(LAUNCH, MiniAppUrl(URL, requireSameOrigin = true))), launch)
            val request = client.sentOf<TdApi.OpenWebApp>().single()
            assertEquals(CHAT, request.chatId)
            assertEquals(BOT, request.botUserId)
            assertEquals("https://example.org/app", request.url)
            assertEquals(3, (request.topicId as TdApi.MessageTopicForum).forumTopicId)
            assertEquals(77, (request.replyTo as TdApi.InputMessageReplyToMessage).messageId)
            assertEquals("android", request.parameters.applicationName)
            assertInstanceOf(TdApi.WebAppOpenModeFullSize::class.java, request.parameters.mode)
            assertEquals(0x102030, request.parameters.theme.backgroundColor)
            assertEquals(0xFFFFFF, request.parameters.theme.buttonTextColor)
        }

    @Test
    fun `closing ends the launch`() =
        runTest {
            client.on(TdApi.CloseWebApp::class, TdResult.Success(TdApi.Ok()))

            assertEquals(Outcome.Success(Unit), repository().close(LAUNCH))
            assertEquals(LAUNCH, client.sentOf<TdApi.CloseWebApp>().single().webAppLaunchId)
        }

    @Test
    fun `reports the launches whose page sent its message`() =
        runTest {
            val sent = mutableListOf<Long>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repository().messageSent.toList(sent) }

            client.emit(TdApi.UpdateWebAppMessageSent(LAUNCH))

            assertEquals(listOf(LAUNCH), sent)
        }

    @Test
    fun `a keyboard button's Mini App gets its address and sends its one answer`() =
        runTest {
            client.on(TdApi.GetWebAppUrl::class, TdResult.Success(TdApi.WebAppUrl(URL, false)))
            client.on(TdApi.SendWebAppData::class, TdResult.Success(TdApi.Ok()))
            val repository = repository()

            val url = repository.url(BOT, "https://example.org/form", OPTIONS.copy(mode = MiniAppMode.Compact))
            val data = repository.sendData(BOT, "Order", "{\"size\":2}")

            assertEquals(Outcome.Success(MiniAppUrl(URL, requireSameOrigin = false)), url)
            val request = client.sentOf<TdApi.GetWebAppUrl>().single()
            assertInstanceOf(TdApi.WebAppOpenModeCompact::class.java, request.parameters.mode)
            assertEquals(Outcome.Success(Unit), data)
            val answer = client.sentOf<TdApi.SendWebAppData>().single()
            assertEquals(listOf(BOT, "Order", "{\"size\":2}"), listOf(answer.botUserId, answer.buttonText, answer.data))
        }

    @Test
    fun `a custom method goes to the bot's backend through Telegram and returns its result`() =
        runTest {
            client.on(TdApi.SendWebAppCustomRequest::class, TdResult.Success(TdApi.CustomRequestResult("[1]")))

            val result = repository().customRequest(BOT, "getItems", "{\"page\":1}")

            assertEquals(Outcome.Success("[1]"), result)
            val request = client.sentOf<TdApi.SendWebAppCustomRequest>().single()
            assertEquals(
                listOf(BOT, "getItems", "{\"page\":1}"),
                listOf(request.botUserId, request.method, request.parameters),
            )
        }

    @Test
    fun `write access lets the bot send the user messages`() =
        runTest {
            client.on(TdApi.AllowBotToSendMessages::class, TdResult.Success(TdApi.Ok()))

            assertEquals(Outcome.Success(Unit), repository().actForUser(BOT, MiniAppUserAction.AllowWriteAccess))
            assertEquals(BOT, client.sentOf<TdApi.AllowBotToSendMessages>().single().botUserId)
        }

    @Test
    fun `whether the bot can already write to the user is TDLib's answer, an error where it cannot`() =
        runTest {
            client.on(TdApi.CanBotSendMessages::class, TdResult.Success(TdApi.Ok()))
            assertEquals(Outcome.Success(Unit), repository().actForUser(BOT, MiniAppUserAction.CheckWriteAccess))

            client.on(TdApi.CanBotSendMessages::class, TdResult.Failure(TdError(400, "BOT_WRITE_FORBIDDEN")))
            val cannot = repository().actForUser(BOT, MiniAppUserAction.CheckWriteAccess)
            assertInstanceOf(Outcome.Failure::class.java, cannot)
            assertEquals(BOT, client.sentOf<TdApi.CanBotSendMessages>().first().botUserId)
        }

    @Test
    fun `sharing the phone number sends the user's own contact into the bot's chat`() =
        runTest {
            val me = TdApiFixtures.user(id = 5, firstName = "Ada", lastName = "Lovelace", phoneNumber = "15550100")
            client.on(TdApi.GetMe::class, TdResult.Success(me))
            client.on(TdApi.CreatePrivateChat::class, TdResult.Success(TdApiFixtures.chat(id = BOT_CHAT)))
            client.on(TdApi.SendMessage::class, TdResult.Success(TdApiFixtures.message(chatId = BOT_CHAT)))

            assertEquals(Outcome.Success(Unit), repository().actForUser(BOT, MiniAppUserAction.SharePhone))

            assertEquals(BOT, client.sentOf<TdApi.CreatePrivateChat>().single().userId)
            val sent = client.sentOf<TdApi.SendMessage>().single()
            val contact = (sent.inputMessageContent as TdApi.InputMessageContact).contact
            assertEquals(BOT_CHAT, sent.chatId)
            assertEquals(
                listOf("15550100", "Ada", "Lovelace", 5L),
                listOf(contact.phoneNumber, contact.firstName, contact.lastName, contact.userId),
            )
        }

    @Test
    fun `the phone number is not sent where the bot's chat cannot be made`() =
        runTest {
            client.on(TdApi.GetMe::class, TdResult.Success(TdApiFixtures.user(id = 5)))
            client.on(TdApi.CreatePrivateChat::class, TdResult.Failure(TdError(400, "USER_ID_INVALID")))

            assertInstanceOf(Outcome.Failure::class.java, repository().actForUser(BOT, MiniAppUserAction.SharePhone))
            assertTrue(client.sentOf<TdApi.SendMessage>().isEmpty())
        }

    @Test
    fun `a bot's main Mini App opens in the mode the bot asks for`() =
        runTest {
            client.on(
                TdApi.GetMainWebApp::class,
                TdResult.Success(TdApi.MainWebApp(webAppUrl, TdApi.WebAppOpenModeFullScreen())),
            )

            val main = repository().mainApp(CHAT, BOT, OPTIONS, startParameter = "ref")

            assertEquals(Outcome.Success(MainMiniApp(MiniAppUrl(URL, true), MiniAppMode.FullScreen)), main)
            assertEquals("ref", client.sentOf<TdApi.GetMainWebApp>().single().startParameter)
        }

    @Test
    fun `a link's Mini App is found, then opened with the write access the user allowed`() =
        runTest {
            val app = TdApi.WebApp("game", "Game", "Play it", null, null)
            client.on(TdApi.SearchWebApp::class, TdResult.Success(TdApi.FoundWebApp(app, true, false)))
            client.on(TdApi.GetWebAppLinkUrl::class, TdResult.Success(webAppUrl))
            val repository = repository()

            val found = repository.search(BOT, "game")
            val url = repository.linkUrl(CHAT, BOT, "game", OPTIONS, startParameter = "level2", allowWriteAccess = true)

            val expected = FoundMiniApp("game", "Game", "Play it", requestsWriteAccess = true, skipConfirmation = false)
            assertEquals(Outcome.Success(expected), found)
            assertEquals(Outcome.Success(MiniAppUrl(URL, true)), url)
            val request = client.sentOf<TdApi.GetWebAppLinkUrl>().single()
            assertEquals(listOf("game", "level2"), listOf(request.webAppShortName, request.startParameter))
            assertEquals(true, request.allowWriteAccess)
        }

    @Test
    fun `adding a bot to the attachment menu adds it, with the write access the user allowed`() =
        runTest {
            client.on(TdApi.ToggleBotIsAddedToAttachmentMenu::class, TdResult.Success(TdApi.Ok()))

            assertEquals(Outcome.Success(Unit), repository().addToAttachmentMenu(BOT, allowWriteAccess = true))

            val request = client.sentOf<TdApi.ToggleBotIsAddedToAttachmentMenu>().single()
            assertEquals(listOf(BOT, true, true), listOf(request.botUserId, request.isAdded, request.allowWriteAccess))
        }

    @Test
    fun `a link to a Mini App that does not exist finds none, other failures stay failures`() =
        runTest {
            client.on(TdApi.SearchWebApp::class, TdResult.Failure(TdError(404, "Not Found")))
            assertEquals(Outcome.Success(null), repository().search(BOT, "gone"))

            client.on(TdApi.SearchWebApp::class, TdResult.Failure(TdError(429, "Too Many Requests: retry after 5")))
            assertEquals(Outcome.Failure(DomainError.FloodWait(5)), repository().search(BOT, "game"))
        }

    @Test
    fun `the address is never written into logs`() {
        assertFalse(MiniAppUrl(URL, true).toString().contains("example"))
    }

    private companion object {
        const val CHAT = 10L
        const val BOT = 20L
        const val BOT_CHAT = 21L
        const val LAUNCH = 30L
        const val URL = "https://example.org/app#tgWebAppData=user"

        val OPTIONS =
            MiniAppOptions(
                MiniAppTheme(
                    background = 0xFF102030.toInt(),
                    secondaryBackground = 0,
                    headerBackground = 0,
                    bottomBarBackground = 0,
                    sectionBackground = 0,
                    sectionSeparator = 0,
                    text = 0,
                    accentText = 0,
                    sectionHeaderText = 0,
                    subtitleText = 0,
                    destructiveText = 0,
                    hint = 0,
                    link = 0,
                    button = 0,
                    buttonText = 0xFFFFFFFF.toInt(),
                ),
            )
    }
}
