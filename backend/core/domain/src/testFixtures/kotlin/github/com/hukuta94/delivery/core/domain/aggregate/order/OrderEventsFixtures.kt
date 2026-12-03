package github.com.hukuta94.delivery.core.domain.aggregate.order

import java.util.UUID

fun orderAssignedEvent(
    eventId: UUID = UUID.randomUUID(),
    orderId: UUID = UUID.randomUUID(),
    courierId: UUID = UUID.randomUUID(),
) = OrderAssignedEvent(
    eventId = eventId,
    orderId = orderId,
    courierId = courierId,
)

fun orderCompletedEvent(
    eventId: UUID = UUID.randomUUID(),
    orderId: UUID = UUID.randomUUID(),
) = OrderCompletedEvent(
    eventId = eventId,
    orderId = orderId,
)
