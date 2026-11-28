package github.com.hukuta94.delivery.core.domain.common

import arrow.core.raise.either
import github.com.hukuta94.delivery.core.domain.BusinessError
import github.com.hukuta94.delivery.core.domain.ValueObject
import kotlin.math.abs

data class Location private constructor(
    val x: Int,
    val y: Int,
) : ValueObject {

    fun distanceTo(other: Location): Int {
        val xDelta = this.x - other.x
        val yDelta = this.y - other.y

        return abs(xDelta) + abs(yDelta)
    }

    companion object {

        /**
         * The smallest valid coordinate, on either axis.
         */
        const val MIN_COORDINATE = 1

        /**
         * The largest valid coordinate, on either axis.
         */
        const val MAX_COORDINATE = 10

        private val VALID_COORDINATE_RANGE = MIN_COORDINATE..MAX_COORDINATE

        fun of(x: Int, y: Int) = either {
            if (x !in VALID_COORDINATE_RANGE || y !in VALID_COORDINATE_RANGE) {
                raise(Error.CoordinatesOutOfRange(x, y))
            }
            Location(x, y)
        }

        fun random() = Location(
            x = (VALID_COORDINATE_RANGE).random(),
            y = (VALID_COORDINATE_RANGE).random(),
        )
    }

    sealed class Error(
        override val message: String,
    ) : BusinessError {
        data class CoordinatesOutOfRange internal constructor(
            val x: Int,
            val y: Int,
        ) : Error("Location coordinates must be in range $VALID_COORDINATE_RANGE. Actual coordinates are x=$x; y=$y")
    }
}
