package github.com.hukuta94.delivery.infrastructure.orm.spring.repository.domain

import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency.concurrentAssignmentTests
import github.com.hukuta94.delivery.infrastructure.orm.spring.integration.SpringJpaIntegrationSpec

/**
 * Courier assignment by several application instances at once on the Spring JPA adapters, see
 * [concurrentAssignmentTests]
 */
internal class OrmConcurrentAssignmentIT : SpringJpaIntegrationSpec() {
    init {
        include(concurrentAssignmentTests(ormPersistenceAdapters(context)))
    }
}
