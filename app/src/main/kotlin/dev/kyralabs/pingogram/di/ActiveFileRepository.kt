package dev.kyralabs.pingogram.di

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.data.di.Accounts
import dev.kyralabs.pingogram.core.domain.model.AuthStep
import dev.kyralabs.pingogram.core.domain.model.DownloadPriority
import dev.kyralabs.pingogram.core.domain.model.FileState
import dev.kyralabs.pingogram.core.domain.model.FileUpload
import dev.kyralabs.pingogram.core.domain.repository.FileRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch

/**
 * Always delegates to the currently active account's [FileRepository], so process-wide singletons (`ImageLoader`,
 * `AnimatedStickers`) keep loading files after switching accounts or entering/leaving the demo.
 */
internal class ActiveFileRepository(
    private val accounts: Accounts,
) : FileRepository {
    override fun observe(fileId: Int): Flow<FileState> = accounts.active.fileRepository().observe(fileId)

    override fun observeUpload(fileId: Int): Flow<FileUpload> = accounts.active.fileRepository().observeUpload(fileId)

    override suspend fun download(
        fileId: Int,
        priority: DownloadPriority,
    ): Outcome<Unit> = accounts.active.fileRepository().download(fileId, priority)

    override suspend fun cancelDownload(fileId: Int): Outcome<Unit> =
        accounts.active.fileRepository().cancelDownload(fileId)
}

/**
 * The [FileRepository] for [slot], or the active account's when [slot] is null (or while demo mode is on). Returns
 * null when [slot] is no longer on the device so a stale request never reads another account's file id.
 */
internal fun Accounts.fileRepositoryFor(slot: Int?): FileRepository? =
    if (slot == null || isDemo.value) {
        active.fileRepository()
    } else {
        all().firstOrNull { it.slot.index == slot }?.component?.fileRepository()
    }

/** Identifies the currently active TDLib/demo instance for cache invalidation. */
internal fun Accounts.activeAccountKey(): String = if (isDemo.value) "demo" else "slot:${registry.value.active}"

/** Emits the active account key whenever the active account or demo state changes. */
internal fun Accounts.activeAccountKeys(): Flow<String> =
    combine(registry, isDemo) { current, demo -> if (demo) "demo" else "slot:${current.active}" }
        .distinctUntilChanged()

/**
 * Calls [clear] whenever the active account changes or the active account's TDLib closes ([AuthStep.Closed]),
 * since TDLib file ids are scoped to one TDLib instance.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun clearOnAccountChangeOrClose(
    activeAccount: Flow<String>,
    activeAuthSteps: () -> Flow<AuthStep>,
    scope: CoroutineScope,
    clear: () -> Unit,
) {
    scope.launch {
        var first = true
        activeAccount
            .distinctUntilChanged()
            .collectLatest {
                if (first) first = false else clear()
                activeAuthSteps().filterIsInstance<AuthStep.Closed>().collect { clear() }
            }
    }
}
