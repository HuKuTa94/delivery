package github.com.hukuta94.delivery.frontend.canvas

import github.com.hukuta94.delivery.frontend.model.Field
import github.com.hukuta94.delivery.frontend.model.Position

/**
 * Where the cells of the [field] are on a canvas of [width] × [height] pixels. The cells are square and as large as
 * the canvas fits them; the cell of [Field.min] is in the top left corner and `y` grows downwards, as on the canvas.
 */
class FieldGeometry(
    private val field: Field,
    width: Double,
    height: Double,
) {
    val cellSize = minOf(width / field.columns, height / field.rows)

    /**
     * The center of a cell at the [position], in pixels: between the centers of two cells of the field while the
     * position is between two locations.
     */
    fun centerOf(position: Position) = Point(
        x = (position.x - field.min.x) * cellSize + cellSize / 2,
        y = (position.y - field.min.y) * cellSize + cellSize / 2,
    )
}

/**
 * A point of the canvas, in pixels from its top left corner.
 */
data class Point(
    val x: Double,
    val y: Double,
)
