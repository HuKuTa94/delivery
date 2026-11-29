package github.com.hukuta94.delivery.infrastructure.orm.spring.repository.domain

import github.com.hukuta94.delivery.core.application.event.EventSerializer
import github.com.hukuta94.delivery.infrastructure.orm.commons.AtomicTransactionOperator
import github.com.hukuta94.delivery.infrastructure.orm.commons.JdbcJobLockAdapter
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency.PersistenceAdapters
import github.com.hukuta94.delivery.infrastructure.orm.spring.repository.event.SpringJpaOutboxEventRepository
import github.com.hukuta94.delivery.infrastructure.orm.spring.repository.event.SpringJpaOutboxEventRepositoryAdapter
import org.springframework.context.ApplicationContext
import org.springframework.transaction.PlatformTransactionManager
import javax.sql.DataSource

/** The Spring JPA adapters of [context], in transactions of its transaction manager as in the application */
internal fun ormPersistenceAdapters(context: ApplicationContext): PersistenceAdapters {
    val outboxRepository = SpringJpaOutboxEventRepositoryAdapter(
        outboxEventJpaRepository = context.getBean(SpringJpaOutboxEventRepository::class.java),
        eventSerializer = EventSerializer(),
    )
    return PersistenceAdapters(
        orderRepository = OrmOrderRepositoryAdapter(context.getBean(OrderJpaRepository::class.java)),
        courierRepository = OrmCourierRepositoryAdapter(context.getBean(CourierJpaRepository::class.java)),
        outboxEventRepository = outboxRepository,
        outboxRelayRepository = outboxRepository,
        atomicOperator = AtomicTransactionOperator(context.getBean(PlatformTransactionManager::class.java)),
        jobLock = JdbcJobLockAdapter(context.getBean(DataSource::class.java)),
    )
}
