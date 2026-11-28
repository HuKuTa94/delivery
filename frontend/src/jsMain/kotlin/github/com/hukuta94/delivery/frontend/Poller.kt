package github.com.hukuta94.delivery.frontend

import github.com.hukuta94.delivery.frontend.api.DeliveryApi
import github.com.hukuta94.delivery.frontend.motion.FieldState
import kotlinx.browser.window
import kotlin.js.Promise

/**
 * Polls the active orders and then the couriers into the [state]. A failed request leaves its part of the state as it
 * was. A poll is skipped while the previous one still waits for the API, so a slow API doesn't pile requests up.
 *
 * The orders go first: the app completes an order as its courier steps onto its location, so the couriers read after
 * the orders always have the courier of a completed order there, or on its way there on the field. Read the other way
 * round, the couriers could have the courier gone on from the order before the orders have it completed, and the
 * order would wait on the field for a courier that already passed it.
 */
class Poller(private val state: FieldState) {
    private var waiting = false

    fun poll() {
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
