package github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency

import kotlinx.coroutines.runBlocking
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit.MILLISECONDS
import java.util.concurrent.TimeoutException
import kotlin.time.Duration
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * Releases threads at once for maximum contention on one action:
 * - races depend on timing, so run it for many rounds;
 * - a hang fails with an [AssertionError] after the timeout instead of blocking the build.
 */
object StartGate {

    /**
     * Runs [action] on [threads] platform threads at once, the whole run within [timeout]:
     * - returns the outcome of every thread, in thread order;
     * - an action that threw is a failure, the scenario decides whether it matters;
     * - the action may suspend: it runs in runBlocking on its thread.
     */
    fun <T> run(
        threads: Int,
        timeout: Duration,
        action: suspend (thread: Int) -> T,
    ): List<Result<T>> {
        require(threads > 0) { "threads must be positive: $threads" }
        val deadline = TimeSource.Monotonic.markNow() + timeout
        val ready = CountDownLatch(threads)
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(threads)
        try {
            val outcomes = List(threads) { thread ->
                executor.submit<Result<T>> {
                    ready.countDown()
                    start.await()
                    runCatching { runBlocking { action(thread) } }
                }
            }
            if (!ready.await(deadline.remainingMillis(), MILLISECONDS)) {
                throw AssertionError("$threads threads did not reach the start gate within $timeout")
            }
            start.countDown()
            return outcomes.map { outcome ->
                outcome.awaitUntil(
                    deadline = deadline,
                    timeout = timeout,
                )
            }
        } finally {
            executor.shutdownNow()
        }
    }

    private fun <T> Future<Result<T>>.awaitUntil(
        deadline: TimeMark,
        timeout: Duration,
    ): Result<T> = try {
        get(
            deadline.remainingMillis(),
            MILLISECONDS,
        )
    } catch (exception: TimeoutException) {
        throw AssertionError("start gate run did not finish within $timeout", exception)
    }

    private fun TimeMark.remainingMillis(): Long = (-elapsedNow()).inWholeMilliseconds.coerceAtLeast(0)
}

/** Failed outcomes of [StartGate.run] by exception class: shows what failed and how often */
fun List<Result<*>>.failuresByType(): Map<String?, Int> = mapNotNull { it.exceptionOrNull() }
    .groupingBy { it::class.qualifiedName }
    .eachCount()
