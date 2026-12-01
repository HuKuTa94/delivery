package github.com.hukuta94.delivery.frontend.model

import kotlin.math.abs
import kotlin.math.sign

/** Cell of the field at [x], [y]. */
data class Location(
    val x: Int,
    val y: Int,
)

/** Point of the field in cells: a [Location] at rest, between two locations while moving. */
data class Position(
    val x: Double,
    val y: Double,
) {
    /** Distance to the [other] position along the grid. */
    fun gridDistanceTo(other: Position): Double = abs(other.x - x) + abs(other.y - y)

    /** Point [distance] cells towards [to] along the grid: `y` first, then `x`, as the app steps a courier. */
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

/** All locations from [min] to [max] on both axes, inclusive. */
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
