package dev.kyralabs.pingogram.core.testing

import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.FoundMiniApp
import dev.kyralabs.pingogram.core.domain.model.MainMiniApp
import dev.kyralabs.pingogram.core.domain.model.MessageTopic
import dev.kyralabs.pingogram.core.domain.model.MiniAppLaunch
import dev.kyralabs.pingogram.core.domain.model.MiniAppMode
import dev.kyralabs.pingogram.core.domain.model.MiniAppOptions
import dev.kyralabs.pingogram.core.domain.model.MiniAppUrl
import dev.kyralabs.pingogram.core.domain.model.MiniAppUserAction
import dev.kyralabs.pingogram.core.domain.model.ReplyTarget
import dev.kyralabs.pingogram.core.domain.repository.MiniAppRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/**
 * [MiniAppRepository] in memory: each entry point answers with the outcome set here (an address on `example.org` at
 * first), and what was opened, closed and sent is recorded. [sendMessage] plays TDLib's `updateWebAppMessageSent`.
 */
class FakeMiniAppRepository : MiniAppRepository {
    var url: Outcome<MiniAppUrl> = Outcome.Success(MiniAppUrl(URL, requireSameOrigin = true))
    var launch: Outcome<MiniAppLaunch>? = null
    var mainMode: MiniAppMode = MiniAppMode.FullSize
    var found: Outcome<FoundMiniApp?> = Outcome.Success(null)
    var sendDataResult: Outcome<Unit> = Outcome.Success(Unit)
    var customResult: Outcome<String> = Outcome.Success("{}")
    var allowResult: Outcome<Unit> = Outcome.Success(Unit)
    var shareResult: Outcome<Unit> = Outcome.Success(Unit)

    /** Whether the bot can already write to the user: not, at first, so the page's request is asked. */
    var canWriteResult: Outcome<Unit> = Outcome.Failure(DomainError.Unknown(400, "BOT_WRITE_FORBIDDEN"))

    /** The custom methods the pages invoked, as (method, parameters). */
    val customRequests = mutableListOf<Pair<String, String>>()

    /** The URLs opened with [open], in order. */
    val opened = mutableListOf<String>()

    /** The launches closed, in order. */
    val closed = mutableListOf<Long>()

    /** What was asked of Telegram for links and the attachment menu, in order: `linkUrl`, `addToAttachmentMenu`. */
    val calls = mutableListOf<String>()

    /** What adding a bot to the attachment menu answers. */
    var addResult: Outcome<Unit> = Outcome.Success(Unit)

    /** The data sent by keyboard buttons' Mini Apps, as (button text, data). */
    val sentData = mutableListOf<Pair<String, String>>()

    /** The options of the latest request. */
    var lastOptions: MiniAppOptions? = null
        private set

    private val messages = MutableSharedFlow<Long>(extraBufferCapacity = 1)

    override val messageSent: SharedFlow<Long> = messages

    /** Launch [launchId]'s page sent its message. */
    fun sendMessage(launchId: Long) {
        messages.tryEmit(launchId)
    }

    override suspend fun open(
        chatId: Long,
        botUserId: Long,
        url: String,
        options: MiniAppOptions,
        topic: MessageTopic?,
        replyTo: ReplyTarget?,
    ): Outcome<MiniAppLaunch> {
        opened += url
        lastOptions = options
        return launch ?: when (val address = this.url) {
            is Outcome.Success -> Outcome.Success(MiniAppLaunch(LAUNCH_ID, address.value))
            is Outcome.Failure -> address
        }
    }

    override suspend fun close(launchId: Long): Outcome<Unit> {
        closed += launchId
        return Outcome.Success(Unit)
    }

    override suspend fun url(
        botUserId: Long,
        url: String,
        options: MiniAppOptions,
    ): Outcome<MiniAppUrl> {
        lastOptions = options
        return this.url
    }

    override suspend fun sendData(
        botUserId: Long,
        buttonText: String,
        data: String,
    ): Outcome<Unit> {
        sentData += buttonText to data
        return sendDataResult
    }

    override suspend fun customRequest(
        botUserId: Long,
        method: String,
        parameters: String,
    ): Outcome<String> {
        customRequests += method to parameters
        return customResult
    }

    override suspend fun mainApp(
        chatId: Long,
        botUserId: Long,
        options: MiniAppOptions,
        startParameter: String,
    ): Outcome<MainMiniApp> {
        lastOptions = options
        return when (val address = url) {
            is Outcome.Success -> Outcome.Success(MainMiniApp(address.value, mainMode))
            is Outcome.Failure -> address
        }
    }

    override suspend fun search(
        botUserId: Long,
        shortName: String,
    ): Outcome<FoundMiniApp?> = found

    override suspend fun linkUrl(
        chatId: Long,
        botUserId: Long,
        shortName: String,
        options: MiniAppOptions,
        startParameter: String,
        allowWriteAccess: Boolean,
    ): Outcome<MiniAppUrl> {
        lastOptions = options
        calls += "linkUrl(allowWriteAccess=$allowWriteAccess)"
        return url
    }

    override suspend fun addToAttachmentMenu(
        botUserId: Long,
        allowWriteAccess: Boolean,
    ): Outcome<Unit> {
        calls += "addToAttachmentMenu(allowWriteAccess=$allowWriteAccess)"
        return addResult
    }

    override suspend fun actForUser(
        botUserId: Long,
        action: MiniAppUserAction,
    ): Outcome<Unit> =
        when (action) {
            MiniAppUserAction.CheckWriteAccess -> canWriteResult.also { calls += "canWriteToUser($botUserId)" }
            MiniAppUserAction.AllowWriteAccess -> allowResult.also { calls += "allowWriteAccess($botUserId)" }
            MiniAppUserAction.SharePhone -> shareResult.also { calls += "sharePhone($botUserId)" }
        }

    companion object {
        const val URL = "https://example.org/app#tgWebAppData=test"
        const val LAUNCH_ID = 1L
    }
}
