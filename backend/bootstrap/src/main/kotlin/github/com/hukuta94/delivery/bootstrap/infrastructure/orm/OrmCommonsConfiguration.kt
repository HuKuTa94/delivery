package github.com.hukuta94.delivery.bootstrap.infrastructure.orm

import github.com.hukuta94.delivery.core.application.port.AtomicOperatorPort
import github.com.hukuta94.delivery.core.application.port.JobLockPort
import github.com.hukuta94.delivery.infrastructure.orm.commons.AtomicTransactionOperator
import github.com.hukuta94.delivery.infrastructure.orm.commons.JdbcJobLockAdapter
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.transaction.PlatformTransactionManager
import javax.sql.DataSource

/** Ports both ORMs implement the same way, in Spring transactions; imported by their configurations */
@Configuration
open class OrmCommonsConfiguration {

    @Bean
    open fun atomicOperator(transactionManager: PlatformTransactionManager): AtomicOperatorPort =
        AtomicTransactionOperator(transactionManager)

    @Bean
    open fun jobLock(dataSource: DataSource): JobLockPort = JdbcJobLockAdapter(dataSource)
}
