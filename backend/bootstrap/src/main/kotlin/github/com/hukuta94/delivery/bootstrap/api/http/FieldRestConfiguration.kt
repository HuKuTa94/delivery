package github.com.hukuta94.delivery.bootstrap.api.http

import github.com.hukuta94.delivery.api.http.field.FieldControllerV1
import github.com.hukuta94.delivery.core.application.query.field.GetFieldQuery
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
open class FieldRestConfiguration {
    @Bean
    open fun fieldControllerV1(getFieldQuery: GetFieldQuery) = FieldControllerV1(getFieldQuery)
}
