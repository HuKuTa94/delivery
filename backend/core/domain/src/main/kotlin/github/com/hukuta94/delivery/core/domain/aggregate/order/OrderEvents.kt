package github.com.hukuta94.delivery.core.domain.aggregate.order

import github.com.hukuta94.delivery.core.domain.DomainEvent
import java.util.*

data class OrderAssignedEvent(
    override val eventId: UUID,
    val orderId: UUID,
    val courierId: UUID,
) : DomainEvent()

data class OrderCompletedEvent(
    override val eventId: UUID,
    val orderId: UUID,
) : DomainEvent()
