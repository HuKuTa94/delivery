package github.com.hukuta94.delivery.infrastructure.orm.commons

import github.com.hukuta94.delivery.core.application.port.JobLockPort
import github.com.hukuta94.delivery.infrastructure.orm.commons.JobRuns.Column.NAME
import github.com.hukuta94.delivery.infrastructure.orm.commons.JobRuns.Column.STARTED_AT
import github.com.hukuta94.delivery.infrastructure.orm.commons.JobRuns.TABLE_NAME
import org.springframework.jdbc.core.JdbcTemplate
import javax.sql.DataSource
import kotlin.time.Duration

/**
 * [JobLockPort] on the connection of the running Spring transaction, the same for every ORM:
 * - a transaction-level advisory lock: never waits, released at commit or rollback;
 * - the start time in [TABLE_NAME], written in the same transaction.
 */
class JdbcJobLockAdapter(
    dataSource: DataSource,
) : JobLockPort {

    private val jdbc = JdbcTemplate(dataSource)

    override fun tryLock(
        job: String,
        minInterval: Duration,
    ): Boolean {
        if (jdbc.queryForObject(TRY_LOCK, Boolean::class.javaObjectType, job) != true) {
            return false
        }
        // Only the holder of the lock reads and writes the start of the job
        val startedWithin = jdbc.queryForObject(
            STARTED_WITHIN,
            Boolean::class.javaObjectType,
            job,
            minInterval.inWholeMilliseconds,
        )
        if (startedWithin == true) {
            return false
        }
        jdbc.update(START, job)
        return true
    }

    private companion object {
        const val TRY_LOCK = "SELECT pg_try_advisory_xact_lock(hashtext(?))"
        const val STARTED_WITHIN = "SELECT EXISTS (SELECT 1 FROM $TABLE_NAME WHERE $NAME = ? " +
            "AND $STARTED_AT > now() - ? * interval '1 millisecond')"
        const val START = "INSERT INTO $TABLE_NAME ($NAME, $STARTED_AT) VALUES (?, now()) " +
            "ON CONFLICT ($NAME) DO UPDATE SET $STARTED_AT = excluded.$STARTED_AT"
    }
}
