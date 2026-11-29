package github.com.hukuta94.delivery.infrastructure.orm.ktorm

import github.com.hukuta94.delivery.core.application.port.repository.domain.CourierRepositoryPort
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.PostgresTestContainer
import github.com.hukuta94.delivery.infrastructure.orm.ktorm.repository.domain.KtormCourierRepository
import org.ktorm.database.Database
import org.ktorm.support.postgresql.PostgreSqlDialect
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.transaction.PlatformTransactionManager
import javax.sql.DataSource

/** Ktorm in Spring transactions, as in the application */
@Configuration
open class KtormTransactionTestConfig {

    // The pool of all specs: closing a context must not close it
    @Bean(destroyMethod = "")
    open fun dataSource(): DataSource = PostgresTestContainer.dataSource

    @Bean
    open fun transactionManager(dataSource: DataSource): PlatformTransactionManager =
        DataSourceTransactionManager(dataSource)

    @Bean
    open fun ktormDatabase(dataSource: DataSource): Database =
        Database.connectWithSpringSupport(
            dataSource = dataSource,
            dialect = PostgreSqlDialect()
        )

    @Bean
    open fun courierRepository(database: Database): CourierRepositoryPort = KtormCourierRepository(database)
}
