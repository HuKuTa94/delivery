package github.com.hukuta94.delivery.frontend.motion

import github.com.hukuta94.delivery.frontend.model.Courier
import github.com.hukuta94.delivery.frontend.model.Location
import github.com.hukuta94.delivery.frontend.model.Position
import github.com.hukuta94.delivery.frontend.model.toPosition

/**
 * Drawn duration of one app step of a courier.
 * The app steps about once a second, so a courier arrives right at its next step, without pauses.
 */
const val COURIER_MOVE_MS = 1000.0

/**
 * The [courier] of the last poll, moving along the grid from [from] through the [waypoints] since [start]:
 * - [from]: where it was drawn when a poll found it elsewhere
 * - [waypoints]: locations polled since, the last one is the [courier]'s
 * - passes every waypoint, the delivered order included, even if a poll finds it further on
 * - goes [speed] cells in [COURIER_MOVE_MS]; a shorter way takes its share of it, a longer one all of it
 * - times are ms of `performance.now()`
 */
data class CourierMotion(
    val courier: Courier,
    private val from: Position = courier.location.toPosition(),
    private val waypoints: List<Location> = listOf(courier.location),
    private val start: Double = 0.0,
    private val speed: Double = 0.0,
    private val lastStep: Double = 0.0,
) {
    private val corners = listOf(from) + waypoints.map { it.toPosition() }

    /** Distance of each of the [corners] from [from] along the way. */
    private val distances = corners
        .zipWithNext(Position::gridDistanceTo)
        .runningFold(0.0) { total, leg -> total + leg }

    private val length = distances.last()

    private val duration = if (length > 0 && length < speed) COURIER_MOVE_MS * length / speed else COURIER_MOVE_MS

    /** Drawn position at [now]. */
    fun positionAt(now: Double): Position {
        val distance = distanceAt(now)
        val next = distances.indexOfFirst { distance <= it }.coerceAtLeast(1)
        return corners[next - 1].alongGridTo(
            to = corners[next],
            distance = distance - distances[next - 1],
        )
    }

    /**
     * Drawn busy at [now]:
     * - always while moving: the app moves only couriers with an order, a poll may miss it busy
     * - once stopped, as the last poll found it
     */
    fun isBusyAt(now: Double): Boolean = reachedAt(now) < waypoints.size || courier.busy

    /** Whether the courier has reached the [location] by [now]. */
    fun hasBeenAt(
        location: Location,
        now: Double,
    ): Boolean = location in waypoints.take(reachedAt(now))

    /**
     * Motion after a poll found the courier as [polled] at [now]:
     * - same location: keeps on its way
     * - elsewhere: goes there from its drawn position, through the waypoints not reached yet
     * - speed: the longer of the last two steps, as the last step to an order may be shorter than the speed
     */
    fun afterPoll(
        polled: Courier,
        now: Double,
    ): CourierMotion {
        if (polled.location == courier.location) return copy(courier = polled)
        val step = courier.location.toPosition().gridDistanceTo(polled.location.toPosition())
        return copy(
            courier = polled,
            from = positionAt(now),
            waypoints = waypoints.drop(reachedAt(now)) + polled.location,
            start = now,
            speed = maxOf(step, lastStep),
            lastStep = step,
        )
    }

    /** Number of [waypoints] reached by [now]. */
    private fun reachedAt(now: Double): Int {
        val distance = distanceAt(now)
        return distances.drop(1).count { it <= distance }
    }

    private fun distanceAt(now: Double): Double = ((now - start) / duration).coerceIn(0.0, 1.0) * length
}
