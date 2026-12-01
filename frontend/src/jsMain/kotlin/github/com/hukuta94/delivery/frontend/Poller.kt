package github.com.hukuta94.delivery.frontend

import github.com.hukuta94.delivery.frontend.api.DeliveryApi
import github.com.hukuta94.delivery.frontend.motion.FieldState
import kotlinx.browser.window
import kotlin.js.Promise

/**
 * Polls the active orders, then the couriers, into the [state] every [intervalMs]:
 * - a failed request keeps its part of the state
 * - a poll is skipped while the previous one waits, so a slow API doesn't pile requests up
 * - orders first: then the courier of a completed order is always at it or on its way;
 *   the other way round, the order could wait for a courier already gone
 */
class Poller(
    private val state: FieldState,
    private val intervalMs: Int,
) {
    private var waiting = false

    /** Polls at once, then every [intervalMs]. */
    fun start() {
        poll()
        window.setInterval(
            handler = ::poll,
            timeout = intervalMs,
        )
    }

    private fun poll() {
        if (waiting) return
        waiting = true
        pollOrders()
            .then { pollCouriers() }
            .then { waiting = false }
    }

    private fun pollOrders(): Promise<Unit> = DeliveryApi.activeOrders()
        .then { orders ->
            state.updateOrders(
                polled = orders,
                now = window.performance.now(),
            )
        }
        .catch { error ->
            console.error("Active orders are not polled", error)
        }

    private fun pollCouriers(): Promise<Unit> = DeliveryApi.couriers()
        .then { couriers ->
            state.updateCouriers(
                polled = couriers,
                now = window.performance.now(),
            )
        }
        .catch { error ->
            console.error("Couriers are not polled", error)
        }
}
