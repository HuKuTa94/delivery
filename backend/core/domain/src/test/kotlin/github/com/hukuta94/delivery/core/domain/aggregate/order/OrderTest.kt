package github.com.hukuta94.delivery.core.domain.aggregate.order

import github.com.hukuta94.delivery.core.domain.aggregate.courier.freeCourier
import github.com.hukuta94.delivery.core.domain.common.randomLocation
import io.kotest.assertions.assertSoftly
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.util.*

class OrderTest : StringSpec({

    "new order is created in correct status and state" {
        // Given
        val id = UUID.randomUUID()
        val location = randomLocation()

        // When
        val order = Order.create(
            id = id,
            location = location,
        )

        // Then
        assertSoftly {
            order.status shouldBe OrderStatus.CREATED
            order.courierId shouldBe null
        }
    }

    "created order can be assigned to courier" {
        // Given
        val order = createdOrder()
        val courier = freeCourier()

        // When
        order.assignCourier(courier)

        // Then
        assertSoftly {
            order.status shouldBe OrderStatus.ASSIGNED
            order.courierId shouldBe courier.id
        }
    }

    "assigned order can not be reassigned to other courier" {
        // Given
        val order = assignedOrder()
        val otherCourier = freeCourier()

        // When
        order.assignCourier(otherCourier)

        // Then
        order.courierId shouldNotBe otherCourier.id
    }

    "completed order can not be assigned to courier" {
        // Given
        val order = completedOrder().apply {
            popDomainEvents() // drop the fixture's events
        }
        val courier = freeCourier()

        // When
        order.assignCourier(courier)

        // Then
        assertSoftly {
            order.status shouldBe OrderStatus.COMPLETED
            order.popDomainEvents().shouldBeEmpty()
        }
    }

    "assigned order can be completed" {
        // Given
        val order = assignedOrder()

        // When
        order.complete()

        // Then
        order.status shouldBe OrderStatus.COMPLETED
    }

    "created order can not be completed" {
        // Given
        val order = createdOrder()

        // When
        order.complete()

        // Then
        assertSoftly {
            order.status shouldBe OrderStatus.CREATED
            order.popDomainEvents().shouldBeEmpty()
        }
    }

    "completed order can not be completed again" {
        // Given
        val order = completedOrder().apply {
            popDomainEvents() // drop the fixture's events
        }

        // When
        order.complete()

        // Then
        assertSoftly {
            order.status shouldBe OrderStatus.COMPLETED
            order.popDomainEvents().shouldBeEmpty()
        }
    }

    "raise order assigned domain event when order is assigned courier" {
        // Given
        val order = assignedOrder()

        // When
        val actualDomainEvent = order.popDomainEvents().last() as OrderAssignedEvent

        // Then
        assertSoftly {
            actualDomainEvent::class shouldBe OrderAssignedEvent::class
            actualDomainEvent.orderId shouldBe order.id
            actualDomainEvent.courierId shouldBe order.courierId
        }
    }

    "raise order completed domain event when order is completed" {
        // Given
        val order = completedOrder()

        // When
        val actualDomainEvent = order.popDomainEvents().last() as OrderCompletedEvent

        // Then
        assertSoftly {
            actualDomainEvent::class shouldBe OrderCompletedEvent::class
            actualDomainEvent.orderId shouldBe order.id
        }
    }
})
