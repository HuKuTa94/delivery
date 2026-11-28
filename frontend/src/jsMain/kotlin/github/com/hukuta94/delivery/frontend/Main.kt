package github.com.hukuta94.delivery.frontend

import github.com.hukuta94.delivery.frontend.api.DeliveryApi
import github.com.hukuta94.delivery.frontend.canvas.FieldPainter
import github.com.hukuta94.delivery.frontend.motion.FieldState
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.HTMLButtonElement
import org.w3c.dom.HTMLCanvasElement

/**
 * Delay between two polls of the API, and between two attempts to load the field.
 */
private const val POLL_INTERVAL_MS = 500

private const val CANVAS_ID = "field"
private const val CREATE_ORDER_BUTTON_ID = "create-order"

fun main() {
    document.getElementById(CREATE_ORDER_BUTTON_ID)
        .unsafeCast<HTMLButtonElement>()
        .also {
            it.onclick = { createOrder() }
        }

    val canvas = document.getElementById(CANVAS_ID).unsafeCast<HTMLCanvasElement>()
    showField(canvas)
}

/**
 * Asks the app to create an order on every click, with no wait for the field: the order shows up on the field once
 * it is loaded. A failed request is only logged, the button stays for the next click.
 */
private fun createOrder() {
    DeliveryApi.createOrder().catch { error ->
        console.error("Order is not created", error)
    }
}

/**
 * Loads the field, again and again until the API answers, then polls the couriers and orders on it and draws them.
 */
private fun showField(canvas: HTMLCanvasElement) {
    DeliveryApi.field().then(
        onFulfilled = { field ->
            val state = FieldState(field)
            val poller = Poller(state)
            poller.poll()
            window.setInterval(
                handler = { poller.poll() },
                timeout = POLL_INTERVAL_MS,
            )
            FieldPainter(
                canvas = canvas,
                state = state,
            ).start()
        },
        onRejected = { error ->
            console.error("Field is not loaded, retrying", error)
            window.setTimeout(
                handler = { showField(canvas) },
                timeout = POLL_INTERVAL_MS,
            )
        },
    )
}
