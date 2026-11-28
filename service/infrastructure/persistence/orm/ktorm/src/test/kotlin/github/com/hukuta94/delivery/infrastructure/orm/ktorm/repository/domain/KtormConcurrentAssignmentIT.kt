package github.com.hukuta94.delivery.infrastructure.orm.ktorm.repository.domain

import github.com.hukuta94.delivery.core.application.event.EventSerializer
import github.com.hukuta94.delivery.core.application.port.repository.UnitOfWorkPort
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency.AssignmentAdapters
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency.concurrentAssignmentTests
import github.com.hukuta94.delivery.infrastructure.orm.ktorm.KtormTransactionTestConfig
import github.com.hukuta94.delivery.infrastructure.orm.ktorm.repository.event.KtormOutboxEventRepository
import io.kotest.core.spec.style.StringSpec
import org.ktorm.database.Database
import org.springframework.context.annotation.AnnotationConfigApplicationContext

/**
 * Courier assignment by several application instances at once on the Ktorm adapters, see [concurrentAssignmentTests]
 */
internal class KtormConcurrentAssignmentIT : StringSpec() {

    // Transactions as in the application: Ktorm's connectWithSpringSupport and the proxied KtormUnitOfWork
    private val context = AnnotationConfigApplicationContext(KtormTransactionTestConfig::class.java)

    init {
        afterSpec { context.close() }

        val database = context.getBean(Database::class.java)
        val outboxRepository = KtormOutboxEventRepository(
            database = database,
            eventSerializer = EventSerializer(),
        )
        val adapters = AssignmentAdapters(
            orderRepository = KtormOrderRepository(database),
            courierRepository = KtormCourierRepository(database),
            outboxEventRepository = outboxRepository,
            outboxRelayRepository = outboxRepository,
            unitOfWork = context.getBean(UnitOfWorkPort::class.java),
        )

        include(concurrentAssignmentTests(adapters))
    }
}
