package github.com.hukuta94.delivery.frontend

import github.com.hukuta94.delivery.frontend.api.DeliveryApi
import github.com.hukuta94.delivery.frontend.canvas.FieldPainter
import github.com.hukuta94.delivery.frontend.model.Field
import github.com.hukuta94.delivery.frontend.motion.FieldState
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.HTMLButtonElement
import org.w3c.dom.HTMLCanvasElement

/** Poll interval and retry delay of the field load. */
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
    loadField { field ->
        showField(
            canvas = canvas,
            field = field,
        )
    }
}

/** Creates an order per click, without waiting for the field; a failure is only logged. */
private fun createOrder() {
    DeliveryApi.createOrder().catch { error ->
        console.error("Order is not created", error)
    }
}

/** Loads the field, retrying until the API answers. */
private fun loadField(onLoaded: (Field) -> Unit) {
    DeliveryApi.field().then(
        onFulfilled = onLoaded,
        onRejected = { error ->
            console.error("Field is not loaded, retrying", error)
            window.setTimeout(
                handler = { loadField(onLoaded) },
                timeout = POLL_INTERVAL_MS,
            )
        },
    )
}

/** Polls and draws the couriers and orders on the [field]. */
private fun showField(
    canvas: HTMLCanvasElement,
    field: Field,
) {
    val state = FieldState(field)
    Poller(
        state = state,
        intervalMs = POLL_INTERVAL_MS,
    ).start()
    FieldPainter(
        canvas = canvas,
        state = state,
    ).start()
}
