package github.com.hukuta94.delivery.infrastructure.orm.ktorm.repository.domain

import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency.concurrentMovementTests
import github.com.hukuta94.delivery.infrastructure.orm.ktorm.KtormTransactionTestConfig
import io.kotest.core.spec.style.StringSpec
import org.springframework.context.annotation.AnnotationConfigApplicationContext

/**
 * Courier movement by several application instances at once on the Ktorm adapters, see [concurrentMovementTests]
 */
internal class KtormConcurrentMovementIT : StringSpec() {

    // Transactions as in the application: Ktorm's connectWithSpringSupport and the proxied KtormUnitOfWork
    private val context = AnnotationConfigApplicationContext(KtormTransactionTestConfig::class.java)

    init {
        afterSpec { context.close() }

        include(concurrentMovementTests(ktormPersistenceAdapters(context)))
    }
}
