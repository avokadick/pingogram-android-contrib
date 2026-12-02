package dev.kyralabs.pingogram.di

import dev.kyralabs.pingogram.core.domain.model.AuthStep
import dev.kyralabs.pingogram.core.domain.repository.AccountGraphs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

/**
 * Each time what an app-wide cache of the active account's files holds stops being valid: another account became
 * active, or an account's TDLib closed (after logout), whose next instance reuses its file ids for other files
 * (`docs/adr/0031-multiple-accounts.md`). TDLib reports [AuthStep.Closed] from its updates, so none is skipped.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun AccountGraphs.staleAccountFiles(): Flow<Unit> =
    merge(
        activeSlot.drop(1).map {},
        accounts.flatMapLatest { graphs ->
            graphs
                .map { graph ->
                    graph.repositories
                        .authRepository()
                        .authStep
                        .filterIsInstance<AuthStep.Closed>()
                }.merge()
                .map {}
        },
    )
