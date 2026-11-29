package github.com.hukuta94.delivery.infrastructure.orm.spring.repository.domain

import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency.concurrentMovementTests
import github.com.hukuta94.delivery.infrastructure.orm.spring.integration.SpringJpaIntegrationSpec

/**
 * Courier movement by several application instances at once on the Spring JPA adapters, see
 * [concurrentMovementTests]
 */
internal class OrmConcurrentMovementIT : SpringJpaIntegrationSpec() {
    init {
        include(concurrentMovementTests(ormPersistenceAdapters(context)))
    }
}
