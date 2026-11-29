package github.com.hukuta94.delivery.core.application.port

import kotlin.time.Duration

/**
 * Lets one instance of the application at a time run a job:
 * - taken inside the atomic block of the run, held until the block ends;
 * - a run that is rolled back doesn't count as a start.
 */
interface JobLockPort {

    /**
     * Takes [job] for the running atomic block, never waiting for another instance.
     *
     * @return `false` when another instance holds [job] or started it less than [minInterval] ago: skip this run
     */
    fun tryLock(
        job: String,
        minInterval: Duration,
    ): Boolean
}
