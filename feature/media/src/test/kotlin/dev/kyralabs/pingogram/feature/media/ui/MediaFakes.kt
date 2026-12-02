package dev.kyralabs.pingogram.feature.media.ui

import androidx.media3.common.Player
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.common.time.WallClock
import dev.kyralabs.pingogram.core.domain.model.AvailableReactions
import dev.kyralabs.pingogram.core.domain.model.Chat
import dev.kyralabs.pingogram.core.domain.model.ChatFolder
import dev.kyralabs.pingogram.core.domain.model.ChatListType
import dev.kyralabs.pingogram.core.domain.model.ChatMediaFilter
import dev.kyralabs.pingogram.core.domain.model.ChatMediaPage
import dev.kyralabs.pingogram.core.domain.model.ChatReportResult
import dev.kyralabs.pingogram.core.domain.model.DeleteChatOptions
import dev.kyralabs.pingogram.core.domain.model.DownloadPriority
import dev.kyralabs.pingogram.core.domain.model.FileState
import dev.kyralabs.pingogram.core.domain.model.FileUpload
import dev.kyralabs.pingogram.core.domain.model.FormattedText
import dev.kyralabs.pingogram.core.domain.model.ForwardOptions
import dev.kyralabs.pingogram.core.domain.model.Message
import dev.kyralabs.pingogram.core.domain.model.MessageLink
import dev.kyralabs.pingogram.core.domain.model.MessageProperties
import dev.kyralabs.pingogram.core.domain.model.MessageTopic
import dev.kyralabs.pingogram.core.domain.model.ReactionType
import dev.kyralabs.pingogram.core.domain.model.ReportOptionId
import dev.kyralabs.pingogram.core.domain.model.SharedFile
import dev.kyralabs.pingogram.core.domain.model.Sticker
import dev.kyralabs.pingogram.core.domain.model.UnreadChatCount
import dev.kyralabs.pingogram.core.domain.model.User
import dev.kyralabs.pingogram.core.domain.model.richMediaMessages
import dev.kyralabs.pingogram.core.domain.repository.ChatMediaRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatRepository
import dev.kyralabs.pingogram.core.domain.repository.FileRepository
import dev.kyralabs.pingogram.core.domain.repository.MessageActionRepository
import dev.kyralabs.pingogram.core.domain.repository.SharedStorageRepository
import dev.kyralabs.pingogram.core.domain.repository.UserRepository
import dev.kyralabs.pingogram.core.ui.time.TimePatterns
import dev.kyralabs.pingogram.feature.media.ui.player.PlaySource
import dev.kyralabs.pingogram.feature.media.ui.player.VideoKind
import dev.kyralabs.pingogram.feature.media.ui.player.VideoPlayer
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

// Fakes of what the media viewer reads, holding their state in fields the tests set.

/**
 * A chat's media, served as TDLib pages them ([serve]), or answered by the tests ([onOpened], [onOlder], [onNewer],
 * [onPosition]). Every request is recorded in [calls]; [deletions] emits deleted messages. Whether a message can be
 * saved is [onCanBeSaved]'s answer, yes unless a test says otherwise; the messages asked about go to [saveChecks].
 */
class FakeChatMediaRepository : ChatMediaRepository {
    /**
     * `opened:<id>`, `rich:<id>`, `older:<filter>:<id>`, `newer:<filter>:<id>` and `position:<filter>:<id>`, in
     * order.
     */
    val calls = mutableListOf<String>()

    var onOpened: suspend (Long) -> Outcome<ChatMediaPage> = { Outcome.Failure(DomainError.NotFound) }

    /** The rich messages [richMedia] answers for, by id: their media as the real repository gives them. */
    val richMessages = mutableMapOf<Long, Message>()
    var onOlder: suspend (Long) -> Outcome<ChatMediaPage> = { Outcome.Failure(DomainError.NotFound) }
    var onNewer: suspend (Long) -> Outcome<ChatMediaPage> = { Outcome.Failure(DomainError.NotFound) }
    var onPosition: suspend (Long) -> Outcome<Int> = { Outcome.Failure(DomainError.Unknown(400, "No position")) }
    var onCanBeSaved: suspend (Long) -> Outcome<Boolean> = { Outcome.Success(true) }
    val saveChecks = mutableListOf<Long>()

    val deletions = MutableSharedFlow<Set<Long>>()

    /**
     * Serves [messages] of [filter] (any order), as TDLib pages them: the opened one alone, [pageSize] per older or
     * newer page, each end reached only by a page with nothing on that side; [total] as the
     * count, and positions counted from the newest.
     */
    fun serve(
        messages: List<Message>,
        filter: ChatMediaFilter = ChatMediaFilter.PhotosAndVideos,
        pageSize: Int = 3,
        total: Int? = messages.size,
    ) {
        val newestFirst = messages.sortedByDescending { it.id }

        fun page(
            found: List<Message>,
            reachedOldest: Boolean,
            reachedNewest: Boolean,
        ) = Outcome.Success(ChatMediaPage(found.toImmutableList(), filter, reachedOldest, reachedNewest, total))
        onOpened = { id ->
            val message = newestFirst.firstOrNull { it.id == id }
            if (message == null) {
                Outcome.Failure(DomainError.NotFound)
            } else {
                Outcome.Success(ChatMediaPage(persistentListOf(message), filter, false, false, null))
            }
        }
        onOlder = { id ->
            val older = newestFirst.filter { it.id < id }.take(pageSize)
            page(older, reachedOldest = older.isEmpty(), reachedNewest = false)
        }
        onNewer = { id ->
            val newer = newestFirst.filter { it.id > id }.takeLast(pageSize)
            page(newer, reachedOldest = false, reachedNewest = newer.isEmpty())
        }
        onPosition = { id -> Outcome.Success(newestFirst.indexOfFirst { it.id == id } + 1) }
    }

    override suspend fun opened(
        chatId: Long,
        messageId: Long,
    ): Outcome<ChatMediaPage> {
        calls += "opened:$messageId"
        return onOpened(messageId)
    }

    override suspend fun richMedia(
        chatId: Long,
        messageId: Long,
    ): Outcome<ChatMediaPage> {
        calls += "rich:$messageId"
        val media = richMessages[messageId]?.richMediaMessages().orEmpty()
        if (media.isEmpty()) return Outcome.Failure(DomainError.NotFound)
        val page = media.sortedByDescending { it.id }.toImmutableList()
        return Outcome.Success(ChatMediaPage(page, ChatMediaFilter.PhotosAndVideos, true, true, media.size))
    }

    override suspend fun older(
        chatId: Long,
        filter: ChatMediaFilter,
        messageId: Long,
    ): Outcome<ChatMediaPage> {
        calls += "older:$filter:$messageId"
        return onOlder(messageId)
    }

    override suspend fun newer(
        chatId: Long,
        filter: ChatMediaFilter,
        messageId: Long,
    ): Outcome<ChatMediaPage> {
        calls += "newer:$filter:$messageId"
        return onNewer(messageId)
    }

    override suspend fun position(
        chatId: Long,
        filter: ChatMediaFilter,
        messageId: Long,
    ): Outcome<Int> {
        calls += "position:$filter:$messageId"
        return onPosition(messageId)
    }

    override suspend fun canBeSaved(
        chatId: Long,
        messageId: Long,
    ): Outcome<Boolean> {
        saveChecks += messageId
        return onCanBeSaved(messageId)
    }

    override fun deletedMessages(chatId: Long): Flow<Set<Long>> = deletions
}

/**
 * Files by id ([files]): [observe] follows a file's entry and emits nothing while it has none, as TDLib does for a file
 * it has not reported. Downloads and cancels are recorded in [calls] and answered with [onDownload].
 */
class FakeFileRepository : FileRepository {
    val files = MutableStateFlow<Map<Int, FileState>>(emptyMap())

    /** `download:<id>:<priority>` and `cancel:<id>`, in order. */
    val calls = mutableListOf<String>()

    var onDownload: suspend (Int) -> Outcome<Unit> = { Outcome.Success(Unit) }

    fun setFile(
        fileId: Int,
        state: FileState,
    ) {
        files.value += fileId to state
    }

    override fun observe(fileId: Int): Flow<FileState> = files.mapNotNull { it[fileId] }.distinctUntilChanged()

    // The media viewer shows received files, never uploads.
    override fun observeUpload(fileId: Int): Flow<FileUpload> = emptyFlow()

    override suspend fun download(
        fileId: Int,
        priority: DownloadPriority,
    ): Outcome<Unit> {
        calls += "download:$fileId:$priority"
        return onDownload(fileId)
    }

    override suspend fun cancelDownload(fileId: Int): Outcome<Unit> {
        calls += "cancel:$fileId"
        return Outcome.Success(Unit)
    }

    override suspend fun cancelShownDownload(fileId: Int): Outcome<Unit> {
        calls += "cancelShown:$fileId"
        return Outcome.Success(Unit)
    }
}

class FakeUserRepository : UserRepository {
    override val myUserId = MutableStateFlow<Long?>(null)
    val userMap = MutableStateFlow<ImmutableMap<Long, User>>(persistentMapOf())

    fun setUsers(vararg users: User) {
        userMap.value = users.associateBy { it.id }.toImmutableMap()
    }

    override val users: Flow<ImmutableMap<Long, User>> = userMap

    override fun user(id: Long): Flow<User?> = unused()

    override suspend fun getUser(id: Long): Outcome<User> = unused()
}

/** The chats TDLib announced ([chats]); the viewer only reads their titles. */
class FakeChatRepository : ChatRepository {
    val chats = MutableStateFlow<Map<Long, Chat>>(emptyMap())

    override fun chat(id: Long): Flow<Chat?> = chats.map { it[id] }.distinctUntilChanged()

    override suspend fun privateChat(userId: Long): Outcome<Chat> = unused()

    override suspend fun getChat(id: Long): Outcome<Chat> = unused()

    override fun chatList(list: ChatListType): Flow<ImmutableList<Chat>> = unused()

    override suspend fun loadChats(
        list: ChatListType,
        limit: Int,
    ): Outcome<Boolean> = unused()

    override val folders: Flow<ImmutableList<ChatFolder>> get() = unused()

    override val mainChatListPosition: Flow<Int> get() = unused()

    override fun unreadChatCount(list: ChatListType): Flow<UnreadChatCount> = unused()

    override suspend fun setPinned(
        chatId: Long,
        list: ChatListType,
        isPinned: Boolean,
    ): Outcome<Unit> = unused()

    override suspend fun setMuted(
        chatId: Long,
        isMuted: Boolean,
    ): Outcome<Unit> = unused()

    override suspend fun setArchived(
        chatId: Long,
        isArchived: Boolean,
    ): Outcome<Unit> = unused()

    override suspend fun markAsRead(chatId: Long): Outcome<Unit> = unused()

    override suspend fun markAsUnread(chatId: Long): Outcome<Unit> = unused()

    override suspend fun deleteOptions(chatId: Long): Outcome<DeleteChatOptions> = unused()

    override suspend fun deleteChat(
        chatId: Long,
        forEveryone: Boolean,
    ): Outcome<Unit> = unused()

    override suspend fun openChat(chatId: Long): Outcome<Unit> = unused()

    override suspend fun closeChat(chatId: Long): Outcome<Unit> = unused()

    override suspend fun viewMessages(
        chatId: Long,
        messageIds: List<Long>,
        topic: MessageTopic?,
    ): Outcome<Unit> = unused()
}

/** A wall clock stopped at [now] in UTC. */
class FakeWallClock(
    private val now: Instant,
) : WallClock {
    override val minutes = MutableStateFlow(now)

    override fun now(): Instant = now

    override fun zone(): ZoneId = ZoneOffset.UTC
}

/** Fixed English patterns, as the platform gives them for `Locale.US`, on the 12-hour clock. */
class FakeTimePatterns : TimePatterns {
    override fun is24HourClock(): Boolean = false

    override fun bestPattern(
        locale: Locale,
        skeleton: String,
    ): String = PATTERNS[skeleton] ?: error("No pattern for $skeleton")

    private companion object {
        val PATTERNS =
            mapOf(
                "MMMdhm" to "MMM d, h:mm a",
                "yMMMdhm" to "MMM d, y, h:mm a",
                "MMMdHm" to "MMM d, HH:mm",
                "yMMMdHm" to "MMM d, y, HH:mm",
                "MMMd" to "MMM d",
                "yMMMd" to "MMM d, y",
            )
    }
}

/**
 * A player that plays nothing: it records what it is told ([calls]), plays at [positionMillis] of [durationMillis],
 * which tests set, and tells its listener what tests make it do: [renderFirstFrame], [end], [pauseBySystem], [fail].
 */
internal class FakeVideoPlayer : VideoPlayer {
    override var listener: VideoPlayer.Listener? = null

    override val surfacePlayer: Player? = null

    override var positionMillis = 0L

    override var durationMillis: Long? = null

    override var bufferedMillis = 0L

    /**
     * `play:<path>:<kind>` (`play:stream:<file id>:<kind>` for a stream), `pause`, `resume`, `seek:<position>`, `stop`,
     * `muted:<muted>` and `release`, in order.
     */
    val calls = mutableListOf<String>()

    override fun play(
        source: PlaySource,
        kind: VideoKind,
    ) {
        val played =
            when (source) {
                is PlaySource.File -> source.path
                is PlaySource.Stream -> "stream:${source.fileId}"
            }
        calls += "play:$played:$kind"
        positionMillis = 0
    }

    override fun pause() {
        calls += "pause"
    }

    override fun resume() {
        calls += "resume"
    }

    override fun seekTo(positionMillis: Long) {
        calls += "seek:$positionMillis"
        this.positionMillis = positionMillis
    }

    override fun stop() {
        calls += "stop"
    }

    override fun setMuted(muted: Boolean) {
        calls += "muted:$muted"
    }

    override fun setSpeed(speed: Float) {
        calls += "speed:$speed"
    }

    override fun release() {
        calls += "release"
    }

    fun renderFirstFrame() = listener?.onFirstFrame()

    fun end() = listener?.onEnded()

    fun pauseBySystem() = listener?.onPlayingChanged(false)

    fun fail() = listener?.onError()
}

/**
 * Saving into a gallery that does what tests say: [needsPermission] as on Android 8–9 without the permission, and
 * [onSave] answering each copy, which goes to [saved] first.
 */
class FakeSharedStorageRepository : SharedStorageRepository {
    var needsPermission = false
    var onSave: suspend (SharedFile) -> Boolean = { true }
    val saved = mutableListOf<SharedFile>()

    override fun needsStoragePermission(): Boolean = needsPermission

    override suspend fun saveToGallery(file: SharedFile): Boolean {
        saved += file
        return onSave(file)
    }

    override suspend fun saveToDownloads(file: SharedFile): Boolean = unused()
}

/**
 * What the user may do with a message, [onProperties]'s answer (delete for themselves and for everyone unless a test
 * says otherwise), the messages asked about going to [propertyChecks]; deletions go to [deleted] and are answered by
 * [onDelete]. The rest is not used by the viewer.
 */
class FakeMessageActionRepository : MessageActionRepository {
    var onProperties: suspend (Long) -> Outcome<MessageProperties> = { Outcome.Success(properties()) }
    var onDelete: suspend (Long) -> Outcome<Unit> = { Outcome.Success(Unit) }
    val propertyChecks = mutableListOf<Long>()

    /** `<message id>:<for everyone>`, in order. */
    val deleted = mutableListOf<String>()

    override suspend fun properties(
        chatId: Long,
        messageId: Long,
    ): Outcome<MessageProperties> {
        propertyChecks += messageId
        return onProperties(messageId)
    }

    override suspend fun delete(
        chatId: Long,
        messageIds: List<Long>,
        forEveryone: Boolean,
    ): Outcome<Unit> {
        val messageId = messageIds.single()
        deleted += "$messageId:$forEveryone"
        return onDelete(messageId)
    }

    override suspend fun availableReactions(
        chatId: Long,
        messageId: Long,
    ): Outcome<AvailableReactions> = unused()

    override suspend fun customEmojiStickers(customEmojiIds: List<Long>): Outcome<ImmutableMap<Long, Sticker>> =
        unused()

    override suspend fun addReaction(
        chatId: Long,
        messageId: Long,
        reaction: ReactionType,
    ): Outcome<Unit> = unused()

    override suspend fun removeReaction(
        chatId: Long,
        messageId: Long,
        reaction: ReactionType,
    ): Outcome<Unit> = unused()

    override suspend fun editText(
        chatId: Long,
        messageId: Long,
        text: FormattedText,
    ): Outcome<Unit> = unused()

    override suspend fun editCaption(
        chatId: Long,
        messageId: Long,
        caption: FormattedText,
        showCaptionAboveMedia: Boolean,
    ): Outcome<Unit> = unused()

    override suspend fun pin(
        chatId: Long,
        messageId: Long,
        onlyForSelf: Boolean,
    ): Outcome<Unit> = unused()

    override suspend fun unpin(
        chatId: Long,
        messageId: Long,
    ): Outcome<Unit> = unused()

    override suspend fun resend(
        chatId: Long,
        messageIds: List<Long>,
    ): Outcome<Unit> = unused()

    override suspend fun forward(
        fromChatId: Long,
        messageIds: List<Long>,
        toChatId: Long,
        comment: FormattedText?,
        options: ForwardOptions,
    ): Outcome<Unit> = unused()

    override suspend fun report(
        chatId: Long,
        messageIds: List<Long>,
        option: ReportOptionId,
        text: String,
    ): Outcome<ChatReportResult> = unused()

    override suspend fun messageLink(
        chatId: Long,
        messageId: Long,
        forAlbum: Boolean,
        inThread: Boolean,
    ): Outcome<MessageLink> = unused()

    companion object {
        /** Message properties that allow deleting as said, and nothing else the viewer reads. */
        fun properties(
            forSelf: Boolean = true,
            forEveryone: Boolean = true,
            forward: Boolean = false,
        ) = MessageProperties(
            canBeReplied = false,
            canBeEdited = false,
            canBePinned = false,
            canBeDeletedOnlyForSelf = forSelf,
            canBeDeletedForAllUsers = forEveryone,
            canBeSaved = true,
            canBeForwarded = forward,
        )
    }
}

private fun unused(): Nothing = throw UnsupportedOperationException("Not used by the media viewer")
