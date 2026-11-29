package dev.kyralabs.pingogram.feature.calls

import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.Call
import dev.kyralabs.pingogram.core.domain.model.CallState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** A call the screen started or answered goes on when the screen closes (its scope cancelled) meanwhile. */
@OptIn(ExperimentalCoroutinesApi::class)
class CallManagerScopeTest {
    private val repository = FakeCallRepository()

    private fun TestScope.manager() =
        CallManager(
            repository,
            FakeCallEngine(),
            FakeCallSystem(),
            FakeCallForeground(),
            FakeCallTones(),
            FakeCallClock(),
            { _, _ -> "Ada" },
            { FakeNetworkRepository() },
            CallLine(),
            { error("No conference calls in these tests") },
            backgroundScope,
        ).also {
            it.start()
            runCurrent()
        }

    @Test
    fun `a call goes on when the screen that started it closes before Telegram created it`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            repository.startGate = gate
            val manager = manager()
            val screen = backgroundScope.launchNow { manager.startCall(42) }

            screen.cancel()
            gate.complete(Unit)
            runCurrent()

            assertEquals(FakeCallRepository.STARTED_CALL_ID, manager.call.value?.callId)
            assertTrue(repository.discarded.isEmpty())
        }

    @Test
    fun `an answer refused after its screen closed still ends the call with why`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            repository.acceptGate = gate
            repository.acceptResult = Outcome.Failure(DomainError.Network)
            val manager = manager()
            val incoming = CallState.Pending(isCreated = true, isReceived = true)
            repository.update(Call(id = 3, userId = 42, isOutgoing = false, isVideo = false, state = incoming))
            runCurrent()
            val screen = backgroundScope.launchNow { manager.answer() }

            screen.cancel()
            gate.complete(Unit)
            runCurrent()

            assertEquals(CallPhase.Ended(CallEndReason.Failed(DomainError.Network)), manager.call.value?.phase)
        }
}
