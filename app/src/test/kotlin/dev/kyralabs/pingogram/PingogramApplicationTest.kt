package dev.kyralabs.pingogram

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * The application's own lifetime in tests: what it starts on its scope ends with it, before its context is gone.
 * These are the only tests that run on it (every other test runs on a plain `Application`), so they wait themselves
 * for its work to end ([waitForApplicationWork]): cancelling cannot stop a call already under way that does not
 * suspend, such as a repository registering with Android as it is made, which could otherwise reach the next test's
 * torn-down context. Some of that work ends on the main thread, which is this test's own here, so the wait keeps the
 * main looper running rather than only blocking it.
 */
@RunWith(RobolectricTestRunner::class)
class PingogramApplicationTest {
    private val application by lazy { ApplicationProvider.getApplicationContext<PingogramApplication>() }

    /**
     * Cancels the application's work and waits for it, at most [TERMINATE_TIMEOUT], before Robolectric drops it. The
     * main looper keeps running meanwhile: work that ends on the main thread (`Dispatchers.Main` is that looper here)
     * cannot end while this test's thread, the main one, only waits.
     */
    @After
    fun waitForApplicationWork() {
        val job = application.applicationScope.coroutineContext.job
        job.cancel()
        val deadline = System.nanoTime() + TERMINATE_TIMEOUT.inWholeNanoseconds
        while (!job.isCompleted && System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper()
            runBlocking { withTimeoutOrNull(LOOPER_TURN) { job.join() } }
        }
    }

    @Test
    fun `terminating the application cancels the work it started on its scope`() {
        assertTrue(application.applicationScope.isActive)

        application.onTerminate()

        assertFalse(application.applicationScope.isActive)
    }

    @Test
    fun `a call already under way on its scope ends before the test does`() {
        val started = CountDownLatch(1)
        val finished = AtomicBoolean(false)
        application.applicationScope.launch {
            started.countDown()
            // A call that does not suspend, which cancelling cannot stop: a registration with Android, say.
            Thread.sleep(BLOCKING_CALL_MILLIS)
            finished.set(true)
        }
        assertTrue(started.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))

        application.onTerminate()
        waitForApplicationWork()

        assertTrue(finished.get())
    }

    @Test
    fun `work that ends on the main thread ends before the test does`() {
        val ended = AtomicBoolean(false)
        // As a collector the application starts on the main thread does: cancelling it resumes it there.
        application.applicationScope.launch(Dispatchers.Main) {
            try {
                awaitCancellation()
            } finally {
                ended.set(true)
            }
        }
        ShadowLooper.idleMainLooper()

        application.onTerminate()
        waitForApplicationWork()

        assertTrue(ended.get())
        assertTrue(application.applicationScope.coroutineContext.job.isCompleted)
    }

    private companion object {
        const val BLOCKING_CALL_MILLIS = 300L
        const val TIMEOUT_SECONDS = 5L
        val TERMINATE_TIMEOUT = 5.seconds

        /** How long the wait blocks the main thread at a time before the main looper runs what came meanwhile. */
        val LOOPER_TURN = 10.milliseconds
    }
}
