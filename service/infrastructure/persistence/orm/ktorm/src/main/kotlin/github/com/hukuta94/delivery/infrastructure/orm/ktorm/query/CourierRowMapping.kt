package github.com.hukuta94.delivery.infrastructure.orm.ktorm.query

import github.com.hukuta94.delivery.core.application.query.courier.CourierResponse
import github.com.hukuta94.delivery.core.domain.aggregate.courier.CourierStatus
import github.com.hukuta94.delivery.infrastructure.orm.commons.toLocationResponse
import github.com.hukuta94.delivery.infrastructure.orm.ktorm.notNull
import github.com.hukuta94.delivery.infrastructure.orm.ktorm.table.CourierTable
import org.ktorm.database.Database
import org.ktorm.dsl.Query
import org.ktorm.dsl.QueryRowSet
import org.ktorm.dsl.from
import org.ktorm.dsl.select

/**
 * Selects the columns of the couriers table that [toCourierResponse] maps.
 */
internal fun Database.selectCouriers(): Query = from(CourierTable)
    .select(
        CourierTable.id,
        CourierTable.name,
        CourierTable.location,
        CourierTable.transportId,
        CourierTable.statusId,
    )

/**
 * Maps a row of [selectCouriers] to the response of the courier queries.
 */
internal fun QueryRowSet.toCourierResponse() = CourierResponse(
    id = notNull(CourierTable.id),
    name = notNull(CourierTable.name),
    location = notNull(CourierTable.location).toLocationResponse(),
    transportId = notNull(CourierTable.transportId),
    status = CourierStatus.from(notNull(CourierTable.statusId)).name,
)
