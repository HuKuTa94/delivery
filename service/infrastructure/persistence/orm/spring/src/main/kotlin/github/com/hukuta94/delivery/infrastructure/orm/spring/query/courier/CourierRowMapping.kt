package github.com.hukuta94.delivery.infrastructure.orm.spring.query.courier

import github.com.hukuta94.delivery.core.application.query.common.LocationResponse
import github.com.hukuta94.delivery.core.application.query.courier.CourierResponse
import github.com.hukuta94.delivery.core.domain.aggregate.courier.CourierStatus
import github.com.hukuta94.delivery.infrastructure.orm.commons.Couriers.Column.ID
import github.com.hukuta94.delivery.infrastructure.orm.commons.Couriers.Column.LOCATION
import github.com.hukuta94.delivery.infrastructure.orm.commons.Couriers.Column.NAME
import github.com.hukuta94.delivery.infrastructure.orm.commons.Couriers.Column.STATUS_ID
import github.com.hukuta94.delivery.infrastructure.orm.commons.Couriers.Column.TRANSPORT_ID
import github.com.hukuta94.delivery.infrastructure.orm.spring.model.converter.LocationConverter
import java.sql.ResultSet
import java.util.UUID

/**
 * Maps the current row of the couriers table to the response of the courier queries.
 */
internal fun ResultSet.toCourierResponse(locationConverter: LocationConverter): CourierResponse {
    val location = locationConverter.convertToEntityAttribute(getString(LOCATION))
    return CourierResponse(
        id = getObject(ID, UUID::class.java),
        name = getString(NAME),
        location = LocationResponse(
            x = location.x,
            y = location.y,
        ),
        transportId = getInt(TRANSPORT_ID),
        status = CourierStatus.from(getInt(STATUS_ID)).name,
    )
}
