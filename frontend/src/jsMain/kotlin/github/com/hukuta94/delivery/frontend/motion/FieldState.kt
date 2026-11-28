package github.com.hukuta94.delivery.frontend.motion

import github.com.hukuta94.delivery.frontend.model.Courier
import github.com.hukuta94.delivery.frontend.model.Field
import github.com.hukuta94.delivery.frontend.model.Order
import github.com.hukuta94.delivery.frontend.model.Position

/**
 * The couriers and the orders on the [field] as the polls found them, by id. The polls write it, the drawing reads its
 * frames. Times are in ms of the page clock (`performance.now()`).
 */
class FieldState(val field: Field) {
    private var couriers: Map<String, CourierMotion> = emptyMap()
    private var activeOrders: Map<String, Order> = emptyMap()

    /**
     * The orders the polls no longer find active while a courier may still be on its way to them, by id.
     */
    private var completedOrders: Map<String, CompletedOrder> = emptyMap()

    /**
     * Puts the couriers new to the [polled] ones where they stand, moves the known ones on to where the poll found
     * them (see [CourierMotion.afterPoll]) and removes the ones the poll misses.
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
     * Makes the [polled] orders the active ones, and an active order they miss a completed one. The app completes an
     * order as its courier steps onto it, but on the field the courier gets there only by the end of its move. So
     * a completed order is drawn until a courier has been at its location, or for [COMPLETED_ORDER_MOVES] moves when
     * none gets there, e.g. as the couriers are not polled.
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

    /**
     * What is drawn at [now]: the active orders, the completed ones a courier is still on its way to, and the couriers
     * where they are on their way.
     */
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
         * The polls read the orders and the couriers at different moments, so the courier of a completed order may be
         * polled at its location a poll later, and then takes a move to get there: three moves leave one to spare.
         */
        const val COMPLETED_ORDER_MOVES = 3
    }
}

/**
 * The orders and the couriers to draw at a moment.
 */
data class Frame(
    val orders: List<Order>,
    val couriers: List<DrawnCourier>,
)

/**
 * A courier at the [position] it is drawn at, in the color of a [busy] or a free one.
 */
data class DrawnCourier(
    val position: Position,
    val busy: Boolean,
)
