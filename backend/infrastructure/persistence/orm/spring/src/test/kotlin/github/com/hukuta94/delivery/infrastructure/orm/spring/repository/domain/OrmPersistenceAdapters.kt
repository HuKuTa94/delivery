package github.com.hukuta94.delivery.infrastructure.orm.spring.repository.domain

import github.com.hukuta94.delivery.core.application.event.EventSerializer
import github.com.hukuta94.delivery.core.application.port.repository.UnitOfWorkPort
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency.PersistenceAdapters
import github.com.hukuta94.delivery.infrastructure.orm.spring.repository.SpringJpaUnitOfWorkAdapter
import github.com.hukuta94.delivery.infrastructure.orm.spring.repository.event.SpringJpaOutboxEventRepository
import github.com.hukuta94.delivery.infrastructure.orm.spring.repository.event.SpringJpaOutboxEventRepositoryAdapter
import org.springframework.aop.support.AopUtils
import org.springframework.context.ApplicationContext

/** The Spring JPA adapters of [context], with the production unit of work proxied for @Transactional */
internal fun ormPersistenceAdapters(context: ApplicationContext): PersistenceAdapters {
    val outboxRepository = SpringJpaOutboxEventRepositoryAdapter(
        outboxEventJpaRepository = context.getBean(SpringJpaOutboxEventRepository::class.java),
        eventSerializer = EventSerializer(),
    )
    val unitOfWork = context.autowireCapableBeanFactory
        .initializeBean(SpringJpaUnitOfWorkAdapter(), "unitOfWork") as UnitOfWorkPort
    check(AopUtils.isAopProxy(unitOfWork)) { "The unit of work must be a transactional proxy" }
    return PersistenceAdapters(
        orderRepository = OrmOrderRepositoryAdapter(context.getBean(OrderJpaRepository::class.java)),
        courierRepository = OrmCourierRepositoryAdapter(context.getBean(CourierJpaRepository::class.java)),
        outboxEventRepository = outboxRepository,
        outboxRelayRepository = outboxRepository,
        unitOfWork = unitOfWork,
    )
}
