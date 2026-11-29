package github.com.hukuta94.delivery.infrastructure.orm.ktorm.repository.domain

import github.com.hukuta94.delivery.core.application.event.EventSerializer
import github.com.hukuta94.delivery.infrastructure.orm.commons.AtomicTransactionOperator
import github.com.hukuta94.delivery.infrastructure.orm.commons.JdbcJobLockAdapter
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency.PersistenceAdapters
import github.com.hukuta94.delivery.infrastructure.orm.ktorm.repository.event.KtormOutboxEventRepository
import org.ktorm.database.Database
import org.springframework.context.ApplicationContext
import org.springframework.transaction.PlatformTransactionManager
import javax.sql.DataSource

/** The Ktorm adapters of [context] built from KtormTransactionTestConfig, with transactions as in the application */
internal fun ktormPersistenceAdapters(context: ApplicationContext): PersistenceAdapters {
    val database = context.getBean(Database::class.java)
    val outboxRepository = KtormOutboxEventRepository(
        database = database,
        eventSerializer = EventSerializer(),
    )
    return PersistenceAdapters(
        orderRepository = KtormOrderRepository(database),
        courierRepository = KtormCourierRepository(database),
        outboxEventRepository = outboxRepository,
        outboxRelayRepository = outboxRepository,
        atomicOperator = AtomicTransactionOperator(context.getBean(PlatformTransactionManager::class.java)),
        jobLock = JdbcJobLockAdapter(context.getBean(DataSource::class.java)),
    )
}
