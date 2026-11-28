package github.com.hukuta94.delivery.bootstrap.infrastructure.persistence.inmemory

import github.com.hukuta94.delivery.core.application.query.field.GetFieldQuery
import github.com.hukuta94.delivery.infrastructure.persistence.inmemory.InMemoryGetFieldQuery
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * One [GetFieldQuery] for every `delivery.orm`: the field is read from the domain, not from the storage.
 */
@Configuration
open class InMemoryFieldQueryConfiguration {
    @Bean
    open fun inMemoryGetFieldQuery(): GetFieldQuery = InMemoryGetFieldQuery()
}
