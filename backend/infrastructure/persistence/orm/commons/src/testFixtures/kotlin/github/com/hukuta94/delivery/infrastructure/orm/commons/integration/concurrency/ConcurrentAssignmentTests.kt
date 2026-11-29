package github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency

import github.com.hukuta94.delivery.core.application.port.repository.domain.CourierRepositoryPort
import github.com.hukuta94.delivery.core.application.usecase.order.AssignCourierToOrderUseCase
import github.com.hukuta94.delivery.core.domain.aggregate.courier.Courier
import github.com.hukuta94.delivery.core.domain.aggregate.courier.freeCourier
import github.com.hukuta94.delivery.core.domain.aggregate.order.OrderAssignedEvent
import github.com.hukuta94.delivery.core.domain.aggregate.order.createdOrder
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
import kotlinx.coroutines.runBlocking
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.seconds

private const val ASSIGNERS = 4
private const val ROUNDS = 30
private val ROUND_TIMEOUT = 10.seconds

/**
 * Courier assignment by several instances at once:
 * - [ASSIGNERS] use cases, each in its own transaction, start together at a [StartGate];
 * - expected: every order goes to one courier, with one OrderAssignedEvent;
 * - racing scenarios repeat [ROUNDS] rounds, the last test fixes the order of the steps.
 */
fun concurrentAssignmentTests(adapters: PersistenceAdapters): TestFactory = stringSpec {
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
        // Given: a created order, a free courier next to it, another one far away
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

/** Scenarios that race by timing, on fresh data every round */
private val RACING_SCENARIOS = listOf(
    // Assigners race only with the commits of each other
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
    // Equal distances: the courier an order gets depends only on the order of the reads
    Scenario(
        name = "over free couriers at one location",
        given = {
            freeCouriers(at = randomLocation(random))
            createdOrders()
        },
    ),
    // Near couriers come up during the round: assigners reading before and after them pick different couriers
    Scenario(
        name = "while free couriers come up next to the orders",
        given = {
            createdOrders(at = maxLocation())
            freeCouriers(at = minLocation())
        },
        alongside = { freeCouriers(at = maxLocation()) },
    ),
    // New orders come up during the round: assigners reading before and after them dispatch different orders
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

/** [given]: the data of a round; [alongside]: a change made while the assigners run */
private class Scenario(
    val name: String,
    val given: RoundData.() -> Unit,
    val alongside: (RoundData.() -> Unit)? = null,
)

private fun List<Round>.shouldKeepAssignmentConsistent() {
    assertSoftly {
        withClue("every BUSY courier has exactly one ASSIGNED order and the other way round") {
            violations { round ->
                couriersOutOfStepWithOrders(
                    assignedOrders = round.assignedOrders,
                    busyCourierIds = round.busyCourierIds,
                )
            }.shouldBeEmpty()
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

/** Runs the rounds: one use case per instance, all on the same adapters, i.e. one database */
private class ConcurrentAssignment(
    private val adapters: PersistenceAdapters,
) {
    private val assigners = List(ASSIGNERS) { assigner(adapters.courierRepository) }

    /** [ROUNDS] rounds, each on a clean database, with every assigner and the change alongside started at once */
    suspend fun rounds(scenario: Scenario): List<Round> {
        // The same data on every run, fresh data in every round
        val data = RoundData(adapters)
        val alongside = scenario.alongside?.let { change -> suspend { change(data) } }
        return List(ROUNDS) {
            round(
                given = { scenario.given(data) },
                assignerRuns = assigners.map { assigner -> suspend { assigner() } },
                alongside = alongside,
            )
        }
    }

    /**
     * One round with a fixed order of steps:
     * - one assigner reads the created orders and waits;
     * - another one runs and commits;
     * - the first one reads the free couriers and goes on.
     */
    suspend fun roundWithAssignmentBetweenReads(given: () -> Unit): Round {
        val otherAssigner = assigner(adapters.courierRepository)
        // The other assigner runs before getAllFree, the second read, on its own thread: not to join this transaction
        val waitingAssigner = assigner(
            courierRepository = object : CourierRepositoryPort by adapters.courierRepository {
                override fun getAllFree(): Collection<Courier> {
                    var failure: Throwable? = null
                    thread { failure = runCatching { runBlocking { otherAssigner() } }.exceptionOrNull() }.join()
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

    private suspend fun round(
        given: () -> Unit,
        assignerRuns: List<suspend () -> Unit>,
        alongside: (suspend () -> Unit)?,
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

        // The change alongside is not under test: its failure fails the round
        outcomes.drop(assignerRuns.size).forEach { it.getOrThrow() }
        return Round(
            assignerOutcomes = outcomes.take(assignerRuns.size),
            createdBefore = createdBefore,
            assignedBefore = assignedBefore,
            freeCouriersBefore = freeCouriersBefore,
            assignedOrders = assignedOrders(),
            busyCourierIds = adapters.courierRepository.getAllBusy().map { it.id }.toSet(),
            assignedEvents = adapters.outboxEvents(OrderAssignedEvent::class.java),
        )
    }

    private fun assigner(courierRepository: CourierRepositoryPort) = AssignCourierToOrderUseCase(
        orderRepository = adapters.orderRepository,
        courierRepository = courierRepository,
        dispatchOrderToCourierBusinessRule = DispatchOrderToCourierBusinessRuleImpl(),
        atomicOperator = adapters.atomicOperator,
        outboxEventRepositoryPort = adapters.outboxEventRepository,
        jobLock = adapters.jobLock,
    )

    private fun assignedOrders(): Map<UUID, UUID> = adapters.orderRepository
        .getAllAssigned()
        .associate { order -> order.id to checkNotNull(order.courierId) }
}

/** The state before and after a round */
private class Round(
    val assignerOutcomes: List<Result<Unit>>,
    private val createdBefore: Set<UUID>,
    private val assignedBefore: Set<UUID>,
    private val freeCouriersBefore: Int,
    val assignedOrders: Map<UUID, UUID>,
    val busyCourierIds: Set<UUID>,
    private val assignedEvents: List<OrderAssignedEvent>,
) {
    /**
     * Assigned orders without exactly one OrderAssignedEvent naming their courier, and events of orders not assigned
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

    /** Fewer assigned orders than the free couriers were enough for, or null */
    fun progressShortfall(): String? {
        val possible = minOf(createdBefore.size, freeCouriersBefore)
        val assigned = assignedOrders.keys.count { it in createdBefore }
        return "$assigned of the created orders are assigned, $possible could be".takeIf { assigned < possible }
    }
}
