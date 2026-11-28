package github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency

import github.com.hukuta94.delivery.core.application.event.EventDeserializer
import github.com.hukuta94.delivery.core.application.event.inoutbox.BoxEventMessage
import github.com.hukuta94.delivery.core.application.event.inoutbox.BoxEventMessageStatus
import github.com.hukuta94.delivery.core.application.port.repository.UnitOfWorkPort
import github.com.hukuta94.delivery.core.application.port.repository.domain.CourierRepositoryPort
import github.com.hukuta94.delivery.core.application.port.repository.domain.OrderRepositoryPort
import github.com.hukuta94.delivery.core.application.port.repository.event.BoxEventMessageRelayRepositoryPort
import github.com.hukuta94.delivery.core.application.port.repository.event.OutboxEventRepositoryPort
import github.com.hukuta94.delivery.core.application.usecase.order.AssignCourierToOrderUseCase
import github.com.hukuta94.delivery.core.domain.aggregate.courier.Courier
import github.com.hukuta94.delivery.core.domain.aggregate.courier.busyCourier
import github.com.hukuta94.delivery.core.domain.aggregate.courier.freeCourier
import github.com.hukuta94.delivery.core.domain.aggregate.order.OrderAssignedEvent
import github.com.hukuta94.delivery.core.domain.aggregate.order.assignedOrder
import github.com.hukuta94.delivery.core.domain.aggregate.order.createdOrder
import github.com.hukuta94.delivery.core.domain.common.Location
import github.com.hukuta94.delivery.core.domain.common.maxLocation
import github.com.hukuta94.delivery.core.domain.common.minLocation
import github.com.hukuta94.delivery.core.domain.common.randomLocation
import github.com.hukuta94.delivery.core.domain.rule.impl.DispatchOrderToCourierBusinessRuleImpl
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.PostgresTestContainer
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.withClue
import io.kotest.core.factory.TestFactory
import io.kotest.core.spec.style.stringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.maps.shouldBeEmpty
import java.util.UUID
import kotlin.concurrent.thread
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

private const val ASSIGNERS = 4
private const val ROUNDS = 30
private const val DELIVERIES = 3
private const val SEED = 42
private const val OUTBOX_READ_LIMIT = 10_000
private val ROUND_TIMEOUT = 10.seconds

/**
 * The adapters of one ORM for [concurrentAssignmentTests]. [unitOfWork] must open real transactions, as in the
 * application: a fake one commits every repository call on its own and hides the race.
 * [outboxRelayRepository] reads back the events [outboxEventRepository] stores, usually it is the same adapter.
 */
class AssignmentAdapters(
    val orderRepository: OrderRepositoryPort,
    val courierRepository: CourierRepositoryPort,
    val outboxEventRepository: OutboxEventRepositoryPort,
    val outboxRelayRepository: BoxEventMessageRelayRepositoryPort,
    val unitOfWork: UnitOfWorkPort,
)

/**
 * Courier assignment run by several application instances, or several threads of one, at the same moment.
 * For the database N instances are N assignment use cases at once, each in a transaction of its own, so every round
 * starts [ASSIGNERS] of them at a [StartGate] on fresh data, in some scenarios with one more thread changing the data
 * under them.
 *
 * Assignment reads created orders and free couriers without locks, in two statements that may see different commits
 * of the other instances, and saves last-write-wins, so two instances may dispatch the same order. The schema keeps
 * one courier per order and one assigned order per courier, so a race shows up as a broken invariant of the four
 * every scenario checks:
 * - every BUSY courier has exactly one ASSIGNED order: a courier busy without one is never freed again;
 * - one OrderAssignedEvent per assignment, naming the courier of the order: another one is a second message out;
 * - no assigner fails: a conflict with another instance is an expected outcome, not an error;
 * - assigners at once assign as many orders as there are free couriers for: they don't keep each other from it.
 *
 * The races depend on timing, so every scenario of [RACING_SCENARIOS] runs [ROUNDS] rounds and checks them all at the
 * end. One more scenario fixes the order of the steps of two assigners instead, so its race happens on every run.
 */
fun concurrentAssignmentTests(adapters: AssignmentAdapters): TestFactory = stringSpec {
    val sut = ConcurrentAssignment(adapters)

    RACING_SCENARIOS.forEach { scenario ->
        "assigners at once ${scenario.name} keep the assignment consistent" {
            // Given: the data of every round, see RACING_SCENARIOS

            // When
            val rounds = sut.rounds(scenario)

            // Then
            rounds.shouldKeepAssignmentConsistent()
        }
    }

    "an assignment committed between the reads of another assigner keeps the assignment consistent" {
        // Given: a created order, a free courier next to it and another one far away. One assigner reads the created
        // order and waits, another one gives it to the near courier and commits, then the first one reads the free
        // couriers, finds only the far one and gives the order to it
        val given: () -> Unit = {
            adapters.orderRepository.add(createdOrder(location = maxLocation()))
            adapters.courierRepository.add(freeCourier(location = maxLocation()))
            adapters.courierRepository.add(freeCourier(location = minLocation()))
        }

        // When
        val round = sut.roundWithAssignmentBetweenReads(given = given)

        // Then
        listOf(round).shouldKeepAssignmentConsistent()
    }
}

/**
 * The scenarios whose assigners race by timing: each stores fresh data before every round, some change it as the
 * assigners start
 */
private val RACING_SCENARIOS = listOf(
    // The same couriers and orders for all assigners: they race with nothing but the commits of each other
    Scenario(
        name = "over fewer couriers than orders",
        given = {
            freeCouriers(count = 3)
            createdOrders(count = 6)
        },
    ),
    Scenario(
        name = "over more couriers than orders",
        given = {
            freeCouriers(count = 6)
            createdOrders(count = 3)
        },
    ),
    Scenario(
        name = "over as many couriers as orders",
        given = {
            freeCouriers(count = 4)
            createdOrders(count = 4)
        },
    ),
    // Every courier is as far from an order as the others, so the courier an order gets depends only on the order
    // the couriers are read in
    Scenario(
        name = "over free couriers in one cell",
        given = {
            freeCouriers(at = randomCell())
            createdOrders()
        },
    ),
    // Orders in one corner of the field and couriers in the opposite one, while couriers come up next to the orders
    // as a registered courier or one freed by movement would. An assigner reading before them gives an order to a far
    // courier, one reading after them to a near one
    Scenario(
        name = "while free couriers come up next to the orders",
        given = {
            createdOrders(at = maxLocation())
            freeCouriers(at = minLocation())
        },
        alongside = { freeCouriers(at = maxLocation()) },
    ),
    // Couriers for all orders, while new orders are created: assigners reading before and after them dispatch
    // different sets of orders
    Scenario(
        name = "while new orders are created",
        given = {
            freeCouriers(count = 2 * DELIVERIES)
            createdOrders()
        },
        alongside = { createdOrders() },
    ),
    Scenario(
        name = "with no created orders",
        given = { freeCouriers() },
    ),
    Scenario(
        name = "with every courier busy",
        given = {
            busyCouriersWithOrders()
            createdOrders()
        },
    ),
)

/**
 * A scenario of [RACING_SCENARIOS]: [given] stores the data of a round before the assigners start, [alongside], if
 * any, changes it as they start
 */
private class Scenario(
    val name: String,
    val given: RoundData.() -> Unit,
    val alongside: (RoundData.() -> Unit)? = null,
)

/**
 * Stores the data of a round through the adapters: [DELIVERIES] of a kind unless the count is given, at the cell
 * given or at random cells picked by [random]
 */
private class RoundData(
    private val adapters: AssignmentAdapters,
    private val random: Random,
) {
    fun freeCouriers(
        count: Int = DELIVERIES,
        at: Location? = null,
    ) {
        repeat(count) {
            adapters.courierRepository.add(freeCourier(location = at ?: randomCell()))
        }
    }

    fun createdOrders(
        count: Int = DELIVERIES,
        at: Location? = null,
    ) {
        repeat(count) {
            adapters.orderRepository.add(createdOrder(location = at ?: randomCell()))
        }
    }

    /**
     * Couriers busy with orders of their own, an order each
     */
    fun busyCouriersWithOrders(count: Int = DELIVERIES) {
        repeat(count) {
            val courier = busyCourier(location = randomCell())
            adapters.courierRepository.add(courier)
            adapters.orderRepository.add(
                assignedOrder(
                    location = randomCell(),
                    courier = courier,
                )
            )
        }
    }

    fun randomCell(): Location = randomLocation(random)
}

private fun List<Round>.shouldKeepAssignmentConsistent() {
    assertSoftly {
        withClue("every BUSY courier has exactly one ASSIGNED order and the other way round") {
            violations { it.couriersOutOfStepWithOrders() }.shouldBeEmpty()
        }
        withClue("one OrderAssignedEvent per assignment, naming the courier of the order") {
            violations { it.eventsOutOfStepWithAssignments() }.shouldBeEmpty()
        }
        withClue("no assigner fails: a conflict with another instance is an expected outcome") {
            flatMap { it.assignerOutcomes }.failuresByType().shouldBeEmpty()
        }
        withClue("assigners at once assign as many orders as there are free couriers for") {
            violations { listOfNotNull(it.progressShortfall()) }.shouldBeEmpty()
        }
    }
}

private fun List<Round>.violations(of: (Round) -> List<String>): List<String> =
    flatMapIndexed { index, round ->
        of(round).map { "round ${index + 1}: $it" }
    }

/**
 * Runs the rounds of a scenario: one assignment use case per application instance, all on the same adapters, as the
 * instances share one database
 */
private class ConcurrentAssignment(
    private val adapters: AssignmentAdapters,
) {
    private val assigners = List(ASSIGNERS) { assigner(adapters.courierRepository) }
    private val eventDeserializer = EventDeserializer()

    /**
     * [ROUNDS] rounds of [scenario], each on a clean database: stores the data of the round, then starts every
     * assigner and the change the scenario makes alongside, if any, at the same moment
     */
    fun rounds(scenario: Scenario): List<Round> {
        // The same data on every run, fresh data in every round
        val data = RoundData(
            adapters = adapters,
            random = Random(SEED),
        )
        val alongside = scenario.alongside?.let { change -> { change(data) } }
        return List(ROUNDS) {
            round(
                given = { scenario.given(data) },
                assignerRuns = assigners.map { assigner -> { assigner() } },
                alongside = alongside,
            )
        }
    }

    /**
     * One round on a clean database with the steps of two assigners in a fixed order: stores the data of the round
     * with [given], then one assigner reads the created orders, the other one runs and commits, and only then the
     * first one reads the free couriers and goes on. A failure of the other assigner fails the first one
     */
    fun roundWithAssignmentBetweenReads(given: () -> Unit): Round {
        val otherAssigner = assigner(adapters.courierRepository)
        // The use case reads the created orders first, so the other assigner runs between the reads. On a thread of
        // its own: on this one it would join the transaction of the waiting assigner
        val waitingAssigner = assigner(
            courierRepository = object : CourierRepositoryPort by adapters.courierRepository {
                override fun getAllFree(): Collection<Courier> {
                    var failure: Throwable? = null
                    thread { failure = runCatching { otherAssigner() }.exceptionOrNull() }.join()
                    failure?.let { throw it }
                    return adapters.courierRepository.getAllFree()
                }
            },
        )
        return round(
            given = given,
            assignerRuns = listOf(waitingAssigner::invoke),
            alongside = null,
        )
    }

    private fun round(
        given: () -> Unit,
        assignerRuns: List<() -> Unit>,
        alongside: (() -> Unit)?,
    ): Round {
        PostgresTestContainer.cleanData()
        given()
        val createdBefore = adapters.orderRepository.getAllCreated().map { it.id }.toSet()
        val assignedBefore = assignedOrders().keys
        val freeCouriersBefore = adapters.courierRepository.getAllFree().size
        val actions = assignerRuns + listOfNotNull(alongside)

        val outcomes = StartGate.run(
            threads = actions.size,
            timeout = ROUND_TIMEOUT,
        ) { thread ->
            actions[thread]()
        }

        // The change made alongside is not under test: if it failed, the round shows nothing
        outcomes.drop(assignerRuns.size).forEach { it.getOrThrow() }
        return Round(
            assignerOutcomes = outcomes.take(assignerRuns.size),
            createdBefore = createdBefore,
            assignedBefore = assignedBefore,
            freeCouriersBefore = freeCouriersBefore,
            assignedOrders = assignedOrders(),
            busyCourierIds = adapters.courierRepository.getAllBusy().map { it.id }.toSet(),
            assignedEvents = assignedEvents(),
        )
    }

    private fun assigner(courierRepository: CourierRepositoryPort) = AssignCourierToOrderUseCase(
        orderRepository = adapters.orderRepository,
        courierRepository = courierRepository,
        dispatchOrderToCourierBusinessRule = DispatchOrderToCourierBusinessRuleImpl(),
        unitOfWork = adapters.unitOfWork,
        outboxEventRepositoryPort = adapters.outboxEventRepository,
    )

    private fun assignedOrders(): Map<UUID, UUID> = adapters.orderRepository
        .getAllAssigned()
        .associate { order -> order.id to checkNotNull(order.courierId) }

    // The relay adapters read the outbox with row locks, which need a transaction
    private fun assignedEvents(): List<OrderAssignedEvent> {
        var messages = emptyList<BoxEventMessage>()
        adapters.unitOfWork.executeInTransaction {
            messages = adapters.outboxRelayRepository.findMessagesInStatuses(
                statuses = setOf(BoxEventMessageStatus.TO_BE_PROCESSED),
                batchSize = OUTBOX_READ_LIMIT,
            )
        }
        return messages
            .filter { it.eventType == OrderAssignedEvent::class.java }
            .map { message ->
                eventDeserializer.deserialize(
                    serializedEvent = message.payload,
                    eventClassType = message.eventType,
                ) as OrderAssignedEvent
            }
    }
}

/**
 * What a round left in the database, next to what it started from
 */
private class Round(
    val assignerOutcomes: List<Result<Unit>>,
    private val createdBefore: Set<UUID>,
    private val assignedBefore: Set<UUID>,
    private val freeCouriersBefore: Int,
    private val assignedOrders: Map<UUID, UUID>,
    private val busyCourierIds: Set<UUID>,
    private val assignedEvents: List<OrderAssignedEvent>,
) {
    /**
     * BUSY couriers without an ASSIGNED order and ASSIGNED orders whose courier is not BUSY
     */
    fun couriersOutOfStepWithOrders(): List<String> {
        val couriersWithOrders = assignedOrders.values.toSet()
        val busyWithoutOrder = (busyCourierIds - couriersWithOrders)
            .map { "courier $it is BUSY without an ASSIGNED order" }
        val assignedToNotBusy = assignedOrders
            .filterValues { it !in busyCourierIds }
            .map { (order, courier) -> "order $order is ASSIGNED to courier $courier, who is not BUSY" }
        return busyWithoutOrder + assignedToNotBusy
    }

    /**
     * Orders the round assigned without exactly one OrderAssignedEvent naming their courier, and events of orders
     * the round did not assign
     */
    fun eventsOutOfStepWithAssignments(): List<String> {
        val assignedInRound = assignedOrders - assignedBefore
        val eventCouriersByOrder = assignedEvents.groupBy(
            keySelector = { it.orderId },
            valueTransform = { it.courierId },
        )
        val assignmentsOutOfStep = assignedInRound.mapNotNull { (order, courier) ->
            val eventCouriers = eventCouriersByOrder[order].orEmpty()
            when (eventCouriers) {
                listOf(courier) -> null
                else -> "order $order is ASSIGNED to courier $courier, its OrderAssignedEvents name $eventCouriers"
            }
        }
        val eventsOfOrdersNotAssigned = (eventCouriersByOrder.keys - assignedInRound.keys)
            .map { "order $it was not assigned by the round, but has an OrderAssignedEvent" }
        return assignmentsOutOfStep + eventsOfOrdersNotAssigned
    }

    /**
     * Says how many orders the round assigned if that is fewer than the orders created before it that the free
     * couriers were enough for, null otherwise
     */
    fun progressShortfall(): String? {
        val possible = minOf(createdBefore.size, freeCouriersBefore)
        val assigned = assignedOrders.keys.count { it in createdBefore }
        return "$assigned of the created orders are assigned, $possible could be".takeIf { assigned < possible }
    }
}
