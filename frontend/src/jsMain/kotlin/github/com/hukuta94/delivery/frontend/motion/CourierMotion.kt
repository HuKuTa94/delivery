package github.com.hukuta94.delivery.frontend.motion

import github.com.hukuta94.delivery.frontend.model.Courier
import github.com.hukuta94.delivery.frontend.model.Location
import github.com.hukuta94.delivery.frontend.model.Position
import github.com.hukuta94.delivery.frontend.model.toPosition

/**
 * Time a courier is drawn going a step of the app, as many cells as its speed. The app steps the couriers about once
 * a second, so a courier arrives about when it takes the next step and doesn't stand between the steps.
 */
const val COURIER_MOVE_MS = 1000.0

/**
 * The [courier] the last poll found, on its way along the grid from [from] through the [waypoints] since [start].
 * [from] is where it was drawn when a poll found it elsewhere, the [waypoints] are the locations the polls found it at
 * since, the last one being the location of the [courier]. So it passes every location it was found at, the order it
 * delivers included, even when a poll finds it further on before it gets there.
 *
 * The courier goes [speed] cells, a step of the app, in [COURIER_MOVE_MS]. A shorter way takes its share of that time
 * and a longer one all of it, so the courier catches up with a poll that found it further on.
 * Times are in ms of the page clock (`performance.now()`).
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

    /**
     * The distance of each of the [corners] from [from] along the way.
     */
    private val distances = corners
        .zipWithNext(Position::gridDistanceTo)
        .runningFold(0.0) { total, leg -> total + leg }

    private val length = distances.last()

    private val duration = if (length > 0 && length < speed) COURIER_MOVE_MS * length / speed else COURIER_MOVE_MS

    /**
     * Where the courier is drawn at [now].
     */
    fun positionAt(now: Double): Position {
        val distance = distanceAt(now)
        val next = distances.indexOfFirst { distance <= it }.coerceAtLeast(1)
        return corners[next - 1].alongGridTo(
            to = corners[next],
            distance = distance - distances[next - 1],
        )
    }

    /**
     * Whether the courier is drawn busy at [now]. On its way it always is, as the app moves only the couriers with an
     * order, though the polls may miss it busy. Once it stops, it is as the last poll found it.
     */
    fun isBusyAt(now: Double): Boolean = reachedAt(now) < waypoints.size || courier.busy

    /**
     * Whether the courier has got to the [location] on its way by [now].
     */
    fun hasBeenAt(
        location: Location,
        now: Double,
    ): Boolean = location in waypoints.take(reachedAt(now))

    /**
     * The motion after a poll found the courier as [polled] at [now]. Found at the same location, it keeps on its way.
     * Found elsewhere, it goes there from where it is drawn at [now], through the waypoints it hasn't got to yet.
     * Its speed is the longer of its last two steps: a step of the app is as long as the speed of the courier, except
     * the last one to an order closer than that.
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

    /**
     * How many of the [waypoints] the courier has got to by [now].
     */
    private fun reachedAt(now: Double): Int {
        val distance = distanceAt(now)
        return distances.drop(1).count { it <= distance }
    }

    private fun distanceAt(now: Double): Double = ((now - start) / duration).coerceIn(0.0, 1.0) * length
}
