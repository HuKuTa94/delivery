package github.com.hukuta94.delivery.frontend

import github.com.hukuta94.delivery.frontend.api.DeliveryApi
import github.com.hukuta94.delivery.frontend.canvas.FieldPainter
import github.com.hukuta94.delivery.frontend.model.Field
import github.com.hukuta94.delivery.frontend.motion.FieldState
import kotlinx.browser.document
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.w3c.dom.HTMLButtonElement
import org.w3c.dom.HTMLCanvasElement
import kotlin.time.Duration.Companion.milliseconds

/** Poll interval and retry delay of the field load. */
private val POLL_INTERVAL = 500.milliseconds

private const val CANVAS_ID = "field"
private const val CREATE_ORDER_BUTTON_ID = "create-order"

fun main() {
    val scope = MainScope()
    document.getElementById(CREATE_ORDER_BUTTON_ID)
        .unsafeCast<HTMLButtonElement>()
        .also {
            it.onclick = { scope.launch { createOrder() } }
        }

    val canvas = document.getElementById(CANVAS_ID).unsafeCast<HTMLCanvasElement>()
    scope.launch {
        showField(
            canvas = canvas,
            field = loadField(),
        )
    }
}

/** Creates an order per click, without waiting for the field; a failure is only logged. */
private suspend fun createOrder() {
    logFailure("Order is not created") { DeliveryApi.createOrder() }
}

/** Loads the field, retrying until the API answers. */
private suspend fun loadField(): Field {
    while (true) {
        logFailure("Field is not loaded, retrying") { DeliveryApi.field() }?.let { return it }
        delay(POLL_INTERVAL)
    }
}

/** Polls and draws the couriers and orders on the [field]; never returns. */
private suspend fun showField(
    canvas: HTMLCanvasElement,
    field: Field,
) {
    val state = FieldState(field)
    coroutineScope {
        launch {
            Poller(
                state = state,
                interval = POLL_INTERVAL,
            ).run()
        }
        launch {
            FieldPainter(
                canvas = canvas,
                state = state,
            ).run()
        }
    }
}
