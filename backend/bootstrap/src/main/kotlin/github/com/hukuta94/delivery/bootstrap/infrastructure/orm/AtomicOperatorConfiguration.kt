package github.com.hukuta94.delivery.bootstrap.infrastructure.orm

import github.com.hukuta94.delivery.core.application.port.AtomicOperatorPort
import github.com.hukuta94.delivery.infrastructure.orm.commons.AtomicTransactionOperator
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.transaction.PlatformTransactionManager

/** The atomic operator of both ORMs, imported by their configurations: either one runs in Spring transactions */
@Configuration
open class AtomicOperatorConfiguration {

    @Bean
    open fun atomicOperator(transactionManager: PlatformTransactionManager): AtomicOperatorPort =
        AtomicTransactionOperator(transactionManager)
}
