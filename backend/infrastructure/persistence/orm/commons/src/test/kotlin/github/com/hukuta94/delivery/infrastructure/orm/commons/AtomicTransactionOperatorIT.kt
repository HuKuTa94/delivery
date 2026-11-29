package github.com.hukuta94.delivery.infrastructure.orm.commons

import github.com.hukuta94.delivery.core.application.port.AtomicOperationPort
import github.com.hukuta94.delivery.core.domain.aggregate.courier.CourierStatus
import github.com.hukuta94.delivery.core.domain.aggregate.courier.Transport
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.PostgresTestContainer
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency.StartGate
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency.failuresByType
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrowExactly
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import java.io.IOException
import java.util.UUID
import kotlin.concurrent.thread
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.time.Duration.Companion.seconds

private const val RESULT = "result"
private val TIMEOUT = 10.seconds

private val jdbc = JdbcTemplate(PostgresTestContainer.dataSource)

/** The contract of AtomicOperatorPort kept by [AtomicTransactionOperator], on plain JDBC */
internal class AtomicTransactionOperatorIT : StringSpec({

    val sut = AtomicTransactionOperator(DataSourceTransactionManager(PostgresTestContainer.dataSource))

    beforeTest { PostgresTestContainer.cleanData() }

    "the changes of a block are committed and its result is returned" {
        // Given
        val block: suspend (AtomicOperationPort) -> String = {
            insertCourier()
            RESULT
        }

        // When
        val result = sut.executeAndAwait(block)

        // Then
        assertSoftly {
            result shouldBe RESULT
            storedCouriers() shouldBe 1
        }
    }

    "a block that fails is rolled back and its exception is rethrown as it is" {
        // Given: a checked exception, the kind a transaction template would wrap
        val block: suspend (AtomicOperationPort) -> Unit = {
            insertCourier()
            throw IOException("failure after the insert")
        }

        // When
        val failure = shouldThrowExactly<IOException> { sut.executeAndAwait(block) }

        // Then
        assertSoftly {
            failure.message shouldBe "failure after the insert"
            storedCouriers() shouldBe 0
        }
    }

    "a block marked for rollback runs to the end, returns its result and commits nothing" {
        // Given
        val block: suspend (AtomicOperationPort) -> String = { operation ->
            insertCourier()
            operation.rollback()
            insertCourier()
            RESULT
        }

        // When
        val result = sut.executeAndAwait(block)

        // Then
        assertSoftly {
            result shouldBe RESULT
            storedCouriers() shouldBe 0
        }
    }

    "a block marked for rollback twice is rolled back once" {
        // Given
        val block: suspend (AtomicOperationPort) -> Unit = { operation ->
            insertCourier()
            operation.rollback()
            operation.rollback()
        }

        // When
        sut.executeAndAwait(block)

        // Then
        storedCouriers() shouldBe 0
    }

    "a block inside a running one sees its changes and is committed with them" {
        // Given
        val block: suspend (AtomicOperationPort) -> Int = {
            insertCourier()
            sut.executeAndAwait { storedCouriers() }
        }

        // When
        val couriersSeenInside = sut.executeAndAwait(block)

        // Then
        assertSoftly {
            couriersSeenInside shouldBe 1
            storedCouriers() shouldBe 1
        }
    }

    "a block inside a running one marked for rollback rolls back the running one, which returns its result" {
        // Given
        val block: suspend (AtomicOperationPort) -> String = {
            insertCourier()
            sut.executeAndAwait { inner -> inner.rollback() }
            RESULT
        }

        // When
        val result = sut.executeAndAwait(block)

        // Then
        assertSoftly {
            result shouldBe RESULT
            storedCouriers() shouldBe 0
        }
    }

    "a block resumed from another thread goes on in its transaction" {
        // Given: an unconfined caller would go on right on the resuming thread
        @Suppress("InjectDispatcher", "Reason: the dispatcher of the caller is what the test is about")
        val unconfinedCaller = Dispatchers.Unconfined

        val block: suspend (AtomicOperationPort) -> Unit = { operation ->
            insertCourier()
            resumeFromAnotherThread()
            insertCourier()
            operation.rollback()
        }

        // When
        withContext(unconfinedCaller) { sut.executeAndAwait(block) }

        // Then
        storedCouriers() shouldBe 0
    }

    "blocks running at once have transactions of their own" {
        // Given: one of them is marked for rollback
        val blocks: List<suspend (AtomicOperationPort) -> Unit> = listOf(
            { operation ->
                insertCourier()
                operation.rollback()
            },
            { insertCourier() },
        )

        // When
        val outcomes = StartGate.run(
            threads = blocks.size,
            timeout = TIMEOUT,
        ) { thread ->
            runBlocking { sut.executeAndAwait(blocks[thread]) }
        }

        // Then
        assertSoftly {
            outcomes.failuresByType().shouldBeEmpty()
            storedCouriers() shouldBe 1
        }
    }
})

private fun insertCourier() {
    jdbc.update(
        "INSERT INTO couriers (id, name, location, status_id, transport_id) VALUES (?, 'Courier', '1,1', ?, ?)",
        UUID.randomUUID(),
        CourierStatus.FREE.id,
        Transport.PEDESTRIAN.id,
    )
}

private fun storedCouriers(): Int =
    checkNotNull(jdbc.queryForObject("SELECT count(*) FROM couriers", Int::class.javaObjectType))

/** Suspends until a thread of its own resumes it, as the callback of a client library does */
private suspend fun resumeFromAnotherThread() {
    suspendCoroutine { continuation -> thread { continuation.resume(Unit) } }
}
