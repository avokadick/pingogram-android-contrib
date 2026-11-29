package dev.kyralabs.pingogram.core.data.repository

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.MessageTopic
import dev.kyralabs.pingogram.core.domain.model.MiniAppLaunch
import dev.kyralabs.pingogram.core.domain.model.MiniAppMode
import dev.kyralabs.pingogram.core.domain.model.MiniAppOptions
import dev.kyralabs.pingogram.core.domain.model.MiniAppTheme
import dev.kyralabs.pingogram.core.domain.model.MiniAppUrl
import dev.kyralabs.pingogram.core.domain.model.ReplyTarget
import dev.kyralabs.pingogram.core.tdlib.TdResult
import dev.kyralabs.pingogram.core.testing.FakeTdlibClient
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
import org.junit.jupiter.api.Test

/**
 * [TdlibMiniAppRepository] on a [FakeTdlibClient]: each entry point's request with the app's colors and the platform
 * `android`, closing a launch and the launches whose page sent its message.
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
    fun `the address is never written into logs`() {
        assertFalse(MiniAppUrl(URL, true).toString().contains("example"))
    }

    private companion object {
        const val CHAT = 10L
        const val BOT = 20L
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
