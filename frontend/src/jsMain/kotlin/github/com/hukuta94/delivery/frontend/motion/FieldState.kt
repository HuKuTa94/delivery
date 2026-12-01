package github.com.hukuta94.delivery.frontend.motion

import github.com.hukuta94.delivery.frontend.model.Courier
import github.com.hukuta94.delivery.frontend.model.Field
import github.com.hukuta94.delivery.frontend.model.Order
import github.com.hukuta94.delivery.frontend.model.Position

/**
 * Polled couriers and orders on the [field], by id:
 * - the polls write it, the painter reads its frames
 * - times are ms of `performance.now()`
 */
class FieldState(val field: Field) {
    private var couriers: Map<String, CourierMotion> = emptyMap()
    private var activeOrders: Map<String, Order> = emptyMap()

    /** Orders no longer active that a courier may still be heading to, by id. */
    private var completedOrders: Map<String, CompletedOrder> = emptyMap()

    /**
     * Applies the [polled] couriers:
     * - new ones stand at their location
     * - known ones move on, see [CourierMotion.afterPoll]
     * - missing ones are removed
     */
    fun updateCouriers(
        polled: List<Courier>,
        now: Double,
    ) {
        // A courier moving on forgets the locations it has got to, so the orders it delivered there are dropped first
        dropDeliveredOrders(now)
        couriers = polled.associate { courier ->
            val motion = couriers[courier.id]?.afterPoll(
                polled = courier,
                now = now,
            ) ?: CourierMotion(courier)
            courier.id to motion
        }
    }

    /**
     * Makes the [polled] orders active, and the active ones they miss completed. A completed order is drawn:
     * - until a courier reaches it: the app completes it on the step, the drawn courier arrives by the move's end
     * - at most [COMPLETED_ORDER_MOVES] moves, e.g. while the couriers are not polled
     */
    fun updateOrders(
        polled: List<Order>,
        now: Double,
    ) {
        val active = polled.associateBy { it.id }
        val completed = (activeOrders - active.keys).mapValues { (_, order) ->
            CompletedOrder(
                order = order,
                completedAt = now,
            )
        }
        completedOrders += completed
        activeOrders = active
        dropDeliveredOrders(now)
    }

    /** What to draw at [now]: active orders, completed ones still awaiting a courier, couriers on their way. */
    fun frameAt(now: Double) = Frame(
        orders = activeOrders.values + completedOrders.values
            .filter { isAwaitingCourier(it, now) }
            .map { it.order },
        couriers = couriers.values.map { motion ->
            DrawnCourier(
                position = motion.positionAt(now),
                busy = motion.isBusyAt(now),
            )
        },
    )

    private fun dropDeliveredOrders(now: Double) {
        completedOrders = completedOrders.filterValues { isAwaitingCourier(it, now) }
    }

    private fun isAwaitingCourier(
        completed: CompletedOrder,
        now: Double,
    ): Boolean {
        val expired = now - completed.completedAt >= COMPLETED_ORDER_MOVES * COURIER_MOVE_MS
        val delivered = couriers.values.any { motion ->
            motion.hasBeenAt(
                location = completed.order.location,
                now = now,
            )
        }
        return !expired && !delivered
    }

    private data class CompletedOrder(
        val order: Order,
        val completedAt: Double,
    )

    private companion object {
        /**
         * Why 3:
         * - the courier of a completed order may be polled at it a poll later
         * - then it takes a move to get there
         * - the third move is spare
         */
        const val COMPLETED_ORDER_MOVES = 3
    }
}

/** Orders and couriers to draw at a moment. */
data class Frame(
    val orders: List<Order>,
    val couriers: List<DrawnCourier>,
)

/** Courier drawn at the [position], colored as [busy] or free. */
data class DrawnCourier(
    val position: Position,
    val busy: Boolean,
)
