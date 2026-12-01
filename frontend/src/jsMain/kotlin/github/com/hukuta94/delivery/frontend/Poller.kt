package github.com.hukuta94.delivery.frontend

import github.com.hukuta94.delivery.frontend.api.DeliveryApi
import github.com.hukuta94.delivery.frontend.motion.FieldState
import kotlinx.browser.window
import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.TimeSource

/**
 * Polls the active orders, then the couriers, into the [state] every [interval]:
 * - a failed request keeps its part of the state
 * - a poll slower than the [interval] starts the next one right after it, polls never overlap
 * - orders first: then the courier of a completed order is always at it or on its way;
 *   the other way round, the order could wait for a courier already gone
 */
class Poller(
    private val state: FieldState,
    private val interval: Duration,
) {
    /** Polls at once, then every [interval]; never returns. */
    suspend fun run() {
        while (true) {
            val started = TimeSource.Monotonic.markNow()
            pollOrders()
            pollCouriers()
            delay(interval - started.elapsedNow())
        }
    }

    private suspend fun pollOrders() {
        logFailure("Active orders are not polled") {
            state.updateOrders(
                polled = DeliveryApi.activeOrders(),
                now = window.performance.now(),
            )
        }
    }

    private suspend fun pollCouriers() {
        logFailure("Couriers are not polled") {
            state.updateCouriers(
                polled = DeliveryApi.couriers(),
                now = window.performance.now(),
            )
        }
    }
}
