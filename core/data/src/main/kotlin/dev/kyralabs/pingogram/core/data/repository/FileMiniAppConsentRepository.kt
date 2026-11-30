package dev.kyralabs.pingogram.core.data.repository

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.kyralabs.pingogram.core.common.ApplicationScope
import dev.kyralabs.pingogram.core.common.Dispatcher
import dev.kyralabs.pingogram.core.common.PingogramDispatchers.IO
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.data.di.AccountScoped
import dev.kyralabs.pingogram.core.data.updates.updateRouter
import dev.kyralabs.pingogram.core.domain.repository.MiniAppConsentRepository
import dev.kyralabs.pingogram.core.tdlib.AccountSlot
import dev.kyralabs.pingogram.core.tdlib.TdlibClient
import dev.kyralabs.pingogram.core.tdlib.TdlibDirectories
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.drinkless.tdlib.TdApi
import java.io.File
import java.io.IOException
import javax.inject.Inject

/**
 * [MiniAppConsentRepository] in a small file of the account's TDLib directory (`miniapp_bots.txt`), which the account
 * leaving the device deletes with the rest of it, as the Unanswered page's dismissals are kept. The demo keeps them in
 * memory only.
 *
 * - **What is kept**: a format line, then one bot's user id per line; nothing of the bot or its Mini App.
 * - **Read** once, on the [io] dispatcher, the first time it is asked; then kept in memory. A file that cannot be
 *   read, of another format or with any line that is not an id counts as no bot agreed to: the user is asked again.
 * - **Written** whole after each change, through a temporary file, so a write cut short leaves the last good one. At
 *   most [MAX_BOTS], the oldest dropped first.
 * - **Logging out** deletes it: it is a [TdlibUpdateCache], made before TDLib starts, so it sees
 *   `AuthorizationStateLoggingOut`. Bot ids outlive TDLib closing, so closing keeps it.
 */
@AccountScoped
class FileMiniAppConsentRepository internal constructor(
    client: TdlibClient,
    private val scope: CoroutineScope,
    private val file: File?,
    private val io: CoroutineDispatcher,
) : MiniAppConsentRepository,
    TdlibUpdateCache {
    @Inject
    constructor(
        client: TdlibClient,
        slot: AccountSlot,
        @ApplicationContext context: Context,
        @ApplicationScope scope: CoroutineScope,
        @Dispatcher(IO) io: CoroutineDispatcher,
    ) : this(
        client = client,
        scope = scope,
        file = if (slot.isDemo) null else TdlibDirectories.of(context.filesDir, slot).root.resolve(FILE_NAME),
        io = io,
    )

    /** The bots agreed to, oldest first; null until read. */
    private var bots: List<Long>? = null

    /** Serializes reading, writing and deleting the file. */
    private val mutex = Mutex()

    init {
        // Subscribed before the constructor returns, as for every TdlibUpdateCache.
        client.updateRouter(scope).onUpdates(setOf(TdApi.UpdateAuthorizationState::class)) { update ->
            val state = (update as TdApi.UpdateAuthorizationState).authorizationState
            if (state is TdApi.AuthorizationStateLoggingOut) scope.launch { clear() }
        }
    }

    override suspend fun isConfirmed(botUserId: Long): Boolean = mutex.withLock { botUserId in loadLocked() }

    override suspend fun confirm(botUserId: Long): Outcome<Unit> =
        mutex.withLock {
            val next = (loadLocked() - botUserId + botUserId).takeLast(MAX_BOTS)
            bots = next
            try {
                write(next)
                Outcome.Success(Unit)
            } catch (error: IOException) {
                Outcome.Failure(DomainError.Unknown(code = 0, message = "Mini App consent not saved: ${error.message}"))
            }
        }

    /** The bots agreed to, read from the file the first time; with [mutex] held. */
    private suspend fun loadLocked(): List<Long> = bots ?: withContext(io) { read() }.also { bots = it }

    private suspend fun clear() {
        mutex.withLock {
            bots = emptyList()
            withContext(io) { file?.delete() }
        }
    }

    private fun read(): List<Long> {
        val lines =
            try {
                file?.takeIf { it.isFile }?.readLines().orEmpty()
            } catch (_: IOException) {
                emptyList()
            }
        return decodeBots(lines)
    }

    private suspend fun write(bots: List<Long>) {
        val target = file ?: return
        withContext(io) {
            target.parentFile?.mkdirs()
            val temporary = File(target.parentFile, "$FILE_NAME.tmp")
            temporary.writeText((listOf(FORMAT) + bots.map(Long::toString)).joinToString(separator = "") { "$it\n" })
            if (!temporary.renameTo(target)) throw IOException("Could not replace $FILE_NAME")
        }
    }

    internal companion object {
        const val FILE_NAME = "miniapp_bots.txt"

        /** The file's first line: another one is a format this version does not know. */
        const val FORMAT = "miniapp-bots 1"

        /** The most bots kept: a few kilobytes at most. */
        const val MAX_BOTS = 1_000
    }
}

/** The bots in [lines], or none where the file is not one this version wrote whole: the user is asked again. */
internal fun decodeBots(lines: List<String>): List<Long> {
    if (lines.firstOrNull() != FileMiniAppConsentRepository.FORMAT) return emptyList()
    val ids = lines.drop(1).filter { it.isNotEmpty() }.map { it.toLongOrNull() }
    return if (ids.any { it == null }) emptyList() else ids.filterNotNull()
}
