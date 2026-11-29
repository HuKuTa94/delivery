package github.com.hukuta94.delivery.infrastructure.orm.ktorm.repository.domain

import github.com.hukuta94.delivery.core.application.event.EventSerializer
import github.com.hukuta94.delivery.core.application.usecase.courier.MoveCouriersUseCase
import github.com.hukuta94.delivery.core.application.usecase.order.AssignCourierToOrderUseCase
import github.com.hukuta94.delivery.core.domain.aggregate.courier.busyCourier
import github.com.hukuta94.delivery.core.domain.aggregate.order.OrderStatus
import github.com.hukuta94.delivery.core.domain.aggregate.order.assignedOrder
import github.com.hukuta94.delivery.core.domain.aggregate.order.createdOrder
import github.com.hukuta94.delivery.core.domain.common.location
import github.com.hukuta94.delivery.core.domain.rule.impl.CompleteOrderBusinessRuleImpl
import github.com.hukuta94.delivery.core.domain.rule.impl.DispatchOrderToCourierBusinessRuleImpl
import github.com.hukuta94.delivery.infrastructure.orm.commons.AtomicTransactionOperator
import github.com.hukuta94.delivery.infrastructure.orm.commons.JdbcJobLockAdapter
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.PostgresTestContainer
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency.StartGate
import github.com.hukuta94.delivery.infrastructure.orm.commons.integration.concurrency.failuresByType
import github.com.hukuta94.delivery.infrastructure.orm.ktorm.KtormTransactionTestConfig
import github.com.hukuta94.delivery.infrastructure.orm.ktorm.repository.event.KtormOutboxEventRepository
import io.kotest.assertions.assertSoftly
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.shouldBe
import org.ktorm.database.Database
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.transaction.PlatformTransactionManager
import javax.sql.DataSource
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Assignment and movement at once, as on their own schedulers:
 * - safe only while they save different rows: free couriers and created orders vs busy couriers and assigned ones;
 * - Ktorm saves every row it is given, so saving the other job's rows from a stale read overwrites its changes.
 */
internal class KtormAssignmentAndMovementRaceIT : StringSpec() {

    // Transactions as in the application: Ktorm's connectWithSpringSupport and AtomicTransactionOperator
    private val context = AnnotationConfigApplicationContext(KtormTransactionTestConfig::class.java)

    init {
        beforeTest { PostgresTestContainer.cleanData() }
        afterSpec { context.close() }

        val database = context.getBean(Database::class.java)
        val atomicOperator = AtomicTransactionOperator(context.getBean(PlatformTransactionManager::class.java))
        val jobLock = JdbcJobLockAdapter(context.getBean(DataSource::class.java))
        val orderRepository = KtormOrderRepository(database)
        val courierRepository = KtormCourierRepository(database)
        val outboxRepository = KtormOutboxEventRepository(
            database = database,
            eventSerializer = EventSerializer(),
        )

        val assignCouriers = AssignCourierToOrderUseCase(
            orderRepository = orderRepository,
            courierRepository = courierRepository,
            dispatchOrderToCourierBusinessRule = DispatchOrderToCourierBusinessRuleImpl(),
            atomicOperator = atomicOperator,
            outboxEventRepositoryPort = outboxRepository,
            jobLock = jobLock,
        )
        val moveCouriers = MoveCouriersUseCase(
            orderRepository = orderRepository,
            courierRepository = courierRepository,
            completeOrderBusinessRule = CompleteOrderBusinessRuleImpl(),
            atomicOperator = atomicOperator,
            outboxEventRepositoryPort = outboxRepository,
            jobLock = jobLock,
            // One mover per round: every round steps the couriers
            minInterval = Duration.ZERO,
        )

        // Couriers a step from their orders and as many created orders, then both use cases at once
        fun round(): Round {
            val deliveries = List(COURIERS_PER_ROUND) {
                val courier = busyCourier(location = location(5, 5))
                val order = assignedOrder(
                    location = location(5, 6),
                    courier = courier,
                )
                courierRepository.add(courier)
                orderRepository.add(order)
                order
            }
            repeat(COURIERS_PER_ROUND) { orderRepository.add(createdOrder()) }
            val outcomes = StartGate.run(
                threads = 2,
                timeout = 10.seconds,
            ) { thread ->
                if (thread == 0) assignCouriers() else moveCouriers()
            }
            return Round(
                deliveredOrderIds = deliveries.map { it.id },
                outcomes = outcomes,
            )
        }

        "assignment and movement at the same time leave every busy courier with exactly one assigned order" {
            // Given: every round adds its own deliveries and created orders, see round()

            // When
            val rounds = List(ROUNDS) { round() }

            // Then
            assertSoftly {
                rounds.flatMap { it.outcomes }.failuresByType().shouldBeEmpty()
                orderRepository.getAllAssigned().map { it.courierId } shouldContainExactlyInAnyOrder
                    courierRepository.getAllBusy().map { it.id }
                rounds.flatMap { it.deliveredOrderIds }
                    .map { orderRepository.getById(it).status }
                    .toSet() shouldBe setOf(OrderStatus.COMPLETED)
                // assignment did run: freed couriers took created orders
                orderRepository.getAllCreated().size shouldBeLessThan ROUNDS * COURIERS_PER_ROUND
            }
        }
    }

    private class Round(
        val deliveredOrderIds: List<UUID>,
        val outcomes: List<Result<Unit>>,
    )

    private companion object {
        const val ROUNDS = 50
        const val COURIERS_PER_ROUND = 5
    }
}
