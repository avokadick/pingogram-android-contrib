package dev.kyralabs.pingogram.di

import dev.kyralabs.pingogram.core.domain.model.AuthStep
import dev.kyralabs.pingogram.core.domain.repository.AccountGraph
import dev.kyralabs.pingogram.core.domain.repository.AccountRepositories
import dev.kyralabs.pingogram.core.domain.repository.AuthRepository
import dev.kyralabs.pingogram.core.domain.repository.FileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.lang.reflect.Proxy

/** Account [slot], whose repositories answer only for its [files] and its TDLib's [authSteps]. */
internal fun account(
    slot: Int,
    files: FileRepository,
    authSteps: Flow<AuthStep> = flowOf(),
): AccountGraph {
    val auth =
        Proxy.newProxyInstance(
            AuthRepository::class.java.classLoader,
            arrayOf(AuthRepository::class.java),
        ) { _, method, _ ->
            if (method.name == "getAuthStep") authSteps else error("Not used: ${method.name}")
        } as AuthRepository
    val repositories =
        Proxy.newProxyInstance(
            AccountRepositories::class.java.classLoader,
            arrayOf(AccountRepositories::class.java),
        ) { self, method, args ->
            when (method.name) {
                "fileRepository" -> files
                "authRepository" -> auth
                "equals" -> self === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(self)
                "toString" -> "AccountRepositories($slot)"
                else -> error("Not used: ${method.name}")
            }
        } as AccountRepositories
    return AccountGraph(slot, repositories)
}
