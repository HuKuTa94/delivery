package github.com.hukuta94.delivery.infrastructure.orm.commons

import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.PostgresTestContainer
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency.StartGate
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency.failuresByType
import io.kotest.assertions.assertSoftly
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit.SECONDS
import kotlin.concurrent.thread
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val JOB = "job"
private const val INSTANCES = 4
private val TIMEOUT = 10.seconds

/** [JdbcJobLockAdapter] in the transactions of [AtomicTransactionOperator], as the use cases take it */
internal class JdbcJobLockAdapterIT : StringSpec({

    val atomicOperator = AtomicTransactionOperator(DataSourceTransactionManager(PostgresTestContainer.dataSource))
    val sut = JdbcJobLockAdapter(PostgresTestContainer.dataSource)

    suspend fun runOfJob(
        job: String = JOB,
        minInterval: Duration = Duration.ZERO,
        rolledBack: Boolean = false,
    ): Boolean = atomicOperator.executeAndAwait { operation ->
        sut.tryLock(
            job = job,
            minInterval = minInterval,
        ).also { if (rolledBack) operation.rollback() }
    }

    beforeTest { PostgresTestContainer.cleanData() }

    "of the instances running a job at once one takes it and the others go on without waiting" {
        // Given: every run holds its transaction until all of them tried
        val tried = CountDownLatch(INSTANCES)

        // When
        val outcomes = StartGate.run(
            threads = INSTANCES,
            timeout = TIMEOUT,
        ) {
            atomicOperator.executeAndAwait {
                sut.tryLock(
                    job = JOB,
                    minInterval = Duration.ZERO,
                ).also {
                    tried.countDown()
                    tried.await(TIMEOUT.inWholeSeconds, SECONDS)
                }
            }
        }

        // Then
        assertSoftly {
            outcomes.failuresByType().shouldBeEmpty()
            outcomes.count { it.getOrNull() == true } shouldBe 1
        }
    }

    "a job is free again once the run that took it ends" {
        // Given
        runOfJob()

        // When
        val taken = runOfJob()

        // Then
        taken shouldBe true
    }

    "a job started less than its interval ago is refused" {
        // Given
        runOfJob()

        // When
        val taken = runOfJob(minInterval = 1.minutes)

        // Then
        taken shouldBe false
    }

    "a run that is rolled back doesn't count as a start" {
        // Given
        runOfJob(rolledBack = true)

        // When
        val taken = runOfJob(minInterval = 1.minutes)

        // Then
        taken shouldBe true
    }

    "a job held by a run doesn't hold another job" {
        // Given
        var otherTaken = false

        // When: while a run holds the job, another job is tried on a thread of its own
        atomicOperator.executeAndAwait {
            sut.tryLock(
                job = JOB,
                minInterval = Duration.ZERO,
            )
            thread { otherTaken = runBlocking { runOfJob(job = "other job") } }.join()
        }

        // Then
        otherTaken shouldBe true
    }
})
