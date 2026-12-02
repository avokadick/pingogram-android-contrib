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
 * [MiniAppConsentRepository] in two small files of the account's TDLib directory, which the account leaving the device
 * deletes with the rest of it, as the Unanswered page's dismissals are kept: the bots agreed to (`miniapp_bots.txt`),
 * and the answers about the location (`miniapp_location.txt`). The demo keeps them in memory only.
 *
 * - **What is kept**: a format line, then one bot's user id per line, followed in the location file by `allowed` or
 *   `refused`; nothing of the bot or its Mini App.
 * - **Read** once each, on the [io] dispatcher, the first time it is asked; then kept in memory. A file that cannot be
 *   read, of another format or with any line it does not expect counts as no bot agreed to, or none answered: the
 *   user is asked again.
 * - **Written** whole after each change, through a temporary file, so a write cut short leaves the last good one. At
 *   most [MAX_BOTS] in each, the oldest dropped first.
 * - **Logging out** deletes them: it is a [TdlibUpdateCache], made before TDLib starts, so it sees
 *   `AuthorizationStateLoggingOut`. Bot ids outlive TDLib closing, so closing keeps them.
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

    /** The answers about the location, the oldest first; null until read. */
    private var locations: Map<Long, Boolean>? = null

    /** The location file, beside the bots'. */
    private val locationFile = file?.let { File(it.parentFile, LOCATION_FILE_NAME) }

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
            saved("Mini App consent") { write(file, FORMAT, next.map(Long::toString)) }
        }

    override suspend fun locationAccess(botUserId: Long): Boolean? = mutex.withLock { loadLocationsLocked()[botUserId] }

    override suspend fun setLocationAccess(
        botUserId: Long,
        allowed: Boolean,
    ): Outcome<Unit> =
        mutex.withLock {
            val next = (loadLocationsLocked() - botUserId + (botUserId to allowed)).entries.toList().takeLast(MAX_BOTS)
            locations = next.associate { it.toPair() }
            val lines = next.map { (bot, isAllowed) -> "$bot ${if (isAllowed) ALLOWED else REFUSED}" }
            saved("Mini App location answer") { write(locationFile, LOCATION_FORMAT, lines) }
        }

    /** The bots agreed to, read from the file the first time; with [mutex] held. */
    private suspend fun loadLocked(): List<Long> = bots ?: withContext(io) { decodeBots(read(file)) }.also { bots = it }

    /** The answers about the location, read from their file the first time; with [mutex] held. */
    private suspend fun loadLocationsLocked(): Map<Long, Boolean> =
        locations ?: withContext(io) { decodeLocations(read(locationFile)) }.also { locations = it }

    private suspend fun clear() {
        mutex.withLock {
            bots = emptyList()
            locations = emptyMap()
            withContext(io) {
                file?.delete()
                locationFile?.delete()
            }
        }
    }

    /** Success once [write] kept the change; a failure saying [what] was not saved where it could not. */
    private suspend fun saved(
        what: String,
        write: suspend () -> Unit,
    ): Outcome<Unit> =
        try {
            write()
            Outcome.Success(Unit)
        } catch (error: IOException) {
            Outcome.Failure(DomainError.Unknown(code = 0, message = "$what not saved: ${error.message}"))
        }

    private fun read(source: File?): List<String> =
        try {
            source?.takeIf { it.isFile }?.readLines().orEmpty()
        } catch (_: IOException) {
            emptyList()
        }

    /** Replaces [target] with [format] and [lines], through a temporary file; nothing for the demo. */
    private suspend fun write(
        target: File?,
        format: String,
        lines: List<String>,
    ) {
        target ?: return
        withContext(io) {
            target.parentFile?.mkdirs()
            val temporary = File(target.parentFile, "${target.name}.tmp")
            temporary.writeText((listOf(format) + lines).joinToString(separator = "") { "$it\n" })
            if (!temporary.renameTo(target)) throw IOException("Could not replace ${target.name}")
        }
    }

    internal companion object {
        const val FILE_NAME = "miniapp_bots.txt"

        /** The file's first line: another one is a format this version does not know. */
        const val FORMAT = "miniapp-bots 1"

        /** The most bots kept: a few kilobytes at most. */
        const val MAX_BOTS = 1_000

        const val LOCATION_FILE_NAME = "miniapp_location.txt"

        /** The location file's first line. */
        const val LOCATION_FORMAT = "miniapp-location 1"

        const val ALLOWED = "allowed"
        const val REFUSED = "refused"
    }
}

/** The bots in [lines], or none where the file is not one this version wrote whole: the user is asked again. */
internal fun decodeBots(lines: List<String>): List<Long> {
    if (lines.firstOrNull() != FileMiniAppConsentRepository.FORMAT) return emptyList()
    val ids = lines.drop(1).filter { it.isNotEmpty() }.map { it.toLongOrNull() }
    return if (ids.any { it == null }) emptyList() else ids.filterNotNull()
}

/** The answers about the location in [lines], or none where the file is not one this version wrote whole. */
internal fun decodeLocations(lines: List<String>): Map<Long, Boolean> {
    if (lines.firstOrNull() != FileMiniAppConsentRepository.LOCATION_FORMAT) return emptyMap()
    val answers = lines.drop(1).filter { it.isNotEmpty() }.map(::decodeLocationAnswer)
    return if (answers.any { it == null }) emptyMap() else answers.filterNotNull().toMap()
}

/** One bot's answer, `<id> allowed` or `<id> refused`; null for any other line. */
private fun decodeLocationAnswer(line: String): Pair<Long, Boolean>? {
    val parts = line.split(' ')
    val bot = parts.first().toLongOrNull()
    val allowed =
        when (parts.getOrNull(1)) {
            FileMiniAppConsentRepository.ALLOWED -> true
            FileMiniAppConsentRepository.REFUSED -> false
            else -> null
        }
    return if (parts.size == 2 && bot != null && allowed != null) bot to allowed else null
}
