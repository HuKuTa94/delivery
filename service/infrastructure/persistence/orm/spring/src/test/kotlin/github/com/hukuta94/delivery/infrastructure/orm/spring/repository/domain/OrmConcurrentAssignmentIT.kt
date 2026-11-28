package github.com.hukuta94.delivery.infrastructure.orm.spring.repository.domain

import github.com.hukuta94.delivery.core.application.event.EventSerializer
import github.com.hukuta94.delivery.core.application.port.repository.UnitOfWorkPort
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency.AssignmentAdapters
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency.concurrentAssignmentTests
import github.com.hukuta94.delivery.infrastructure.orm.spring.integration.SpringJpaIntegrationSpec
import github.com.hukuta94.delivery.infrastructure.orm.spring.repository.SpringJpaUnitOfWorkAdapter
import github.com.hukuta94.delivery.infrastructure.orm.spring.repository.event.SpringJpaOutboxEventRepository
import github.com.hukuta94.delivery.infrastructure.orm.spring.repository.event.SpringJpaOutboxEventRepositoryAdapter
import org.springframework.aop.support.AopUtils

/**
 * Courier assignment by several application instances at once on the Spring JPA adapters, see
 * [concurrentAssignmentTests]
 */
internal class OrmConcurrentAssignmentIT : SpringJpaIntegrationSpec() {
    init {
        val outboxRepository = SpringJpaOutboxEventRepositoryAdapter(
            outboxEventJpaRepository = context.getBean(SpringJpaOutboxEventRepository::class.java),
            eventSerializer = EventSerializer(),
        )
        // The production adapter, proxied by the context as in the application: its @Transactional makes each use
        // case run one transaction (a fake unit of work would commit every repository call on its own)
        val unitOfWork = context.autowireCapableBeanFactory
            .initializeBean(SpringJpaUnitOfWorkAdapter(), "unitOfWork") as UnitOfWorkPort
        check(AopUtils.isAopProxy(unitOfWork)) { "The unit of work must be a transactional proxy" }
        val adapters = AssignmentAdapters(
            orderRepository = OrmOrderRepositoryAdapter(context.getBean(OrderJpaRepository::class.java)),
            courierRepository = OrmCourierRepositoryAdapter(context.getBean(CourierJpaRepository::class.java)),
            outboxEventRepository = outboxRepository,
            outboxRelayRepository = outboxRepository,
            unitOfWork = unitOfWork,
        )

        include(concurrentAssignmentTests(adapters))
    }
}
