package github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency

import github.com.hukuta94.delivery.core.application.event.EventDeserializer
import github.com.hukuta94.delivery.core.application.event.inoutbox.BoxEventMessage
import github.com.hukuta94.delivery.core.application.event.inoutbox.BoxEventMessageStatus
import github.com.hukuta94.delivery.core.application.port.repository.UnitOfWorkPort
import github.com.hukuta94.delivery.core.application.port.repository.domain.CourierRepositoryPort
import github.com.hukuta94.delivery.core.application.port.repository.domain.OrderRepositoryPort
import github.com.hukuta94.delivery.core.application.port.repository.event.BoxEventMessageRelayRepositoryPort
import github.com.hukuta94.delivery.core.application.port.repository.event.OutboxEventRepositoryPort
import github.com.hukuta94.delivery.core.domain.DomainEvent
import github.com.hukuta94.delivery.core.domain.aggregate.courier.Transport
import github.com.hukuta94.delivery.core.domain.aggregate.courier.busyCourier
import github.com.hukuta94.delivery.core.domain.aggregate.courier.freeCourier
import github.com.hukuta94.delivery.core.domain.aggregate.order.assignedOrder
import github.com.hukuta94.delivery.core.domain.aggregate.order.createdOrder
import github.com.hukuta94.delivery.core.domain.common.Location
import github.com.hukuta94.delivery.core.domain.common.randomLocation
import java.util.UUID
import kotlin.random.Random

/** Couriers or orders of a kind per round, unless a scenario gives the count */
internal const val DELIVERIES = 3

private const val SEED = 42
private const val OUTBOX_READ_LIMIT = 10_000

private val eventDeserializer = EventDeserializer()

/**
 * The adapters of one ORM for [concurrentAssignmentTests] and [concurrentMovementTests]:
 * - [unitOfWork] opens real transactions: a fake one commits every call on its own and hides the race;
 * - [outboxRelayRepository] reads back what [outboxEventRepository] stores, usually the same adapter.
 */
class PersistenceAdapters(
    val orderRepository: OrderRepositoryPort,
    val courierRepository: CourierRepositoryPort,
    val outboxEventRepository: OutboxEventRepositoryPort,
    val outboxRelayRepository: BoxEventMessageRelayRepositoryPort,
    val unitOfWork: UnitOfWorkPort,
)

/**
 * Stores the data of a round through the adapters:
 * - [DELIVERIES] of a kind unless the count is given;
 * - at the location given or a random one of the seeded [random]: the same data on every run.
 */
internal class RoundData(
    private val adapters: PersistenceAdapters,
) {
    val random = Random(SEED)

    fun freeCouriers(
        count: Int = DELIVERIES,
        at: Location? = null,
    ) {
        repeat(count) {
            adapters.courierRepository.add(freeCourier(location = at ?: randomLocation(random)))
        }
    }

    fun createdOrders(
        count: Int = DELIVERIES,
        at: Location? = null,
    ) {
        repeat(count) {
            adapters.orderRepository.add(createdOrder(location = at ?: randomLocation(random)))
        }
    }

    /** Busy couriers with an order each: at a random location or [stepsAway] steps of the courier away */
    fun busyCouriersWithOrders(
        count: Int = DELIVERIES,
        transport: Transport? = null,
        stepsAway: Int? = null,
    ) {
        repeat(count) {
            val courier = busyCourier(
                transport = transport,
                location = randomLocation(random),
            )
            val orderLocation = when (stepsAway) {
                null -> randomLocation(random)
                else -> locationStepsAway(
                    from = courier.location,
                    steps = stepsAway,
                    speed = courier.transport.speed,
                )
            }
            adapters.courierRepository.add(courier)
            adapters.orderRepository.add(
                assignedOrder(
                    location = orderLocation,
                    courier = courier,
                )
            )
        }
    }

    // Every step but the last covers the whole speed, the last one 1 to speed
    private fun locationStepsAway(
        from: Location,
        steps: Int,
        speed: Int,
    ): Location {
        val distances = (steps - 1) * speed + 1..steps * speed
        return generateSequence { randomLocation(random) }.first { from.distanceTo(it) in distances }
    }
}

/** The events of [type] in the outbox */
internal fun <E : DomainEvent> PersistenceAdapters.outboxEvents(type: Class<E>): List<E> {
    var messages = emptyList<BoxEventMessage>()
    // The relay adapters read the outbox with row locks, which need a transaction
    unitOfWork.executeInTransaction {
        messages = outboxRelayRepository.findMessagesInStatuses(
            statuses = setOf(BoxEventMessageStatus.TO_BE_PROCESSED),
            batchSize = OUTBOX_READ_LIMIT,
        )
    }
    return messages
        .filter { it.eventType == type }
        .map { message ->
            val event = eventDeserializer.deserialize(
                serializedEvent = message.payload,
                eventClassType = type,
            )
            type.cast(event)
        }
}

/** What [of] finds wrong in each round, prefixed with the round number */
internal fun <R> List<R>.violations(of: (R) -> List<String>): List<String> =
    flatMapIndexed { index, round ->
        of(round).map { "round ${index + 1}: $it" }
    }

/** BUSY couriers without an ASSIGNED order and the other way round; [assignedOrders] maps order to courier */
internal fun couriersOutOfStepWithOrders(
    assignedOrders: Map<UUID, UUID>,
    busyCourierIds: Set<UUID>,
): List<String> {
    val couriersWithOrders = assignedOrders.values.toSet()
    val busyWithoutOrder = (busyCourierIds - couriersWithOrders)
        .map { "courier $it is BUSY without an ASSIGNED order" }
    val assignedToNotBusy = assignedOrders
        .filterValues { it !in busyCourierIds }
        .map { (order, courier) -> "order $order is ASSIGNED to courier $courier, who is not BUSY" }
    return busyWithoutOrder + assignedToNotBusy
}
