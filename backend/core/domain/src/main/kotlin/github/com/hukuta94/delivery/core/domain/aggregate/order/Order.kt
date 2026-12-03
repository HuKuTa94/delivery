package github.com.hukuta94.delivery.core.domain.aggregate.order

import github.com.hukuta94.delivery.core.domain.aggregate.Aggregate
import github.com.hukuta94.delivery.core.domain.aggregate.courier.Courier
import github.com.hukuta94.delivery.core.domain.common.Location
import java.util.UUID

class Order internal constructor(
    override val id: UUID,
    val location: Location,
) : Aggregate<UUID>() {

    lateinit var status: OrderStatus
        private set

    var courierId: UUID? = null
        private set

    // TODO add Either as return type
    fun assignCourier(courier: Courier) {
        if (status != OrderStatus.CREATED) {
            return
        }

        status = OrderStatus.ASSIGNED
        courierId = courier.id
        raiseDomainEvent(
            OrderAssignedEvent(
                eventId = UUID.randomUUID(),
                orderId = id,
                courierId = courier.id,
            )
        )
    }

    // TODO add Either as return type
    fun complete() {
        if (status == OrderStatus.ASSIGNED) {
            status = OrderStatus.COMPLETED
            raiseDomainEvent(
                OrderCompletedEvent(
                    eventId = UUID.randomUUID(),
                    orderId = id,
                )
            )
        }
    }

    companion object {
        fun create(
            id: UUID,
            location: Location,
            status: OrderStatus = OrderStatus.CREATED,
            courierId: UUID? = null,
        ): Order {
            return Order(
                id = id,
                location = location,
            ).apply {
                this.status = status
                this.courierId = courierId
            }
        }
    }
}
