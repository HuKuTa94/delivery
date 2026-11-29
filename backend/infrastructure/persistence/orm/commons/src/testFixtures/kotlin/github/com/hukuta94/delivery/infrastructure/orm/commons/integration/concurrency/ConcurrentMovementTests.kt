package github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency

import github.com.hukuta94.delivery.core.application.port.repository.domain.OrderRepositoryPort
import github.com.hukuta94.delivery.core.application.usecase.courier.MoveCouriersUseCase
import github.com.hukuta94.delivery.core.application.usecase.order.AssignCourierToOrderUseCase
import github.com.hukuta94.delivery.core.domain.aggregate.courier.Courier
import github.com.hukuta94.delivery.core.domain.aggregate.courier.CourierStatus
import github.com.hukuta94.delivery.core.domain.aggregate.courier.Transport
import github.com.hukuta94.delivery.core.domain.aggregate.courier.busyCourier
import github.com.hukuta94.delivery.core.domain.aggregate.order.Order
import github.com.hukuta94.delivery.core.domain.aggregate.order.OrderCompletedEvent
import github.com.hukuta94.delivery.core.domain.aggregate.order.OrderStatus
import github.com.hukuta94.delivery.core.domain.aggregate.order.assignedOrder
import github.com.hukuta94.delivery.core.domain.aggregate.order.createdOrder
import github.com.hukuta94.delivery.core.domain.common.Location
import github.com.hukuta94.delivery.core.domain.common.location
import github.com.hukuta94.delivery.core.domain.common.maxLocation
import github.com.hukuta94.delivery.core.domain.common.minLocation
import github.com.hukuta94.delivery.core.domain.rule.impl.CompleteOrderBusinessRuleImpl
import github.com.hukuta94.delivery.core.domain.rule.impl.DispatchOrderToCourierBusinessRuleImpl
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.PostgresTestContainer
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.withClue
import io.kotest.core.factory.TestFactory
import io.kotest.core.spec.style.stringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.maps.shouldBeEmpty
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val MOVERS = 4
private const val ROUNDS = 30
private const val ASSIGNMENTS_ALONGSIDE = 5
private val ROUND_TIMEOUT = 10.seconds

/** Movers of a round start at once: the round is one tick of the movement */
private val TICK = 1.minutes

/**
 * Courier movement by several instances at once:
 * - [MOVERS] use cases, each in its own transaction, start together at a [StartGate];
 * - expected: a busy courier makes one step per round, however many instances run;
 * - racing scenarios repeat [ROUNDS] rounds, the last test fixes the order of the steps.
 */
fun concurrentMovementTests(adapters: PersistenceAdapters): TestFactory = stringSpec {
    val sut = ConcurrentMovement(adapters)

    RACING_SCENARIOS.forEach { scenario ->
        "movers at once ${scenario.name} keep the movement consistent" {
            // Given: the data of every round, see RACING_SCENARIOS

            // When
            val rounds = sut.rounds(scenario)

            // Then
            rounds.shouldKeepMovementConsistent()
        }
    }

    "a completion and an assignment committed between the reads of another mover keep the movement consistent" {
        // Given: a courier a step from its order, a created order far away
        val given: () -> Unit = {
            val courier = busyCourier(
                location = location(
                    x = 10,
                    y = 9,
                ),
            )
            adapters.courierRepository.add(courier)
            adapters.orderRepository.add(
                assignedOrder(
                    location = maxLocation(),
                    courier = courier,
                )
            )
            adapters.orderRepository.add(createdOrder(location = minLocation()))
        }

        // When
        val round = sut.roundWithChangesBetweenReads(given = given)

        // Then
        listOf(round).shouldKeepMovementConsistent()
    }
}

/** Scenarios that race by timing, on fresh data every round */
private val RACING_SCENARIOS = listOf(
    // Every mover that read before the first commit completes the orders again
    MovementScenario(
        name = "over couriers a step from their orders",
        given = { busyCouriersWithOrders(stepsAway = 1) },
    ),
    // A mover that reads after another commit steps the couriers once more
    MovementScenario(
        name = "over couriers several steps from their orders",
        given = { busyCouriersWithOrders(stepsAway = 3) },
    ),
    // Steps of every speed, some of them completing the order
    MovementScenario(
        name = "over couriers of every transport",
        given = {
            Transport.entries.forEach { transport ->
                busyCouriersWithOrders(
                    count = 1,
                    transport = transport,
                    stepsAway = 1,
                )
                busyCouriersWithOrders(
                    count = 1,
                    transport = transport,
                    stepsAway = 2,
                )
            }
        },
    ),
    // A stale mover may free a courier again under its new order or step it twice
    MovementScenario(
        name = "while assignment gives orders to free and freed couriers",
        given = {
            busyCouriersWithOrders(stepsAway = 1)
            freeCouriers()
            createdOrders(count = 2 * DELIVERIES)
        },
        assignmentAlongside = true,
    ),
    MovementScenario(
        name = "with no busy couriers",
        given = {
            freeCouriers()
            createdOrders()
        },
    ),
)

/** [given]: the data of a round; [assignmentAlongside]: assignment runs during the round */
private class MovementScenario(
    val name: String,
    val given: RoundData.() -> Unit,
    val assignmentAlongside: Boolean = false,
)

private fun List<MovementRound>.shouldKeepMovementConsistent() {
    assertSoftly {
        withClue("every BUSY courier has exactly one ASSIGNED order and the other way round") {
            violations { round ->
                couriersOutOfStepWithOrders(
                    assignedOrders = round.assignedOrders,
                    busyCourierIds = round.busyCourierIds,
                )
            }.shouldBeEmpty()
        }
        withClue("one OrderCompletedEvent per completed order") {
            violations { it.completionEventsOutOfStep() }.shouldBeEmpty()
        }
        withClue("a courier makes at most one step in a round, toward its order") {
            violations { it.wrongSteps() }.shouldBeEmpty()
        }
        withClue("no mover fails: a conflict with another instance is an expected outcome") {
            flatMap { it.moverOutcomes }.failuresByType().shouldBeEmpty()
        }
        withClue("the assignment alongside doesn't fail on the data the movers leave") {
            flatMap { it.assignmentOutcomes }.failuresByType().shouldBeEmpty()
        }
        withClue("every busy courier makes its step") {
            violations { it.missedSteps() }.shouldBeEmpty()
        }
    }
}

/** Runs the rounds: one use case per instance, all on the same adapters, i.e. one database */
private class ConcurrentMovement(
    private val adapters: PersistenceAdapters,
) {
    private val movers = List(MOVERS) { mover(adapters.orderRepository) }
    private val assigner = AssignCourierToOrderUseCase(
        orderRepository = adapters.orderRepository,
        courierRepository = adapters.courierRepository,
        dispatchOrderToCourierBusinessRule = DispatchOrderToCourierBusinessRuleImpl(),
        atomicOperator = adapters.atomicOperator,
        outboxEventRepositoryPort = adapters.outboxEventRepository,
        jobLock = adapters.jobLock,
    )

    /** [ROUNDS] rounds, each on a clean database, with every mover and the assignment alongside started at once */
    suspend fun rounds(scenario: MovementScenario): List<MovementRound> {
        // The same data on every run, fresh data in every round
        val data = RoundData(adapters)
        // Repeated: a single run reads before the movers commit and never sees the couriers they free
        val alongside = suspend { repeat(ASSIGNMENTS_ALONGSIDE) { assigner() } }
            .takeIf { scenario.assignmentAlongside }
        return List(ROUNDS) {
            round(
                given = { scenario.given(data) },
                moverRuns = movers.map { mover -> suspend { mover() } },
                alongside = alongside,
            )
        }
    }

    /**
     * One round with a fixed order of steps:
     * - one mover reads the busy couriers and waits;
     * - another mover runs and commits, then the assignment;
     * - the first mover reads the assigned orders and goes on.
     */
    suspend fun roundWithChangesBetweenReads(given: () -> Unit): MovementRound {
        val otherMover = mover(adapters.orderRepository)
        // The others run before getAllAssigned, the second read, on their own thread: not to join this transaction
        val waitingMover = mover(
            orderRepository = object : OrderRepositoryPort by adapters.orderRepository {
                override fun getAllAssigned(): Collection<Order> {
                    var failure: Throwable? = null
                    thread {
                        failure = runCatching {
                            runBlocking {
                                otherMover()
                                assigner()
                            }
                        }.exceptionOrNull()
                    }.join()
                    failure?.let { throw it }
                    return adapters.orderRepository.getAllAssigned()
                }
            },
        )
        return round(
            given = given,
            moverRuns = listOf(waitingMover::invoke),
            alongside = null,
        )
    }

    private suspend fun round(
        given: () -> Unit,
        moverRuns: List<suspend () -> Unit>,
        alongside: (suspend () -> Unit)?,
    ): MovementRound {
        PostgresTestContainer.cleanData()
        given()
        val couriersBefore = (adapters.courierRepository.getAllFree() + adapters.courierRepository.getAllBusy())
            .associateBy { it.id }
        val ordersBefore = adapters.orderRepository.getAllNotCompleted().associateBy { it.id }
        val actions = moverRuns + listOfNotNull(alongside)

        val outcomes = StartGate.run(
            threads = actions.size,
            timeout = ROUND_TIMEOUT,
        ) { thread ->
            actions[thread]()
        }

        return MovementRound(
            moverOutcomes = outcomes.take(moverRuns.size),
            assignmentOutcomes = outcomes.drop(moverRuns.size),
            couriersBefore = couriersBefore,
            ordersBefore = ordersBefore,
            couriersAfter = couriersBefore.keys.associateWith { adapters.courierRepository.getById(it) },
            ordersAfter = ordersBefore.keys.associateWith { adapters.orderRepository.getById(it) },
            completedEvents = adapters.outboxEvents(OrderCompletedEvent::class.java),
        )
    }

    private fun mover(orderRepository: OrderRepositoryPort) = MoveCouriersUseCase(
        orderRepository = orderRepository,
        courierRepository = adapters.courierRepository,
        completeOrderBusinessRule = CompleteOrderBusinessRuleImpl(),
        atomicOperator = adapters.atomicOperator,
        outboxEventRepositoryPort = adapters.outboxEventRepository,
        jobLock = adapters.jobLock,
        minInterval = TICK,
    )
}

/** The state before and after a round; no order is completed before it */
private class MovementRound(
    val moverOutcomes: List<Result<Unit>>,
    val assignmentOutcomes: List<Result<Unit>>,
    private val couriersBefore: Map<UUID, Courier>,
    private val ordersBefore: Map<UUID, Order>,
    private val couriersAfter: Map<UUID, Courier>,
    private val ordersAfter: Map<UUID, Order>,
    private val completedEvents: List<OrderCompletedEvent>,
) {
    val assignedOrders: Map<UUID, UUID> = ordersAfter.values
        .filter { it.status == OrderStatus.ASSIGNED }
        .associate { order -> order.id to checkNotNull(order.courierId) }
    val busyCourierIds: Set<UUID> = couriersAfter.values
        .filter { it.status == CourierStatus.BUSY }
        .map { it.id }
        .toSet()

    /** Completed orders without exactly one OrderCompletedEvent, and events of orders not completed */
    fun completionEventsOutOfStep(): List<String> {
        val completedInRound = ordersAfter.filterValues { it.status == OrderStatus.COMPLETED }.keys
        val eventsByOrder = completedEvents.groupingBy { it.orderId }.eachCount()
        val completedNotOnce = completedInRound.mapNotNull { order ->
            val events = eventsByOrder[order] ?: 0
            "order $order is COMPLETED with $events OrderCompletedEvents".takeIf { events != 1 }
        }
        val eventsOfOrdersNotCompleted = (eventsByOrder.keys - completedInRound)
            .map { "order $it was not completed by the round, but has an OrderCompletedEvent" }
        return completedNotOnce + eventsOfOrdersNotCompleted
    }

    /** Couriers that moved other than one step toward their order, see [ordersOf] */
    fun wrongSteps(): List<String> = couriersBefore.values.mapNotNull { before ->
        val after = couriersAfter.getValue(before.id).location
        val orders = ordersOf(before)
        val moved = after != before.location
        val stepped = orders.any { order ->
            isOneStep(
                courier = before,
                to = after,
                toward = order.location,
            )
        }
        val orderLocations = orders.map { "${it.id} at ${it.location}" }
        val violation = "${before.transport} courier ${before.id} moved from ${before.location} to $after, " +
            "not one step toward its orders $orderLocations"
        violation.takeIf { moved && !stepped }
    }

    /** Busy couriers that didn't move although away from their order */
    fun missedSteps(): List<String> = couriersBefore.values
        .filter { it.status == CourierStatus.BUSY }
        .mapNotNull { before ->
            val after = couriersAfter.getValue(before.id).location
            val order = ordersOf(before).single()
            "courier ${before.id} is still at $after, its order ${order.id} is at ${order.location}"
                .takeIf { after == before.location && after != order.location }
        }

    // A busy courier steps toward its order at the start, a free one toward the orders it got in the round
    private fun ordersOf(courier: Courier): List<Order> = when (courier.status) {
        CourierStatus.BUSY -> ordersBefore.values.filter { it.courierId == courier.id }
        CourierStatus.FREE -> ordersAfter.values.filter { order ->
            order.courierId == courier.id && ordersBefore.getValue(order.id).courierId == null
        }
    }

    /** One step: the distance to [toward] shrinks by the speed (or to zero), [to] is that far from the courier */
    private fun isOneStep(
        courier: Courier,
        to: Location,
        toward: Location,
    ): Boolean {
        val distance = courier.location.distanceTo(toward)
        val step = minOf(courier.transport.speed, distance)
        return courier.location.distanceTo(to) == step && to.distanceTo(toward) == distance - step
    }
}
