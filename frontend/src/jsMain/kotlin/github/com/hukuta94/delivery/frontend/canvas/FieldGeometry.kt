package github.com.hukuta94.delivery.frontend.canvas

import github.com.hukuta94.delivery.frontend.model.Field
import github.com.hukuta94.delivery.frontend.model.Position

/**
 * Cells of the [field] on a [width] × [height] canvas in pixels:
 * - square, as large as the canvas fits
 * - [Field.min] in the top left corner, `y` grows downwards
 */
class FieldGeometry(
    private val field: Field,
    width: Double,
    height: Double,
) {
    val cellSize = minOf(width / field.columns, height / field.rows)

    /** Cell center at the [position] in pixels, between two centers while the courier moves. */
    fun centerOf(position: Position) = Point(
        x = (position.x - field.min.x) * cellSize + cellSize / 2,
        y = (position.y - field.min.y) * cellSize + cellSize / 2,
    )
}

/** Canvas point in pixels from the top left corner. */
data class Point(
    val x: Double,
    val y: Double,
)
