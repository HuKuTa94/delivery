package github.com.hukuta94.delivery.frontend.model

import kotlin.math.abs
import kotlin.math.sign

/**
 * The cell of the field at [x], [y].
 */
data class Location(
    val x: Int,
    val y: Int,
)

/**
 * A point of the field in cells: a [Location] while a courier stands in it, a point between two locations while it
 * moves.
 */
data class Position(
    val x: Double,
    val y: Double,
) {
    /**
     * The length of the way from here to the [other] position along the grid.
     */
    fun gridDistanceTo(other: Position): Double = abs(other.x - x) + abs(other.y - y)

    /**
     * The point [distance] cells from here on the way to [to] along the grid: first along `y`, then along `x`, the way
     * the app steps a courier.
     */
    fun alongGridTo(
        to: Position,
        distance: Double,
    ): Position {
        val dx = to.x - x
        val dy = to.y - y
        val yDistance = minOf(distance, abs(dy))
        val xDistance = distance - yDistance
        return Position(
            x = x + sign(dx) * xDistance,
            y = y + sign(dy) * yDistance,
        )
    }
}

fun Location.toPosition() = Position(
    x = x.toDouble(),
    y = y.toDouble(),
)

/**
 * Every location from [min] to [max] on both axes, the bounds included.
 */
data class Field(
    val min: Location,
    val max: Location,
) {
    val columns = max.x - min.x + 1
    val rows = max.y - min.y + 1
}

data class Courier(
    val id: String,
    val location: Location,
    val busy: Boolean,
)

data class Order(
    val id: String,
    val location: Location,
)
