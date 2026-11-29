package github.com.hukuta94.delivery.core.application.port

/**
 * Runs the block at once without a transaction: every repository call takes effect on its own.
 * [rolledBack]: the last block was marked for rollback.
 */
class AtomicOperatorFake : AtomicOperatorPort {

    var rolledBack = false
        private set

    override suspend fun <OUT> executeAndAwait(block: suspend (AtomicOperationPort) -> OUT): OUT {
        rolledBack = false
        return block(
            object : AtomicOperationPort {
                override fun rollback() {
                    rolledBack = true
                }
            },
        )
    }
}
