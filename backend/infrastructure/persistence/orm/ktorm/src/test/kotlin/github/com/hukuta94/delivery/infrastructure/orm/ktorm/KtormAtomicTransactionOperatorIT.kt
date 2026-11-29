package github.com.hukuta94.delivery.infrastructure.orm.ktorm

import github.com.hukuta94.delivery.core.application.port.AtomicOperationPort
import github.com.hukuta94.delivery.core.application.port.repository.domain.CourierRepositoryPort
import github.com.hukuta94.delivery.core.domain.aggregate.courier.freeCourier
import github.com.hukuta94.delivery.infrastructure.orm.commons.AtomicTransactionOperator
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.PostgresTestContainer
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.transaction.PlatformTransactionManager

/** [AtomicTransactionOperator] over Ktorm's connectWithSpringSupport, as in the application */
internal class KtormAtomicTransactionOperatorIT : StringSpec() {

    private val context = AnnotationConfigApplicationContext(KtormTransactionTestConfig::class.java)
    private val courierRepository = context.getBean(CourierRepositoryPort::class.java)
    private val sut = AtomicTransactionOperator(context.getBean(PlatformTransactionManager::class.java))

    init {
        beforeTest { PostgresTestContainer.cleanData() }
        afterSpec { context.close() }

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
