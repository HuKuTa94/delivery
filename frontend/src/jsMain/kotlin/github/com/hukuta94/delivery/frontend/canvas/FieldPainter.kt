package github.com.hukuta94.delivery.frontend.canvas

import github.com.hukuta94.delivery.frontend.model.Order
import github.com.hukuta94.delivery.frontend.model.toPosition
import github.com.hukuta94.delivery.frontend.motion.DrawnCourier
import github.com.hukuta94.delivery.frontend.motion.FieldState
import kotlinx.browser.window
import org.w3c.dom.CanvasRenderingContext2D
import org.w3c.dom.HTMLCanvasElement
import kotlin.math.PI

/**
 * Draws a frame of the [state] on the [canvas] on every animation frame of the browser: the grid of the field, the
 * orders as squares and the couriers as circles over them, a busy courier in another color than a free one.
 * It only reads the state.
 */
class FieldPainter(
    private val canvas: HTMLCanvasElement,
    private val state: FieldState,
) {
    private val context = canvas.getContext("2d").unsafeCast<CanvasRenderingContext2D>()

    fun start() {
        window.requestAnimationFrame(::drawFrame)
    }

    /**
     * Draws the frame at [now], the time of the page clock the browser passes to every frame.
     */
    private fun drawFrame(now: Double) {
        val width = canvas.width.toDouble()
        val height = canvas.height.toDouble()
        val geometry = FieldGeometry(
            field = state.field,
            width = width,
            height = height,
        )
        context.clearRect(
            x = 0.0,
            y = 0.0,
            w = width,
            h = height,
        )
        val frame = state.frameAt(now)
        drawGrid(geometry)
        frame.orders.forEach { order -> drawOrder(geometry, order) }
        frame.couriers.forEach { courier -> drawCourier(geometry, courier) }
        window.requestAnimationFrame(::drawFrame)
    }

    private fun drawGrid(geometry: FieldGeometry) {
        val right = state.field.columns * geometry.cellSize
        val bottom = state.field.rows * geometry.cellSize
        context.beginPath()
        for (column in 0..state.field.columns) {
            val x = column * geometry.cellSize
            context.moveTo(x, 0.0)
            context.lineTo(x, bottom)
        }
        for (row in 0..state.field.rows) {
            val y = row * geometry.cellSize
            context.moveTo(0.0, y)
            context.lineTo(right, y)
        }
        context.strokeStyle = GRID_COLOR
        context.lineWidth = GRID_LINE_WIDTH
        context.stroke()
    }

    private fun drawOrder(
        geometry: FieldGeometry,
        order: Order,
    ) {
        val center = geometry.centerOf(order.location.toPosition())
        val side = geometry.cellSize * ORDER_SIZE
        context.fillStyle = ORDER_COLOR
        context.fillRect(
            x = center.x - side / 2,
            y = center.y - side / 2,
            w = side,
            h = side,
        )
    }

    private fun drawCourier(
        geometry: FieldGeometry,
        courier: DrawnCourier,
    ) {
        val center = geometry.centerOf(courier.position)
        context.beginPath()
        context.arc(
            x = center.x,
            y = center.y,
            radius = geometry.cellSize * COURIER_RADIUS,
            startAngle = 0.0,
            endAngle = 2 * PI,
        )
        context.fillStyle = if (courier.busy) BUSY_COURIER_COLOR else FREE_COURIER_COLOR
        context.fill()
    }

    companion object {
        private const val GRID_COLOR = "#d0d0d0"
        private const val GRID_LINE_WIDTH = 1.0
        private const val ORDER_COLOR = "#90caf9"
        private const val FREE_COURIER_COLOR = "#2e7d32"
        private const val BUSY_COURIER_COLOR = "#ef6c00"

        /**
         * Share of a cell the side of an order's square takes.
         */
        private const val ORDER_SIZE = 0.7

        /**
         * Share of a cell the radius of a courier's circle takes: the circle is smaller than the square of an order, so
         * the order stays visible under the courier that delivers it.
         */
        private const val COURIER_RADIUS = 0.25
    }
}
