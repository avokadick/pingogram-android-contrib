package dev.kyralabs.pingogram.core.data.repository

import dev.kyralabs.pingogram.core.common.ApplicationScope
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.common.result.map
import dev.kyralabs.pingogram.core.data.di.AccountScoped
import dev.kyralabs.pingogram.core.data.mapper.toInputMessageReplyTo
import dev.kyralabs.pingogram.core.data.mapper.toTdMessageTopic
import dev.kyralabs.pingogram.core.data.updates.updateRouter
import dev.kyralabs.pingogram.core.data.updates.updatesOf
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
import dev.kyralabs.pingogram.core.domain.repository.MiniAppRepository
import dev.kyralabs.pingogram.core.tdlib.TdlibClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.drinkless.tdlib.TdApi
import javax.inject.Inject

/**
 * [MiniAppRepository] on TDLib's web app functions. Nothing is cached: each address is built by Telegram's server for
 * one open, with the user's data in its fragment, and is neither kept nor logged. Every page sees the platform
 * `android` (`webAppOpenParameters.application_name`), which names the system, not the client
 * (`docs/adr/0044-mini-apps.md` point 4).
 */
@AccountScoped
class TdlibMiniAppRepository
    @Inject
    constructor(
        private val client: TdlibClient,
        @ApplicationScope scope: CoroutineScope,
    ) : MiniAppRepository {
        override suspend fun open(
            chatId: Long,
            botUserId: Long,
            url: String,
            options: MiniAppOptions,
            topic: MessageTopic?,
            replyTo: ReplyTarget?,
        ): Outcome<MiniAppLaunch> {
            val open =
                TdApi.OpenWebApp(
                    chatId,
                    botUserId,
                    url,
                    topic?.toTdMessageTopic(),
                    replyTo?.toInputMessageReplyTo(),
                    options.toTdApi(),
                )
            return client.request(open).map { MiniAppLaunch(it.launchId, it.url.toMiniAppUrl()) }
        }

        override suspend fun close(launchId: Long): Outcome<Unit> = client.request(TdApi.CloseWebApp(launchId)).map {}

        override val messageSent: Flow<Long> =
            client
                .updateRouter(scope)
                .updatesOf<TdApi.UpdateWebAppMessageSent>()
                .map { it.webAppLaunchId }

        override suspend fun url(
            botUserId: Long,
            url: String,
            options: MiniAppOptions,
        ): Outcome<MiniAppUrl> =
            client.request(TdApi.GetWebAppUrl(botUserId, url, options.toTdApi())).map { it.toMiniAppUrl() }

        override suspend fun sendData(
            botUserId: Long,
            buttonText: String,
            data: String,
        ): Outcome<Unit> = client.request(TdApi.SendWebAppData(botUserId, buttonText, data)).map {}

        override suspend fun customRequest(
            botUserId: Long,
            method: String,
            parameters: String,
        ): Outcome<String> =
            client.request(TdApi.SendWebAppCustomRequest(botUserId, method, parameters)).map { it.result.orEmpty() }

        override suspend fun mainApp(
            chatId: Long,
            botUserId: Long,
            options: MiniAppOptions,
            startParameter: String,
        ): Outcome<MainMiniApp> =
            client
                .request(TdApi.GetMainWebApp(chatId, botUserId, startParameter, options.toTdApi()))
                .map { MainMiniApp(it.url.toMiniAppUrl(), it.mode.toMiniAppMode()) }

        override suspend fun search(
            botUserId: Long,
            shortName: String,
        ): Outcome<FoundMiniApp?> =
            when (val found = client.request(TdApi.SearchWebApp(botUserId, shortName))) {
                is Outcome.Success -> Outcome.Success(found.value.toFoundMiniApp())

                // "Returns a 404 error if the Web App is not found" (td_api.tl).
                is Outcome.Failure -> if (found.error == DomainError.NotFound) Outcome.Success(null) else found
            }

        override suspend fun linkUrl(
            chatId: Long,
            botUserId: Long,
            shortName: String,
            options: MiniAppOptions,
            startParameter: String,
            allowWriteAccess: Boolean,
        ): Outcome<MiniAppUrl> {
            val link =
                TdApi.GetWebAppLinkUrl(
                    chatId,
                    botUserId,
                    shortName,
                    startParameter,
                    allowWriteAccess,
                    options.toTdApi(),
                )
            return client.request(link).map { it.toMiniAppUrl() }
        }

        override suspend fun addToAttachmentMenu(
            botUserId: Long,
            allowWriteAccess: Boolean,
        ): Outcome<Unit> =
            client.request(TdApi.ToggleBotIsAddedToAttachmentMenu(botUserId, true, allowWriteAccess)).map {}

        override suspend fun actForUser(
            botUserId: Long,
            action: MiniAppUserAction,
        ): Outcome<Unit> =
            when (action) {
                MiniAppUserAction.CheckWriteAccess -> client.request(TdApi.CanBotSendMessages(botUserId)).map {}
                MiniAppUserAction.AllowWriteAccess -> client.request(TdApi.AllowBotToSendMessages(botUserId)).map {}
                MiniAppUserAction.SharePhone -> client.sharePhone(botUserId)
            }
    }

/** The platform name every Mini App sees (`tgWebAppPlatform`). */
private const val APPLICATION_NAME = "android"

/** TDLib's colors are RGB, without alpha. */
private const val RGB = 0xFFFFFF

private fun MiniAppOptions.toTdApi() =
    TdApi.WebAppOpenParameters(
        theme.toTdApi(),
        APPLICATION_NAME,
        when (mode) {
            MiniAppMode.Compact -> TdApi.WebAppOpenModeCompact()
            MiniAppMode.FullSize -> TdApi.WebAppOpenModeFullSize()
            MiniAppMode.FullScreen -> TdApi.WebAppOpenModeFullScreen()
        },
    )

private fun MiniAppTheme.toTdApi() =
    TdApi.ThemeParameters(
        background and RGB,
        secondaryBackground and RGB,
        headerBackground and RGB,
        bottomBarBackground and RGB,
        sectionBackground and RGB,
        sectionSeparator and RGB,
        text and RGB,
        accentText and RGB,
        sectionHeaderText and RGB,
        subtitleText and RGB,
        destructiveText and RGB,
        hint and RGB,
        link and RGB,
        button and RGB,
        buttonText and RGB,
    )

/**
 * Sends the user's own contact (`getMe`: phone number, names) into bot [botUserId]'s chat (`createPrivateChat`), as
 * Telegram's apps answer `web_app_request_phone`: not `sharePhoneNumber`, which is for a contact's action bar.
 */
private suspend fun TdlibClient.sharePhone(botUserId: Long): Outcome<Unit> =
    when (val me = request(TdApi.GetMe())) {
        is Outcome.Failure -> {
            me
        }

        is Outcome.Success -> {
            when (val chat = request(TdApi.CreatePrivateChat(botUserId, false))) {
                is Outcome.Failure -> {
                    chat
                }

                is Outcome.Success -> {
                    request(TdApi.SendMessage(chat.value.id, null, null, null, null, me.value.contact()))
                        .map {}
                }
            }
        }
    }

/** The user's own contact, [this] being `getMe`'s answer. */
private fun TdApi.User.contact() = TdApi.InputMessageContact(TdApi.Contact(phoneNumber, firstName, lastName, "", id))

private fun TdApi.WebAppUrl.toMiniAppUrl() = MiniAppUrl(url, requireSameOrigin)

private fun TdApi.WebAppOpenMode?.toMiniAppMode() =
    when (this) {
        is TdApi.WebAppOpenModeCompact -> MiniAppMode.Compact
        is TdApi.WebAppOpenModeFullScreen -> MiniAppMode.FullScreen
        else -> MiniAppMode.FullSize
    }

private fun TdApi.FoundWebApp.toFoundMiniApp() =
    webApp?.let {
        FoundMiniApp(
            shortName = it.shortName,
            title = it.title,
            description = it.description.orEmpty(),
            requestsWriteAccess = requestWriteAccess,
            skipConfirmation = skipConfirmation,
        )
    }
