package github.com.hukuta94.delivery.frontend.canvas

import github.com.hukuta94.delivery.frontend.model.Order
import github.com.hukuta94.delivery.frontend.model.toPosition
import github.com.hukuta94.delivery.frontend.motion.DrawnCourier
import github.com.hukuta94.delivery.frontend.motion.FieldState
import kotlinx.browser.window
import kotlinx.coroutines.awaitAnimationFrame
import org.w3c.dom.CanvasRenderingContext2D
import org.w3c.dom.HTMLCanvasElement
import kotlin.math.PI

/**
 * Draws the [state] on the [canvas] every animation frame, read-only:
 * - the grid
 * - orders as squares
 * - couriers as circles over them, busy and free in different colors
 */
class FieldPainter(
    private val canvas: HTMLCanvasElement,
    private val state: FieldState,
) {
    private val context = canvas.getContext("2d").unsafeCast<CanvasRenderingContext2D>()

    /** Draws every animation frame; never returns. */
    suspend fun run() {
        while (true) {
            drawFrame(window.awaitAnimationFrame())
        }
    }

    /** [now]: page clock time the browser passes to the frame. */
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

        /** Order square side, share of a cell. */
        private const val ORDER_SIZE = 0.7

        /** Courier circle radius, share of a cell: smaller than an order, so the order stays visible under it. */
        private const val COURIER_RADIUS = 0.25
    }
}
