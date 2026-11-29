package github.com.hukuta94.delivery.infrastructure.orm.commons

import github.com.hukuta94.delivery.core.application.port.AtomicOperationPort
import github.com.hukuta94.delivery.core.application.port.AtomicOperatorPort
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.runBlocking
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.TransactionStatus
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext

/**
 * [AtomicOperatorPort] over a Spring transaction of [transactionManager], the same for every ORM:
 * - the transaction is bound to its thread, so the block runs there in [runBlocking] and may suspend;
 * - code the block runs on another dispatcher is outside the transaction;
 * - a call inside a running block joins it.
 */
class AtomicTransactionOperator(
    private val transactionManager: PlatformTransactionManager,
) : AtomicOperatorPort {

    override suspend fun <OUT> executeAndAwait(block: suspend (AtomicOperationPort) -> OUT): OUT {
        val context = currentCoroutineContext()
        val running = context[AtomicOperationByTransactionStatus]
        if (running != null) {
            return block(running)
        }

        val status = transactionManager.getTransaction(TransactionDefinition.withDefaults())
        val operation = AtomicOperationByTransactionStatus(status)

        @Suppress(
            "TooGenericExceptionCaught",
            "Reason: whatever the block throws rolls the transaction back and is rethrown as it is",
        )
        val result = try {
            // Without the caller's dispatcher: the event loop of runBlocking keeps the block on this thread
            runBlocking(context.minusKey(ContinuationInterceptor) + operation) {
                block(operation)
            }
        } catch (failure: Throwable) {
            rollback(
                status = status,
                failure = failure,
            )
            throw failure
        }
        transactionManager.commit(status)
        return result
    }

    // A failed rollback doesn't hide the failure of the block
    private fun rollback(
        status: TransactionStatus,
        failure: Throwable,
    ) {
        runCatching { transactionManager.rollback(status) }
            .onFailure { failure.addSuppressed(it) }
    }
}

/** [AtomicOperationPort] of a running transaction, kept in the context of its block for the calls that join it */
private class AtomicOperationByTransactionStatus(
    private val status: TransactionStatus,
) : AbstractCoroutineContextElement(
    key = Key,
), AtomicOperationPort {

    override fun rollback() {
        status.setRollbackOnly()
    }

    companion object Key : CoroutineContext.Key<AtomicOperationByTransactionStatus>
}
