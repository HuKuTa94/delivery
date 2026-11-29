package github.com.hukuta94.delivery.infrastructure.orm.spring.repository

import github.com.hukuta94.delivery.core.application.port.AtomicOperationPort
import github.com.hukuta94.delivery.core.domain.aggregate.courier.freeCourier
import github.com.hukuta94.delivery.infrastructure.orm.commons.AtomicTransactionOperator
import github.com.hukuta94.delivery.infrastructure.orm.spring.integration.SpringJpaIntegrationSpec
import github.com.hukuta94.delivery.infrastructure.orm.spring.repository.domain.CourierJpaRepository
import github.com.hukuta94.delivery.infrastructure.orm.spring.repository.domain.OrmCourierRepositoryAdapter
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.springframework.transaction.PlatformTransactionManager

/** [AtomicTransactionOperator] over the JPA transaction manager, as in the application */
internal class OrmAtomicTransactionOperatorIT : SpringJpaIntegrationSpec() {
    init {
        val courierRepository = OrmCourierRepositoryAdapter(context.getBean(CourierJpaRepository::class.java))
        val sut = AtomicTransactionOperator(context.getBean(PlatformTransactionManager::class.java))

        "a courier added in a block is stored" {
            // Given
            val courier = freeCourier()

            // When
            sut.executeAndAwait { courierRepository.add(courier) }

            // Then
            courierRepository.existsById(courier.id) shouldBe true
        }

        "a courier added in a block that fails is not stored" {
            // Given
            val courier = freeCourier()
            val block: suspend (AtomicOperationPort) -> Unit = {
                courierRepository.add(courier)
                error("failure after the insert")
            }

            // When
            shouldThrow<IllegalStateException> { sut.executeAndAwait(block) }

            // Then
            courierRepository.existsById(courier.id) shouldBe false
        }

        "a courier added in a block marked for rollback is not stored" {
            // Given
            val courier = freeCourier()
            val block: suspend (AtomicOperationPort) -> Unit = { operation ->
                courierRepository.add(courier)
                operation.rollback()
            }

            // When
            sut.executeAndAwait(block)

            // Then
            courierRepository.existsById(courier.id) shouldBe false
        }
    }
}
