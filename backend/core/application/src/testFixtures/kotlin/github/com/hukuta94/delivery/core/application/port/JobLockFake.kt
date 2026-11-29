package github.com.hukuta94.delivery.core.application.port

import kotlin.time.Duration

/** Gives every job unless [heldByAnotherInstance]; [minIntervals] are those the runs asked for, by job */
class JobLockFake : JobLockPort {

    var heldByAnotherInstance = false

    val minIntervals = mutableMapOf<String, Duration>()

    override fun tryLock(
        job: String,
        minInterval: Duration,
    ): Boolean {
        minIntervals[job] = minInterval
        return !heldByAnotherInstance
    }
}
