package github.com.hukuta94.delivery.bootstrap.core.application.usecase

import github.com.hukuta94.delivery.core.application.usecase.courier.MoveCouriersUseCase
import github.com.hukuta94.delivery.core.application.usecase.courier.RegisterCourierUseCase
import github.com.hukuta94.delivery.core.domain.rule.CompleteOrderBusinessRule
import github.com.hukuta94.delivery.core.application.port.AtomicOperatorPort
import github.com.hukuta94.delivery.core.application.port.repository.domain.CourierRepositoryPort
import github.com.hukuta94.delivery.core.application.port.repository.domain.OrderRepositoryPort
import github.com.hukuta94.delivery.core.application.port.repository.event.OutboxEventRepositoryPort
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
open class CourierUseCaseConfiguration {

    @Bean
    open fun moveCouriersUseCase(
        orderRepository: OrderRepositoryPort,
        courierRepository: CourierRepositoryPort,
        completeOrderBusinessRule: CompleteOrderBusinessRule,
        atomicOperator: AtomicOperatorPort,
        outboxEventRepositoryPort: OutboxEventRepositoryPort,
    ) = MoveCouriersUseCase(
        orderRepository = orderRepository,
        courierRepository = courierRepository,
        completeOrderBusinessRule = completeOrderBusinessRule,
        atomicOperator = atomicOperator,
        outboxEventRepositoryPort = outboxEventRepositoryPort,
    )

    @Bean
    open fun registerCourierUseCase(courierRepository: CourierRepositoryPort) = RegisterCourierUseCase(
        courierRepository = courierRepository,
    )
}
